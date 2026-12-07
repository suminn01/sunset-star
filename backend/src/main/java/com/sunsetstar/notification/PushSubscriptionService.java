package com.sunsetstar.notification;

import com.sunsetstar.auth.LoginUser;
import com.sunsetstar.auth.User;
import com.sunsetstar.auth.UserRepository;
import com.sunsetstar.global.ApiException;
import com.sunsetstar.global.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * 기기 푸시 구독 저장·삭제 (기능명세서 F10 구독 흐름).
 *
 * 저장
 * - 구독 주소는 https이고 알려진 푸시 서비스(구글·모질라·애플·마이크로소프트)여야 한다. 아니면 400
 * - 열쇠 길이를 확인한다 (p256dh 65바이트, auth 16바이트). 아니면 400
 * - 같은 기기(endpoint)가 이미 있으면 새 열쇠와 지금 회원으로 고치고, 없으면 새로 만든다
 *
 * 삭제
 * - 내 구독일 때만 지운다. 없거나 남의 것이면 아무것도 하지 않는다 (알림 끄기는 여러 번 눌러도 같은 결과)
 */
@Service
public class PushSubscriptionService {

    static final String ENDPOINT_INVALID = "지원하지 않는 푸시 구독 주소예요";
    static final String KEYS_INVALID = "구독 열쇠(keys) 형식이 올바르지 않아요";

    private final PushSubscriptionRepository subscriptionRepository;
    private final UserRepository userRepository;

    public PushSubscriptionService(PushSubscriptionRepository subscriptionRepository, UserRepository userRepository) {
        this.subscriptionRepository = subscriptionRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void subscribe(LoginUser loginUser, PushSubscriptionRequest request) {
        String endpoint = request.endpoint().strip();
        checkEndpoint(endpoint);
        String p256dh = request.keys().p256dh().strip();
        String auth = request.keys().auth().strip();
        checkKeys(p256dh, auth);

        User user = userRepository.getReferenceById(loginUser.id());
        subscriptionRepository.findByEndpoint(endpoint).ifPresentOrElse(
                existing -> existing.renew(user, p256dh, auth),
                () -> subscriptionRepository.save(new PushSubscription(user, endpoint, p256dh, auth)));
    }

    @Transactional
    public void unsubscribe(LoginUser loginUser, String endpoint) {
        subscriptionRepository.findByEndpoint(endpoint.strip())
                .filter(subscription -> subscription.getUser().getId().equals(loginUser.id()))
                .ifPresent(subscriptionRepository::delete);
    }

    /** https + 알려진 푸시 서비스 주소인지 */
    static void checkEndpoint(String endpoint) {
        URI uri;
        try {
            uri = new URI(endpoint);
        } catch (URISyntaxException e) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER, ENDPOINT_INVALID);
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean knownService = NotificationRules.PUSH_SERVICE_HOSTS.stream()
                .anyMatch(service -> host.equals(service) || host.endsWith("." + service));
        if (!"https".equals(uri.getScheme()) || !knownService) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER, ENDPOINT_INVALID);
        }
    }

    private static void checkKeys(String p256dh, String auth) {
        try {
            if (P256.decode(p256dh).length != NotificationRules.SUBSCRIPTION_PUBLIC_KEY_BYTES
                    || P256.decode(auth).length != NotificationRules.SUBSCRIPTION_AUTH_BYTES) {
                throw new ApiException(ErrorCode.INVALID_PARAMETER, KEYS_INVALID);
            }
        } catch (IllegalArgumentException e) {
            // base64url 글자가 아님
            throw new ApiException(ErrorCode.INVALID_PARAMETER, KEYS_INVALID);
        }
    }
}
