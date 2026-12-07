package com.sunsetstar.notification;

import com.sunsetstar.forecast.LightPollution;

import java.util.List;

/**
 * 알림 기준 숫자와 문구 (기능명세서 F10).
 *
 * | 종류 | 확인 시각     | 보내는 조건                     | 문구 예                                          |
 * | 노을 | 매일 15:00   | 알림 위치의 오늘 노을 점수 ≥ 기준  | 오늘 노을 84점! 18:05 ~ 18:40 사이 서쪽 하늘을 봐 주세요 |
 * | 별   | 매일 19:00   | 알림 위치의 오늘 밤 별 점수 ≥ 기준 | 오늘 밤 별 82점! 밤 11시부터 잘 보여요               |
 *
 * 기준 점수는 하나지만 노을과 별에 따로 적용한다. 같은 종류 알림은 하루 한 번만 보낸다.
 */
public final class NotificationRules {

    /** 스케줄러 시각 (초 분 시 일 월 요일). Asia/Seoul 기준 */
    public static final String SUNSET_CHECK_CRON = "0 0 15 * * *";
    public static final String STAR_CHECK_CRON = "0 0 19 * * *";
    public static final String ZONE = "Asia/Seoul";

    /** 고를 수 있는 기준 점수와 기본값 */
    public static final List<Integer> THRESHOLD_CHOICES = List.of(60, 70, 80, 90);
    public static final int DEFAULT_THRESHOLD = 80;

    public static final int LOCATION_NAME_MAX = 100;

    public static final String LAT_MESSAGE = "위도(latitude)는 -90 ~ 90 사이여야 해요";
    public static final String LON_MESSAGE = "경도(longitude)는 -180 ~ 180 사이여야 해요";
    public static final String THRESHOLD_MESSAGE = "기준 점수(threshold)는 60, 70, 80, 90 중에서 골라 주세요";

    /** 도심에서 별 알림도 받고 싶을 때 추천하는 기준 점수 */
    public static final int CITY_RECOMMENDED_THRESHOLD = 70;
    public static final String CITY_WARNING =
            "도심에서는 별 점수가 최고 75점이라 별 알림이 오지 않아요. 별 알림도 받고 싶다면 70점을 추천해요.";

    /** 알림 문구. %d = 점수, %s = 시각 */
    public static final String SUNSET_TITLE = "오늘 노을 %d점!";
    public static final String SUNSET_BODY = "%s ~ %s 사이 서쪽 하늘을 봐 주세요";
    public static final String STAR_TITLE = "오늘 밤 별 %d점!";
    public static final String STAR_BODY = "%s부터 잘 보여요";

    /**
     * 구독 주소(endpoint)로 받는 푸시 서비스. 이 주소 끝으로 끝나는 https 주소만 받는다.
     * 서버가 나중에 이 주소로 요청을 보내기 때문에, 아무 주소나 받으면 남이 우리 서버를 시켜
     * 내부 주소(예: http://localhost)에 요청을 보내게 만들 수 있다
     */
    public static final List<String> PUSH_SERVICE_HOSTS = List.of(
            "fcm.googleapis.com",          // 크롬, 엣지(일부), 삼성 인터넷, 안드로이드
            "push.services.mozilla.com",   // 파이어폭스
            "push.apple.com",              // 사파리, 아이폰 홈 화면 PWA
            "notify.windows.com");         // 엣지

    public static final int ENDPOINT_MAX = 500;
    /** 브라우저 공개키(p256dh)는 65바이트, 인증 비밀값(auth)은 16바이트 */
    public static final int SUBSCRIPTION_PUBLIC_KEY_BYTES = 65;
    public static final int SUBSCRIPTION_AUTH_BYTES = 16;

    /**
     * 푸시 서버가 알림을 보관하는 시간(초). 휴대폰이 꺼져 있으면 켜질 때까지 기다렸다 전달하는데,
     * 4시간이 지나면 버린다. 15시 노을 알림이 밤늦게 도착하면 의미가 없어서다
     */
    public static final int PUSH_TTL_SECONDS = 4 * 60 * 60;

    /** 알림을 누르면 열 주소 (앱의 오늘 화면) */
    public static final String OPEN_URL = "/?from=notification";

    private NotificationRules() {
    }

    /** 이 빛 공해 단계에서 별 점수가 나올 수 있는 최고점. 도심 75, 교외 90, 시골 100 */
    public static int maxStarScore(LightPollution light) {
        return (int) Math.round(100 * light.factor());
    }

    /**
     * 도심 안내를 보여 줄지. 별 최고점보다 기준 점수가 높으면 별 알림이 절대 오지 않으니 알려 준다.
     * 도심 + 80 또는 90일 때 true (기능명세서 F10 도심 안내)
     */
    public static boolean showsCityWarning(LightPollution light, int threshold) {
        return light == LightPollution.CITY && threshold > maxStarScore(light);
    }
}
