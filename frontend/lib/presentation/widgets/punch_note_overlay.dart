import 'package:flutter/material.dart';

import '../../core/theme/app_theme.dart';

/// Phủ biểu tượng ghi chú lên góc ô giờ vào / ra khi nhân viên có nhập ghi chú lúc chấm (V37).
/// Rê chuột hoặc chạm vào biểu tượng để đọc nội dung. Không có ghi chú thì trả nguyên [child].
class PunchNoteOverlay extends StatelessWidget {
  final String? note;
  final Widget child;

  const PunchNoteOverlay({super.key, required this.note, required this.child});

  @override
  Widget build(BuildContext context) {
    final text = (note ?? '').trim();
    if (text.isEmpty) return child;
    return Stack(
      children: [
        child,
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
      ],
    );
  }
}
