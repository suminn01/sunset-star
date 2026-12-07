package com.sunsetstar.notification;

import com.sunsetstar.forecast.DailyStarForecast;
import com.sunsetstar.forecast.DailySunsetForecast;
import com.sunsetstar.forecast.Grade;
import com.sunsetstar.forecast.SkyType;
import com.sunsetstar.forecast.SunsetScore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 알림 문구 테스트 (기능명세서 F10 발송 규칙의 문구 예).
 */
class NotificationMessagesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

    @Test
    void 노을_알림_문구() {
        DailySunsetForecast day = new DailySunsetForecast(TODAY, TODAY.atTime(18, 20),
                new SunsetScore(84, Grade.WORTH_IT, List.of(), List.of()),
                TODAY.atTime(18, 5), TODAY.atTime(18, 40), null);

        PushMessage message = NotificationMessages.sunset(day);

        assertThat(message.type()).isEqualTo(SkyType.SUNSET);
        assertThat(message.title()).isEqualTo("오늘 노을 84점!");
        assertThat(message.body()).isEqualTo("18:05 ~ 18:40 사이 서쪽 하늘을 봐 주세요");
        assertThat(message.url()).isEqualTo(NotificationRules.OPEN_URL);
    }

    @Test
    void 별_알림_문구() {
        DailyStarForecast night = new DailyStarForecast(TODAY, TODAY.atTime(18, 50), List.of(), 82, Grade.WORTH_IT,
                TODAY.atTime(23, 0), TODAY.plusDays(1).atTime(2, 0), null, null, null);

        PushMessage message = NotificationMessages.star(night);

        assertThat(message.type()).isEqualTo(SkyType.STAR);
        assertThat(message.title()).isEqualTo("오늘 밤 별 82점!");
        assertThat(message.body()).isEqualTo("밤 11시부터 잘 보여요");
    }

    @ParameterizedTest(name = "{0}:{1} → {2}")
    @CsvSource({
            "19, 0, 저녁 7시",
            "20, 30, 저녁 8시 30분",
            "21, 0, 밤 9시",
            "23, 0, 밤 11시",
            "0, 0, 새벽 12시",
            "1, 30, 새벽 1시 30분",
            "4, 0, 새벽 4시",
    })
    void 밤_시각을_말하듯이_쓴다(int hour, int minute, String expected) {
        assertThat(NotificationMessages.koreanTime(LocalDateTime.of(TODAY, java.time.LocalTime.of(hour, minute))))
                .isEqualTo(expected);
    }
}
