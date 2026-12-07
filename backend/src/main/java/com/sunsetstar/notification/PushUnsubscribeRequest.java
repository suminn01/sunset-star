package com.sunsetstar.notification;

import jakarta.validation.constraints.NotBlank;

/**
 * 이 기기 구독 삭제 (DELETE /api/push/subscriptions). 예: {"endpoint": "https://fcm.googleapis.com/fcm/send/abc..."}
 */
public record PushUnsubscribeRequest(
        @NotBlank(message = "구독 주소(endpoint)가 비어 있어요")
        String endpoint
) {
}
