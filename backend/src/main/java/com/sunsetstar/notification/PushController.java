package com.sunsetstar.notification;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 웹 푸시 API (기능명세서 F10).
 *
 * GET /api/push/vapid-public-key  브라우저가 구독할 때 쓸 공개키. 로그인 없이 누구나
 * (기기 구독 저장·삭제는 다음 커밋에서 추가)
 */
@Tag(name = "알림", description = "알림 설정과 기기 푸시 구독 (로그인 필요)")
@RestController
@RequestMapping("/api/push")
public class PushController {

    private final VapidKeys vapidKeys;

    public PushController(VapidKeys vapidKeys) {
        this.vapidKeys = vapidKeys;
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
}
