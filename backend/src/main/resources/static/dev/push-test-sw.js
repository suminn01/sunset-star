// 시험용 서비스 워커: 브라우저 뒤에서 계속 살아 있다가, 푸시 알림이 오면 화면에 띄운다.
// 진짜 앱의 서비스 워커는 프런트를 만들 때 따로 만든다. 이 파일은 /dev/ 아래에서만 쓴다.

// 서버가 보낸 알림 도착: 서버의 PushMessage {type, title, body, url}가 암호가 풀린 채로 들어온다
self.addEventListener('push', (event) => {
  let message = { title: '노을별', body: '' };
  try {
    message = event.data ? event.data.json() : message;
  } catch (e) {
    message.body = event.data ? event.data.text() : '';
  }
  event.waitUntil(
    self.registration.showNotification(message.title, {
      body: message.body,
      tag: message.type || 'sunset-star', // 같은 종류 알림은 하나로 겹쳐 보인다
      data: { url: '/dev/push-test.html?from=notification' },
    })
  );
});

// 알림을 누르면 시험 페이지를 연다
self.addEventListener('notificationclick', (event) => {
  event.notification.close();
  event.waitUntil(self.clients.openWindow(event.notification.data.url));
});
