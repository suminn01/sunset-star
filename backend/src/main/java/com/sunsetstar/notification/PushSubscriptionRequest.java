package com.sunsetstar.notification;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 브라우저가 만든 푸시 구독 (POST /api/push/subscriptions).
 * 브라우저의 PushSubscription을 JSON.stringify 한 모양 그대로다. expirationTime 같은 다른 칸은 무시한다.
 *
 * 예: {"endpoint": "https://fcm.googleapis.com/fcm/send/abc...",
 *      "keys": {"p256dh": "BNc...", "auth": "tBH..."}}
 */
public record PushSubscriptionRequest(
        @Schema(description = "푸시 서비스에 있는 이 기기 전용 주소", example = "https://fcm.googleapis.com/fcm/send/abc123")
        @NotBlank(message = "구독 주소(endpoint)가 비어 있어요")
        @Size(max = NotificationRules.ENDPOINT_MAX, message = "구독 주소(endpoint)가 너무 길어요")
        String endpoint,

        @NotNull(message = "구독 열쇠(keys)가 비어 있어요")
        @Valid
        Keys keys
) {

    /**
     * @param p256dh 이 기기의 공개키 (base64url, 65바이트)
     * @param auth   이 기기의 인증 비밀값 (base64url, 16바이트)
     */
    public record Keys(
            @NotBlank(message = "구독 열쇠(keys.p256dh)가 비어 있어요")
            @Size(max = 255, message = "구독 열쇠(keys.p256dh)가 너무 길어요")
            String p256dh,

            @NotBlank(message = "구독 열쇠(keys.auth)가 비어 있어요")
            @Size(max = 255, message = "구독 열쇠(keys.auth)가 너무 길어요")
            String auth
    ) {
    }
}
