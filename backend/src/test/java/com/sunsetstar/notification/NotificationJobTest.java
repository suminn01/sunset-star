package com.sunsetstar.notification;

import com.sunsetstar.auth.User;
import com.sunsetstar.auth.UserRepository;
import com.sunsetstar.forecast.DailyStarForecast;
import com.sunsetstar.forecast.DailySunsetForecast;
import com.sunsetstar.forecast.ForecastService;
import com.sunsetstar.forecast.Grade;
import com.sunsetstar.forecast.LightPollution;
import com.sunsetstar.forecast.SkyType;
import com.sunsetstar.forecast.SunsetScore;
import com.sunsetstar.global.ApiException;
import com.sunsetstar.global.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 알림 발송 규칙 테스트 (기능명세서 F10). 날씨 계산, DB, 실제 발송은 Mockito 가짜를 쓴다.
 */
class NotificationJobTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    private NotificationSettingRepository settingRepository;
    private NotificationLogRepository logRepository;
    private ForecastService forecastService;
    private NotificationSender sender;
    private NotificationJob job;

    @BeforeEach
    void setUp() {
        settingRepository = mock(NotificationSettingRepository.class);
        logRepository = mock(NotificationLogRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        forecastService = mock(ForecastService.class);
        sender = mock(NotificationSender.class);
        job = new NotificationJob(settingRepository, logRepository, userRepository, forecastService, sender);

        when(userRepository.getReferenceById(anyLong()))
                .thenAnswer(invocation -> user(invocation.getArgument(0)));
        when(logRepository.saveAndFlush(any(NotificationLog.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(sender.sendToUser(anyLong(), any())).thenReturn(1);
    }

    private static User user(long id) {
        User user = User.local("user" + id + "@example.com", "$2a$hash", "회원");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    /** 회원 id, 알림 위치, 기준 점수가 정해진 설정 (노을·별 모두 켬) */
    private static NotificationSetting setting(long userId, String latitude, int threshold) {
        NotificationSetting setting = new NotificationSetting(user(userId), true, true,
                new BigDecimal(latitude), new BigDecimal("126.92"), "서울 마포구 서교동", LightPollution.SUBURB, threshold);
        ReflectionTestUtils.setField(setting, "userId", userId);
        return setting;
    }

    /** 노을 점수 sunsetScore, 별 점수 starScore인 하루. 30점 미만이면 쉬는 날(추천 시간 없음) */
    private static ForecastService.DayScores day(int sunsetScore, int starScore) {
        boolean sunsetRest = sunsetScore < 30;
        boolean starRest = starScore < 30;
        DailySunsetForecast sunset = new DailySunsetForecast(TODAY, TODAY.atTime(17, 20),
                new SunsetScore(sunsetScore, Grade.of(sunsetScore), List.of(), List.of()),
                sunsetRest ? null : TODAY.atTime(17, 5), sunsetRest ? null : TODAY.atTime(17, 40), null);
        DailyStarForecast star = new DailyStarForecast(TODAY, TODAY.atTime(18, 50), List.of(), starScore,
                Grade.of(starScore), starRest ? null : TODAY.atTime(21, 0), starRest ? null : TODAY.atTime(23, 0),
                null, null, null);
        return new ForecastService.DayScores(sunset, star);
    }

    private void todayIs(ForecastService.DayScores scores) {
        when(forecastService.dayScores(anyDouble(), anyDouble(), any(), eq(TODAY))).thenReturn(scores);
    }

    @Test
    void 기준_이상이면_보내고_보낸_기록을_남긴다() {
        when(settingRepository.findBySunsetEnabledTrue()).thenReturn(List.of(setting(1L, "37.55", 80)));
        todayIs(day(84, 50));

        Map<NotificationJob.Status, Integer> summary = job.runAll(SkyType.SUNSET, TODAY);

        assertThat(summary).containsEntry(NotificationJob.Status.SENT, 1);
        ArgumentCaptor<PushMessage> message = ArgumentCaptor.forClass(PushMessage.class);
        verify(sender).sendToUser(eq(1L), message.capture());
        assertThat(message.getValue().title()).isEqualTo("오늘 노을 84점!");
        ArgumentCaptor<NotificationLog> saved = ArgumentCaptor.forClass(NotificationLog.class);
        verify(logRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getScore()).isEqualTo(84);
        assertThat(saved.getValue().getType()).isEqualTo(SkyType.SUNSET);
    }

    @Test
    void 기준_점수는_노을과_별에_따로_적용한다() {
        when(settingRepository.findByStarsEnabledTrue()).thenReturn(List.of(setting(1L, "37.55", 80)));
        todayIs(day(90, 70)); // 노을은 넘지만 별은 못 넘음

        Map<NotificationJob.Status, Integer> summary = job.runAll(SkyType.STAR, TODAY);

        assertThat(summary).containsEntry(NotificationJob.Status.BELOW_THRESHOLD, 1);
        verify(sender, never()).sendToUser(anyLong(), any());
    }

    @Test
    void 오늘_이미_보냈으면_점수도_계산하지_않는다() {
        when(settingRepository.findBySunsetEnabledTrue()).thenReturn(List.of(setting(1L, "37.55", 60)));
        when(logRepository.existsByUserIdAndTypeAndSentDate(1L, SkyType.SUNSET, TODAY)).thenReturn(true);

        Map<NotificationJob.Status, Integer> summary = job.runAll(SkyType.SUNSET, TODAY);

        assertThat(summary).containsEntry(NotificationJob.Status.ALREADY_SENT, 1);
        verify(forecastService, never()).dayScores(anyDouble(), anyDouble(), any(), any());
        verify(sender, never()).sendToUser(anyLong(), any());
    }

    @Test
    void 동시에_다른_곳에서_먼저_기록했으면_보내지_않는다() {
        when(settingRepository.findBySunsetEnabledTrue()).thenReturn(List.of(setting(1L, "37.55", 60)));
        todayIs(day(84, 50));
        when(logRepository.saveAndFlush(any(NotificationLog.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry"));

        Map<NotificationJob.Status, Integer> summary = job.runAll(SkyType.SUNSET, TODAY);

        assertThat(summary).containsEntry(NotificationJob.Status.ALREADY_SENT, 1);
        verify(sender, never()).sendToUser(anyLong(), any());
    }

    @Test
    void 받은_기기가_없으면_보낸_기록을_지운다() {
        when(settingRepository.findBySunsetEnabledTrue()).thenReturn(List.of(setting(1L, "37.55", 60)));
        todayIs(day(84, 50));
        when(sender.sendToUser(anyLong(), any())).thenReturn(0);

        Map<NotificationJob.Status, Integer> summary = job.runAll(SkyType.SUNSET, TODAY);

        assertThat(summary).containsEntry(NotificationJob.Status.NO_DEVICE, 1);
        verify(logRepository).delete(any(NotificationLog.class));
    }

    @Test
    void 같은_좌표는_한_번만_계산한다() {
        when(settingRepository.findBySunsetEnabledTrue()).thenReturn(List.of(
                setting(1L, "37.551", 60), setting(2L, "37.552", 60), setting(3L, "35.10", 60)));
        todayIs(day(84, 50));

        job.runAll(SkyType.SUNSET, TODAY);

        // 37.551과 37.552는 둘째 자리로 같은 37.55 → 한 번, 35.10 → 한 번
        verify(forecastService, times(2)).dayScores(anyDouble(), anyDouble(), any(), eq(TODAY));
        verify(sender, times(3)).sendToUser(anyLong(), any());
    }

    @Test
    void 한_사람이_날씨를_못_받아도_다음_사람은_계속한다() {
        when(settingRepository.findBySunsetEnabledTrue()).thenReturn(List.of(
                setting(1L, "37.55", 60), setting(2L, "35.10", 60)));
        when(forecastService.dayScores(eq(37.55), anyDouble(), any(), eq(TODAY)))
                .thenThrow(new ApiException(ErrorCode.WEATHER_UNAVAILABLE));
        when(forecastService.dayScores(eq(35.10), anyDouble(), any(), eq(TODAY))).thenReturn(day(84, 50));

        Map<NotificationJob.Status, Integer> summary = job.runAll(SkyType.SUNSET, TODAY);

        assertThat(summary)
                .containsEntry(NotificationJob.Status.WEATHER_UNAVAILABLE, 1)
                .containsEntry(NotificationJob.Status.SENT, 1);
        verify(sender).sendToUser(eq(2L), any());
    }

    @Test
    void 수동_실행에서_기준을_무시하면_낮은_점수도_보낸다() {
        when(settingRepository.findById(1L)).thenReturn(Optional.of(setting(1L, "37.55", 90)));
        todayIs(day(65, 50));

        NotificationJob.UserResult result = job.runForUser(1L, SkyType.SUNSET, TODAY, true, false);

        assertThat(result.status()).isEqualTo(NotificationJob.Status.SENT);
        assertThat(result.score()).isEqualTo(65);
        assertThat(result.threshold()).isEqualTo(90);
        assertThat(result.notification().title()).isEqualTo("오늘 노을 65점!");
    }

    @Test
    void 쉬는_날은_기준을_무시해도_보내지_않는다() {
        when(settingRepository.findById(1L)).thenReturn(Optional.of(setting(1L, "37.55", 60)));
        todayIs(day(20, 10));

        NotificationJob.UserResult result = job.runForUser(1L, SkyType.SUNSET, TODAY, true, false);

        assertThat(result.status()).isEqualTo(NotificationJob.Status.REST_DAY);
        assertThat(result.score()).isEqualTo(20);
        verify(sender, never()).sendToUser(anyLong(), any());
    }

    @Test
    void 수동_실행에서_하루_제한을_무시하면_또_보내고_기록은_하나만_남긴다() {
        when(settingRepository.findById(1L)).thenReturn(Optional.of(setting(1L, "37.55", 60)));
        when(logRepository.existsByUserIdAndTypeAndSentDate(1L, SkyType.SUNSET, TODAY)).thenReturn(true);
        todayIs(day(84, 50));

        NotificationJob.UserResult result = job.runForUser(1L, SkyType.SUNSET, TODAY, false, true);

        assertThat(result.status()).isEqualTo(NotificationJob.Status.SENT);
        verify(logRepository, never()).saveAndFlush(any());
    }

    @Test
    void 설정이_없으면_NO_SETTING() {
        when(settingRepository.findById(1L)).thenReturn(Optional.empty());

        assertThat(job.runForUser(1L, SkyType.SUNSET, TODAY, false, false).status())
                .isEqualTo(NotificationJob.Status.NO_SETTING);
    }
}
