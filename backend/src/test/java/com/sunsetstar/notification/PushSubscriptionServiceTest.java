package com.sunsetstar.notification;

import com.sunsetstar.auth.LoginUser;
import com.sunsetstar.auth.User;
import com.sunsetstar.auth.UserRepository;
import com.sunsetstar.global.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 푸시 구독 저장·삭제 규칙 테스트. DB 대신 Mockito 가짜를 쓴다.
 */
class PushSubscriptionServiceTest {

    private static final LoginUser SUMIN = new LoginUser(1L, "sumin@example.com");
    private static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/abc123";
    /** 65바이트(0x04로 시작)와 16바이트를 base64url로 바꾼 값 */
    private static final String P256DH = P256.encode(withFirstByte(new byte[65], (byte) 0x04));
    private static final String AUTH = P256.encode(new byte[16]);

    private PushSubscriptionRepository subscriptionRepository;
    private User sumin;
    private PushSubscriptionService service;

    private static byte[] withFirstByte(byte[] bytes, byte first) {
        bytes[0] = first;
        return bytes;
    }

    private static User user(long id, String email) {
        User user = User.local(email, "$2a$hash", "회원");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    @BeforeEach
    void setUp() {
        subscriptionRepository = mock(PushSubscriptionRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        service = new PushSubscriptionService(subscriptionRepository, userRepository);

        sumin = user(1L, "sumin@example.com");
        when(userRepository.getReferenceById(1L)).thenReturn(sumin);
        when(subscriptionRepository.findByEndpoint(ENDPOINT)).thenReturn(Optional.empty());
    }

    private PushSubscriptionRequest request(String endpoint, String p256dh, String auth) {
        return new PushSubscriptionRequest(endpoint, new PushSubscriptionRequest.Keys(p256dh, auth));
    }

    @Test
    void 처음_구독하면_새로_저장한다() {
        service.subscribe(SUMIN, request(ENDPOINT, P256DH, AUTH));

        ArgumentCaptor<PushSubscription> saved = ArgumentCaptor.forClass(PushSubscription.class);
        verify(subscriptionRepository).save(saved.capture());
        assertThat(saved.getValue().getEndpoint()).isEqualTo(ENDPOINT);
        assertThat(saved.getValue().getUser()).isSameAs(sumin);
    }

    @Test
    void 같은_기기가_다시_구독하면_새로_만들지_않고_주인과_열쇠를_바꾼다() {
        PushSubscription existing = new PushSubscription(user(2L, "other@example.com"), ENDPOINT, "old", "old");
        when(subscriptionRepository.findByEndpoint(ENDPOINT)).thenReturn(Optional.of(existing));

        service.subscribe(SUMIN, request(ENDPOINT, P256DH, AUTH));

        verify(subscriptionRepository, never()).save(any());
        assertThat(existing.getUser()).isSameAs(sumin);
        assertThat(existing.getP256dh()).isEqualTo(P256DH);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://fcm.googleapis.com/fcm/send/abc",   // https가 아님
            "https://localhost:8080/api/auth/logout",    // 푸시 서비스가 아님
            "https://evil-fcm.googleapis.com.example.com/x",
            "https://fakefcm.googleapis.com/x",         // 이름만 비슷함
            "아무 글자"
    })
    void 알려진_푸시_서비스의_https_주소가_아니면_400(String endpoint) {
        assertThatThrownBy(() -> service.subscribe(SUMIN, request(endpoint, P256DH, AUTH)))
                .isInstanceOf(ApiException.class)
                .hasMessage(PushSubscriptionService.ENDPOINT_INVALID);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://updates.push.services.mozilla.com/wpush/v2/abc",
            "https://web.push.apple.com/abc",
            "https://wns2-par02p.notify.windows.com/w/?token=abc"
    })
    void 파이어폭스_사파리_엣지_주소도_받는다(String endpoint) {
        when(subscriptionRepository.findByEndpoint(endpoint)).thenReturn(Optional.empty());

        service.subscribe(SUMIN, request(endpoint, P256DH, AUTH));

        verify(subscriptionRepository).save(any(PushSubscription.class));
    }

    @Test
    void 열쇠_길이가_틀리면_400() {
        String shortKey = P256.encode(new byte[10]);

        assertThatThrownBy(() -> service.subscribe(SUMIN, request(ENDPOINT, shortKey, AUTH)))
                .hasMessage(PushSubscriptionService.KEYS_INVALID);
        assertThatThrownBy(() -> service.subscribe(SUMIN, request(ENDPOINT, P256DH, "열쇠")))
                .hasMessage(PushSubscriptionService.KEYS_INVALID);
    }

    @Test
    void 내_구독만_지운다() {
        PushSubscription mine = new PushSubscription(sumin, ENDPOINT, P256DH, AUTH);
        when(subscriptionRepository.findByEndpoint(ENDPOINT)).thenReturn(Optional.of(mine));

        service.unsubscribe(SUMIN, ENDPOINT);

        verify(subscriptionRepository).delete(mine);
    }

    @Test
    void 남의_구독이나_없는_구독은_지우지_않는다() {
        PushSubscription others = new PushSubscription(user(2L, "other@example.com"), ENDPOINT, P256DH, AUTH);
        when(subscriptionRepository.findByEndpoint(ENDPOINT)).thenReturn(Optional.of(others));

        service.unsubscribe(SUMIN, ENDPOINT);
        service.unsubscribe(SUMIN, "https://fcm.googleapis.com/fcm/send/none");

        verify(subscriptionRepository, never()).delete(any());
    }
}
