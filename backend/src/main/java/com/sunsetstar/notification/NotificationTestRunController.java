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
 * application.yml의 app.notification.test-run-enabled가 true일 때만 생긴다 (@ConditionalOnProperty).
 * 배포할 때는 false로 바꿔서 이 주소를 없앤다. 로그인이 필요하다 (/api/notifications/**).
 */
@Tag(name = "알림", description = "알림 설정과 기기 푸시 구독 (로그인 필요)")
@RestController
@RequestMapping("/api/notifications/test-run")
@ConditionalOnProperty(name = "app.notification.test-run-enabled", havingValue = "true")
public class NotificationTestRunController {

    private final NotificationJob job;

    public NotificationTestRunController(NotificationJob job) {
        this.job = job;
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
}
