package com.sunsetstar.notification;

import com.sunsetstar.forecast.SkyType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;

/**
 * notification_logs 저장소.
 */
public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    /** 오늘 이 종류 알림을 이미 보냈는지 */
    boolean existsByUserIdAndTypeAndSentDate(Long userId, SkyType type, LocalDate sentDate);

    /** 이 회원에게 보낸 알림 수 (알림 후 관측률 계산용) */
    long countByUserId(Long userId);
}
