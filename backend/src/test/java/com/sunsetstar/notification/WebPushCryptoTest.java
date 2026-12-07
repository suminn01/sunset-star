package com.sunsetstar.notification;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 웹 푸시 암호화와 서명 쪽지 테스트.
 *
 * 암호화는 표준 문서(RFC 8291) 5장에 실린 예시 값을 그대로 넣어, 문서의 결과와 한 글자도 다르지 않은지 확인한다.
 * 이게 맞으면 크롬·사파리 같은 진짜 브라우저도 우리가 잠근 알림을 열 수 있다.
 */
class WebPushCryptoTest {

    @Test
    void RFC_8291_예시와_똑같이_암호화한다() throws Exception {
        byte[] plaintext = "When I grow up, I want to be a watermelon".getBytes(StandardCharsets.UTF_8);
        KeyPair serverKeys = new KeyPair(
                P256.publicKey(P256.decode(
                        "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8")),
                P256.privateKey(P256.decode("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw")));
        byte[] browserPublic = P256.decode(
                "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4");
        byte[] authSecret = P256.decode("BTBZMqHH6r4Tts7J_aSIgg");
        byte[] salt = P256.decode("DGv6ra1nlYgDCS1FRnbzlw");

        byte[] body = WebPushCrypto.encrypt(plaintext, browserPublic, authSecret, serverKeys, salt);

        assertThat(P256.encode(body)).isEqualTo(
                "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_"
                        + "yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN");
    }

    @Test
    void 일회용_열쇠는_매번_달라서_같은_내용도_다르게_잠긴다() throws Exception {
        KeyPair browser = newPair();
        byte[] browserPublic = P256.toBytes((ECPublicKey) browser.getPublic());
        byte[] plaintext = "{\"title\":\"오늘 노을 84점!\"}".getBytes(StandardCharsets.UTF_8);

        byte[] first = WebPushCrypto.encrypt(plaintext, browserPublic, new byte[16]);
        byte[] second = WebPushCrypto.encrypt(plaintext, browserPublic, new byte[16]);

        assertThat(first).isNotEqualTo(second);
        // 머리말 86바이트 + 내용 + 마지막 표시 1바이트 + 인증 태그 16바이트
        assertThat(first).hasSize(86 + plaintext.length + 1 + 16);
    }

    @Test
    void 서명_쪽지는_VAPID_공개키로_확인할_수_있다() throws Exception {
        KeyPair vapid = newPair();

        String jwt = VapidJwt.create((ECPrivateKey) vapid.getPrivate(),
                "https://fcm.googleapis.com/fcm/send/abc123", "mailto:sumin@example.com",
                Instant.ofEpochSecond(1_800_000_000L));

        String[] parts = jwt.split("\\.");
        assertThat(new String(P256.decode(parts[0]), StandardCharsets.UTF_8))
                .isEqualTo("{\"typ\":\"JWT\",\"alg\":\"ES256\"}");
        assertThat(new String(P256.decode(parts[1]), StandardCharsets.UTF_8)).isEqualTo(
                "{\"aud\":\"https://fcm.googleapis.com\",\"exp\":1800000000,\"sub\":\"mailto:sumin@example.com\"}");

        Signature verifier = Signature.getInstance("SHA256withECDSAinP1363Format");
        verifier.initVerify(vapid.getPublic());
        verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(verifier.verify(P256.decode(parts[2]))).isTrue();
    }

    @Test
    void aud는_구독_주소의_푸시_서버_부분만() {
        assertThat(VapidJwt.audience("https://web.push.apple.com/QGuQyavXutnMp/abc"))
                .isEqualTo("https://web.push.apple.com");
        assertThat(VapidJwt.audience("http://127.0.0.1:8123/push/abc")).isEqualTo("http://127.0.0.1:8123");
    }

    private static KeyPair newPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(P256.params());
        return generator.generateKeyPair();
    }
}
