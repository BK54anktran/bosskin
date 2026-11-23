import 'dart:convert';
import 'dart:io';

import 'package:bosskin/core/constants/hrm_routes.dart';
import 'package:bosskin/core/navigation/attendance_alert_route.dart';
import 'package:bosskin/data/services/hrm_notification_settings.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/config/server_config.dart';
import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/localization/language_service.dart';
import 'package:bosskin_core/data/services/notification_service.dart';
import 'package:bosskin_core/data/services/profile_service.dart';
import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart' hide NotificationSettings;
import 'package:flutter/foundation.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:shared_preferences/shared_preferences.dart';

// Thông báo nhắc ca / check-in / check-out của nhân sự (tách từ notification_service của lõi): kênh `shift_reminders`,
// nút Check-in / Check-out ngay trong thông báo, gọi API chấm công khi app đóng. Nội dung chuyển nguyên từ lõi.

/// Hành động tự chấm công đang chờ màn Check-in xử lý (đặt khi bấm thông báo / nút "Mở và check-in").
String? pendingShiftAutoAction;

String? consumePendingShiftAutoAction() {
  final a = pendingShiftAutoAction;
  pendingShiftAutoAction = null;
  return a;
}

const _channelId         = 'shift_reminders';
String get _channelName => _l10n().shiftReminderTitle;
const _channelResultId   = 'check_results';
String get _channelResultName => _l10n().uiCheckResultChannelName;

const _actionCheckIn      = 'action_check_in';
const _actionCheckOut     = 'action_check_out';
const _actionOpenCheckIn  = 'action_open_check_in';
const _actionOpenCheckOut = 'action_open_check_out';

const _typeCheckIn  = 'CHECK_IN_REMINDER';
const _typeCheckOut = 'CHECK_OUT_REMINDER';

AppLocalizations _l10n() => lookupAppLocalizations(LanguageService.instance.locale);

// ── FCM background handler ───────────────────────────────────────────────────

@pragma('vm:entry-point')
Future<void> hrmOnBackgroundMessage(RemoteMessage message) async {
  await Firebase.initializeApp();
  await LanguageService.instance.load();
  final type = message.data['type'] as String?;
  if (message.notification != null && type != _typeCheckIn && type != _typeCheckOut) return;
  await initLocalNotificationsPlugin();
  await _ensureResultChannel();
  await _showShiftNotification(message);
}

@pragma('vm:entry-point')
void hrmOnBackgroundActionResponse(NotificationResponse response) {
  _handleBackgroundAction(response);
}

Future<void> _handleBackgroundAction(NotificationResponse response) async {
  final actionId = response.actionId;
  if (actionId != _actionCheckIn && actionId != _actionCheckOut) return;
  await LanguageService.instance.load();
  await initLocalNotificationsPlugin();
  await _ensureResultChannel();
  await _callCheckInOut(actionId!);
}

// ── Foreground action / tap handler ─────────────────────────────────────────

void hrmOnForegroundResponse(NotificationResponse response) {
  final actionId = response.actionId;

  if (actionId == _actionCheckIn || actionId == _actionCheckOut) {
    _callCheckInOut(actionId!);
    return;
  }

  if (actionId == _actionOpenCheckIn || actionId == _actionOpenCheckOut) {
    pendingShiftAutoAction =
        actionId == _actionOpenCheckIn ? _actionCheckIn : _actionCheckOut;
    NotificationService.instance.navigateOrPend(HrmRoutes.checkInOut);
    return;
  }

  final payload = response.payload;
  if (payload == _actionCheckIn || payload == _actionCheckOut) {
    pendingShiftAutoAction = payload;
  }
  if (payload != null) NotificationService.instance.navigateOrPend(HrmRoutes.checkInOut);
}

// ── Core: gọi API check-in / check-out (silent) ──────────────────────────────

Future<void> _callCheckInOut(String actionId) async {
  final prefs = await SharedPreferences.getInstance();
  final token = prefs.getString(AppConstants.tokenKey);
  await ServerConfig.load();
  final host  = ServerConfig.host;

  if (token == null) {
    await _showResultNotif(_l10n().uiNotifSessionExpired);
    return;
  }

  final isCheckIn = actionId == _actionCheckIn;
  final path = isCheckIn
      ? '/api/v1/attendances/self/check-in'   // F1: trước đây sai đường dẫn (/attendance)
      : '/api/v1/attendances/self/check-out';

  try {
    final client = HttpClient();
    final req = await client.postUrl(Uri.parse('$host$path'));
    req.headers.set(HttpHeaders.authorizationHeader, 'Bearer $token');
    req.headers.contentType = ContentType.json;
    req.write('{}');
    final res  = await req.close();
    final body = await res.transform(utf8.decoder).join();
    client.close();

    if (res.statusCode == 200 || res.statusCode == 201) {
      await _showResultNotif(
          isCheckIn ? _l10n().uiNotifCheckInSuccess : _l10n().uiNotifCheckOutSuccess);
      return;
    }

    final errorKey = _parseErrorKey(body);
    if (errorKey == 'error.attendance.location_required') {
      await _showOpenAppNotif(isCheckIn);
    } else {
      await _showResultNotif(_parseMsg(body, isCheckIn));
    }
  } catch (_) {
    await _showResultNotif(_l10n().uiNotifConnectionError);
  }
}

Future<void> _showOpenAppNotif(bool isCheckIn) async {
  final openAction = isCheckIn ? _actionOpenCheckIn : _actionOpenCheckOut;
  final s          = _l10n();
  final label      = isCheckIn ? s.uiNotifOpenAndCheckIn : s.uiNotifOpenAndCheckOut;
  final msg        = isCheckIn
      ? s.uiNotifGpsRequiredCheckIn
      : s.uiNotifGpsRequiredCheckOut;

  await localNotifications.show(
    DateTime.now().millisecondsSinceEpoch ~/ 1000,
    'BossKin',
    msg,
    NotificationDetails(
      android: AndroidNotificationDetails(
        _channelResultId,
        _channelResultName,
        importance: Importance.high,
        priority: Priority.high,
        largeIcon: const DrawableResourceAndroidBitmap('ic_launcher'),
        actions: [
          AndroidNotificationAction(openAction, label, showsUserInterface: true),
        ],
      ),
      iOS: const DarwinNotificationDetails(
        presentAlert: true,
        presentSound: true,
      ),
    ),
    payload: isCheckIn ? _actionCheckIn : _actionCheckOut,
  );
}

Future<void> _showResultNotif(String message) async {
  await localNotifications.show(
    DateTime.now().millisecondsSinceEpoch ~/ 1000,
    'BossKin',
    message,
    NotificationDetails(
      android: AndroidNotificationDetails(
        _channelResultId,
        _channelResultName,
        importance: Importance.high,
        priority: Priority.high,
        largeIcon: const DrawableResourceAndroidBitmap('ic_launcher'),
      ),
      iOS: const DarwinNotificationDetails(
        presentAlert: true,
        presentSound: true,
      ),
    ),
  );
}

Future<void> _showShiftNotification(RemoteMessage message) async {
  final title = message.data['title'] ?? message.notification?.title;
  final body  = message.data['body']  ?? message.notification?.body;
  if (title == null && body == null) return;

  final type    = message.data['type'] as String?;
  final actions = _actionsFor(type);
  final payload = (type == _typeCheckIn || type == _typeCheckOut)
      ? (type == _typeCheckIn ? _actionCheckIn : _actionCheckOut)
      : null;

  NotificationDetails details({required bool withLargeIcon}) => NotificationDetails(
        android: AndroidNotificationDetails(
          _channelId,
          _channelName,
          importance: Importance.high,
          priority: Priority.high,
          largeIcon: withLargeIcon ? const DrawableResourceAndroidBitmap('ic_launcher') : null,
          actions: actions,
        ),
        iOS: const DarwinNotificationDetails(
          presentAlert: true,
          presentBadge: true,
          presentSound: true,
        ),
      );
  final id = message.hashCode & 0x7fffffff;
  try {
    await localNotifications.show(id, title, body, details(withLargeIcon: true), payload: payload);
  } catch (e) {
    // Ảnh lớn không đọc được (bản release rút gọn tài nguyên…) → vẫn phải hiện thông báo
    debugPrint('local notification with large icon failed: $e');
    try {
      await localNotifications.show(id, title, body, details(withLargeIcon: false), payload: payload);
    } catch (e2) {
      debugPrint('local notification failed: $e2');
    }
  }
}

List<AndroidNotificationAction> _actionsFor(String? type) {
  if (type == _typeCheckIn) {
    return const [AndroidNotificationAction(
        _actionCheckIn, 'Check-in', showsUserInterface: false)];
  }
  if (type == _typeCheckOut) {
    return const [AndroidNotificationAction(
        _actionCheckOut, 'Check-out', showsUserInterface: false)];
  }
  return const [];
}

Future<void> _ensureResultChannel() => ensureNotificationChannel(AndroidNotificationChannel(
      _channelResultId, _channelResultName, importance: Importance.high,
    ));

String _parseErrorKey(String body) {
  try {
    return (jsonDecode(body) as Map<String, dynamic>)['message'] as String? ?? '';
  } catch (_) {
    return '';
  }
}

String _parseMsg(String body, bool isCheckIn) {
  try {
    final msg = (jsonDecode(body) as Map<String, dynamic>)['message'] as String?;
    if (msg != null && msg.isNotEmpty) return msg;
  } catch (_) {}
  return isCheckIn ? _l10n().uiNotifCheckInFailed : _l10n().uiNotifCheckOutFailed;
}


// ── Gắn vào lõi ──────────────────────────────────────────────────────────────

void _handleFcmTap(RemoteMessage message) {
  final type = message.data['type'] as String?;
  if (type == _typeCheckIn) {
    pendingShiftAutoAction = _actionCheckIn;
    NotificationService.instance.navigateOrPend(HrmRoutes.checkInOut);
  } else if (type == _typeCheckOut) {
    pendingShiftAutoAction = _actionCheckOut;
    NotificationService.instance.navigateOrPend(HrmRoutes.checkInOut);
  } else {
    // Báo quản lý về lượt chấm của nhân viên: mở thẳng chi tiết lượt chấm đó
    NotificationService.instance.navigateOrPend(attendanceAlertRoute(type, message.data));
  }
}

void _onLaunchResponse(NotificationResponse? response) {
  final payload = response?.payload;
  final actionId = response?.actionId;
  if (actionId == _actionOpenCheckIn || actionId == _actionOpenCheckOut) {
    pendingShiftAutoAction = actionId == _actionOpenCheckIn ? _actionCheckIn : _actionCheckOut;
    NotificationService.instance.navigateOrPend(HrmRoutes.checkInOut);
  } else if (payload == _actionCheckIn || payload == _actionCheckOut) {
    pendingShiftAutoAction = payload;
    NotificationService.instance.navigateOrPend(HrmRoutes.checkInOut);
  } else if (payload != null) {
    NotificationService.instance.navigateOrPend(payload);
  }
}

/// Cài đặt thông báo của nhân sự cần quyết định có gắn thiết bị lúc đăng nhập / gửi lại khi gắn.
bool _wantsPush(NotificationSettings s) =>
    s.shiftReminderMinutes != null ||
    s.checkInOutNotifMinutes != null ||
    s.lateAlert ||
    s.earlyLeaveAlert ||
    s.checkInAlert ||
    s.checkOutAlert ||
    s.absentAlert ||
    s.missedCheckoutAlert;

/// Xử lý thông báo của nhân sự cắm vào [NotificationService.initialize].
final shiftNotificationHooks = NotificationHooks(
  channels: () => [
    AndroidNotificationChannel(_channelId, _channelName, importance: Importance.high),
    AndroidNotificationChannel(_channelResultId, _channelResultName, importance: Importance.high),
  ],
  onBackgroundMessage: hrmOnBackgroundMessage,
  onBackgroundResponse: hrmOnBackgroundActionResponse,
  onForegroundResponse: hrmOnForegroundResponse,
  onForegroundMessage: _showShiftNotification,
  onMessageOpened: _handleFcmTap,
  onLaunchResponse: _onLaunchResponse,
  wantsPush: _wantsPush,
  resendFields: (s) => {
    'shiftReminderMinutes': s.shiftReminderMinutes,
    'checkInOutNotifMinutes': s.checkInOutNotifMinutes,
  },
);
