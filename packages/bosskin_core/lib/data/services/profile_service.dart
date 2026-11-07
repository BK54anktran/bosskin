import 'package:dio/dio.dart';
import 'api_service.dart';

/// Tài khoản của người dùng hiện tại: đổi mật khẩu, cài đặt thông báo. Hồ sơ nhân viên + yêu cầu sửa hồ sơ ở apps/hrm (HrmProfileService).
class ProfileService {
  static final ProfileService instance = ProfileService._();
  ProfileService._();

  Dio get _dio => ApiService.instance.dio;

  Future<void> changePassword({
    required String currentPassword,
    required String newPassword,
    required String confirmPassword,
  }) async {
    await _dio.patch(
      '/profile/password',
      data: {
        'currentPassword': currentPassword,
        'newPassword': newPassword,
        'confirmPassword': confirmPassword,
      },
    );
  }

  Future<void> updateNotificationSettings({
    required String? fcmToken,
    required int? shiftReminderMinutes,
    int? checkInOutNotifMinutes,
    bool? lateAlert,
    bool? earlyLeaveAlert,
    bool? absentAlert,
    int? absentMinutes,
    bool? missedCheckoutAlert,
    int? missedCheckoutMinutes,
    Map<String, bool>? categories,
  }) async {
    await _dio.patch('/profile/notification-settings', data: {
      'fcmToken': fcmToken,
      'shiftReminderMinutes': shiftReminderMinutes,
      'checkInOutNotifMinutes': checkInOutNotifMinutes,
      if (lateAlert != null) 'lateAlert': lateAlert,
      if (earlyLeaveAlert != null) 'earlyLeaveAlert': earlyLeaveAlert,
      if (absentAlert != null) 'absentAlert': absentAlert,
      if (absentMinutes != null) 'absentMinutes': absentMinutes,
      if (missedCheckoutAlert != null) 'missedCheckoutAlert': missedCheckoutAlert,
      if (missedCheckoutMinutes != null) 'missedCheckoutMinutes': missedCheckoutMinutes,
      if (categories != null) 'categories': categories,
    });
  }

  /// Gửi một thông báo thử tới thiết bị đang gắn với tài khoản (token backend đã lưu).
  Future<void> sendTestNotification({required String title, required String body}) async {
    await _dio.post('/profile/notification-settings/test', data: {'title': title, 'body': body});
  }

  Future<NotificationSettings> getNotificationSettings() async {
    final res = await _dio.get('/profile/notification-settings');
    return NotificationSettings.fromJson(res.data as Map<String, dynamic>);
  }
}

/// Cài đặt thông báo của tài khoản — lưu ở máy chủ, dùng chung mọi thiết bị.
class NotificationSettings {
  final bool enabled;
  final int deviceCount;
  final int? shiftReminderMinutes;
  final int? checkInOutNotifMinutes;
  final bool lateAlert;
  final bool earlyLeaveAlert;

  /// Báo vắng: bật + số phút chờ sau giờ vào ca (mặc định 15).
  final bool absentAlert;
  final int absentMinutes;

  /// Báo quên check-out: bật + số phút chờ sau giờ ra ca (mặc định 15).
  final bool missedCheckoutAlert;
  final int missedCheckoutMinutes;

  /// Có nhân viên quản lý trực tiếp → hiện mục báo đi trễ / về sớm.
  final bool manager;

  /// Bật / tắt theo loại thông báo, và mục nào được hiện (đủ quyền + tính năng công ty đang bật).
  final Map<String, bool> categories;
  final Map<String, bool> available;

  const NotificationSettings({
    required this.enabled,
    this.deviceCount = 0,
    this.shiftReminderMinutes,
    this.checkInOutNotifMinutes,
    this.lateAlert = false,
    this.earlyLeaveAlert = false,
    this.absentAlert = false,
    this.absentMinutes = 15,
    this.missedCheckoutAlert = false,
    this.missedCheckoutMinutes = 15,
    this.manager = false,
    this.categories = const {},
    this.available = const {},
  });

  factory NotificationSettings.fromJson(Map<String, dynamic> j) =>
      NotificationSettings(
        enabled: j['enabled'] as bool? ?? false,
        deviceCount: (j['deviceCount'] as num?)?.toInt() ?? 0,
        shiftReminderMinutes: (j['shiftReminderMinutes'] as num?)?.toInt(),
        checkInOutNotifMinutes: (j['checkInOutNotifMinutes'] as num?)?.toInt(),
        lateAlert: j['lateAlert'] as bool? ?? false,
        earlyLeaveAlert: j['earlyLeaveAlert'] as bool? ?? false,
        absentAlert: j['absentAlert'] as bool? ?? false,
        absentMinutes: (j['absentMinutes'] as num?)?.toInt() ?? 15,
        missedCheckoutAlert: j['missedCheckoutAlert'] as bool? ?? false,
        missedCheckoutMinutes: (j['missedCheckoutMinutes'] as num?)?.toInt() ?? 15,
        manager: j['manager'] as bool? ?? false,
        categories: _boolMap(j['categories']),
        available: _boolMap(j['available']),
      );

  static Map<String, bool> _boolMap(dynamic v) =>
      v is Map ? {for (final e in v.entries) e.key as String: e.value == true} : const {};
}
