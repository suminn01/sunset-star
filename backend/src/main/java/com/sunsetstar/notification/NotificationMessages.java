package com.sunsetstar.notification;

import com.sunsetstar.forecast.DailyStarForecast;
import com.sunsetstar.forecast.DailySunsetForecast;
import com.sunsetstar.forecast.SkyType;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 알림 문구를 만든다 (기능명세서 F10 발송 규칙).
 *
 * 노을: "오늘 노을 84점!" / "18:05 ~ 18:40 사이 서쪽 하늘을 봐 주세요"
 * 별:   "오늘 밤 별 82점!" / "밤 11시부터 잘 보여요"
 */
public final class NotificationMessages {

    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

    private NotificationMessages() {
    }

    public static PushMessage sunset(DailySunsetForecast day) {
        return new PushMessage(SkyType.SUNSET,
                NotificationRules.SUNSET_TITLE.formatted(day.score().score()),
                NotificationRules.SUNSET_BODY.formatted(
                        day.recommendFrom().format(HOUR_MINUTE), day.recommendTo().format(HOUR_MINUTE)),
                NotificationRules.OPEN_URL);
    }

    public static PushMessage star(DailyStarForecast night) {
        return new PushMessage(SkyType.STAR,
                NotificationRules.STAR_TITLE.formatted(night.score()),
                NotificationRules.STAR_BODY.formatted(koreanTime(night.recommendFrom())),
                NotificationRules.OPEN_URL);
    }

    /**
     * 밤 시각을 말하듯이 쓴다. 18~20시 저녁, 21~23시 밤, 0~5시 새벽, 그 밖은 오전·오후.
     * 예: 20:00 → "저녁 8시", 23:00 → "밤 11시", 01:30 → "새벽 1시 30분"
     */
    static String koreanTime(LocalDateTime time) {
        int hour = time.getHour();
        String part;
        int shown;
        if (hour <= 5) {
            part = "새벽";
            shown = hour == 0 ? 12 : hour;
        } else if (hour < 12) {
            part = "오전";
            shown = hour;
        } else if (hour < 18) {
            part = "오후";
            shown = hour == 12 ? 12 : hour - 12;
        } else if (hour <= 20) {
            part = "저녁";
            shown = hour - 12;
        } else {
            part = "밤";
            shown = hour - 12;
        }
        String minute = time.getMinute() == 0 ? "" : " " + time.getMinute() + "분";
        return part + " " + shown + "시" + minute;
    }
}
