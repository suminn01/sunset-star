package com.sunsetstar.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 회원 한 명의 모든 기기에 알림을 보낸다 (기능명세서 F10).
 *
 * - 폰과 노트북을 둘 다 등록했으면 둘 다 보낸다
 * - 푸시 서버가 "없는 기기"(404·410)라고 하면 그 구독을 지운다
 * - 한 기기라도 받았으면 "보냄"으로 센다. 보낸 기기 수를 돌려준다
 */
@Service
public class NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(NotificationSender.class);

    private final PushSubscriptionRepository subscriptionRepository;
    private final WebPushSender webPushSender;
    private final JsonMapper jsonMapper;

    public NotificationSender(PushSubscriptionRepository subscriptionRepository, WebPushSender webPushSender,
                              JsonMapper jsonMapper) {
        this.subscriptionRepository = subscriptionRepository;
        this.webPushSender = webPushSender;
        this.jsonMapper = jsonMapper;
    }

    /** @return 알림이 전달된 기기 수. 0이면 받은 기기가 없다 */
    public int sendToUser(Long userId, PushMessage message) {
        List<PushSubscription> subscriptions = subscriptionRepository.findByUserId(userId);
        if (subscriptions.isEmpty()) {
            return 0;
        }
        byte[] payload = jsonMapper.writeValueAsBytes(message);

        int delivered = 0;
        for (PushSubscription subscription : subscriptions) {
            WebPushSender.Result result = webPushSender.send(subscription, payload);
            if (result == WebPushSender.Result.SENT) {
                delivered++;
            } else if (result == WebPushSender.Result.EXPIRED) {
                log.info("만료된 구독 삭제 (회원 {}, 구독 id {})", userId, subscription.getId());
                subscriptionRepository.delete(subscription);
            }
        }
        return delivered;
    }
}
