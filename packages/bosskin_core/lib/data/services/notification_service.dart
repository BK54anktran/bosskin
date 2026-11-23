import 'dart:io';
import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart' hide NotificationSettings;
import 'package:flutter/foundation.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:go_router/go_router.dart';
import 'package:flutter/widgets.dart' show BuildContext;
import '../../core/navigation/navigator_keys.dart';
import '../../core/config/runtime_host.dart';
import '../repositories/notification_repository.dart';
import 'profile_service.dart';

// ── AppNotification ──────────────────────────────────────────────────────────

class AppNotification {
  final String id;
  final String title;
  final String body;
  final String? type;
  final DateTime time;
  final bool isRead;
  final Map<String, String> data;

  const AppNotification({
    required this.id,
    required this.title,
    required this.body,
    this.type,
    required this.time,
    this.isRead = false,
    this.data = const {},
  });

  AppNotification copyWith({bool? isRead}) => AppNotification(
        id: id,
        title: title,
        body: body,
        type: type,
        time: time,
        isRead: isRead ?? this.isRead,
        data: data,
      );

  /// Màn hình mở khi bấm thông báo: đường dẫn trong app do máy chủ đặt vào `data['route']` (mỗi loại thông báo một màn). Không có / không hợp lệ → null.
  String? get route => safeNotificationRoute(data['route']);

  /// Thông báo từ hộp thư máy chủ (`GET /notifications`).
  factory AppNotification.fromServer(Map<String, dynamic> m) => AppNotification(
        id: '${m['id']}',
        title: m['title'] as String? ?? '',
        body: m['body'] as String? ?? '',
        type: m['type'] as String?,
        time: DateTime.parse(m['createdAt'] as String),
        isRead: m['read'] as bool? ?? false,
        data: ((m['data'] as Map?) ?? const {}).map((k, v) => MapEntry('$k', '$v')),
      );
}


/// Chỉ nhận đường dẫn tương đối trong app (bắt đầu bằng một dấu "/", không phải địa chỉ ngoài) — dữ liệu thông báo không được đưa người dùng ra ngoài app.
String? safeNotificationRoute(Object? route) {
  final r = route?.toString().trim();
  if (r == null || r.isEmpty || !r.startsWith('/') || r.startsWith('//') || r.contains('://') || r.contains('\\')) return null;
  return r;
}

/// Plugin thông báo cục bộ dùng chung (mỗi isolate một bản — cả isolate nền của FCM).
final localNotifications = FlutterLocalNotificationsPlugin();

/// Khởi tạo plugin thông báo cục bộ (không đăng ký callback) — dùng được trong isolate nền.
Future<void> initLocalNotificationsPlugin() async {
  const androidSettings = AndroidInitializationSettings('@mipmap/ic_launcher');
  const iosSettings = DarwinInitializationSettings(
    requestAlertPermission: false,
    requestBadgePermission: false,
    requestSoundPermission: false,
  );
  await localNotifications.initialize(
    const InitializationSettings(android: androidSettings, iOS: iosSettings),
  );
}

/// Tạo kênh thông báo Android (idempotent).
Future<void> ensureNotificationChannel(AndroidNotificationChannel channel) async {
  final plugin = localNotifications.resolvePlatformSpecificImplementation<AndroidFlutterLocalNotificationsPlugin>();
  await plugin?.createNotificationChannel(channel);
}

/// Điểm mở rộng của thông báo đẩy: lõi lo FCM, token, hộp thư; module (nhân sự: nhắc ca, nút check-in / check-out trong thông báo)
/// cắm xử lý riêng qua đây. Hàm chạy ở isolate nền ({@link onBackgroundMessage}, {@link onBackgroundResponse}) PHẢI là hàm cấp cao nhất
/// có {@code @pragma('vm:entry-point')} của module.
class NotificationHooks {
  const NotificationHooks({
    this.channels,
    this.onBackgroundMessage,
    this.onBackgroundResponse,
    this.onForegroundResponse,
    this.onForegroundMessage,
    this.onMessageOpened,
    this.onLaunchResponse,
    this.wantsPush,
    this.resendFields,
  });

  /// Kênh Android cần tạo khi khởi động (tên kênh theo ngôn ngữ hiện tại nên trả về bằng hàm).
  final List<AndroidNotificationChannel> Function()? channels;
  final Future<void> Function(RemoteMessage message)? onBackgroundMessage;
  final void Function(NotificationResponse response)? onBackgroundResponse;
  final void Function(NotificationResponse response)? onForegroundResponse;
  /// Tin FCM đến lúc app đang mở (ngoài việc tải lại hộp thư).
  final Future<void> Function(RemoteMessage message)? onForegroundMessage;
  final void Function(RemoteMessage message)? onMessageOpened;
  /// Thông báo cục bộ đã mở app (lúc khởi động).
  final void Function(NotificationResponse? response)? onLaunchResponse;
  /// Tài khoản này có bật nhận thông báo đẩy theo cài đặt của module không (quyết định có gắn thiết bị lúc đăng nhập).
  final bool Function(NotificationSettings settings)? wantsPush;
  /// Trường cài đặt của module cần gửi lại nguyên văn khi gắn thiết bị (máy chủ ghi đè mọi trường được gửi).
  final Map<String, dynamic> Function(NotificationSettings settings)? resendFields;
}

// ── Service class ────────────────────────────────────────────────────────────

class NotificationService {
  static final NotificationService instance = NotificationService._();
  NotificationService._();

  late final _fcm = FirebaseMessaging.instance;

  NotificationHooks _hooks = const NotificationHooks();

  /// main.dart gắn hàm kiểm tra đã đăng nhập (tránh import vòng với AuthService).
  bool Function()? onTokenRefreshWhileSignedIn;
  String? _pendingRoute;

  final inbox = ValueNotifier<List<AppNotification>>([]);

  int get unreadCount => inbox.value.where((n) => !n.isRead).length;

  String? consumePendingRoute() {
    final r = _pendingRoute;
    _pendingRoute = null;
    return r;
  }

  /// Chuyển tới màn hình ngay nếu app đang mở, không thì nhớ để mở sau khi đăng nhập xong.
  void navigateOrPend(String? route) {
    if (route == null) return;
    final ctx = rootNavigatorKey.currentContext;
    if (ctx != null && ctx.mounted) {
      ctx.go(route);
    } else {
      _pendingRoute = route;
    }
  }

  /// Bấm một thông báo trong hộp thư: đánh dấu đã đọc rồi mở màn hình riêng của loại thông báo đó (nếu có).
  void open(BuildContext context, AppNotification n) {
    markRead(n);
    final route = n.route;
    if (route != null) GoRouter.of(context).go(route);
  }

  final _inboxRepo = NotificationRepository();
  bool _inboxLoading = false;

  /// Tải lại hộp thư từ máy chủ (mọi thiết bị của tài khoản thấy cùng danh sách). Lỗi mạng → giữ danh sách cũ.
  Future<void> refreshInbox() async {
    if (_inboxLoading) return;
    _inboxLoading = true;
    try {
      inbox.value = await _inboxRepo.getAll();
    } catch (_) {
      // chưa đăng nhập / mất mạng: để nguyên
    } finally {
      _inboxLoading = false;
    }
  }

  /// Xoá hộp thư trong bộ nhớ khi đăng xuất (không để lộ thông báo của tài khoản trước).
  void clearLocal() => inbox.value = [];

  Future<void> markAllRead() async {
    if (inbox.value.every((n) => n.isRead)) return;
    inbox.value = inbox.value.map((n) => n.copyWith(isRead: true)).toList();
    try {
      await _inboxRepo.markAllRead();
    } catch (_) {}
  }

  Future<void> markRead(AppNotification n) async {
    if (n.isRead) return;
    inbox.value = inbox.value.map((x) => x.id == n.id ? x.copyWith(isRead: true) : x).toList();
    try {
      await _inboxRepo.markRead(n.id);
    } catch (_) {}
  }

  Future<void> deleteNotification(AppNotification n) async {
    inbox.value = inbox.value.where((x) => x.id != n.id).toList();
    try {
      await _inboxRepo.delete(n.id);
    } catch (_) {}
  }

  Future<void> clearAll() async {
    inbox.value = [];
    try {
      await _inboxRepo.clear();
    } catch (_) {}
  }

  bool _firebaseReady = false;

  /// Khoá Web Push (VAPID) — chỉ bản web, lấy từ env.js.
  String? _webVapidKey;

  /// Thiết bị / trình duyệt này nhận được thông báo đẩy (Firebase đã sẵn sàng; bản web cần đủ cấu hình FIREBASE_WEB_*).
  bool get available => _firebaseReady;

  /// Ứng dụng có được phép hiện thông báo không; chưa thì hỏi quyền (Android 13+ / iOS).
  /// false = người dùng đã từ chối → phải bật trong cài đặt của điện thoại.
  Future<bool> ensurePermission() async {
    if (!_firebaseReady) return false;
    if (kIsWeb) {
      // Trình duyệt: chỉ hỏi được khi người dùng vừa bấm nút; đã chặn thì phải mở lại trong cài đặt trang
      try {
        final st = await _fcm.requestPermission(alert: true, badge: true, sound: true);
        return st.authorizationStatus == AuthorizationStatus.authorized ||
            st.authorizationStatus == AuthorizationStatus.provisional;
      } catch (_) {
        return false;
      }
    }
    try {
      final android = localNotifications.resolvePlatformSpecificImplementation<
          AndroidFlutterLocalNotificationsPlugin>();
      if (android != null) {
        if (await android.areNotificationsEnabled() ?? true) return true;
        return await android.requestNotificationsPermission() ?? false;
      }
      final st = await _fcm.requestPermission(alert: true, badge: true, sound: true);
      return st.authorizationStatus == AuthorizationStatus.authorized ||
          st.authorizationStatus == AuthorizationStatus.provisional;
    } catch (_) {
      return true; // không hỏi được thì cứ thử gửi
    }
  }

  /// FCM token của thiết bị này (null khi Firebase chưa sẵn sàng, hoặc bản web chưa được cấp quyền thông báo).
  Future<String?> deviceToken() async {
    if (!_firebaseReady) return null;
    try {
      if (kIsWeb) {
        final st = await _fcm.getNotificationSettings();
        if (st.authorizationStatus != AuthorizationStatus.authorized &&
            st.authorizationStatus != AuthorizationStatus.provisional) {
          return null;
        }
        return await _fcm.getToken(vapidKey: _webVapidKey);
      }
      return await _fcm.getToken();
    } catch (_) {
      return null;
    }
  }

  /// Gọi sau khi đăng nhập / khôi phục phiên và khi FCM đổi token (F10):
  /// nếu tài khoản đang bật thông báo thì gắn thông báo về thiết bị hiện tại.
  /// Backend gỡ token này khỏi tài khoản khác (máy dùng chung) và chỉ giữ một thiết bị.
  Future<void> syncDeviceToken({String? token}) async {
    if (!_firebaseReady) return;
    try {
      final t = token ?? await deviceToken();
      if (t == null) return;
      final settings = await ProfileService.instance.getNotificationSettings();
      // Cài đặt lưu theo tài khoản: đăng nhập thêm một máy thì máy đó cũng nhận (nhiều thiết bị / tài khoản)
      final wantsPush = _hooks.wantsPush?.call(settings) ?? false;
      if (!wantsPush && !settings.enabled) return;
      await ProfileService.instance.updateNotificationSettings(
        fcmToken: t,
        extra: _hooks.resendFields?.call(settings) ?? const {},
      );
    } catch (_) {
      // chưa đăng nhập / mất mạng: lần đăng nhập sau sẽ đồng bộ lại
    }
  }

  /// [hooks]: xử lý riêng của module (nhân sự…); không truyền = chỉ hộp thư + token.
  Future<void> initialize({NotificationHooks hooks = const NotificationHooks()}) async {
    _hooks = hooks;
    if (kIsWeb) {
      await _initializeWeb();
      return;
    }

    try {
      await Firebase.initializeApp();
      _firebaseReady = true;
    } catch (_) {
      return;
    }

    _fcm.onTokenRefresh.listen((t) {
      if (onTokenRefreshWhileSignedIn?.call() ?? false) syncDeviceToken(token: t);
    });

    final bg = hooks.onBackgroundMessage;
    if (bg != null) FirebaseMessaging.onBackgroundMessage(bg);

    if (Platform.isAndroid || Platform.isIOS) {
      await _fcm.requestPermission(alert: true, badge: true, sound: true);
    }

    const androidSettings = AndroidInitializationSettings('@mipmap/ic_launcher');
    const iosSettings = DarwinInitializationSettings(
      requestAlertPermission: false,
      requestBadgePermission: false,
      requestSoundPermission: false,
    );
    await localNotifications.initialize(
      const InitializationSettings(android: androidSettings, iOS: iosSettings),
      onDidReceiveNotificationResponse: hooks.onForegroundResponse,
      onDidReceiveBackgroundNotificationResponse: hooks.onBackgroundResponse,
    );

    for (final ch in hooks.channels?.call() ?? const <AndroidNotificationChannel>[]) {
      await ensureNotificationChannel(ch);
    }

    final launch = await localNotifications.getNotificationAppLaunchDetails();
    if (launch?.didNotificationLaunchApp == true) hooks.onLaunchResponse?.call(launch!.notificationResponse);

    FirebaseMessaging.onMessage.listen((msg) {
      hooks.onForegroundMessage?.call(msg);
      refreshInbox();   // thông báo đã được máy chủ lưu — chỉ cần tải lại
    });

    final opened = hooks.onMessageOpened;
    if (opened != null) {
      FirebaseMessaging.onMessageOpenedApp.listen(opened);
      final initial = await _fcm.getInitialMessage();
      if (initial != null) opened(initial);
    }
  }

  /// Bản web: Firebase khởi tạo bằng cấu hình trong env.js; thông báo do web/firebase-messaging-sw.js hiện (cả khi
  /// trang đang mở — xem lý do trong file đó), ở đây chỉ tải lại hộp thông báo từ máy chủ. Không xin quyền ở đây — trình duyệt chỉ cho xin
  /// khi người dùng bấm nút (Lưu cài đặt thông báo / Gửi thông báo thử).
  Future<void> _initializeWeb() async {
    final cfg = runtimeFirebaseConfig();
    if (cfg == null) return;
    try {
      await Firebase.initializeApp(
        options: FirebaseOptions(
          apiKey: cfg['apiKey']!,
          appId: cfg['appId']!,
          messagingSenderId: cfg['messagingSenderId']!,
          projectId: cfg['projectId']!,
        ),
      );
      if (!await _fcm.isSupported()) return;
      _webVapidKey = cfg['vapidKey'];
      _firebaseReady = true;
    } catch (_) {
      return;
    }

    _fcm.onTokenRefresh.listen((t) {
      if (onTokenRefreshWhileSignedIn?.call() ?? false) syncDeviceToken(token: t);
    });
    FirebaseMessaging.onMessage.listen((_) => refreshInbox());
  }

  /// Gắn thiết bị này vào tài khoản (một tài khoản có nhiều thiết bị) và lưu cài đặt thông báo.
  /// [extra]: trường cài đặt của module (nhân sự: nhắc ca, báo vắng…) gửi nguyên văn lên máy chủ.
  Future<void> registerToken({Map<String, dynamic> extra = const {}, Map<String, bool>? categories}) async {
    final token = await deviceToken();
    await ProfileService.instance.updateNotificationSettings(fcmToken: token, extra: extra, categories: categories);
  }

  /// Lưu cài đặt không gắn thiết bị (cũng dùng khi tắt hết nhắc).
  Future<void> saveSettingsOnly({Map<String, dynamic> extra = const {}, Map<String, bool>? categories}) =>
      ProfileService.instance.updateNotificationSettings(fcmToken: null, extra: extra, categories: categories);
}
