package com.sunsetstar.notification;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.interfaces.ECPublicKey;
import java.util.Arrays;

/**
 * 알림 내용을 받는 기기만 읽을 수 있게 암호화한다 (웹 푸시 표준 RFC 8291, aes128gcm).
 *
 * 푸시 서버(구글·애플)는 알림을 전달만 하고 내용은 읽지 못한다. 그래서 기기의 열쇠로 잠가서 보낸다.
 *
 * 순서
 * 1. 이번 알림에만 쓸 일회용 열쇠 한 쌍과 무작위 소금(salt 16바이트)을 만든다
 * 2. 일회용 비밀키 + 기기 공개키(p256dh)로 둘만 아는 공통 비밀을 만든다 (ECDH)
 *    기기는 자기 비밀키 + 우리 일회용 공개키로 똑같은 공통 비밀을 만들 수 있다
 * 3. 공통 비밀 + 기기 인증값(auth) + 소금을 섞어(HKDF) 암호 열쇠(16바이트)와 nonce(12바이트)를 만든다
 * 4. AES-128-GCM으로 내용을 잠근다
 * 5. 머리말(소금, 묶음 크기, 일회용 공개키) + 잠근 내용을 이어 붙여 보낸다
 */
public final class WebPushCrypto {

    /** 암호화 묶음 하나의 최대 크기. 알림 내용은 작아서 한 묶음에 다 들어간다 */
    static final int RECORD_SIZE = 4096;
    static final int SALT_BYTES = 16;
    private static final int KEY_BYTES = 16;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    /** 마지막 묶음이라는 표시 */
    private static final byte LAST_RECORD = 0x02;

    private static final SecureRandom RANDOM = new SecureRandom();

    private WebPushCrypto() {
    }

    /**
     * @param plaintext  보낼 내용 (알림 JSON)
     * @param uaPublic   기기 공개키 p256dh (65바이트)
     * @param authSecret 기기 인증값 auth (16바이트)
     * @return 푸시 서버로 보낼 본문
     */
    public static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret) throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(P256.params());
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return encrypt(plaintext, uaPublic, authSecret, generator.generateKeyPair(), salt);
    }

    /** 일회용 열쇠와 소금을 정해서 암호화한다. 표준 문서의 예시 값으로 테스트할 때 쓴다 */
    static byte[] encrypt(byte[] plaintext, byte[] uaPublic, byte[] authSecret,
                          KeyPair asKeys, byte[] salt) throws GeneralSecurityException {
        if (plaintext.length + 1 + TAG_BITS / 8 > RECORD_SIZE) {
            throw new GeneralSecurityException("알림 내용이 너무 길어요");
        }
        byte[] asPublic = P256.toBytes((ECPublicKey) asKeys.getPublic());

        // 2. 공통 비밀 (ECDH)
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(asKeys.getPrivate());
        agreement.doPhase(P256.publicKey(uaPublic), true);
        byte[] ecdhSecret = agreement.generateSecret();

        // 3. 열쇠 만들기 (HKDF)
        byte[] keyInfo = concat("WebPush: info".getBytes(StandardCharsets.US_ASCII), new byte[]{0}, uaPublic, asPublic);
        byte[] ikm = hkdf(authSecret, ecdhSecret, keyInfo, 32);
        byte[] cek = hkdf(salt, ikm, info("Content-Encoding: aes128gcm"), KEY_BYTES);
        byte[] nonce = hkdf(salt, ikm, info("Content-Encoding: nonce"), NONCE_BYTES);

        // 4. 잠그기 (내용 끝에 "마지막 묶음" 표시 0x02를 붙인다)
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(cek, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
        byte[] ciphertext = cipher.doFinal(concat(plaintext, new byte[]{LAST_RECORD}));

        // 5. 머리말: salt(16) + 묶음 크기(4) + 공개키 길이(1) + 일회용 공개키(65)
        byte[] header = ByteBuffer.allocate(SALT_BYTES + 4 + 1 + asPublic.length)
                .put(salt)
                .putInt(RECORD_SIZE)
                .put((byte) asPublic.length)
                .put(asPublic)
                .array();
        return concat(header, ciphertext);
    }

    /** HKDF (RFC 5869): 비밀 재료를 섞어 원하는 길이의 열쇠를 뽑는다. 여기서는 32바이트 이하만 뽑는다 */
    static byte[] hkdf(byte[] salt, byte[] ikm, byte[] info, int length) throws GeneralSecurityException {
        byte[] prk = hmac(salt, ikm);
        byte[] okm = hmac(prk, concat(info, new byte[]{1}));
        return Arrays.copyOf(okm, length);
    }

    private static byte[] info(String type) {
        return concat(type.getBytes(StandardCharsets.US_ASCII), new byte[]{0});
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }
}
