import 'package:flutter/material.dart';

import '../../core/theme/app_theme.dart';
import '../../l10n/app_localizations.dart';

/// Danh sách cặp "tên – giá trị": mỗi cặp một dòng, bấm "+" để thêm dòng, bấm nút xoá ở cuối dòng để bỏ. Dùng cho header, tham số URL…
/// [onChanged] nhận bản đồ các dòng có tên (tên trùng thì dòng sau thắng; dòng chưa gõ tên bị bỏ qua).
class KeyValueRowsField extends StatefulWidget {
  final String label;
  final Map<String, String> initial;
  final ValueChanged<Map<String, String>> onChanged;
  const KeyValueRowsField({required this.label, required this.initial, required this.onChanged, super.key});

  @override
  State<KeyValueRowsField> createState() => _KeyValueRowsFieldState();
}

class _Row {
  final TextEditingController key;
  final TextEditingController value;
  final FocusNode focus = FocusNode();
  _Row(String k, String v)
      : key = TextEditingController(text: k),
        value = TextEditingController(text: v);

  void dispose() {
    key.dispose();
    value.dispose();
    focus.dispose();
  }
}

class _KeyValueRowsFieldState extends State<KeyValueRowsField> {
  late final List<_Row> _rows = widget.initial.entries.map((e) => _Row(e.key, e.value)).toList();

  @override
  void dispose() {
    for (final r in _rows) {
      r.dispose();
    }
    super.dispose();
  }

  void _emit() {
    final out = <String, String>{};
    for (final r in _rows) {
      final k = r.key.text.trim();
      if (k.isNotEmpty) out[k] = r.value.text.trim();
    }
    widget.onChanged(out);
  }

  void _add() {
    final row = _Row('', '');
    setState(() => _rows.add(row));
    WidgetsBinding.instance.addPostFrameCallback((_) => row.focus.requestFocus());
  }

  void _remove(_Row row) {
    setState(() => _rows.remove(row));
    row.dispose();
    _emit();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Row(children: [
        Expanded(child: Text(widget.label, style: TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: AppTheme.textSecondary))),
        IconButton(
          onPressed: _add,
          icon: const Icon(Icons.add),
          tooltip: s.add,
          visualDensity: VisualDensity.compact,
        ),
      ]),
      for (final r in _rows)
        Padding(
          key: ObjectKey(r),
          padding: const EdgeInsets.only(bottom: 8),
          child: Row(crossAxisAlignment: CrossAxisAlignment.center, children: [
            Expanded(
              flex: 2,
              child: TextField(
                controller: r.key,
                focusNode: r.focus,
                decoration: InputDecoration(labelText: s.keyValueName),
                onChanged: (_) => _emit(),
              ),
            ),
            const SizedBox(width: 6),
            Expanded(
              flex: 3,
              child: TextField(
                controller: r.value,
                decoration: InputDecoration(labelText: s.keyValueValue),
                onChanged: (_) => _emit(),
              ),
            ),
            IconButton(
              onPressed: () => _remove(r),
              icon: const Icon(Icons.close, size: 20),
              tooltip: s.delete,
              padding: EdgeInsets.zero,
              constraints: const BoxConstraints(minWidth: 32, minHeight: 32),
            ),
          ]),
        ),
    ]);
  }
}
