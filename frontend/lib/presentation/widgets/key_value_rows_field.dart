import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

/// Giá trị máy chủ trả thay cho nội dung đang được bảo vệ (khoá); gửi lại đúng dấu này = giữ giá trị đã lưu.
const String protectedValueMark = '********';

/// Danh sách cặp "tên – giá trị": mỗi cặp một dòng, bấm "+" để thêm dòng, bấm nút xoá ở cuối dòng để bỏ. Dùng cho header, tham số URL…
/// [onChanged] nhận bản đồ các dòng có tên (tên trùng thì dòng sau thắng; dòng chưa gõ tên bị bỏ qua).
///
/// [lockable]: mỗi dòng có biểu tượng khoá bên phải. Dòng khoá = giá trị được bảo vệ (hiện dạng chấm, không xuất ra gói AI / Excel,
/// máy chủ không trả lại; để trống ô giá trị = giữ giá trị đã lưu). [initialLocked] = tên các dòng đang khoá (null: dòng có sẵn không khoá);
/// dòng thêm mới mặc định khoá. [onLockedChanged] nhận danh sách tên đang khoá.
class KeyValueRowsField extends StatefulWidget {
  final String label;
  final Map<String, String> initial;
  final ValueChanged<Map<String, String>> onChanged;
  final bool lockable;
  final List<String>? initialLocked;
  final ValueChanged<List<String>>? onLockedChanged;
  const KeyValueRowsField({
    required this.label,
    required this.initial,
    required this.onChanged,
    this.lockable = false,
    this.initialLocked,
    this.onLockedChanged,
    super.key,
  });

  @override
  State<KeyValueRowsField> createState() => _KeyValueRowsFieldState();
}

class _Row {
  final TextEditingController key;
  final TextEditingController value;
  final FocusNode focus = FocusNode();
  bool locked;

  /// Máy chủ chỉ trả dấu che cho dòng này: ô giá trị để trống, để trống = giữ giá trị đã lưu.
  final bool hasStoredSecret;

  _Row(String k, String v, {required this.locked})
      : key = TextEditingController(text: k),
        value = TextEditingController(text: v == protectedValueMark ? '' : v),
        hasStoredSecret = v == protectedValueMark;

  String get effectiveValue {
    final t = value.text.trim();
    return t.isEmpty && hasStoredSecret ? protectedValueMark : t;
  }

  void dispose() {
    key.dispose();
    value.dispose();
    focus.dispose();
  }
}

class _KeyValueRowsFieldState extends State<KeyValueRowsField> {
  late final List<_Row> _rows = widget.initial.entries
      .map((e) => _Row(e.key, e.value,
          locked: widget.lockable && (widget.initialLocked?.any((n) => n.toLowerCase() == e.key.toLowerCase()) ?? false)))
      .toList();

  @override
  void dispose() {
    for (final r in _rows) {
      r.dispose();
    }
    super.dispose();
  }

  void _emit() {
    final out = <String, String>{};
    final locked = <String>[];
    for (final r in _rows) {
      final k = r.key.text.trim();
      if (k.isEmpty) continue;
      out[k] = r.effectiveValue;
      if (r.locked) locked.add(k);
    }
    widget.onChanged(out);
    widget.onLockedChanged?.call(locked);
  }

  void _add() {
    final row = _Row('', '', locked: widget.lockable);
    setState(() => _rows.add(row));
    WidgetsBinding.instance.addPostFrameCallback((_) => row.focus.requestFocus());
    _emit();
  }

  void _remove(_Row row) {
    setState(() => _rows.remove(row));
    row.dispose();
    _emit();
  }

  void _toggleLock(_Row row) {
    setState(() => row.locked = !row.locked);
    _emit();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final narrow = MediaQuery.of(context).size.width < 600; // điện thoại: tên và giá trị chia đều để tên header không bị cắt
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
              flex: narrow ? 1 : 2,
              child: TextField(
                controller: r.key,
                focusNode: r.focus,
                decoration: InputDecoration(labelText: s.keyValueName),
                onChanged: (_) => _emit(),
              ),
            ),
            SizedBox(width: narrow ? 4 : 6),
            Expanded(
              flex: narrow ? 1 : 3,
              child: TextField(
                controller: r.value,
                obscureText: r.locked,
                decoration: InputDecoration(
                  labelText: s.keyValueValue,
                  hintText: r.locked && r.hasStoredSecret ? '••••••••' : null,
                  floatingLabelBehavior: r.locked && r.hasStoredSecret ? FloatingLabelBehavior.always : null,
                ),
                onChanged: (_) => _emit(),
              ),
            ),
            if (widget.lockable)
              IconButton(
                onPressed: () => _toggleLock(r),
                icon: Icon(r.locked ? Icons.lock : Icons.lock_open, size: 20, color: r.locked ? AppTheme.primary : AppTheme.textMuted),
                tooltip: r.locked ? s.keyValueUnlock : s.keyValueLock,
                padding: EdgeInsets.zero,
                constraints: const BoxConstraints(minWidth: 32, minHeight: 32),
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
