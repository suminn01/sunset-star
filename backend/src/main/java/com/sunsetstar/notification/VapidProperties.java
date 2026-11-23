package com.sunsetstar.notification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * application-secret.yml의 push.vapid.* 설정 (기능명세서 F10: VAPID 키 쌍은 application-secret.yml에 둔다).
 *
 * VAPID: 알림을 보낼 때 "이건 노을별 서버가 보낸 거예요"라고 푸시 서비스(구글·애플)에 증명하는 열쇠 한 쌍.
 * - 공개키: 브라우저가 구독할 때 쓴다. 누구에게 보여 줘도 괜찮다 (GET /api/push/vapid-public-key)
 * - 비밀키: 서버가 알림에 서명할 때 쓴다. 절대 커밋하거나 보여 주면 안 된다
 * - subject: 푸시 서비스가 문제가 생겼을 때 연락할 주소 (mailto:이메일)
 *
 * 값이 비어 있으면 서버가 켜지지 않고 무엇을 넣어야 하는지 알려 준다.
 */
@Validated
@ConfigurationProperties(prefix = "push.vapid")
public record VapidProperties(
        @NotBlank(message = "application-secret.yml에 push.vapid.public-key를 넣어 주세요 (VapidKeyGenerator로 만들 수 있어요)")
        String publicKey,
        @NotBlank(message = "application-secret.yml에 push.vapid.private-key를 넣어 주세요 (VapidKeyGenerator로 만들 수 있어요)")
        String privateKey,
        @NotBlank(message = "application-secret.yml에 push.vapid.subject를 넣어 주세요 (예: mailto:내이메일)")
        @Pattern(regexp = "^(mailto:|https://).+", message = "push.vapid.subject는 mailto: 또는 https:// 로 시작해야 해요")
        String subject
) {

    /** 로그나 에러에 비밀키가 찍히지 않도록 가린다 */
    @Override
    public String toString() {
        return "VapidProperties[publicKey=" + publicKey + ", privateKey=****, subject=" + subject + "]";
    }
}
