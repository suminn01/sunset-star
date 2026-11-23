package com.sunsetstar.notification;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;

/**
 * VAPID 키 한 쌍을 새로 만들어 화면에 찍는 도구. 테스트가 아니라 처음에 한 번만 직접 실행한다.
 *
 * 사용법
 * 1. IntelliJ에서 main 옆 초록 ▶ → Run
 * 2. 아래 Run 창에 나온 public-key, private-key 두 줄을 application-secret.yml의 push.vapid 아래에 붙여 넣는다
 * 3. 비밀키는 절대 커밋하거나 채팅·캡처에 올리지 않는다
 *
 * 키를 바꾸면 이미 구독한 기기는 알림을 못 받으니, 한 번 만든 키는 계속 쓴다.
 */
public class VapidKeyGenerator {

    public static void main(String[] args) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(P256.params());
        KeyPair pair = generator.generateKeyPair();

        String publicKey = P256.encode(P256.toBytes((ECPublicKey) pair.getPublic()));
        String privateKey = P256.encode(P256.toBytes((ECPrivateKey) pair.getPrivate()));

        System.out.println("아래 두 줄을 application-secret.yml의 push: vapid: 아래에 붙여 넣으세요");
        System.out.println("    public-key: " + publicKey);
        System.out.println("    private-key: " + privateKey);
    }
}
