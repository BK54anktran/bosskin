import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

/// Ô "Xem theo" chọn cách xem (kỳ lương / tuần / khoảng thời gian…) — dùng chung cho Ca làm và Chấm công để cùng một kiểu.
class ViewRangeDropdown<T> extends StatelessWidget {
  final T value;
  final List<(T, String)> options;
  final ValueChanged<T> onChanged;
  final double minWidth;

  const ViewRangeDropdown({
    super.key,
    required this.value,
    required this.options,
    required this.onChanged,
    this.minWidth = 150,
  });

  @override
  Widget build(BuildContext context) {
    final current = options.firstWhere((o) => o.$1 == value, orElse: () => options.first).$2;
    return IntrinsicWidth(
      child: ConstrainedBox(
        constraints: BoxConstraints(minWidth: minWidth),
        child: PopupMenuButton<T>(
          initialValue: value,
          onSelected: onChanged,
          offset: const Offset(0, 48),
          itemBuilder: (_) => [for (final o in options) PopupMenuItem(value: o.$1, child: Text(o.$2))],
          child: InputDecorator(
            isEmpty: false,
            decoration: InputDecoration(
              labelText: AppLocalizations.of(context).viewRange,
              isDense: true,
              border: const OutlineInputBorder(),
              contentPadding: const EdgeInsets.fromLTRB(12, 16, 12, 16),
              floatingLabelBehavior: FloatingLabelBehavior.always,
            ),
            child: Row(
              mainAxisSize: MainAxisSize.max,
              children: [
                Expanded(child: Text(current, maxLines: 1, overflow: TextOverflow.ellipsis)),
                const Icon(Icons.arrow_drop_down, size: 20),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
