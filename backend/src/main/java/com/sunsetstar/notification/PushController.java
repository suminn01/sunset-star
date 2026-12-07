package com.sunsetstar.notification;

import com.sunsetstar.auth.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 웹 푸시 API (기능명세서 F10).
 *
 * | 주소                              | 로그인 | 하는 일                                   |
 * | GET    /api/push/vapid-public-key | 불필요 | 브라우저가 구독할 때 쓸 공개키              |
 * | POST   /api/push/subscriptions    | 필요   | 이 기기 구독 저장 → 204                    |
 * | DELETE /api/push/subscriptions    | 필요   | 이 기기 구독 삭제 (endpoint 기준) → 204     |
 */
@Tag(name = "알림", description = "알림 설정과 기기 푸시 구독 (로그인 필요)")
@RestController
@RequestMapping("/api/push")
public class PushController {

    private final VapidKeys vapidKeys;
    private final PushSubscriptionService subscriptionService;

    public PushController(VapidKeys vapidKeys, PushSubscriptionService subscriptionService) {
        this.vapidKeys = vapidKeys;
        this.subscriptionService = subscriptionService;
    }

    /** 응답 예: {"publicKey": "BPx1...65바이트를 base64url로..."} */
    public record VapidPublicKeyResponse(String publicKey) {
    }

    @Operation(summary = "VAPID 공개키",
            description = "프런트가 pushManager.subscribe({applicationServerKey: 이 값})로 구독할 때 쓴다. 로그인 필요 없음")
    @GetMapping("/vapid-public-key")
    public VapidPublicKeyResponse vapidPublicKey() {
        return new VapidPublicKeyResponse(vapidKeys.publicKeyText());
    }

    /**
     * 프런트는 브라우저가 만든 구독을 그대로 보낸다: fetch(..., {body: JSON.stringify(subscription)})
     * 같은 기기가 다시 보내면 새로 만들지 않고 고친다.
     */
    @Operation(summary = "이 기기 푸시 구독 저장",
            description = "알림 켜기를 눌러 브라우저가 만든 구독(endpoint, keys.p256dh, keys.auth)을 저장한다. 한 회원이 여러 기기를 등록할 수 있다")
    @PostMapping("/subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(@AuthenticationPrincipal LoginUser user, @Valid @RequestBody PushSubscriptionRequest request) {
        subscriptionService.subscribe(user, request);
    }

    @Operation(summary = "이 기기 푸시 구독 삭제", description = "알림 끄기. 내 구독이 아니거나 이미 없으면 아무것도 하지 않는다")
    @DeleteMapping("/subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(@AuthenticationPrincipal LoginUser user, @Valid @RequestBody PushUnsubscribeRequest request) {
        subscriptionService.unsubscribe(user, request.endpoint());
    }
}
