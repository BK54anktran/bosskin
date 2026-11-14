import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:flutter/material.dart';

/// Màn từ bề rộng này trở lên hiện danh sách dạng bảng; hẹp hơn dùng thẻ.
const double billingWideBreakpoint = 900;

class BillingColumn {
  final String label;
  final int flex;
  final bool right;
  final String? sortKey; // null = cột không sắp xếp
  const BillingColumn(this.label, this.flex, {this.right = false, this.sortKey});
}

/// Bảng danh sách dùng chung của tab Đề nghị thanh toán: dòng tiêu đề, các dòng bấm được, kẻ phân cách.
class BillingTable extends StatelessWidget {
  final List<BillingColumn> columns;
  final List<List<Widget>> rows;
  final void Function(int index) onTap;
  final String? sortKey; // cột đang sắp xếp
  final bool sortAsc;
  final void Function(String key)? onSort; // bấm tiêu đề cột có sortKey
  const BillingTable({super.key, required this.columns, required this.rows, required this.onTap, this.sortKey, this.sortAsc = true, this.onSort});

  Widget _header(int j) {
    final c = columns[j];
    final active = c.sortKey != null && c.sortKey == sortKey;
    final style = TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: active ? AppTheme.primary : AppTheme.textSecondary);
    final label = Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        Flexible(child: Text(c.label, style: style, overflow: TextOverflow.ellipsis)),
        if (active) Padding(padding: const EdgeInsets.only(left: 4), child: Icon(sortAsc ? Icons.arrow_upward : Icons.arrow_downward, size: 14, color: AppTheme.primary)),
      ],
    );
    if (c.sortKey == null || onSort == null) return label;
    return MouseRegion(cursor: SystemMouseCursors.click, child: InkWell(onTap: () => onSort!(c.sortKey!), borderRadius: BorderRadius.circular(4), child: label));
  }

  Widget _cell(int index, Widget child) {
    final c = columns[index];
    return Expanded(
      flex: c.flex,
      child: Padding(
        padding: EdgeInsets.only(right: index == columns.length - 1 ? 0 : 16),
        child: Align(alignment: c.right ? Alignment.centerRight : Alignment.centerLeft, child: child),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Container(
      clipBehavior: Clip.antiAlias,
      decoration: BoxDecoration(
        color: AppTheme.background,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppTheme.border),
      ),
      child: Column(children: [
        Container(
          color: AppTheme.surfaceAlt,
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
          child: Row(children: [
            for (var j = 0; j < columns.length; j++)
              _cell(j, _header(j)),
          ]),
        ),
        for (var i = 0; i < rows.length; i++) ...[
          Divider(height: 1, color: AppTheme.border),
          MouseRegion(
            cursor: SystemMouseCursors.click,
            child: InkWell(
              onTap: () => onTap(i),
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
                child: Row(children: [
                  for (var j = 0; j < columns.length; j++) _cell(j, rows[i][j]),
                ]),
              ),
            ),
          ),
        ],
      ]),
    );
  }
}
