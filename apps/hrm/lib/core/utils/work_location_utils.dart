import 'package:flutter/material.dart';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';

/// Nhãn loại địa điểm làm việc (V35); loại lạ giữ nguyên mã.
String workLocationTypeLabel(AppLocalizations s, String type) => switch (type) {
      'OFFICE' => s.workLocationTypeOffice,
      'WAREHOUSE' => s.workLocationTypeWarehouse,
      'SITE' => s.workLocationTypeSite,
      'HOME' => s.workLocationTypeHome,
      'OTHER' => s.workLocationTypeOther,
      _ => type,
    };

IconData workLocationTypeIcon(String type) => switch (type) {
      'OFFICE' => Icons.storefront_outlined,
      'WAREHOUSE' => Icons.warehouse_outlined,
      'SITE' => Icons.construction_outlined,
      'HOME' => Icons.home_work_outlined,
      _ => Icons.place_outlined,
    };

/// Màu địa điểm (#RRGGBB); không đặt hoặc sai định dạng → màu chủ đạo.
Color workLocationColor(String? hex) {
  if (hex == null || !RegExp(r'^#[0-9A-Fa-f]{6}$').hasMatch(hex)) return AppTheme.primary;
  return Color(int.parse(hex.replaceFirst('#', 'FF'), radix: 16));
}

/// Màu → "#RRGGBB" để gửi lên server.
String workLocationColorHex(Color c) =>
    '#${(c.toARGB32() & 0xFFFFFF).toRadixString(16).padLeft(6, '0').toUpperCase()}';

/// Các màu gợi ý khi tạo địa điểm.
const workLocationPalette = <Color>[
  Color(0xFF1565C0), // ui: ok
  Color(0xFF2E7D32), // ui: ok
  Color(0xFFEF6C00), // ui: ok
  Color(0xFF6A1B9A), // ui: ok
  Color(0xFFC62828), // ui: ok
  Color(0xFF00838F), // ui: ok
  Color(0xFF5D4037), // ui: ok
  Color(0xFF455A64), // ui: ok
];
