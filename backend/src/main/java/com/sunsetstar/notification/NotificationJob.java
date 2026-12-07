package com.sunsetstar.notification;

import com.sunsetstar.auth.UserRepository;
import com.sunsetstar.forecast.DailyStarForecast;
import com.sunsetstar.forecast.DailySunsetForecast;
import com.sunsetstar.forecast.ForecastService;
import com.sunsetstar.forecast.SkyType;
import com.sunsetstar.global.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 알림을 켠 사용자마다 그날 점수를 계산해서, 기준 이상이면 알림을 보낸다 (기능명세서 F10 발송 규칙).
 *
 * 사용자 한 명 처리 순서
 * 1. 오늘 이 종류 알림을 이미 보냈으면 건너뛴다
 * 2. 알림 위치의 오늘 점수를 계산한다 (같은 좌표·빛 공해는 한 번만 계산)
 * 3. 30점 미만인 쉬는 날이면 건너뛴다 (알림에 넣을 추천 시간이 없다)
 * 4. 기준 점수 미만이면 건너뛴다
 * 5. 보낸 기록(notification_logs)을 "먼저" 남긴다. DB의 UNIQUE 덕분에 동시에 두 번 돌아도 한쪽만 성공한다
 * 6. 모든 기기에 보낸다. 한 기기도 받지 못했으면 5번 기록을 지운다 (보낸 알림 수에 세지 않으려고)
 *
 * 한 사용자에서 실패해도(날씨 못 받음 등) 다음 사용자는 계속 처리한다.
 */
@Service
public class NotificationJob {

    private static final Logger log = LoggerFactory.getLogger(NotificationJob.class);

    /** 사용자 한 명의 처리 결과 */
    public enum Status {
        SENT("알림을 보냈어요"),
        ALREADY_SENT("오늘 이미 보냈어요"),
        BELOW_THRESHOLD("점수가 기준보다 낮아서 보내지 않았어요"),
        REST_DAY("오늘은 30점 미만인 쉬는 날이라 추천 시간이 없어서 보내지 않았어요"),
        NO_DEVICE("알림을 받을 기기가 없어요. 이 기기에서 알림을 켰는지 확인해 주세요"),
        NO_FORECAST("오늘 예보가 없어요"),
        WEATHER_UNAVAILABLE("날씨를 가져오지 못했어요"),
        DISABLED("이 종류 알림이 꺼져 있어요"),
        NO_SETTING("알림 설정이 없어요. 먼저 알림 설정을 저장해 주세요");

        private final String message;

        Status(String message) {
            this.message = message;
        }

        public String message() {
            return message;
        }
    }

    /**
     * @param score     오늘 점수 (계산하지 못했으면 null)
     * @param devices   알림이 전달된 기기 수
     */
    public record UserResult(Status status, String message, Integer score, int threshold, int devices,
                             PushMessage notification) {

        static UserResult of(Status status, Integer score, int threshold, int devices, PushMessage notification) {
            return new UserResult(status, status.message(), score, threshold, devices, notification);
        }
    }

    private final NotificationSettingRepository settingRepository;
    private final NotificationLogRepository logRepository;
    private final UserRepository userRepository;
    private final ForecastService forecastService;
    private final NotificationSender sender;

    public NotificationJob(NotificationSettingRepository settingRepository, NotificationLogRepository logRepository,
                           UserRepository userRepository, ForecastService forecastService,
                           NotificationSender sender) {
        this.settingRepository = settingRepository;
        this.logRepository = logRepository;
        this.userRepository = userRepository;
        this.forecastService = forecastService;
        this.sender = sender;
    }

    /** 스케줄러가 부른다: 이 종류 알림을 켠 모든 사용자 처리. 결과별 사용자 수를 돌려준다 */
    public Map<Status, Integer> runAll(SkyType type, LocalDate date) {
        List<NotificationSetting> settings = type == SkyType.SUNSET
                ? settingRepository.findBySunsetEnabledTrue()
                : settingRepository.findByStarsEnabledTrue();

        Map<String, ForecastService.DayScores> scoreCache = new HashMap<>();
        Map<Status, Integer> summary = new EnumMap<>(Status.class);
        for (NotificationSetting setting : settings) {
            Status status;
            try {
                status = process(setting, type, date, scoreCache, false, false).status();
            } catch (RuntimeException e) {
                log.error("알림 처리 중 오류 (회원 {}): {}", setting.getUserId(), e.getMessage(), e);
                continue;
            }
            summary.merge(status, 1, Integer::sum);
        }
        log.info("{} 알림 {} 완료: 대상 {}명, 결과 {}", type.label(), date, settings.size(), summary);
        return summary;
    }

    /**
     * 개발용 수동 실행: 로그인한 사용자 한 명만 처리한다.
     *
     * @param ignoreThreshold  점수가 기준보다 낮아도 보낸다 (알림이 오는지 확인할 때)
     * @param ignoreDailyLimit 오늘 이미 보냈어도 또 보낸다 (기록은 하루 하나만 남는다)
     */
    public UserResult runForUser(Long userId, SkyType type, LocalDate date,
                                 boolean ignoreThreshold, boolean ignoreDailyLimit) {
        NotificationSetting setting = settingRepository.findById(userId).orElse(null);
        if (setting == null) {
            return UserResult.of(Status.NO_SETTING, null, NotificationRules.DEFAULT_THRESHOLD, 0, null);
        }
        if (!isEnabled(setting, type)) {
            return UserResult.of(Status.DISABLED, null, setting.getThreshold(), 0, null);
        }
        return process(setting, type, date, new HashMap<>(), ignoreThreshold, ignoreDailyLimit);
    }

    private UserResult process(NotificationSetting setting, SkyType type, LocalDate date,
                               Map<String, ForecastService.DayScores> scoreCache,
                               boolean ignoreThreshold, boolean ignoreDailyLimit) {
        Long userId = setting.getUserId();
        int threshold = setting.getThreshold();

        // 1. 오늘 이미 보냈는지
        boolean alreadySent = logRepository.existsByUserIdAndTypeAndSentDate(userId, type, date);
        if (alreadySent && !ignoreDailyLimit) {
            return UserResult.of(Status.ALREADY_SENT, null, threshold, 0, null);
        }

        // 2. 오늘 점수
        ForecastService.DayScores scores;
        try {
            scores = scoresFor(setting, date, scoreCache);
        } catch (ApiException e) {
            log.warn("날씨를 못 받아 알림을 건너뜁니다 (회원 {}): {}", userId, e.getMessage());
            return UserResult.of(Status.WEATHER_UNAVAILABLE, null, threshold, 0, null);
        }
        Integer score = scoreOf(scores, type);
        if (score == null) {
            return UserResult.of(Status.NO_FORECAST, null, threshold, 0, null);
        }

        // 3. 쉬는 날(30점 미만, 추천 시간 없음)은 알림 문구에 넣을 시간이 없어서 기준을 무시해도 보내지 않는다
        if (isRestDay(scores, type)) {
            return UserResult.of(Status.REST_DAY, score, threshold, 0, null);
        }
        // 4. 기준 점수
        if (score < threshold && !ignoreThreshold) {
            return UserResult.of(Status.BELOW_THRESHOLD, score, threshold, 0, null);
        }
        PushMessage message = type == SkyType.SUNSET
                ? NotificationMessages.sunset(scores.sunset())
                : NotificationMessages.star(scores.star());

        // 5. 보낸 기록을 먼저 남긴다 (이미 있으면 그대로 둔다)
        NotificationLog claimed = null;
        if (!alreadySent) {
            try {
                claimed = logRepository.saveAndFlush(
                        new NotificationLog(userRepository.getReferenceById(userId), type, date, score));
            } catch (DataIntegrityViolationException e) {
                // 다른 곳에서 방금 먼저 보냈다
                return UserResult.of(Status.ALREADY_SENT, score, threshold, 0, null);
            }
        }

        // 6. 모든 기기에 보내기
        int devices = sender.sendToUser(userId, message);
        if (devices == 0) {
            if (claimed != null) {
                logRepository.delete(claimed);
            }
            return UserResult.of(Status.NO_DEVICE, score, threshold, 0, message);
        }
        return UserResult.of(Status.SENT, score, threshold, devices, message);
    }

    /** 같은 좌표(둘째 자리)·빛 공해는 한 번만 계산한다 */
    private ForecastService.DayScores scoresFor(NotificationSetting setting, LocalDate date,
                                                Map<String, ForecastService.DayScores> cache) {
        double latitude = setting.getLatitude().doubleValue();
        double longitude = setting.getLongitude().doubleValue();
        String key = Math.round(latitude * 100) + ":" + Math.round(longitude * 100) + ":" + setting.getLightPollution();
        ForecastService.DayScores cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        ForecastService.DayScores scores = forecastService.dayScores(latitude, longitude, setting.getLightPollution(), date);
        cache.put(key, scores);
        return scores;
    }

    private static Integer scoreOf(ForecastService.DayScores scores, SkyType type) {
        if (type == SkyType.SUNSET) {
            DailySunsetForecast sunset = scores.sunset();
            return sunset == null ? null : sunset.score().score();
        }
        DailyStarForecast star = scores.star();
        return star == null ? null : star.score();
    }

    private static boolean isRestDay(ForecastService.DayScores scores, SkyType type) {
        return type == SkyType.SUNSET ? scores.sunset().isRestDay() : scores.star().isRestDay();
    }

    private static boolean isEnabled(NotificationSetting setting, SkyType type) {
        return type == SkyType.SUNSET ? setting.isSunsetEnabled() : setting.isStarsEnabled();
    }
}
