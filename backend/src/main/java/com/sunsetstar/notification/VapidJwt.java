package com.sunsetstar.notification;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.time.Instant;

/**
 * 푸시 서버에 "노을별 서버가 보낸 알림"이라고 증명하는 서명 쪽지(JWT)를 만든다 (VAPID, RFC 8292).
 *
 * JWT = 머리말.내용.서명 (각각 base64url)
 * - 머리말: {"typ":"JWT","alg":"ES256"}  ← P-256 열쇠로 서명했다는 뜻
 * - 내용:   {"aud":"https://fcm.googleapis.com", "exp":만료 시각(초), "sub":"mailto:이메일"}
 *           aud는 알림을 받을 푸시 서버 주소(앞부분만), exp는 24시간 이내여야 한다
 * - 서명:   VAPID 비밀키로 "머리말.내용"에 서명한 값 (64바이트)
 *
 * 푸시 서버는 같이 보낸 VAPID 공개키로 서명을 확인한다.
 */
public final class VapidJwt {

    private static final String HEADER = "{\"typ\":\"JWT\",\"alg\":\"ES256\"}";

    private VapidJwt() {
    }

    public static String create(ECPrivateKey privateKey, String endpoint, String subject, Instant expiresAt)
            throws GeneralSecurityException {
        String claims = "{\"aud\":\"" + audience(endpoint) + "\",\"exp\":" + expiresAt.getEpochSecond()
                + ",\"sub\":\"" + subject.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
        String unsigned = P256.encode(HEADER.getBytes(StandardCharsets.UTF_8)) + "."
                + P256.encode(claims.getBytes(StandardCharsets.UTF_8));

        // P1363 형식: 서명을 r(32바이트) + s(32바이트) 그대로 이어 붙인 모양. JWT가 이 모양을 쓴다
        Signature signer = Signature.getInstance("SHA256withECDSAinP1363Format");
        signer.initSign(privateKey);
        signer.update(unsigned.getBytes(StandardCharsets.US_ASCII));
        return unsigned + "." + P256.encode(signer.sign());
    }

    /** 구독 주소에서 푸시 서버 부분만. 예: https://fcm.googleapis.com/fcm/send/abc → https://fcm.googleapis.com */
    static String audience(String endpoint) {
        URI uri = URI.create(endpoint);
        String port = uri.getPort() == -1 ? "" : ":" + uri.getPort();
        return uri.getScheme() + "://" + uri.getHost() + port;
    }
}
