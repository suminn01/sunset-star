package com.sunsetstar.notification;

import com.sunsetstar.auth.LoginUser;
import com.sunsetstar.auth.UserRepository;
import com.sunsetstar.global.ApiException;
import com.sunsetstar.global.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 내 알림 설정을 읽고 저장한다 (기능명세서 F10 알림 설정).
 *
 * - 처음 읽을 때 설정이 없으면 기본값(둘 다 켜짐, 80점, 위치 없음)과 configured=false를 돌려준다
 * - 저장은 처음이면 새로 만들고, 있으면 고친다. 회원당 하나뿐이라 회원 id로 찾는다
 */
@Service
public class NotificationSettingService {

    private final NotificationSettingRepository settingRepository;
    private final UserRepository userRepository;

    public NotificationSettingService(NotificationSettingRepository settingRepository, UserRepository userRepository) {
        this.settingRepository = settingRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public NotificationSettingResponse get(LoginUser user) {
        return settingRepository.findById(user.id())
                .map(NotificationSettingResponse::from)
                .orElseGet(NotificationSettingResponse::defaults);
    }

    @Transactional
    public NotificationSettingResponse save(LoginUser user, NotificationSettingRequest request) {
        if (!NotificationRules.THRESHOLD_CHOICES.contains(request.threshold())) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER, NotificationRules.THRESHOLD_MESSAGE);
        }
        BigDecimal latitude = round(request.latitude());
        BigDecimal longitude = round(request.longitude());
        String locationName = request.locationName().strip();

        NotificationSetting setting = settingRepository.findById(user.id()).orElse(null);
        if (setting == null) {
            setting = settingRepository.save(new NotificationSetting(userRepository.getReferenceById(user.id()),
                    request.sunsetEnabled(), request.starsEnabled(), latitude, longitude, locationName,
                    request.lightPollution(), request.threshold()));
        } else {
            // 이미 DB에서 꺼낸 것을 고치면, 트랜잭션이 끝날 때 JPA가 바뀐 칸을 알아서 UPDATE 한다
            setting.update(request.sunsetEnabled(), request.starsEnabled(), latitude, longitude, locationName,
                    request.lightPollution(), request.threshold());
        }
        return NotificationSettingResponse.from(setting);
    }

    private static BigDecimal round(BigDecimal value) {
        return value.setScale(6, RoundingMode.HALF_UP);
    }
}
