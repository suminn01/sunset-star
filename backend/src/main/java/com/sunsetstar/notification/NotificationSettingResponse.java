package com.sunsetstar.notification;

import com.sunsetstar.forecast.LightPollution;

import java.math.BigDecimal;
import java.util.List;

/**
 * 내 알림 설정 응답.
 *
 * @param configured       알림 위치까지 저장한 적이 있는지. false면 처음이라 화면에서 "어디 기준으로 알려드릴까요?"를 묻는다
 * @param thresholdChoices 고를 수 있는 기준 점수 (60, 70, 80, 90)
 * @param cityWarning      도심 + 80·90점이면 안내 문장, 아니면 null (화면에서 점수 버튼 아래에 보여 준다)
 */
public record NotificationSettingResponse(
        boolean configured,
        boolean sunsetEnabled,
        boolean starsEnabled,
        BigDecimal latitude,
        BigDecimal longitude,
        String locationName,
        LightPollution lightPollution,
        int threshold,
        List<Integer> thresholdChoices,
        String cityWarning
) {

    /** 아직 설정이 없을 때 보여 줄 기본값. 둘 다 켜짐, 기준 80점, 위치는 비어 있음 */
    public static NotificationSettingResponse defaults() {
        return new NotificationSettingResponse(false, true, true, null, null, null,
                null, NotificationRules.DEFAULT_THRESHOLD, NotificationRules.THRESHOLD_CHOICES, null);
    }

    public static NotificationSettingResponse from(NotificationSetting setting) {
        String warning = NotificationRules.showsCityWarning(setting.getLightPollution(), setting.getThreshold())
                ? NotificationRules.CITY_WARNING : null;
        return new NotificationSettingResponse(true,
                setting.isSunsetEnabled(), setting.isStarsEnabled(),
                setting.getLatitude(), setting.getLongitude(), setting.getLocationName(),
                setting.getLightPollution(), setting.getThreshold(),
                NotificationRules.THRESHOLD_CHOICES, warning);
    }
}
