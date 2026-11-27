import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/time_input_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import '../../../data/models/custom_table.dart';
import '../../../data/repositories/custom_table_repository.dart';
import '../../widgets/ct_employee_field.dart';
import '../../widgets/ct_info_icon.dart';
import '../../widgets/department_picker_field.dart';

/// Hộp thêm / sửa một dòng của bảng tuỳ biến: form dựng từ các cột của bảng. Trả true khi đã lưu.
class CustomRecordDialog extends StatefulWidget {
  final CtTable table;
  final CtRecord? record;
  const CustomRecordDialog({super.key, required this.table, this.record});

  @override
  State<CustomRecordDialog> createState() => _CustomRecordDialogState();
}

class _CustomRecordDialogState extends State<CustomRecordDialog> {
  final _repo = CustomTableRepository();
  final Map<String, TextEditingController> _text = {};
  final Map<String, dynamic> _value = {};
  List<DepartmentFlat> _departments = const [];
  bool _saving = false;
  String? _error;

  bool get _editing => widget.record != null;

  @override
  void initState() {
    super.initState();
    final first = widget.table.firstOf('EMPLOYEE');
    for (final c in widget.table.activeColumns) {
      final v = widget.record?.values[c.key];
      switch (c.type) {
        case 'TEXT':
        case 'TEXTAREA':
        case 'TIME':
          _text[c.key!] = TextEditingController(text: v == null ? '' : v.toString());
        case 'NUMBER':
        case 'MONEY':
          _text[c.key!] = TextEditingController(text: v == null ? '' : (v is num ? v.toStringAsFixed(c.decimals) : v.toString()));
        default:
          _value[c.key!] = v;
      }
    }
    // người chỉ được nhập dòng của mình: ô Nhân viên đầu tiên mặc định là chính mình
    final me = AuthService.instance.currentUser;
    if (!_editing && first != null && me?.employeeId != null && !(me?.can('CUSTOM_TABLE_EDIT') ?? false)) {
      _value[first.key!] = me!.employeeId;
    }
    if (widget.table.activeColumns.any((c) => c.type == 'DEPARTMENT')) _loadDepartments();
  }

  @override
  void dispose() {
    for (final c in _text.values) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _loadDepartments() async {
    try {
      final l = await DepartmentService.instance.getFlat();
      if (mounted) setState(() => _departments = l);
    } catch (_) {}
  }

  Future<void> _save() async {
    final values = <String, dynamic>{};
    for (final c in widget.table.activeColumns) {
      final k = c.key!;
      switch (c.type) {
        case 'TEXT':
        case 'TEXTAREA':
          values[k] = _text[k]!.text.trim();
        case 'TIME':
          values[k] = normalizeTimeInput(_text[k]!.text.trim());
        case 'NUMBER':
        case 'MONEY':
          values[k] = _text[k]!.text.trim();
        default:
          values[k] = _value[k];
      }
    }
    setState(() { _saving = true; _error = null; });
    try {
      if (_editing) {
        await _repo.updateRecord(widget.table.code, widget.record!.id, values);
      } else {
        await _repo.createRecord(widget.table.code, values);
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) setState(() { _saving = false; _error = serverMsg(e); });
    }
  }

  Widget _field(AppLocalizations s, CtColumn c) {
    final k = c.key!;
    final label = c.required ? '${c.displayLabel} *' : c.displayLabel;
    switch (c.type) {
      case 'TEXT':
        return TextField(controller: _text[k], decoration: InputDecoration(labelText: label));
      case 'TEXTAREA':
        return TextField(controller: _text[k], minLines: 2, maxLines: 5, decoration: InputDecoration(labelText: label));
      case 'TIME':
        return TextField(
          controller: _text[k],
          keyboardType: TextInputType.datetime,
          decoration: InputDecoration(labelText: label),
          onEditingComplete: () {
            _text[k]!.text = normalizeTimeInput(_text[k]!.text.trim());
            FocusScope.of(context).nextFocus();
          },
        );
      case 'NUMBER':
      case 'MONEY':
        return TextField(
          controller: _text[k],
          keyboardType: const TextInputType.numberWithOptions(decimal: true, signed: true),
          decoration: InputDecoration(labelText: label),
        );
      case 'DATE':
        final raw = _value[k];
        return DateField(
          label: label,
          value: raw is String ? DateTime.tryParse(raw) : null,
          clearable: !c.required,
          onChanged: (d) => setState(() => _value[k] = d == null ? null : DateFormat('yyyy-MM-dd').format(d)),
        );
      case 'BOOL':
        return SwitchListTile(
          contentPadding: EdgeInsets.zero,
          title: Text(label),
          value: _value[k] == true,
          onChanged: (v) => setState(() => _value[k] = v),
        );
      case 'SELECT':
        final v = _value[k] as String?;
        return AppDropdown<String?>(
          value: c.options.contains(v) ? v : null,
          label: label,
          items: [
            const DropdownMenuItem<String?>(value: null, child: Text('—')),
            for (final o in c.options) DropdownMenuItem<String?>(value: o, child: Text(o)),
          ],
          onChanged: (x) => setState(() => _value[k] = x),
        );
      case 'EMPLOYEE':
        final isOwner = widget.table.firstOf('EMPLOYEE')?.key == k;
        return CtEmployeeField(
          label: label,
          value: (_value[k] as num?)?.toInt(),
          knownLabel: isOwner && _value[k] == widget.record?.employeeId ? widget.record?.employeeName : null,
          clearable: !c.required,
          onChanged: (id) => setState(() => _value[k] = id),
        );
      case 'DEPARTMENT':
        return DepartmentPickerField(
          departments: _departments,
          value: (_value[k] as num?)?.toInt(),
          label: label,
          allowAll: !c.required,
          allLabel: '—',
          onChanged: (id) => setState(() => _value[k] = id),
        );
      default:
        return const SizedBox.shrink();
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(_editing ? s.ctEditRowTitle(widget.table.name) : '${widget.table.addLabel ?? s.ctAddRow} · ${widget.table.name}'),
      content: SizedBox(
        width: 620,
        child: SingleChildScrollView(
          child: FormColumn(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            for (final c in widget.table.activeColumns)
              c.description == null
                  ? _field(s, c)
                  : Row(crossAxisAlignment: CrossAxisAlignment.center, children: [Expanded(child: _field(s, c)), CtInfoIcon(c.description!)]),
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
