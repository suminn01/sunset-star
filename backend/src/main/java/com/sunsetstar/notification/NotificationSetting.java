package com.sunsetstar.notification;

import com.sunsetstar.auth.User;
import com.sunsetstar.forecast.LightPollution;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 회원 한 명의 알림 설정 = notification_settings 테이블의 한 줄 (기능명세서 DB 설계).
 *
 * 회원과의 관계: 회원 한 명당 설정은 하나뿐이다 (1:1, @OneToOne).
 * @MapsId: 따로 id를 만들지 않고 회원 id(user_id)를 그대로 이 줄의 id로 쓴다.
 * 그래서 "회원 3번의 설정"은 findById(3)으로 바로 찾을 수 있고, 한 회원이 설정을 두 개 가질 수 없다.
 *
 * 알림 위치는 앱을 열 때의 현재 위치와 별개다. 서버는 앱이 꺼져 있을 때도 알림을 보내야 해서
 * 항상 여기 저장한 위치 기준으로 점수를 계산한다.
 */
@Entity
@Table(name = "notification_settings")
public class NotificationSetting {

    private static final ZoneId SEOUL = ZoneId.of(NotificationRules.ZONE);

    @Id
    private Long userId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false)
    private boolean sunsetEnabled;

    @Column(nullable = false)
    private boolean starsEnabled;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal longitude;

    /** 화면 표시용 지역명. 예: "서울 마포구 서교동", "합정역" */
    @Column(nullable = false, length = NotificationRules.LOCATION_NAME_MAX)
    private String locationName;

    /** CITY / SUBURB / RURAL */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LightPollution lightPollution;

    /** 기준 점수 60 / 70 / 80 / 90 */
    @Column(nullable = false)
    private int threshold;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected NotificationSetting() {
    }

    public NotificationSetting(User user, boolean sunsetEnabled, boolean starsEnabled,
                               BigDecimal latitude, BigDecimal longitude, String locationName,
                               LightPollution lightPollution, int threshold) {
        this.user = user;
        update(sunsetEnabled, starsEnabled, latitude, longitude, locationName, lightPollution, threshold);
    }

    /** 설정을 통째로 바꾼다 (PUT) */
    public void update(boolean sunsetEnabled, boolean starsEnabled,
                       BigDecimal latitude, BigDecimal longitude, String locationName,
                       LightPollution lightPollution, int threshold) {
        this.sunsetEnabled = sunsetEnabled;
        this.starsEnabled = starsEnabled;
        this.latitude = latitude;
        this.longitude = longitude;
        this.locationName = locationName;
        this.lightPollution = lightPollution;
        this.threshold = threshold;
        this.updatedAt = LocalDateTime.now(SEOUL);
    }

    public Long getUserId() { return userId; }
    public User getUser() { return user; }
    public boolean isSunsetEnabled() { return sunsetEnabled; }
    public boolean isStarsEnabled() { return starsEnabled; }
    public BigDecimal getLatitude() { return latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public String getLocationName() { return locationName; }
    public LightPollution getLightPollution() { return lightPollution; }
    public int getThreshold() { return threshold; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
