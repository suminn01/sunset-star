package com.sunsetstar.notification;

import com.sunsetstar.auth.User;
import com.sunsetstar.forecast.SkyType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 보낸 알림 기록 = notification_logs 테이블의 한 줄 (기능명세서 DB 설계).
 *
 * (user_id, type, sent_date)를 UNIQUE로 묶었다. "같은 회원에게, 같은 종류를, 같은 날" 두 번 적으려고 하면
 * DB가 거절하므로, 서버를 두 대 띄우거나 스케줄러가 두 번 돌아도 같은 알림이 두 번 가지 않는다.
 * 관측 통계의 "알림 후 관측률"을 낼 때 보낸 알림 수로도 쓴다.
 */
@Entity
@Table(name = "notification_logs",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_logs_user_type_date",
                columnNames = {"user_id", "type", "sent_date"}))
public class NotificationLog {

    private static final ZoneId SEOUL = ZoneId.of(NotificationRules.ZONE);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** SUNSET(노을) / STAR(별) */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SkyType type;

    @Column(nullable = false)
    private LocalDate sentDate;

    /** 알림에 쓴 점수 */
    @Column(nullable = false)
    private int score;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected NotificationLog() {
    }

    public NotificationLog(User user, SkyType type, LocalDate sentDate, int score) {
        this.user = user;
        this.type = type;
        this.sentDate = sentDate;
        this.score = score;
        this.createdAt = LocalDateTime.now(SEOUL);
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public SkyType getType() { return type; }
    public LocalDate getSentDate() { return sentDate; }
    public int getScore() { return score; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
