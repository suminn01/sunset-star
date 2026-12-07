package com.sunsetstar.notification;

import com.sunsetstar.auth.User;
import com.sunsetstar.forecast.SkyType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 회원의 여러 기기에 보내기 테스트. 실제 발송(WebPushSender)과 DB는 Mockito 가짜를 쓴다.
 */
class NotificationSenderTest {

    private static final PushMessage MESSAGE = new PushMessage(SkyType.SUNSET,
            "오늘 노을 84점!", "18:05 ~ 18:40 사이 서쪽 하늘을 봐 주세요", NotificationRules.OPEN_URL);

    private PushSubscriptionRepository subscriptionRepository;
    private WebPushSender webPushSender;
    private NotificationSender notificationSender;

    private final User sumin = User.local("sumin@example.com", "$2a$hash", "노을러");
    private final PushSubscription phone = new PushSubscription(sumin, "https://fcm.googleapis.com/fcm/send/phone", "p", "a");
    private final PushSubscription laptop = new PushSubscription(sumin, "https://fcm.googleapis.com/fcm/send/laptop", "p", "a");

    @BeforeEach
    void setUp() {
        subscriptionRepository = mock(PushSubscriptionRepository.class);
        webPushSender = mock(WebPushSender.class);
        notificationSender = new NotificationSender(subscriptionRepository, webPushSender, JsonMapper.builder().build());
    }

    @Test
    void 폰과_노트북_둘_다_보낸다() {
        when(subscriptionRepository.findByUserId(1L)).thenReturn(List.of(phone, laptop));
        when(webPushSender.send(any(), any())).thenReturn(WebPushSender.Result.SENT);

        assertThat(notificationSender.sendToUser(1L, MESSAGE)).isEqualTo(2);
    }

    @Test
    void 알림_내용은_서비스_워커가_읽을_JSON이다() {
        when(subscriptionRepository.findByUserId(1L)).thenReturn(List.of(phone));
        when(webPushSender.send(eq(phone), any())).thenAnswer(invocation -> {
            String json = new String((byte[]) invocation.getArgument(1), StandardCharsets.UTF_8);
            assertThat(json).contains("\"type\":\"SUNSET\"", "\"title\":\"오늘 노을 84점!\"",
                    "\"url\":\"" + NotificationRules.OPEN_URL + "\"");
            return WebPushSender.Result.SENT;
        });

        assertThat(notificationSender.sendToUser(1L, MESSAGE)).isEqualTo(1);
    }

    @Test
    void 없는_기기라고_하면_구독을_지우고_세지_않는다() {
        when(subscriptionRepository.findByUserId(1L)).thenReturn(List.of(phone, laptop));
        when(webPushSender.send(eq(phone), any())).thenReturn(WebPushSender.Result.SENT);
        when(webPushSender.send(eq(laptop), any())).thenReturn(WebPushSender.Result.EXPIRED);

        assertThat(notificationSender.sendToUser(1L, MESSAGE)).isEqualTo(1);
        verify(subscriptionRepository).delete(laptop);
        verify(subscriptionRepository, never()).delete(phone);
    }

    @Test
    void 잠깐_실패한_구독은_지우지_않는다() {
        when(subscriptionRepository.findByUserId(1L)).thenReturn(List.of(phone));
        when(webPushSender.send(any(), any())).thenReturn(WebPushSender.Result.FAILED);

        assertThat(notificationSender.sendToUser(1L, MESSAGE)).isZero();
        verify(subscriptionRepository, never()).delete(any());
    }

    @Test
    void 등록한_기기가_없으면_0() {
        when(subscriptionRepository.findByUserId(1L)).thenReturn(List.of());

        assertThat(notificationSender.sendToUser(1L, MESSAGE)).isZero();
        verify(webPushSender, never()).send(any(), any());
    }
}
