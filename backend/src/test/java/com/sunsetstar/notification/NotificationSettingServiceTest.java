package com.sunsetstar.notification;

import com.sunsetstar.auth.LoginUser;
import com.sunsetstar.auth.User;
import com.sunsetstar.auth.UserRepository;
import com.sunsetstar.forecast.LightPollution;
import com.sunsetstar.global.ApiException;
import com.sunsetstar.global.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 알림 설정 저장 규칙 테스트. DB 대신 Mockito 가짜를 쓴다.
 */
class NotificationSettingServiceTest {

    private static final LoginUser SUMIN = new LoginUser(1L, "sumin@example.com");

    private NotificationSettingRepository settingRepository;
    private NotificationSettingService service;

    @BeforeEach
    void setUp() {
        settingRepository = mock(NotificationSettingRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        service = new NotificationSettingService(settingRepository, userRepository);

        when(userRepository.getReferenceById(1L)).thenReturn(User.local("sumin@example.com", "$2a$hash", "노을러"));
        when(settingRepository.findById(1L)).thenReturn(Optional.empty());
        when(settingRepository.save(any(NotificationSetting.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private NotificationSettingRequest request(LightPollution light, int threshold) {
        return new NotificationSettingRequest(true, false,
                new BigDecimal("37.55521234"), new BigDecimal("126.919"), " 서울 마포구 서교동 ", light, threshold);
    }

    @Test
    void 처음이면_기본값과_configured_false() {
        NotificationSettingResponse response = service.get(SUMIN);

        assertThat(response.configured()).isFalse();
        assertThat(response.sunsetEnabled()).isTrue();
        assertThat(response.starsEnabled()).isTrue();
        assertThat(response.threshold()).isEqualTo(80);
        assertThat(response.thresholdChoices()).containsExactly(60, 70, 80, 90);
    }

    @Test
    void 처음_저장하면_새로_만든다() {
        NotificationSettingResponse response = service.save(SUMIN, request(LightPollution.SUBURB, 70));

        verify(settingRepository).save(any(NotificationSetting.class));
        assertThat(response.configured()).isTrue();
        assertThat(response.starsEnabled()).isFalse();
        assertThat(response.latitude()).isEqualByComparingTo("37.555212");
        assertThat(response.locationName()).isEqualTo("서울 마포구 서교동");
        assertThat(response.cityWarning()).isNull();
    }

    @Test
    void 이미_있으면_새로_만들지_않고_고친다() {
        NotificationSetting existing = new NotificationSetting(User.local("sumin@example.com", "$2a$hash", "노을러"),
                true, true, new BigDecimal("37.5"), new BigDecimal("127.0"), "회사", LightPollution.SUBURB, 80);
        when(settingRepository.findById(1L)).thenReturn(Optional.of(existing));

        service.save(SUMIN, request(LightPollution.RURAL, 60));

        verify(settingRepository, never()).save(any());
        assertThat(existing.getThreshold()).isEqualTo(60);
        assertThat(existing.getLightPollution()).isEqualTo(LightPollution.RURAL);
        assertThat(existing.getLocationName()).isEqualTo("서울 마포구 서교동");
    }

    @Test
    void 도심에서_80점을_고르면_안내_문장이_온다() {
        NotificationSettingResponse response = service.save(SUMIN, request(LightPollution.CITY, 80));

        assertThat(response.cityWarning()).isEqualTo(NotificationRules.CITY_WARNING);
    }

    @Test
    void 기준_점수가_60_70_80_90이_아니면_400() {
        assertThatThrownBy(() -> service.save(SUMIN, request(LightPollution.SUBURB, 75)))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).errorCode())
                .isEqualTo(ErrorCode.INVALID_PARAMETER);
        verify(settingRepository, never()).save(any());
    }
}
