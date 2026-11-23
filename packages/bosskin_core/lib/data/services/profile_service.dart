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

  /// [extra]: trường cài đặt của module (nhân sự: nhắc ca, báo vắng…) gửi nguyên văn; lõi chỉ biết token + công tắc theo loại.
  Future<void> updateNotificationSettings({
    required String? fcmToken,
    Map<String, dynamic> extra = const {},
    Map<String, bool>? categories,
  }) async {
    await _dio.patch('/profile/notification-settings', data: {
      'fcmToken': fcmToken,
      ...extra,
      if (categories != null) 'categories': categories,
    });
  }

  /// [fcmToken] (mã thiết bị đang dùng): có thì máy chủ trả thêm [NotificationSettings.thisDeviceRegistered]. Gửi bằng header, không nằm trong địa chỉ.
  Future<NotificationSettings> getNotificationSettings({String? fcmToken}) async {
    final res = await _dio.get('/profile/notification-settings',
        options: fcmToken == null || fcmToken.isEmpty ? null : Options(headers: {'X-Fcm-Token': fcmToken}));
    return NotificationSettings.fromJson(res.data as Map<String, dynamic>);
  }
}

/// Cài đặt thông báo của tài khoản — lưu ở máy chủ, dùng chung mọi thiết bị. Trường riêng của module nằm trong [raw].
class NotificationSettings {
  final bool enabled;
  final int deviceCount;

  /// Thiết bị đang dùng đã đăng ký nhận thông báo đẩy chưa (null = không hỏi / chưa có mã thiết bị).
  final bool? thisDeviceRegistered;

  /// Bật / tắt theo loại thông báo, và mục nào được hiện (đủ quyền + tính năng công ty đang bật).
  final Map<String, bool> categories;
  final Map<String, bool> available;

  /// Toàn bộ JSON máy chủ trả (module đọc trường của mình từ đây).
  final Map<String, dynamic> raw;

  const NotificationSettings({
    required this.enabled,
    this.deviceCount = 0,
    this.thisDeviceRegistered,
    this.categories = const {},
    this.available = const {},
    this.raw = const {},
  });

  factory NotificationSettings.fromJson(Map<String, dynamic> j) => NotificationSettings(
        enabled: j['enabled'] as bool? ?? false,
        deviceCount: (j['deviceCount'] as num?)?.toInt() ?? 0,
        thisDeviceRegistered: j['thisDeviceRegistered'] as bool?,
        categories: _boolMap(j['categories']),
        available: _boolMap(j['available']),
        raw: j,
      );

  static Map<String, bool> _boolMap(dynamic v) =>
      v is Map ? {for (final e in v.entries) e.key as String: e.value == true} : const {};
}
