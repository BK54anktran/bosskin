import 'package:bosskin_core/data/services/notification_service.dart';
import 'package:bosskin_core/data/services/profile_service.dart';

/// Trường cài đặt thông báo của nhân sự (nhắc ca, nhắc check-in / check-out, báo quản lý đi trễ / về sớm / vắng / quên check-out).
/// Lõi chỉ giữ token + công tắc theo loại; các trường này đọc từ [NotificationSettings.raw].
extension HrmNotificationSettings on NotificationSettings {
  int? get shiftReminderMinutes => (raw['shiftReminderMinutes'] as num?)?.toInt();
  int? get checkInOutNotifMinutes => (raw['checkInOutNotifMinutes'] as num?)?.toInt();
  bool get lateAlert => raw['lateAlert'] as bool? ?? false;
  bool get earlyLeaveAlert => raw['earlyLeaveAlert'] as bool? ?? false;
  bool get checkInAlert => raw['checkInAlert'] as bool? ?? false;
  bool get checkOutAlert => raw['checkOutAlert'] as bool? ?? false;
  bool get absentAlert => raw['absentAlert'] as bool? ?? false;
  int get absentMinutes => (raw['absentMinutes'] as num?)?.toInt() ?? 15;
  bool get missedCheckoutAlert => raw['missedCheckoutAlert'] as bool? ?? false;
  int get missedCheckoutMinutes => (raw['missedCheckoutMinutes'] as num?)?.toInt() ?? 15;
  bool get manager => raw['manager'] as bool? ?? false;
}

/// Thân yêu cầu lưu cài đặt thông báo của nhân sự (giữ đúng các khoá và quy tắc "null = không gửi" như trước khi tách khỏi lõi).
Map<String, dynamic> hrmNotificationFields({
  required int? shiftReminderMinutes,
  required int? checkInOutNotifMinutes,
  bool? lateAlert,
  bool? earlyLeaveAlert,
  bool? checkInAlert,
  bool? checkOutAlert,
  bool? absentAlert,
  int? absentMinutes,
  bool? missedCheckoutAlert,
  int? missedCheckoutMinutes,
}) =>
    {
      'shiftReminderMinutes': shiftReminderMinutes,
      'checkInOutNotifMinutes': checkInOutNotifMinutes,
      if (lateAlert != null) 'lateAlert': lateAlert,
      if (earlyLeaveAlert != null) 'earlyLeaveAlert': earlyLeaveAlert,
      if (checkInAlert != null) 'checkInAlert': checkInAlert,
      if (checkOutAlert != null) 'checkOutAlert': checkOutAlert,
      if (absentAlert != null) 'absentAlert': absentAlert,
      if (absentMinutes != null) 'absentMinutes': absentMinutes,
      if (missedCheckoutAlert != null) 'missedCheckoutAlert': missedCheckoutAlert,
      if (missedCheckoutMinutes != null) 'missedCheckoutMinutes': missedCheckoutMinutes,
    };

/// Gắn thiết bị này vào tài khoản và lưu cài đặt thông báo (nhân sự + loại thông báo).
Future<void> registerHrmNotificationToken({
  required int? shiftReminderMinutes,
  required int? checkInOutNotifMinutes,
  bool? lateAlert,
  bool? earlyLeaveAlert,
  bool? checkInAlert,
  bool? checkOutAlert,
  bool? absentAlert,
  int? absentMinutes,
  bool? missedCheckoutAlert,
  int? missedCheckoutMinutes,
  Map<String, bool>? categories,
}) =>
    NotificationService.instance.registerToken(
      extra: hrmNotificationFields(
        shiftReminderMinutes: shiftReminderMinutes,
        checkInOutNotifMinutes: checkInOutNotifMinutes,
        lateAlert: lateAlert,
        earlyLeaveAlert: earlyLeaveAlert,
        checkInAlert: checkInAlert,
        checkOutAlert: checkOutAlert,
        absentAlert: absentAlert,
        absentMinutes: absentMinutes,
        missedCheckoutAlert: missedCheckoutAlert,
        missedCheckoutMinutes: missedCheckoutMinutes,
      ),
      categories: categories,
    );

/// Lưu cài đặt không gắn thiết bị (cũng dùng khi tắt hết nhắc).
Future<void> saveHrmNotificationSettings({
  required int? shiftReminderMinutes,
  required int? checkInOutNotifMinutes,
  bool? lateAlert,
  bool? earlyLeaveAlert,
  bool? checkInAlert,
  bool? checkOutAlert,
  bool? absentAlert,
  int? absentMinutes,
  bool? missedCheckoutAlert,
  int? missedCheckoutMinutes,
  Map<String, bool>? categories,
}) =>
    NotificationService.instance.saveSettingsOnly(
      extra: hrmNotificationFields(
        shiftReminderMinutes: shiftReminderMinutes,
        checkInOutNotifMinutes: checkInOutNotifMinutes,
        lateAlert: lateAlert,
        earlyLeaveAlert: earlyLeaveAlert,
        checkInAlert: checkInAlert,
        checkOutAlert: checkOutAlert,
        absentAlert: absentAlert,
        absentMinutes: absentMinutes,
        missedCheckoutAlert: missedCheckoutAlert,
        missedCheckoutMinutes: missedCheckoutMinutes,
      ),
      categories: categories,
    );
