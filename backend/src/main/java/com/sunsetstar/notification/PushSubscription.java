package com.sunsetstar.notification;

import com.sunsetstar.auth.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 기기 하나의 푸시 구독 = push_subscriptions 테이블의 한 줄 (기능명세서 DB 설계).
 *
 * 브라우저가 알림을 허락하면 "이 주소(endpoint)로 보내면 이 기기에 도착해요"라는 정보를 만들어 준다.
 * - endpoint: 구글·애플 푸시 서버에 있는 이 기기 전용 주소. 기기마다 달라서 UNIQUE
 * - p256dh, auth: 알림 내용을 이 기기만 읽을 수 있게 암호화할 때 쓰는 열쇠
 *
 * 한 회원이 폰, 노트북처럼 여러 기기를 등록할 수 있다 (1:N, @ManyToOne).
 */
@Entity
@Table(name = "push_subscriptions")
public class PushSubscription {

    private static final ZoneId SEOUL = ZoneId.of(NotificationRules.ZONE);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 500)
    private String endpoint;

    @Column(nullable = false, length = 255)
    private String p256dh;

    @Column(nullable = false, length = 255)
    private String auth;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected PushSubscription() {
    }

    public PushSubscription(User user, String endpoint, String p256dh, String auth) {
        this.user = user;
        this.endpoint = endpoint;
        this.p256dh = p256dh;
        this.auth = auth;
        this.createdAt = LocalDateTime.now(SEOUL);
    }

    /**
     * 같은 기기(endpoint)가 다시 구독하면 새 열쇠와 지금 로그인한 회원으로 바꾼다.
     * 예: 한 노트북에서 다른 계정으로 로그인해 알림을 켠 경우
     */
    public void renew(User user, String p256dh, String auth) {
        this.user = user;
        this.p256dh = p256dh;
        this.auth = auth;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getEndpoint() { return endpoint; }
    public String getP256dh() { return p256dh; }
    public String getAuth() { return auth; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
