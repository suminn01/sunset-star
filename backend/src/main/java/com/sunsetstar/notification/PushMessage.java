package com.sunsetstar.notification;

import com.sunsetstar.forecast.SkyType;

/**
 * 기기에 보내는 알림 내용. 이 모양 그대로 JSON이 되어 암호화된 뒤 서비스 워커(sw.js)에 도착한다.
 *
 * 예: {"type":"SUNSET","title":"오늘 노을 84점!","body":"18:05 ~ 18:40 사이 서쪽 하늘을 봐 주세요","url":"/?from=notification"}
 * 서비스 워커는 title·body로 알림을 띄우고, 누르면 url을 연다.
 */
public record PushMessage(SkyType type, String title, String body, String url) {
}
