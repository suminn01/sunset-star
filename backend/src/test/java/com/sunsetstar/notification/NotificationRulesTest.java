package com.sunsetstar.notification;

import com.sunsetstar.forecast.LightPollution;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 도심 안내 조건 테스트 (기능명세서 F10: 도심이고 기준 점수가 80 또는 90이면 안내를 보여 준다).
 */
class NotificationRulesTest {

    @ParameterizedTest(name = "{0} 최고 별 점수 {1}점")
    @CsvSource({"CITY, 75", "SUBURB, 90", "RURAL, 100"})
    void 빛_공해마다_별_최고점(LightPollution light, int max) {
        assertThat(NotificationRules.maxStarScore(light)).isEqualTo(max);
    }

    @ParameterizedTest(name = "{0} + 기준 {1}점 → 안내 {2}")
    @CsvSource({
            "CITY, 60, false",
            "CITY, 70, false",
            "CITY, 80, true",
            "CITY, 90, true",
            "SUBURB, 90, false",   // 교외 최고점 90이라 90점 알림은 올 수 있다
            "RURAL, 90, false",
    })
    void 도심에서_80점_이상을_고르면_안내한다(LightPollution light, int threshold, boolean warning) {
        assertThat(NotificationRules.showsCityWarning(light, threshold)).isEqualTo(warning);
    }
}
