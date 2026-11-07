import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';

import '../../core/theme/app_theme.dart';
import '../../core/utils/dialog_utils.dart';
import 'search_text_field.dart';

/// Ô chọn một trong danh sách dài: bấm mở hộp có ô tìm kiếm (không dấu / hoa thường không quan trọng), chọn một dòng.
/// [clearable] cho phép bỏ chọn. Dùng cho danh sách lấy từ dữ liệu có sẵn (nhân viên, phòng ban, bậc lương…).
class SearchableSelectField<T> extends StatelessWidget {
  final String label;
  final T? value;
  final List<({T id, String label})> options;
  final ValueChanged<T?> onChanged;
  final bool clearable;
  final bool loading;

  const SearchableSelectField({
    super.key,
    required this.label,
    required this.value,
    required this.options,
    required this.onChanged,
    this.clearable = true,
    this.loading = false,
  });

  String? get _selectedLabel {
    for (final o in options) {
      if (o.id == value) return o.label;
    }
    return null;
  }

  Future<void> _open(BuildContext context) async {
    final picked = await showInstantDialog<_Pick<T>>(
      context,
      (ctx) => _PickDialog<T>(title: label, options: options, value: value, clearable: clearable),
    );
    if (picked != null) onChanged(picked.id);
  }

  @override
  Widget build(BuildContext context) {
    if (loading) {
      return InputDecorator(decoration: InputDecoration(labelText: label, isDense: true), child: const LinearProgressIndicator());
    }
    final text = _selectedLabel;
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      child: InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: () => _open(context),
        child: InputDecorator(
          decoration: InputDecoration(labelText: label, isDense: true, suffixIcon: const Icon(Icons.arrow_drop_down)),
          child: Text(text ?? '', maxLines: 1, overflow: TextOverflow.ellipsis),
        ),
      ),
    );
  }
}

/// Bọc kết quả để phân biệt "đóng hộp" (null) với "bỏ chọn" (id null).
class _Pick<T> {
  final T? id;
  const _Pick(this.id);
}

class _PickDialog<T> extends StatefulWidget {
  final String title;
  final List<({T id, String label})> options;
  final T? value;
  final bool clearable;

  const _PickDialog({required this.title, required this.options, required this.value, required this.clearable});

  @override
  State<_PickDialog<T>> createState() => _PickDialogState<T>();
}

class _PickDialogState<T> extends State<_PickDialog<T>> {
  final _search = TextEditingController();

  @override
  void dispose() {
    _search.dispose();
    super.dispose();
  }

  /// Bỏ dấu tiếng Việt + chữ thường để tìm "nguyen" ra "Nguyễn".
  static String _fold(String s) {
    const from = '\u00e0\u00e1\u1ea3\u00e3\u1ea1\u0103\u1eb1\u1eaf\u1eb3\u1eb5\u1eb7\u00e2\u1ea7\u1ea5\u1ea9\u1eab\u1ead\u00e8\u00e9\u1ebb\u1ebd\u1eb9\u00ea\u1ec1\u1ebf\u1ec3\u1ec5\u1ec7\u00ec\u00ed\u1ec9\u0129\u1ecb\u00f2\u00f3\u1ecf\u00f5\u1ecd\u00f4\u1ed3\u1ed1\u1ed5\u1ed7\u1ed9\u01a1\u1edd\u1edb\u1edf\u1ee1\u1ee3\u00f9\u00fa\u1ee7\u0169\u1ee5\u01b0\u1eeb\u1ee9\u1eed\u1eef\u1ef1\u1ef3\u00fd\u1ef7\u1ef9\u1ef5\u0111';
    const to = 'aaaaaaaaaaaaaaaaaeeeeeeeeeeeiiiiiooooooooooooooooouuuuuuuuuuuyyyyyd';
    final b = StringBuffer();
    for (final r in s.toLowerCase().runes) {
      final c = String.fromCharCode(r);
      final i = from.indexOf(c);
      b.write(i >= 0 ? to[i] : c);
    }
    return b.toString();
  }

  @override
  Widget build(BuildContext context) {
    final s = CoreLocalizations.of(context);
    final q = _fold(_search.text.trim());
    final items = q.isEmpty ? widget.options : widget.options.where((o) => _fold(o.label).contains(q)).toList();
    return AlertDialog(
      title: Text(widget.title),
      content: SizedBox(
        width: 420,
        height: 380,
        child: Column(children: [
          SearchTextField(controller: _search, onChanged: (_) => setState(() {}), onClear: () => setState(() {})),
          const SizedBox(height: 8),
          Expanded(
            child: items.isEmpty
                ? Center(child: Text(s.wfNoMatch, style: TextStyle(color: AppTheme.textSecondary)))
                : ListView.builder(
                    itemCount: items.length,
                    itemBuilder: (_, i) {
                      final o = items[i];
                      final selected = o.id == widget.value;
                      return ListTile(
                        dense: true,
                        title: Text(o.label, maxLines: 2, overflow: TextOverflow.ellipsis),
                        trailing: selected ? const Icon(Icons.check, size: 18) : null,
                        onTap: () => Navigator.pop(context, _Pick<T>(o.id)),
                      );
                    },
                  ),
          ),
        ]),
      ),
      actions: [
        if (widget.clearable && widget.value != null)
          TextButton(onPressed: () => Navigator.pop(context, _Pick<T>(null)), child: Text(s.wfClearSelection)),
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
      ],
    );
  }
}
