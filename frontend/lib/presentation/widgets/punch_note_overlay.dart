import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';

import '../../core/theme/app_theme.dart';
import 'attendance_location_chip.dart';

/// Một biểu tượng nhỏ ở mép phải ô giờ vào / ra khi lượt chấm có ghi chú (V37) và / hoặc vị trí lúc tự chấm.
/// Bấm mở popup chi tiết (ghi chú + bản đồ + nút sang Google Maps) thay vì xếp nhiều biểu tượng trong ô.
/// Không có gì để xem thì trả nguyên [child].
class PunchNoteOverlay extends StatelessWidget {
  final String? note;
  final Widget child;

  /// Toạ độ lúc tự chấm (null = chấm tay / không có vị trí) và nhãn "Check-in" / "Check-out" của popup.
  final double? latitude;
  final double? longitude;
  final String? locationLabel;

  const PunchNoteOverlay({
    super.key,
    required this.note,
    required this.child,
    this.latitude,
    this.longitude,
    this.locationLabel,
  });

  @override
  Widget build(BuildContext context) {
    final text = (note ?? '').trim();
    final hasLocation = latitude != null && longitude != null;
    if (text.isEmpty && !hasLocation) return child;
    final s = AppLocalizations.of(context);
    return Stack(
      children: [
        child,
        Positioned(
          top: 0,
          bottom: 0,
          right: 3,
          child: Center(
            child: Tooltip(
              message: hasLocation ? s.attendanceLocationTitle : s.note,
              child: MouseRegion(
                cursor: SystemMouseCursors.click,
                child: GestureDetector(
                  onTap: () => showPunchDetail(
                    context,
                    label: locationLabel ?? '',
                    note: text,
                    lat: latitude,
                    lng: longitude,
                  ),
                  child: Icon(
                    hasLocation ? Icons.place_outlined : Icons.sticky_note_2_outlined,
                    size: 13,
                    color: text.isNotEmpty ? AppTheme.warning : AppTheme.textMuted,
                  ),
                ),
              ),
            ),
          ),
        ),
      ],
    );
  }
}
