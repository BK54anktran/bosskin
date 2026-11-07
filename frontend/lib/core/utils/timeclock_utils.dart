import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';

/// Nhãn / màu trạng thái lượt quẹt máy chấm công (V59) — một chỗ duy nhất cho màn Máy chấm công.
String timeclockStatusLabel(AppLocalizations s, String status) => switch (status) {
      'APPLIED' => s.timeclockStatusApplied,
      'DUPLICATE' => s.timeclockStatusDuplicate,
      'UNMAPPED' => s.timeclockStatusUnmapped,
      'REJECTED' => s.timeclockStatusRejected,
      _ => status,
    };

Color timeclockStatusColor(String status) => switch (status) {
      'APPLIED' => AppTheme.secondary,
      'DUPLICATE' => AppTheme.textSecondary,
      'UNMAPPED' => AppTheme.warning,
      'REJECTED' => AppTheme.error,
      _ => AppTheme.textSecondary,
    };

/// Giờ quẹt / kết nối của máy: giờ địa phương công ty, không đổi múi giờ.
String timeclockDateTime(DateTime d) => DateFormat('dd/MM/yyyy HH:mm:ss').format(d);

/// Trạng thái hoạt động của máy: DISABLED | NEVER | ONLINE | OFFLINE | ERROR.
String timeclockDeviceStatusLabel(AppLocalizations s, String status) => switch (status) {
      'DISABLED' => s.timeclockDevStatusDisabled,
      'NEVER' => s.timeclockDevStatusNever,
      'ONLINE' => s.timeclockDevStatusOnline,
      'OFFLINE' => s.timeclockDevStatusOffline,
      'ERROR' => s.timeclockDevStatusError,
      _ => status,
    };

Color timeclockDeviceStatusColor(String status) => switch (status) {
      'ONLINE' => AppTheme.secondary,
      'OFFLINE' => AppTheme.warning,
      'ERROR' => AppTheme.error,
      _ => AppTheme.textSecondary,
    };

/// Tên mẫu cấu hình theo hãng (mã mẫu do máy chủ trả).
String timeclockTemplateLabel(AppLocalizations s, String id) => switch (id) {
      'ZKTECO_ADMS' => s.timeclockTplZktecoAdms,
      'JSON_FLAT' => s.timeclockTplJsonFlat,
      'CSV_HEADER' => s.timeclockTplCsvHeader,
      'QUERY_PARAMS' => s.timeclockTplQueryParams,
      'HIKVISION_ISAPI' => s.timeclockTplHikvision,
      'ZKBIO_TIME' => s.timeclockTplZkbio,
      'ZKBIO_TIME_JWT' => s.timeclockTplZkbioJwt,
      'SUPREMA_BIOSTAR2' => s.timeclockTplBiostar,
      'ZKTECO_TCP' => s.timeclockTplZktecoTcp,
      'WEBSOCKET_JSON' => s.timeclockTplWebSocket,
      'MQTT_JSON' => s.timeclockTplMqtt,
      'SOCKET_TEXT' => s.timeclockTplSocket,
      _ => id,
    };

String timeclockVendorLabel(AppLocalizations s, String vendor) => switch (vendor) {
      'ZK_ADMS' => s.timeclockVendorZk,
      'GENERIC' => s.timeclockVendorGeneric,
      'HTTP_PULL' => s.timeclockVendorPull,
      'ZK_TCP' => s.timeclockVendorZkTcp,
      'WEBSOCKET' => s.timeclockVendorWebSocket,
      'MQTT' => s.timeclockVendorMqtt,
      'SOCKET' => s.timeclockVendorSocket,
      _ => vendor,
    };

/// Mã lỗi lần gọi vào máy gần nhất (`http_401`, `timeout`, `login_http_401`…) → chữ cho người dùng.
String timeclockPullErrorLabel(AppLocalizations s, String code) {
  if (code.startsWith('http_')) return s.timeclockPullErrHttp(code.substring(5));
  if (code.startsWith('login_')) return s.timeclockPullErrLogin(timeclockPullErrorLabel(s, code.substring(6)));
  return switch (code) {
    'timeout' => s.timeclockPullErrTimeout,
    'connect' => s.timeclockPullErrConnect,
    'blocked_address' => s.timeclockPullErrBlocked,
    'dns' => s.timeclockPullErrDns,
    'body_invalid' => s.timeclockPullErrBody,
    'truncated' => s.timeclockPullErrTruncated,
    'secret' => s.timeclockPullErrSecret,
    'auth' => s.timeclockPullErrAuth,
    'closed' => s.timeclockPullErrClosed,
    'protocol' => s.timeclockPullErrProtocol,
    'device_error' => s.timeclockPullErrDevice,
    'too_large' => s.timeclockPullErrTooLarge,
    'empty' => s.timeclockPullErrEmpty,
    'ingest' => s.timeclockPullErrIngest,
    'config' => s.timeclockPullErrConfig,
    'tls' => s.timeclockPullErrTls,
    _ => s.timeclockPullErrOther(code),
  };
}
