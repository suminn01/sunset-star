package com.sunsetstar.notification;

import com.sunsetstar.auth.LoginUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 알림 설정 API (기능명세서 F10). 로그인이 필요하다 (SecurityConfig의 /api/notifications/**).
 *
 * GET /api/notifications/settings  내 설정. 처음이면 기본값 + configured=false
 * PUT /api/notifications/settings  설정 전체 저장 (처음이면 만들고, 있으면 고친다)
 */
@Tag(name = "알림", description = "알림 설정과 기기 푸시 구독 (로그인 필요)")
@RestController
@RequestMapping("/api/notifications/settings")
public class NotificationSettingController {

    private final NotificationSettingService settingService;

    public NotificationSettingController(NotificationSettingService settingService) {
        this.settingService = settingService;
    }

    @Operation(summary = "내 알림 설정", description = "처음이면 기본값(둘 다 켜짐, 80점, 위치 없음)과 configured=false")
    @GetMapping
    public NotificationSettingResponse get(@AuthenticationPrincipal LoginUser user) {
        return settingService.get(user);
    }

    @Operation(summary = "알림 설정 저장",
            description = "노을·별 켜기, 알림 위치, 빛 공해, 기준 점수(60/70/80/90)를 한 번에 저장한다. 도심+80·90점이면 cityWarning이 온다")
    @PutMapping
    public NotificationSettingResponse save(@AuthenticationPrincipal LoginUser user,
                                            @Valid @RequestBody NotificationSettingRequest request) {
        return settingService.save(user, request);
    }
}
