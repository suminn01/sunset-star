package com.sunsetstar.notification;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;

/**
 * 설정의 VAPID 키 글자를 자바 열쇠로 바꿔 들고 있는다.
 *
 * 서버가 켜질 때 한 번 확인한다.
 * - 글자가 올바른 P-256 열쇠인지
 * - 공개키와 비밀키가 짝이 맞는지 (비밀키로 서명하고 공개키로 확인해 본다)
 * 틀리면 서버가 켜지지 않는다. 알림을 보낼 때가 아니라 켤 때 바로 알 수 있게 하려는 것이다.
 */
@Component
public class VapidKeys {

    private final ECPublicKey publicKey;
    private final ECPrivateKey privateKey;
    private final String publicKeyText;
    private final String subject;

    public VapidKeys(VapidProperties properties) {
        try {
            this.publicKey = P256.publicKey(P256.decode(properties.publicKey()));
            this.privateKey = P256.privateKey(P256.decode(properties.privateKey()));
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException(
                    "push.vapid 키 형식이 올바르지 않아요. VapidKeyGenerator로 다시 만들어 주세요: " + e.getMessage(), e);
        }
        if (!isPair(publicKey, privateKey)) {
            throw new IllegalStateException("push.vapid 공개키와 비밀키가 짝이 맞지 않아요. 같은 때 만든 두 줄을 넣어 주세요");
        }
        this.publicKeyText = P256.encode(P256.toBytes(publicKey));
        this.subject = properties.subject();
    }

    public ECPublicKey publicKey() {
        return publicKey;
    }

    public ECPrivateKey privateKey() {
        return privateKey;
    }

    /** 브라우저에 줄 공개키 글자 (base64url) */
    public String publicKeyText() {
        return publicKeyText;
    }

    public String subject() {
        return subject;
    }

    /** 비밀키로 서명한 것을 공개키로 확인할 수 있으면 짝이다 */
    static boolean isPair(ECPublicKey publicKey, ECPrivateKey privateKey) {
        try {
            byte[] message = "sunset-star".getBytes(StandardCharsets.UTF_8);
            Signature signer = Signature.getInstance("SHA256withECDSA");
            signer.initSign(privateKey);
            signer.update(message);
            byte[] signature = signer.sign();

            Signature verifier = Signature.getInstance("SHA256withECDSA");
            verifier.initVerify(publicKey);
            verifier.update(message);
            return verifier.verify(signature);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }
}
