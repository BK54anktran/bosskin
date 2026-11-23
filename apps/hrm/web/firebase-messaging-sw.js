// Service worker nhận thông báo đẩy (FCM) cho bản web — cả khi trang đang mở lẫn khi đóng / chạy nền.
// Firebase đăng ký file này ở phạm vi riêng (/firebase-cloud-messaging-push-scope), không đụng service worker của Flutter.
// Cấu hình đọc từ env.js (cùng nguồn với trang) — thiếu thì không làm gì.
importScripts('env.js');
importScripts('https://www.gstatic.com/firebasejs/10.14.1/firebase-app-compat.js');
importScripts('https://www.gstatic.com/firebasejs/10.14.1/firebase-messaging-compat.js');

// Bản mới thay ngay bản cũ (không chờ đóng hết tab)
self.addEventListener('install', function () { self.skipWaiting(); });
self.addEventListener('activate', function (event) { event.waitUntil(self.clients.claim()); });

// Backend gửi tin dạng data (title / body / type) — LUÔN tự hiện thông báo ngay trong sự kiện push.
// Không giao cho trang hiện khi trang đang mở: Safari (iPhone) coi lần đẩy không hiện thông báo trong sự kiện push
// là "đẩy im lặng", đủ 3 lần thì huỷ đăng ký nhận thông báo → các lần nhắc sau không tới nữa.
function perPersonTag(d) {
  var type = d.type || '';
  if (type.indexOf('ATTENDANCE_') === 0 && d.employeeId) return type + ':' + d.employeeId + ':' + (d.date || '');
  return type || undefined;
}

self.addEventListener('push', function (event) {
  var payload = {};
  try { payload = event.data ? event.data.json() : {}; } catch (e) { return; }
  var d = payload.data || {};
  var n = payload.notification || {};
  var title = d.title || n.title;
  if (!title) return;
  event.waitUntil(self.registration.showNotification(title, {
    body: d.body || n.body || '',
    icon: 'icons/Icon-192.png',
    badge: 'icons/Icon-192.png',
    // Cùng tag = thông báo sau thay thông báo trước. Nhắc ca / nhắc chấm công: cùng loại gộp một. Báo về từng nhân viên
    // (ATTENDANCE_*): tag theo loại + nhân viên + ngày để mỗi người hiện riêng, và renotify để mỗi lượt vẫn rung lại.
    tag: perPersonTag(d),
    renotify: !!perPersonTag(d) && String(d.type || '').indexOf('ATTENDANCE_') === 0,
    data: { type: d.type || '', employeeId: d.employeeId || '', date: d.date || '', kind: d.kind || '' },
  }));
});

(function () {
  var c = self.BOSSKIN_FIREBASE || {};
  if (!c.apiKey || !c.appId || !c.messagingSenderId || !c.projectId) return;
  firebase.initializeApp({ apiKey: c.apiKey, appId: c.appId, messagingSenderId: c.messagingSenderId, projectId: c.projectId });
  // Vẫn khởi tạo Firebase Messaging: nó chuyển tin cho trang đang mở (onMessage → hộp thông báo trong app).
  // Không đặt onBackgroundMessage — thông báo đã hiện ở trên.
  firebase.messaging();
})();

// Bấm thông báo: đưa tab BossKin đang mở ra trước, chưa có thì mở mới
self.addEventListener('notificationclick', function (event) {
  event.notification.close();
  var nd = event.notification.data || {};
  var type = nd.type;
  var path = (type === 'CHECK_IN_REMINDER' || type === 'CHECK_OUT_REMINDER') ? 'check-in-out' : '';
  // Báo chấm công của nhân viên (đi trễ / về sớm / check-in / check-out): mở trang Chấm công, tới thẳng chi tiết lượt chấm
  var attendance = String(type || '').indexOf('ATTENDANCE_') === 0 && nd.date && nd.employeeId && nd.kind;
  if (attendance) path = 'attendance?date=' + encodeURIComponent(nd.date) + '&employeeId=' + encodeURIComponent(nd.employeeId) + '&kind=' + encodeURIComponent(nd.kind);
  var base = self.registration.scope.replace('firebase-cloud-messaging-push-scope', '');
  event.waitUntil(self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(function (list) {
    for (var i = 0; i < list.length; i++) {
      if ('focus' in list[i]) {
        var c = list[i];
        return c.focus().then(function (w) { return attendance && w && 'navigate' in w ? w.navigate(new URL(path, base).href) : w; });
      }
    }
    return self.clients.openWindow(new URL(path, base).href);
  }));
});
