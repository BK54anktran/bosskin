import 'package:flutter/material.dart';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import '../../../data/models/custom_table.dart';
import '../../../data/repositories/custom_table_repository.dart';

/// Một dòng cột đang sửa trong hộp thoại (giữ controller của chữ).
class _ColRow {
  final CtColumn col;
  final TextEditingController label;
  final TextEditingController group;
  final TextEditingController description;
  final TextEditingController options;

  _ColRow(this.col)
      : label = TextEditingController(text: col.label),
        group = TextEditingController(text: col.groupLabel ?? ''),
        description = TextEditingController(text: col.description ?? ''),
        options = TextEditingController(text: col.options.join('\n'));

  void dispose() {
    label.dispose();
    group.dispose();
    description.dispose();
    options.dispose();
  }
}

String ctTypeLabel(AppLocalizations s, String type) => switch (type) {
      'TEXT' => s.ctTypeText,
      'TEXTAREA' => s.ctTypeTextarea,
      'NUMBER' => s.ctTypeNumber,
      'MONEY' => s.ctTypeMoney,
      'DATE' => s.ctTypeDate,
      'TIME' => s.ctTypeTime,
      'BOOL' => s.ctTypeBool,
      'SELECT' => s.ctTypeSelect,
      'EMPLOYEE' => s.ctTypeEmployee,
      'DEPARTMENT' => s.ctTypeDepartment,
      _ => type,
    };

/// Hộp tạo / sửa bảng: tên, mã, hiện ở menu, quyền theo bảng, danh sách cột. Trả true khi đã lưu.
class CustomTableDialog extends StatefulWidget {
  final CtTable? table;
  const CustomTableDialog({super.key, this.table});

  @override
  State<CustomTableDialog> createState() => _CustomTableDialogState();
}

class _CustomTableDialogState extends State<CustomTableDialog> {
  final _repo = CustomTableRepository();
  final _name = TextEditingController();
  final _code = TextEditingController();
  final List<_ColRow> _cols = [];
  bool _showInMenu = false;
  String _selfEntry = 'NONE';
  final _addLabel = TextEditingController();
  final Set<int> _viewRoles = {};
  final Set<int> _editRoles = {};
  List<({int id, String name})> _roles = const [];
  bool _saving = false;
  String? _error;

  bool get _editing => widget.table != null;

  @override
  void initState() {
    super.initState();
    final t = widget.table;
    if (t != null) {
      _name.text = t.name;
      _code.text = t.code;
      _showInMenu = t.showInMenu;
      _selfEntry = t.selfEntry;
      _addLabel.text = t.addLabel ?? '';
      _viewRoles.addAll(t.viewRoleIds);
      _editRoles.addAll(t.editRoleIds);
      for (final c in t.activeColumns) {
        _cols.add(_ColRow(CtColumn(key: c.key, label: c.label, groupLabel: c.groupLabel, description: c.description, type: c.type, required: c.required, options: List.of(c.options), decimals: c.decimals, showInList: c.showInList)));
      }
    } else {
      _cols.add(_ColRow(CtColumn(label: '', type: 'TEXT')));
    }
    _loadRoles();
  }

  @override
  void dispose() {
    _name.dispose();
    _code.dispose();
    _addLabel.dispose();
    for (final c in _cols) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _loadRoles() async {
    try {
      final l = await ApiService.instance.get('/roles', (d) => (d as List).map((e) => (id: ((e as Map)['id'] as num).toInt(), name: e['name'].toString())).toList());
      if (mounted) setState(() => _roles = l);
    } catch (_) {
      // không có quyền xem vai trò: ẩn phần chọn vai trò, bảng vẫn lưu được
    }
  }

  void _move(int i, int delta) {
    final j = i + delta;
    if (j < 0 || j >= _cols.length) return;
    setState(() {
      final x = _cols.removeAt(i);
      _cols.insert(j, x);
    });
  }

  Future<void> _save() async {
    final columns = <Map<String, dynamic>>[];
    for (final r in _cols) {
      r.col.label = r.label.text;
      r.col.groupLabel = r.group.text.trim().isEmpty ? null : r.group.text.trim();
      r.col.description = r.description.text.trim().isEmpty ? null : r.description.text.trim();
      r.col.options = r.options.text.split('\n').map((e) => e.trim()).where((e) => e.isNotEmpty).toList();
      columns.add(r.col.toJson());
    }
    final body = <String, dynamic>{
      'code': _code.text.trim().toUpperCase(),
      'name': _name.text.trim(),
      'icon': widget.table?.icon ?? 'table',
      'showInMenu': _showInMenu,
      'menuOrder': widget.table?.menuOrder ?? 0,
      'selfEntry': _selfEntry,
      'addLabel': _addLabel.text.trim(),
      'viewRoleIds': _viewRoles.toList(),
      'editRoleIds': _editRoles.toList(),
      'columns': columns,
    };
    setState(() { _saving = true; _error = null; });
    try {
      if (_editing) {
        await _repo.updateTable(widget.table!.code, body);
      } else {
        await _repo.createTable(body);
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) setState(() { _saving = false; _error = serverMsg(e); });
    }
  }

  Widget _colEditor(AppLocalizations s, int i, bool narrow) {
    final r = _cols[i];
    final c = r.col;
    final labelField = TextField(controller: r.label, decoration: InputDecoration(labelText: s.ctColName, isDense: true));
    final typeField = AppDropdown<String>(
      value: c.type,
      label: s.ctColType,
      items: [for (final t in ctColumnTypes) DropdownMenuItem(value: t, child: Text(ctTypeLabel(s, t)))],
      // đã có dữ liệu thì backend khoá đổi kiểu của cột cũ; cột mới đổi tự do
      onChanged: _editing && c.key != null && widget.table!.recordCount > 0 ? null : (v) => setState(() => c.type = v ?? c.type),
    );
    final requiredChip = FilterChip(
      label: Text(s.ctRequired),
      selected: c.required,
      showCheckmark: true,
      onSelected: (v) => setState(() => c.required = v),
    );
    final actions = Row(mainAxisSize: MainAxisSize.min, children: [
      IconButton(tooltip: s.ctMoveUp, icon: const Icon(Icons.arrow_upward, size: 18), onPressed: i == 0 ? null : () => _move(i, -1)),
      IconButton(tooltip: s.ctMoveDown, icon: const Icon(Icons.arrow_downward, size: 18), onPressed: i == _cols.length - 1 ? null : () => _move(i, 1)),
      IconButton(
        tooltip: s.delete,
        icon: const Icon(Icons.delete_outline, size: 18, color: AppTheme.error),
        onPressed: _cols.length <= 1 ? null : () => setState(() => _cols.removeAt(i).dispose()),
      ),
    ]);
    final extra = <Widget>[
      TextField(controller: r.group, maxLength: 60, decoration: InputDecoration(labelText: s.ctColGroup, isDense: true, counterText: '')),
      TextField(controller: r.description, maxLength: 200, decoration: InputDecoration(labelText: s.ctColDescription, isDense: true, counterText: '')),
      if (c.type == 'SELECT')
        TextField(controller: r.options, minLines: 2, maxLines: 5, decoration: InputDecoration(labelText: s.ctOptions, isDense: true)),
      if (c.type == 'NUMBER' || c.type == 'MONEY')
        AppDropdown<int>(
          value: c.decimals,
          label: s.ctDecimals,
          items: [for (var d = 0; d <= 4; d++) DropdownMenuItem(value: d, child: Text('$d'))],
          onChanged: (v) => setState(() => c.decimals = v ?? 0),
        ),
    ];
    return Container(
      margin: const EdgeInsets.only(bottom: 10),
      padding: const EdgeInsets.fromLTRB(8, FormSpacing.field, 8, 8),
      decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(8)),
      child: narrow
          ? FormColumn(topRoom: false, children: [
              labelField,
              typeField,
              Row(children: [requiredChip, const Spacer(), actions]),
              ...extra,
            ])
          : FormColumn(topRoom: false, children: [
              Row(children: [
                Expanded(flex: 2, child: labelField),
                const SizedBox(width: 8),
                Expanded(child: typeField),
                const SizedBox(width: 8),
                requiredChip,
                actions,
              ]),
              ...extra,
            ]),
    );
  }

  Widget _roleChips(AppLocalizations s, String title, Set<int> selected) {
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text(title, style: Theme.of(context).textTheme.bodyMedium?.copyWith(color: AppTheme.textSecondary)),
      const SizedBox(height: 6),
      Wrap(spacing: 8, runSpacing: 4, children: [
        for (final r in _roles)
          FilterChip(
            label: Text(r.name),
            selected: selected.contains(r.id),
            onSelected: (v) => setState(() => v ? selected.add(r.id) : selected.remove(r.id)),
          ),
      ]),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final narrow = MediaQuery.sizeOf(context).width < 640;
    return AlertDialog(
      title: Text(_editing ? s.ctDialogEdit : s.ctDialogAdd),
      content: SizedBox(
        width: 700,
        child: SingleChildScrollView(
          child: FormColumn(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            TextField(controller: _name, decoration: InputDecoration(labelText: s.ctName)),
            TextField(
              controller: _code,
              enabled: !_editing,
              textCapitalization: TextCapitalization.characters,
              decoration: InputDecoration(labelText: s.ctCode),
            ),
            TextField(controller: _addLabel, maxLength: 40, decoration: InputDecoration(labelText: s.ctAddLabel, hintText: s.ctAddRow, counterText: '')),
            SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.ctShowInMenu), value: _showInMenu, onChanged: (v) => setState(() => _showInMenu = v)),
            AppDropdown<String>(
              value: _selfEntry,
              label: s.ctSelfEntry,
              items: [
                DropdownMenuItem(value: 'NONE', child: Text(s.ctSelfNone)),
                DropdownMenuItem(value: 'VIEW', child: Text(s.ctSelfView)),
                DropdownMenuItem(value: 'ENTER', child: Text(s.ctSelfEnter)),
              ],
              onChanged: (v) => setState(() => _selfEntry = v ?? 'NONE'),
            ),
            if (_roles.isNotEmpty) _roleChips(s, s.ctViewRoles, _viewRoles),
            if (_roles.isNotEmpty) _roleChips(s, s.ctEditRoles, _editRoles),
            const Divider(height: 1),
            Text(s.ctColumnsTitle(_cols.length), style: Theme.of(context).textTheme.titleSmall),
            for (var i = 0; i < _cols.length; i++) _colEditor(s, i, narrow),
            Align(
              alignment: Alignment.centerLeft,
              child: OutlinedButton.icon(
                onPressed: _cols.length >= 30 ? null : () => setState(() => _cols.add(_ColRow(CtColumn()))),
                icon: const Icon(Icons.add, size: 18),
                label: Text(s.ctAddColumn),
              ),
            ),
            if (_error != null) Text(_error!, style: const TextStyle(color: AppTheme.error)),
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context, false), child: Text(s.cancel)),
        FilledButton(onPressed: _saving ? null : _save, child: Text(s.save)),
      ],
    );
  }
}
