package com.sunsetstar.notification;

import com.sunsetstar.auth.LoginUser;
import com.sunsetstar.forecast.SkyType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 개발용: 15시·19시를 기다리지 않고 "나에게만" 알림 확인을 지금 바로 실행한다.
 *
 * POST /api/notifications/test-run       스케줄러와 같은 규칙으로 실행 (점수·기준·하루 한 번 확인)
 * POST /api/notifications/test-run/push  점수와 상관없이 시험 알림 한 통을 내 기기에 보낸다 (알림이 오는지만 확인)
 *
 * application.yml의 app.notification.test-run-enabled가 true일 때만 생긴다 (@ConditionalOnProperty).
 * 배포할 때는 false로 바꿔서 이 주소를 없앤다. 로그인이 필요하다 (/api/notifications/**).
 */
@Tag(name = "알림", description = "알림 설정과 기기 푸시 구독 (로그인 필요)")
@RestController
@RequestMapping("/api/notifications/test-run")
@ConditionalOnProperty(name = "app.notification.test-run-enabled", havingValue = "true")
public class NotificationTestRunController {

    private final NotificationJob job;
    private final NotificationSender sender;

    public NotificationTestRunController(NotificationJob job, NotificationSender sender) {
        this.job = job;
        this.sender = sender;
    }

    /** 시험 알림 결과. devices = 알림이 전달된 기기 수 */
    public record TestPushResult(int devices, String message) {
    }

    @Operation(summary = "[개발용] 내 알림 지금 실행",
            description = "스케줄러와 같은 규칙으로 나에게만 알림을 확인·발송한다. 결과(status)와 점수, 보낸 기기 수를 돌려준다")
    @PostMapping
    public NotificationJob.UserResult run(
            @AuthenticationPrincipal LoginUser user,
            @Parameter(description = "SUNSET(노을) / STAR(별)") @RequestParam(defaultValue = "SUNSET") SkyType type,
            @Parameter(description = "점수가 기준보다 낮아도 보내기") @RequestParam(defaultValue = "false") boolean ignoreThreshold,
            @Parameter(description = "오늘 이미 보냈어도 또 보내기") @RequestParam(defaultValue = "false") boolean ignoreDailyLimit) {
        return job.runForUser(user.id(), type, LocalDate.now(ZoneId.of(NotificationRules.ZONE)),
                ignoreThreshold, ignoreDailyLimit);
    }

    @Operation(summary = "[개발용] 시험 알림 보내기",
            description = "점수·기준과 상관없이 내 모든 기기에 시험 알림 한 통을 보낸다. 기록(notification_logs)은 남기지 않는다")
    @PostMapping("/push")
    public TestPushResult push(@AuthenticationPrincipal LoginUser user) {
        int devices = sender.sendToUser(user.id(), new PushMessage(SkyType.SUNSET,
                "노을별 시험 알림", "알림이 잘 도착했어요. 하늘이 예쁜 날 또 알려 드릴게요", NotificationRules.OPEN_URL));
        String message = devices > 0
                ? devices + "개 기기에 보냈어요"
                : "받을 기기가 없어요. 이 브라우저에서 알림 켜기를 먼저 눌러 주세요";
        return new TestPushResult(devices, message);
    }
}
