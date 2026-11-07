import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';

/// Một mục trong [ActionsMenuButton].
class ActionMenuItem {
  final IconData icon;
  final String label;
  final VoidCallback? onTap;
  /// Đang chạy: hiện vòng xoay thay biểu tượng và khoá mục.
  final bool loading;

  const ActionMenuItem({required this.icon, required this.label, this.onTap, this.loading = false});
}

/// Gom nhiều nút thao tác (xuất / nhập Excel, duyệt, khoá kỳ…) vào một nút "⋯" xổ ra danh sách — dùng cho điện thoại
/// nơi hàng nút không đủ chỗ.
class ActionsMenuButton extends StatelessWidget {
  final List<ActionMenuItem> items;

  const ActionsMenuButton({super.key, required this.items});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (items.isEmpty) return const SizedBox.shrink();
    return PopupMenuButton<int>(
      tooltip: s.moreActions,
      icon: Icon(Icons.more_vert, color: AppTheme.textPrimary),
      onSelected: (i) => items[i].onTap?.call(),
      itemBuilder: (_) => [
        for (var i = 0; i < items.length; i++)
          PopupMenuItem<int>(
            value: i,
            enabled: items[i].onTap != null && !items[i].loading,
            child: Row(children: [
              items[i].loading
                  ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                  : Icon(items[i].icon, size: 18),
              const SizedBox(width: 12),
              Flexible(child: Text(items[i].label)),
            ]),
          ),
      ],
    );
  }
}
