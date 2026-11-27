import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';

/// Biểu tượng ⓘ nhỏ hiện mô tả của cột: đưa chuột vào (desktop) hoặc bấm vào (điện thoại).
class CtInfoIcon extends StatelessWidget {
  final String message;
  const CtInfoIcon(this.message, {super.key});

  @override
  Widget build(BuildContext context) {
    return Tooltip(
      message: message,
      triggerMode: TooltipTriggerMode.tap,
      showDuration: const Duration(seconds: 6),
      constraints: const BoxConstraints(maxWidth: 260),
      child: MouseRegion(
        cursor: SystemMouseCursors.help,
        child: Padding(
          padding: const EdgeInsets.all(4),
          child: Icon(Icons.info_outline, size: 14, color: AppTheme.textMuted),
        ),
      ),
    );
  }
}
