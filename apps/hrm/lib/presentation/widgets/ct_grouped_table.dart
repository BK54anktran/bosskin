import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import '../../data/models/custom_table.dart';
import 'ct_info_icon.dart';

/// Bảng dữ liệu tuỳ biến có tiêu đề 2 tầng: các cột liền nhau cùng nhóm hiển thị dưới một ô tiêu đề gộp ngang,
/// cột không thuộc nhóm gộp dọc qua cả hai tầng (như ô gộp trong Excel). Chỉ dùng khi có ít nhất một cột có nhóm.
class CtGroupedTable extends StatelessWidget {
  final List<CtColumn> columns;
  final List<CtRecord> rows;
  final String Function(CtColumn, CtRecord) cellText;

  /// Ô thao tác cuối dòng (sửa / xoá); null = không có cột thao tác.
  final Widget Function(CtRecord)? actions;

  const CtGroupedTable({super.key, required this.columns, required this.rows, required this.cellText, this.actions});

  static const double _headH = 40;
  static const double _rowH = 44;
  static const double _actionsW = 96;

  static double _width(CtColumn c) => switch (c.type) {
        'TEXTAREA' => 220,
        'TEXT' => 180,
        'EMPLOYEE' => 180,
        'DEPARTMENT' => 160,
        'SELECT' => 140,
        'DATE' => 120,
        'TIME' => 100,
        'BOOL' => 90,
        'NUMBER' || 'MONEY' => 130,
        _ => 140,
      };

  /// Tên cột + ⓘ (nếu có mô tả).
  Widget _label(CtColumn c, TextStyle? style) => Row(mainAxisSize: MainAxisSize.min, children: [
        Flexible(child: Text(c.label, style: style, overflow: TextOverflow.ellipsis)),
        if (c.description != null) CtInfoIcon(c.description!),
      ]);

  bool _right(CtColumn c) => c.groupLabel == null && (c.type == 'NUMBER' || c.type == 'MONEY');

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final head = theme.textTheme.bodySmall?.copyWith(fontWeight: FontWeight.w600, color: AppTheme.textPrimary);
    final body = theme.textTheme.bodyMedium;
    final border = BorderSide(color: AppTheme.border);
    return LayoutBuilder(builder: (context, box) {
      final base = columns.map(_width).toList();
      final actionsW = actions == null ? 0.0 : _actionsW;
      final total = base.fold<double>(0, (a, b) => a + b) + actionsW;
      final scale = box.maxWidth.isFinite && box.maxWidth > total ? (box.maxWidth - actionsW) / (total - actionsW) : 1.0;
      final w = [for (final x in base) x * scale];

      // Các đoạn tiêu đề: cột lẻ (gộp dọc) hoặc một nhóm các cột liền nhau cùng tên nhóm (gộp ngang)
      final segments = <Widget>[];
      final isEdge = List<bool>.filled(columns.length, false); // cột đầu / cuối nhóm cần đường kẻ dọc ở thân bảng
      var i = 0;
      while (i < columns.length) {
        final g = columns[i].groupLabel;
        if (g == null) {
          segments.add(Container(
            width: w[i],
            height: _headH * 2,
            alignment: _right(columns[i]) ? Alignment.centerRight : Alignment.centerLeft,
            padding: const EdgeInsets.symmetric(horizontal: 12),
            decoration: BoxDecoration(color: AppTheme.surfaceAlt, border: Border(bottom: border)),
            child: _label(columns[i], head),
          ));
          i++;
          continue;
        }
        var j = i;
        while (j < columns.length && columns[j].groupLabel == g) {
          j++;
        }
        final groupW = [for (var k = i; k < j; k++) w[k]].fold<double>(0, (a, b) => a + b);
        segments.add(SizedBox(
          width: groupW,
          child: Column(children: [
            Container(
              height: _headH,
              alignment: Alignment.center,
              decoration: BoxDecoration(color: AppTheme.surfaceAlt, border: Border(left: border, right: border, bottom: border)),
              child: Text(g, style: head, overflow: TextOverflow.ellipsis),
            ),
            Row(children: [
              for (var k = i; k < j; k++)
                Container(
                  width: w[k],
                  height: _headH,
                  alignment: Alignment.center,
                  decoration: BoxDecoration(
                      color: AppTheme.surfaceAlt,
                      border: Border(left: k == i ? border : BorderSide.none, right: border, bottom: border)),
                  child: _label(columns[k], head),
                ),
            ]),
          ]),
        ));
        isEdge[i] = true;
        isEdge[j - 1] = true;
        i = j;
      }
      if (actions != null) {
        segments.add(Container(width: actionsW, height: _headH * 2, decoration: BoxDecoration(color: AppTheme.surfaceAlt, border: Border(bottom: border))));
      }

      Widget cell(int k, CtRecord r) {
        final c = columns[k];
        final grouped = c.groupLabel != null;
        return Container(
          width: w[k],
          height: _rowH,
          alignment: grouped ? Alignment.center : (_right(c) ? Alignment.centerRight : Alignment.centerLeft),
          padding: const EdgeInsets.symmetric(horizontal: 12),
          decoration: BoxDecoration(
            border: Border(
              bottom: border,
              left: grouped && _isFirstOfGroup(k) ? border : BorderSide.none,
              right: grouped && _isLastOfGroup(k) ? border : BorderSide.none,
            ),
          ),
          child: Text(cellText(c, r), style: body, overflow: TextOverflow.ellipsis),
        );
      }

      return SingleChildScrollView(
        scrollDirection: Axis.horizontal,
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: segments),
          for (final r in rows)
            Row(children: [
              for (var k = 0; k < columns.length; k++) cell(k, r),
              if (actions != null)
                Container(width: actionsW, height: _rowH, alignment: Alignment.center, decoration: BoxDecoration(border: Border(bottom: border)), child: actions!(r)),
            ]),
        ]),
      );
    });
  }

  bool _isFirstOfGroup(int k) => columns[k].groupLabel != null && (k == 0 || columns[k - 1].groupLabel != columns[k].groupLabel);
  bool _isLastOfGroup(int k) => columns[k].groupLabel != null && (k == columns.length - 1 || columns[k + 1].groupLabel != columns[k].groupLabel);
}
