package com.sunsetstar.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * push_subscriptions 저장소.
 */
public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    /** 같은 기기가 이미 등록돼 있는지 */
    Optional<PushSubscription> findByEndpoint(String endpoint);

    /** 이 회원의 기기 전부 (알림을 보낼 곳) */
    List<PushSubscription> findByUserId(Long userId);
}
