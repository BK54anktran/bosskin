import 'dart:async';

import 'package:flutter/material.dart';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import '../../data/models/custom_table.dart';
import '../../data/repositories/custom_table_repository.dart';

/// Ô chọn nhân viên cho bảng dữ liệu tuỳ biến: bấm mở hộp có ô tìm kiếm (không dấu, tìm phía server, chờ 300 ms sau khi gõ)
/// và danh sách tải từng 20 người ("Tải thêm"). Nhãn của giá trị đã chọn lấy theo mã nên không phụ thuộc trang đang mở.
class CtEmployeeField extends StatefulWidget {
  final String label;
  final int? value;

  /// Nhãn đã biết sẵn (vd. tên trong dòng dữ liệu); thiếu thì tự tra theo mã.
  final String? knownLabel;
  final ValueChanged<int?> onChanged;
  final bool clearable;

  /// Dùng làm bộ lọc: biểu tượng tìm kiếm thay mũi tên combobox.
  final bool filter;

  const CtEmployeeField({
    super.key,
    required this.label,
    required this.value,
    required this.onChanged,
    this.knownLabel,
    this.clearable = true,
    this.filter = false,
  });

  @override
  State<CtEmployeeField> createState() => _CtEmployeeFieldState();
}

class _CtEmployeeFieldState extends State<CtEmployeeField> {
  final _repo = CustomTableRepository();
  String? _label;
  int? _labelFor;

  @override
  void initState() {
    super.initState();
    _resolve();
  }

  @override
  void didUpdateWidget(CtEmployeeField old) {
    super.didUpdateWidget(old);
    if (old.value != widget.value) _resolve();
  }

  Future<void> _resolve() async {
    final id = widget.value;
    if (id == null) {
      if (mounted) setState(() { _label = null; _labelFor = null; });
      return;
    }
    if (_labelFor == id && _label != null) return;
    if (widget.knownLabel != null) {
      setState(() { _label = widget.knownLabel; _labelFor = id; });
      return;
    }
    try {
      final p = await _repo.employeeOptions(ids: [id]);
      if (mounted && widget.value == id) setState(() { _label = p.items.isEmpty ? '#$id' : p.items.first.label; _labelFor = id; });
    } catch (_) {
      if (mounted) setState(() { _label = '#$id'; _labelFor = id; });
    }
  }

  Future<void> _open() async {
    final picked = await showInstantDialog<_Picked>(
      context,
      (ctx) => _EmployeePickDialog(title: widget.label, clearable: widget.clearable && widget.value != null),
    );
    if (picked == null) return;
    if (picked.option != null) {
      setState(() { _label = picked.option!.label; _labelFor = picked.option!.id; });
      widget.onChanged(picked.option!.id);
    } else {
      widget.onChanged(null);
    }
  }

  @override
  Widget build(BuildContext context) {
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      child: InkWell(
        onTap: _open,
        child: InputDecorator(
          decoration: InputDecoration(labelText: widget.label, isDense: true, suffixIcon: widget.filter ? const Icon(Icons.search, size: 18) : const Icon(Icons.arrow_drop_down)),
          child: Text(
            widget.value == null ? '—' : (_label ?? '…'),
            style: Theme.of(context).textTheme.bodyLarge,
            overflow: TextOverflow.ellipsis,
          ),
        ),
      ),
    );
  }
}

class _Picked {
  final CtEmployeeOption? option;
  const _Picked(this.option);
}

class _EmployeePickDialog extends StatefulWidget {
  final String title;
  final bool clearable;
  const _EmployeePickDialog({required this.title, required this.clearable});

  @override
  State<_EmployeePickDialog> createState() => _EmployeePickDialogState();
}

class _EmployeePickDialogState extends State<_EmployeePickDialog> {
  static const _pageSize = 20;
  final _repo = CustomTableRepository();
  final _ctrl = TextEditingController();
  Timer? _debounce;
  final List<CtEmployeeOption> _items = [];
  int _total = 0;
  bool _loading = true;
  String? _error;
  String _keyword = '';
  int _seq = 0;

  @override
  void initState() {
    super.initState();
    _load(reset: true);
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _ctrl.dispose();
    super.dispose();
  }

  Future<void> _load({required bool reset}) async {
    final seq = ++_seq;
    setState(() { _loading = true; _error = null; if (reset) _items.clear(); });
    try {
      final p = await _repo.employeeOptions(keyword: _keyword, page: reset ? 0 : _items.length ~/ _pageSize, size: _pageSize);
      if (!mounted || seq != _seq) return;
      setState(() { _items.addAll(p.items); _total = p.total; _loading = false; });
    } catch (e) {
      if (mounted && seq == _seq) setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  void _onSearch(String v) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 300), () {
      _keyword = v.trim();
      _load(reset: true);
    });
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return AlertDialog(
      title: Text(widget.title),
      content: SizedBox(
        width: 460,
        height: 420,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const SizedBox(height: FormSpacing.field),
          SearchTextField(controller: _ctrl, hint: s.ctEmployeeSearchHint, onChanged: _onSearch),
          const SizedBox(height: 8),
          Expanded(
            child: _error != null
                ? Center(child: Text(_error!, style: const TextStyle(color: AppTheme.error)))
                : _items.isEmpty && !_loading
                    ? Center(child: Text(s.ctNoMatch, style: TextStyle(color: AppTheme.textSecondary)))
                    : ListView(children: [
                        for (final o in _items)
                          ListTile(
                            dense: true,
                            title: Text(o.name, overflow: TextOverflow.ellipsis),
                            subtitle: Text([o.code, if (o.department != null) o.department!].join(' · '), style: theme.textTheme.bodySmall),
                            onTap: () => Navigator.pop(context, _Picked(o)),
                          ),
                        if (_loading) const Padding(padding: EdgeInsets.all(16), child: Center(child: CircularProgressIndicator())),
                        if (!_loading && _items.length < _total)
                          TextButton(onPressed: () => _load(reset: false), child: Text(s.ctLoadMore(_items.length, _total))),
                      ]),
          ),
        ]),
      ),
      actions: [
        if (widget.clearable) TextButton(onPressed: () => Navigator.pop(context, const _Picked(null)), child: Text(s.ctClear)),
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
      ],
    );
  }
}
