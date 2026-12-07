package com.sunsetstar.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.Instant;

/**
 * 알림 하나를 기기 하나에 보낸다 (웹 푸시 표준 RFC 8030).
 *
 * 1. 내용을 그 기기만 읽을 수 있게 암호화한다 (WebPushCrypto)
 * 2. "노을별 서버가 보냄" 서명 쪽지를 만든다 (VapidJwt)
 * 3. 구독 주소(endpoint)로 POST 한다. 받는 쪽은 구글·애플 같은 푸시 서버이고, 그 서버가 기기에 전달한다
 *
 * 푸시 서버의 답
 * | 답          | 뜻                                | 결과    |
 * | 201 등 2xx  | 잘 받았고 기기에 전달할게요          | SENT    |
 * | 404, 410    | 그런 기기 없어요 (알림 끔, 앱 삭제)  | EXPIRED → 구독을 DB에서 지운다 |
 * | 그 밖       | 잠깐 문제가 있어요                   | FAILED  |
 */
@Component
public class WebPushSender {

    public enum Result { SENT, EXPIRED, FAILED }

    private static final Logger log = LoggerFactory.getLogger(WebPushSender.class);

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    /** 서명 쪽지 유효 시간. 표준은 24시간 이내 */
    private static final Duration JWT_LIFETIME = Duration.ofHours(12);

    private final VapidKeys vapidKeys;
    private final HttpClient httpClient;

    @Autowired
    public WebPushSender(VapidKeys vapidKeys) {
        this(vapidKeys, HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
    }

    /** 테스트에서 HttpClient를 바꿔 끼울 때 쓴다 */
    WebPushSender(VapidKeys vapidKeys, HttpClient httpClient) {
        this.vapidKeys = vapidKeys;
        this.httpClient = httpClient;
    }

    public Result send(PushSubscription subscription, byte[] payload) {
        HttpRequest request;
        try {
            byte[] body = WebPushCrypto.encrypt(payload,
                    P256.decode(subscription.getP256dh()), P256.decode(subscription.getAuth()));
            String jwt = VapidJwt.create(vapidKeys.privateKey(), subscription.getEndpoint(),
                    vapidKeys.subject(), Instant.now().plus(JWT_LIFETIME));
            request = HttpRequest.newBuilder(URI.create(subscription.getEndpoint()))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Authorization", "vapid t=" + jwt + ", k=" + vapidKeys.publicKeyText())
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("TTL", String.valueOf(NotificationRules.PUSH_TTL_SECONDS))
                    .header("Urgency", "normal")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            log.warn("푸시 암호화 실패 (구독 id {}): {}", subscription.getId(), e.getMessage());
            return Result.FAILED;
        }

        try {
            int status = httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status == 404 || status == 410) {
                return Result.EXPIRED;
            }
            if (status >= 200 && status < 300) {
                return Result.SENT;
            }
            log.warn("푸시 서버가 {}로 답함 (구독 id {})", status, subscription.getId());
            return Result.FAILED;
        } catch (IOException e) {
            log.warn("푸시 서버에 연결 실패 (구독 id {}): {}", subscription.getId(), e.getMessage());
            return Result.FAILED;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.FAILED;
        }
    }
}
