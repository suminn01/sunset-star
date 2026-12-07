package com.sunsetstar.notification;

import com.sunsetstar.forecast.SkyType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 매일 정해진 시각에 서버가 스스로 알림을 확인한다 (기능명세서 F10).
 *
 * @Scheduled(cron = ...): 요청이 오지 않아도 시계가 그 시각이 되면 Spring이 이 메서드를 부른다.
 * cron "0 0 15 * * *" = 초 0, 분 0, 시 15, 매일, 매월, 모든 요일 → 매일 15:00:00
 * zone을 Asia/Seoul로 정해 둬서, 나중에 서버를 외국 시간대 컴퓨터에 올려도 한국 시각으로 돈다.
 */
@Component
public class NotificationScheduler {

    private final NotificationJob job;

    public NotificationScheduler(NotificationJob job) {
        this.job = job;
    }

    /** 매일 15:00 노을 알림 */
    @Scheduled(cron = NotificationRules.SUNSET_CHECK_CRON, zone = NotificationRules.ZONE)
    public void checkSunset() {
        job.runAll(SkyType.SUNSET, LocalDate.now(ZoneId.of(NotificationRules.ZONE)));
    }

    /** 매일 19:00 별 알림 */
    @Scheduled(cron = NotificationRules.STAR_CHECK_CRON, zone = NotificationRules.ZONE)
    public void checkStar() {
        job.runAll(SkyType.STAR, LocalDate.now(ZoneId.of(NotificationRules.ZONE)));
    }
}
