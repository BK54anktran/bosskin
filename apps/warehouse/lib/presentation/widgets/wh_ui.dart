import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

/// Đọc JSON từ API Kho: trường null có thể vắng, coi vắng = null.
extension WhJson on Map<String, dynamic> {
  String? str(String k) => this[k] is String ? this[k] as String : (this[k] == null ? null : '${this[k]}');
  String text(String k) => str(k) ?? '';
  double? dbl(String k) => this[k] == null ? null : (this[k] is num ? (this[k] as num).toDouble() : double.tryParse('${this[k]}'));
  int? integer(String k) => this[k] == null ? null : (this[k] is num ? (this[k] as num).toInt() : int.tryParse('${this[k]}'));
  bool flag(String k) => this[k] == true;
  List<Map<String, dynamic>> maps(String k) => ((this[k] as List?) ?? const []).map((e) => Map<String, dynamic>.from(e as Map)).toList();
}

/// Số lượng: tối đa 3 số lẻ, bỏ số 0 thừa. Số âm giữ dấu trừ.
String whQty(num? v, [String locale = 'vi']) => v == null ? '' : NumberFormat('#,##0.###', locale).format(v);

/// Tiền (giá vốn, trị giá): tối đa 2 số lẻ.
String whMoney(num? v, [String locale = 'vi']) => v == null ? '' : NumberFormat('#,##0.##', locale).format(v);

String whDate(String? iso, [String locale = 'vi']) {
  if (iso == null || iso.length < 10) return '';
  final d = DateTime.tryParse(iso.substring(0, 10));
  return d == null ? iso : DateFormat('dd/MM/yyyy', locale).format(d);
}

String whDateTime(String? iso, [String locale = 'vi']) {
  if (iso == null) return '';
  final d = DateTime.tryParse(iso);
  return d == null ? iso : DateFormat('dd/MM/yyyy HH:mm', locale).format(d);
}

String whIsoDate(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

/// Hiện lỗi từ server (đã dịch) bằng thanh thông báo.
void whError(BuildContext context, Object e) {
  ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
}

void whToast(BuildContext context, String message) {
  ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(message)));
}

/// Cột của bảng tự co: [flex] bề rộng tương đối; [numeric] căn phải.
class WhCol<T> {
  final String title;
  final Widget Function(T row) cell;
  final double flex;
  final bool numeric;
  final bool hideOnPhone;
  const WhCol(this.title, this.cell, {this.flex = 1, this.numeric = false, this.hideOnPhone = false});
}

/// Danh sách một nguồn dữ liệu, hai dạng: bảng (desktop, từ 700 dp) và thẻ (điện thoại). Có trạng thái tải / lỗi / rỗng.
class WhList<T> extends StatelessWidget {
  final List<T> rows;
  final bool loading;
  final String? error;
  final String emptyMessage;
  final List<WhCol<T>> columns;
  final Widget Function(BuildContext, T) card;
  final void Function(T)? onTap;
  final Color? Function(T)? rowColor;
  final VoidCallback? onRetry;

  const WhList({super.key, required this.rows, required this.loading, required this.error, required this.emptyMessage, required this.columns, required this.card, this.onTap, this.rowColor, this.onRetry});

  @override
  Widget build(BuildContext context) {
    if (loading && rows.isEmpty) return const Center(child: Padding(padding: EdgeInsets.all(32), child: CircularProgressIndicator()));
    if (error != null && rows.isEmpty) {
      return Center(child: Padding(padding: const EdgeInsets.all(24), child: Column(mainAxisSize: MainAxisSize.min, children: [
        Text(error!, style: TextStyle(color: AppTheme.error), textAlign: TextAlign.center),
        if (onRetry != null) Padding(padding: const EdgeInsets.only(top: 12), child: OutlinedButton(onPressed: onRetry, child: const Icon(Icons.refresh, size: 18))),
      ])));
    }
    if (rows.isEmpty) return EmptyState(message: emptyMessage);
    return LayoutBuilder(builder: (context, c) {
      final wide = c.maxWidth >= 700;
      if (!wide) {
        return ListView.builder(
          padding: const EdgeInsets.all(12),
          itemCount: rows.length,
          itemBuilder: (ctx, i) => Padding(
            padding: const EdgeInsets.only(bottom: 10),
            child: Material(
              color: rowColor?.call(rows[i]) ?? AppTheme.background,
              shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(10), side: BorderSide(color: AppTheme.border)),
              child: InkWell(borderRadius: BorderRadius.circular(10), onTap: onTap == null ? null : () => onTap!(rows[i]), child: Padding(padding: const EdgeInsets.all(12), child: card(ctx, rows[i]))),
            ),
          ),
        );
      }
      final cols = columns.where((x) => !x.hideOnPhone || wide).toList();
      return ListView(padding: const EdgeInsets.all(16), children: [
        Container(
          decoration: BoxDecoration(color: AppTheme.background, borderRadius: BorderRadius.circular(10), border: Border.all(color: AppTheme.border)),
          clipBehavior: Clip.antiAlias,
          child: Column(children: [
            Container(
              color: AppTheme.surfaceAlt,
              padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
              child: Row(children: [for (final col in cols) Expanded(flex: (col.flex * 10).round(), child: Padding(padding: const EdgeInsets.only(right: 12), child: Text(col.title, textAlign: col.numeric ? TextAlign.right : TextAlign.left, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.textSecondary))))]),
            ),
            for (final r in rows) ...[
              Divider(height: 1, color: AppTheme.border),
              MouseRegion(
                cursor: onTap == null ? MouseCursor.defer : SystemMouseCursors.click,
                child: InkWell(
                  onTap: onTap == null ? null : () => onTap!(r),
                  child: Container(
                    color: rowColor?.call(r),
                    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
                    child: Row(crossAxisAlignment: CrossAxisAlignment.center, children: [
                      for (final col in cols) Expanded(flex: (col.flex * 10).round(), child: Padding(padding: const EdgeInsets.only(right: 12), child: Align(alignment: col.numeric ? Alignment.centerRight : Alignment.centerLeft, child: col.cell(r)))),
                    ]),
                  ),
                ),
              ),
            ],
          ]),
        ),
      ]);
    });
  }
}

/// Chip trạng thái nhỏ.
class WhChip extends StatelessWidget {
  final String label;
  final Color color;
  const WhChip(this.label, this.color, {super.key});

  @override
  Widget build(BuildContext context) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 2),
        decoration: BoxDecoration(color: AppTheme.tint(color), borderRadius: BorderRadius.circular(12)),
        child: Text(label, style: TextStyle(fontSize: 11, fontWeight: FontWeight.w600, color: color)),
      );
}

/// Hàng công cụ phía trên danh sách (tìm kiếm, lọc, nút): xuống dòng khi hẹp.
class WhToolbar extends StatelessWidget {
  final List<Widget> children;
  const WhToolbar({super.key, required this.children});

  @override
  Widget build(BuildContext context) => SizedBox(width: double.infinity, child: Padding(padding: const EdgeInsets.fromLTRB(16, 12, 16, 0), child: Wrap(spacing: 10, runSpacing: 10, crossAxisAlignment: WrapCrossAlignment.center, children: children)));
}

/// Hộp thoại nhập liệu: tiêu đề, nội dung cuộn, nút Huỷ / Lưu. Trả giá trị `onSave` khi lưu thành công.
class WhDialog extends StatelessWidget {
  final String title;
  final Widget child;
  final List<Widget> actions;
  final double width;
  const WhDialog({super.key, required this.title, required this.child, required this.actions, this.width = 640});

  @override
  Widget build(BuildContext context) => Dialog(
        backgroundColor: AppTheme.background,
        insetPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 24),
        child: ConstrainedBox(
          constraints: BoxConstraints(maxWidth: width, maxHeight: MediaQuery.sizeOf(context).height * 0.92),
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            Padding(padding: const EdgeInsets.fromLTRB(24, 20, 24, 8), child: Align(alignment: Alignment.centerLeft, child: Text(title, style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w600)))),
            Flexible(child: SingleChildScrollView(padding: const EdgeInsets.fromLTRB(24, 12, 24, 8), child: child)),
            Padding(padding: const EdgeInsets.fromLTRB(24, 8, 24, 16), child: Row(mainAxisAlignment: MainAxisAlignment.end, children: [for (var i = 0; i < actions.length; i++) ...[if (i > 0) const SizedBox(width: 8), actions[i]]])),
          ]),
        ),
      );
}

/// Khoảng cách chuẩn giữa các ô trong form (quy tắc: ≥ 12, chuẩn 16).
const whGap = SizedBox(height: 16);
