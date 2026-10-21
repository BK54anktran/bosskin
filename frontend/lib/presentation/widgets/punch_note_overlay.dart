import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';

import '../../core/theme/app_theme.dart';
import 'attendance_location_chip.dart';

/// Phủ biểu tượng lên ô giờ vào / ra: ghi chú nhân viên nhập lúc chấm (V37, góc trên phải) và
/// ghim vị trí lúc tự chấm (góc dưới phải, bấm mở bản đồ nhỏ + nút sang Google Maps).
/// Rê chuột hoặc chạm vào biểu tượng ghi chú để đọc nội dung. Không có gì để phủ thì trả nguyên [child].
class PunchNoteOverlay extends StatelessWidget {
  final String? note;
  final Widget child;

  /// Toạ độ lúc tự chấm (null = chấm tay / không có vị trí) và nhãn "Check-in" / "Check-out" của hộp bản đồ.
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
    return Stack(
      children: [
        child,
        if (text.isNotEmpty)
          Positioned(
            top: 2,
            right: 2,
            child: Tooltip(
              message: text,
              triggerMode: TooltipTriggerMode.tap,
              showDuration: const Duration(seconds: 6),
              child: MouseRegion(
                cursor: SystemMouseCursors.click,
                child: Icon(Icons.sticky_note_2_outlined, size: 12, color: AppTheme.warning),
              ),
            ),
          ),
        if (hasLocation)
          Positioned(
            top: 0,
            bottom: 0,
            right: 3,
            child: Center(
                child: Tooltip(
              message: AppLocalizations.of(context).attendanceLocationTitle,
              child: MouseRegion(
                cursor: SystemMouseCursors.click,
                child: GestureDetector(
                  onTap: () => showAttendanceLocation(
                      context, locationLabel ?? '', latitude!, longitude!, AppTheme.primary),
                  child: Icon(Icons.place_outlined, size: 12, color: AppTheme.textMuted),
                ),
              ),
            )),
          ),
      ],
    );
  }
}
