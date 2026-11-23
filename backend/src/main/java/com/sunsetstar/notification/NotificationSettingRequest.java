package com.sunsetstar.notification;

import com.sunsetstar.forecast.LightPollution;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * 알림 설정 저장 때 프런트가 보내는 JSON (PUT /api/notifications/settings). 설정 전체를 한 번에 보낸다.
 *
 * 알림 위치는 화면에서 "지금 위치로"(좌표 → 지역명 API) 또는 "다른 곳 검색"(위치 검색 API)으로 정한 값을 그대로 보낸다.
 * 예: {"sunsetEnabled": true, "starsEnabled": true, "latitude": 37.5552, "longitude": 126.919,
 *      "locationName": "서울 마포구 서교동", "lightPollution": "CITY", "threshold": 70}
 */
public record NotificationSettingRequest(
        @Schema(example = "true")
        @NotNull(message = "노을 알림 켜기(sunsetEnabled)를 정해 주세요")
        Boolean sunsetEnabled,

        @Schema(example = "true")
        @NotNull(message = "별 알림 켜기(starsEnabled)를 정해 주세요")
        Boolean starsEnabled,

        @Schema(example = "37.5552")
        @NotNull(message = NotificationRules.LAT_MESSAGE)
        @DecimalMin(value = "-90", message = NotificationRules.LAT_MESSAGE) @DecimalMax(value = "90", message = NotificationRules.LAT_MESSAGE)
        BigDecimal latitude,

        @Schema(example = "126.919")
        @NotNull(message = NotificationRules.LON_MESSAGE)
        @DecimalMin(value = "-180", message = NotificationRules.LON_MESSAGE) @DecimalMax(value = "180", message = NotificationRules.LON_MESSAGE)
        BigDecimal longitude,

        @Schema(description = "화면에 보여 줄 지역명", example = "서울 마포구 서교동")
        @NotBlank(message = "알림 위치 이름(locationName)을 입력해 주세요")
        @Size(max = NotificationRules.LOCATION_NAME_MAX, message = "알림 위치 이름은 100자 이하로 써 주세요")
        String locationName,

        @Schema(description = "CITY(도심) / SUBURB(교외) / RURAL(시골)", example = "CITY")
        @NotNull(message = "빛 공해(lightPollution)를 골라 주세요")
        LightPollution lightPollution,

        @Schema(description = "기준 점수 60 / 70 / 80 / 90", example = "70")
        @NotNull(message = NotificationRules.THRESHOLD_MESSAGE)
        Integer threshold
) {
}
