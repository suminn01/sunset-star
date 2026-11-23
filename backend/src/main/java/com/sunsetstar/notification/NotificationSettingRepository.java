package com.sunsetstar.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * notification_settings 저장소. id가 곧 회원 id라서 findById(회원 id)로 내 설정을 찾는다.
 */
public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, Long> {

    /** 15시 스케줄러: 노을 알림을 켠 설정 전부 */
    List<NotificationSetting> findBySunsetEnabledTrue();

    /** 19시 스케줄러: 별 알림을 켠 설정 전부 */
    List<NotificationSetting> findByStarsEnabledTrue();
}
