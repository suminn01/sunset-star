package com.sunsetstar.notification;

import com.sun.net.httpserver.HttpServer;
import com.sunsetstar.auth.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 알림 발송 테스트. 진짜 구글 서버 대신 내 컴퓨터에 가짜 푸시 서버(HttpServer)를 띄워서,
 * 무엇을 보냈는지 보고 푸시 서버의 답(201, 410 등)을 바꿔 가며 확인한다.
 */
class WebPushSenderTest {

    private static final byte[] PAYLOAD = "{\"title\":\"오늘 노을 84점!\"}".getBytes(StandardCharsets.UTF_8);

    private HttpServer fakePushServer;
    private final AtomicInteger answer = new AtomicInteger(201);
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> contentEncoding = new AtomicReference<>();
    private final AtomicReference<String> ttl = new AtomicReference<>();
    private final AtomicInteger receivedBytes = new AtomicInteger();

    private VapidKeys vapidKeys;
    private WebPushSender sender;
    private PushSubscription subscription;

    @BeforeEach
    void setUp() throws Exception {
        fakePushServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fakePushServer.createContext("/push", exchange -> {
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            contentEncoding.set(exchange.getRequestHeaders().getFirst("Content-Encoding"));
            ttl.set(exchange.getRequestHeaders().getFirst("TTL"));
            receivedBytes.set(exchange.getRequestBody().readAllBytes().length);
            exchange.sendResponseHeaders(answer.get(), -1);
            exchange.close();
        });
        fakePushServer.start();

        KeyPair vapid = newPair();
        vapidKeys = new VapidKeys(new VapidProperties(
                P256.encode(P256.toBytes((ECPublicKey) vapid.getPublic())),
                P256.encode(P256.toBytes((ECPrivateKey) vapid.getPrivate())),
                "mailto:sumin@example.com"));
        sender = new WebPushSender(vapidKeys);

        KeyPair browser = newPair();
        subscription = new PushSubscription(User.local("sumin@example.com", "$2a$hash", "노을러"),
                "http://127.0.0.1:" + fakePushServer.getAddress().getPort() + "/push/abc123",
                P256.encode(P256.toBytes((ECPublicKey) browser.getPublic())),
                P256.encode(new byte[16]));
    }

    @AfterEach
    void tearDown() {
        fakePushServer.stop(0);
    }

    @Test
    void 암호화한_내용과_서명_쪽지를_보낸다() {
        WebPushSender.Result result = sender.send(subscription, PAYLOAD);

        assertThat(result).isEqualTo(WebPushSender.Result.SENT);
        assertThat(authorization.get()).startsWith("vapid t=").endsWith(", k=" + vapidKeys.publicKeyText());
        assertThat(contentEncoding.get()).isEqualTo("aes128gcm");
        assertThat(ttl.get()).isEqualTo(String.valueOf(NotificationRules.PUSH_TTL_SECONDS));
        // 평문이 아니라 암호화된 크기: 머리말 86 + 내용 + 1 + 태그 16
        assertThat(receivedBytes.get()).isEqualTo(86 + PAYLOAD.length + 1 + 16);
    }

    @ParameterizedTest(name = "푸시 서버가 {0}으로 답하면 {1}")
    @CsvSource({"201, SENT", "202, SENT", "404, EXPIRED", "410, EXPIRED", "429, FAILED", "500, FAILED"})
    void 푸시_서버의_답에_따라_결과가_정해진다(int status, WebPushSender.Result expected) {
        answer.set(status);

        assertThat(sender.send(subscription, PAYLOAD)).isEqualTo(expected);
    }

    @Test
    void 구독_열쇠가_망가졌으면_보내지_않고_FAILED() {
        PushSubscription broken = new PushSubscription(User.local("sumin@example.com", "$2a$hash", "노을러"),
                subscription.getEndpoint(), "abc", P256.encode(new byte[16]));

        assertThat(sender.send(broken, PAYLOAD)).isEqualTo(WebPushSender.Result.FAILED);
        assertThat(authorization.get()).isNull(); // 가짜 푸시 서버에 아무 요청도 안 감
    }

    @Test
    void 푸시_서버가_꺼져_있으면_FAILED() {
        fakePushServer.stop(0);

        assertThat(sender.send(subscription, PAYLOAD)).isEqualTo(WebPushSender.Result.FAILED);
    }

    private static KeyPair newPair() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(P256.params());
        return generator.generateKeyPair();
    }
}
