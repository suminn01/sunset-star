package com.sunsetstar.notification;

import java.math.BigInteger;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;

/**
 * 웹 푸시에서 쓰는 P-256 타원곡선 열쇠를 글자 ↔ 자바 열쇠로 바꾸는 도구.
 *
 * 웹 푸시 표준은 열쇠를 이렇게 주고받는다 (자바 기본 형식과 달라서 직접 바꿔야 한다).
 * - 공개키: 0x04 + X좌표 32바이트 + Y좌표 32바이트 = 65바이트 → base64url 글자
 * - 비밀키: 숫자 d 32바이트 → base64url 글자
 * base64url은 base64에서 +, / 대신 -, _ 를 쓰고 끝의 = 를 뺀 것이라 주소(URL)에 그대로 넣을 수 있다.
 */
public final class P256 {

    static final int COORDINATE_BYTES = 32;
    static final int PUBLIC_KEY_BYTES = 1 + 2 * COORDINATE_BYTES;

    private static final ECParameterSpec PARAMS = loadParams();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private P256() {
    }

    public static ECParameterSpec params() {
        return PARAMS;
    }

    /** 공개키 → 65바이트 (0x04 + X + Y) */
    public static byte[] toBytes(ECPublicKey key) {
        byte[] result = new byte[PUBLIC_KEY_BYTES];
        result[0] = 0x04;
        System.arraycopy(fixedLength(key.getW().getAffineX()), 0, result, 1, COORDINATE_BYTES);
        System.arraycopy(fixedLength(key.getW().getAffineY()), 0, result, 1 + COORDINATE_BYTES, COORDINATE_BYTES);
        return result;
    }

    /** 비밀키 → 32바이트 */
    public static byte[] toBytes(ECPrivateKey key) {
        return fixedLength(key.getS());
    }

    /** 65바이트 → 공개키 */
    public static ECPublicKey publicKey(byte[] bytes) throws GeneralSecurityException {
        if (bytes.length != PUBLIC_KEY_BYTES || bytes[0] != 0x04) {
            throw new GeneralSecurityException("P-256 공개키는 0x04로 시작하는 65바이트여야 해요");
        }
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(bytes, 1, 1 + COORDINATE_BYTES));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(bytes, 1 + COORDINATE_BYTES, PUBLIC_KEY_BYTES));
        return (ECPublicKey) KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x, y), PARAMS));
    }

    /** 32바이트 → 비밀키 */
    public static ECPrivateKey privateKey(byte[] bytes) throws GeneralSecurityException {
        if (bytes.length != COORDINATE_BYTES) {
            throw new GeneralSecurityException("P-256 비밀키는 32바이트여야 해요");
        }
        return (ECPrivateKey) KeyFactory.getInstance("EC")
                .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, bytes), PARAMS));
    }

    public static String encode(byte[] bytes) {
        return ENCODER.encodeToString(bytes);
    }

    public static byte[] decode(String text) {
        return DECODER.decode(text.strip());
    }

    /** 큰 숫자를 앞에 0을 채워 정확히 32바이트로 만든다 (BigInteger는 길이가 들쭉날쭉해서) */
    private static byte[] fixedLength(BigInteger value) {
        byte[] raw = value.toByteArray();
        if (raw.length == COORDINATE_BYTES) {
            return raw;
        }
        byte[] result = new byte[COORDINATE_BYTES];
        if (raw.length > COORDINATE_BYTES) {
            // 맨 앞에 부호용 0 바이트가 붙은 경우
            System.arraycopy(raw, raw.length - COORDINATE_BYTES, result, 0, COORDINATE_BYTES);
        } else {
            System.arraycopy(raw, 0, result, COORDINATE_BYTES - raw.length, raw.length);
        }
        return result;
    }

    private static ECParameterSpec loadParams() {
        try {
            AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec("secp256r1"));
            return parameters.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("이 자바에서 P-256을 쓸 수 없어요", e);
        }
    }
}
