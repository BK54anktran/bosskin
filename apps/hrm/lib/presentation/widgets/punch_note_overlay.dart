import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'attendance_location_chip.dart';

/// Ô giờ vào / ra có ghi chú (V37) / vị trí lúc tự chấm / giờ sửa tay: bấm vào CẢ Ô mở popup chi tiết (ghi chú + bản đồ + nút sang
/// Google Maps); biểu tượng nhỏ ở góc trên phải chỉ để báo ô có thêm thông tin.
/// Không có gì để xem thì trả nguyên [child].
class PunchNoteOverlay extends StatelessWidget {
  final String? note;
  final Widget child;

  /// Toạ độ lúc tự chấm (null = chấm tay / không có vị trí) và nhãn "Check-in" / "Check-out" của popup.
  final double? latitude;
  final double? longitude;
  final String? locationLabel;

  /// Các dòng thông tin chi tiết của lượt chấm (nhãn, giá trị) hiện đầu popup; [forceShow] = có biểu tượng dù không có ghi chú / vị trí
  /// (vd. giờ đã sửa tay).
  final List<(String, String)> lines;
  final bool forceShow;

  /// Ảnh chụp lúc chấm (V91), null = không có ảnh để xem.
  final Future<String> Function()? photo;

  /// Tắt khi dòng đang ở chế độ sửa giờ (ô là ô nhập, không bắt chạm).
  final bool enabled;

  const PunchNoteOverlay({
    super.key,
    required this.note,
    required this.child,
    this.latitude,
    this.longitude,
    this.locationLabel,
    this.lines = const [],
    this.forceShow = false,
    this.photo,
    this.enabled = true,
  });

  @override
  Widget build(BuildContext context) {
    final text = (note ?? '').trim();
    final hasLocation = latitude != null && longitude != null;
    if (!enabled || (text.isEmpty && !hasLocation && !forceShow && photo == null)) return child;
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      child: GestureDetector(
        behavior: HitTestBehavior.opaque,
        onTap: () => showPunchDetail(
          context,
          label: locationLabel ?? '',
          note: text,
          lat: latitude,
          lng: longitude,
          lines: lines,
          photo: photo,
        ),
        child: Stack(
          children: [
            child,
            Positioned(
              top: 2,
              right: 2,
              child: Icon(
                hasLocation
                    ? Icons.place_outlined
                    : (text.isNotEmpty ? Icons.sticky_note_2_outlined : Icons.info_outline),
                size: 12,
                color: text.isNotEmpty ? AppTheme.warning : AppTheme.textMuted,
              ),
            ),
          ],
        ),
      ),
    );
  }
}
