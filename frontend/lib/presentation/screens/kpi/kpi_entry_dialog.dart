import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/file_picker_utils.dart';
import '../../../data/models/kpi.dart';
import '../../../data/repositories/kpi_repository.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/searchable_select_field.dart';

/// Thêm / sửa một bản ghi KPI theo các trường của bộ. Trả true khi đã lưu.
class KpiEntryDialog extends StatefulWidget {
  final KpiSet set;
  final KpiEntry? entry;
  const KpiEntryDialog({super.key, required this.set, this.entry});

  @override
  State<KpiEntryDialog> createState() => _KpiEntryDialogState();
}

class _KpiEntryDialogState extends State<KpiEntryDialog> {
  final _repo = KpiRepository();
  final _ctrls = <String, TextEditingController>{};
  final _values = <String, dynamic>{};
  final _files = <String, List<KpiFile>>{};
  List<({int id, String label})>? _employees;
  int? _employeeId;
  DateTime _date = companyToday();
  bool _saving = false;
  bool _uploading = false;

  @override
  void initState() {
    super.initState();
    final e = widget.entry;
    if (e != null) {
      _employeeId = e.employeeId;
      _date = e.entryDate;
    }
    for (final f in widget.set.spec.fields) {
      final v = e?.values[f.code];
      switch (f.type) {
        case 'FILE':
          _files[f.code] = (e?.files ?? const <KpiFile>[]).where((x) => x.fieldCode == f.code).toList();
        case 'BOOL':
          _values[f.code] = v == true;
        case 'DATE':
        case 'SELECT':
          _values[f.code] = v;
        default:
          _ctrls[f.code] = TextEditingController(text: v?.toString() ?? '');
      }
    }
    _loadEmployees();
  }

  @override
  void dispose() {
    for (final c in _ctrls.values) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _loadEmployees() async {
    try {
      final list = await _repo.getAssignments(widget.set.id!);
      final seen = <int>{};
      final opts = <({int id, String label})>[
        for (final a in list)
          if (seen.add(a.employeeId)) (id: a.employeeId, label: '${a.employeeName} · ${a.employeeCode}'),
      ];
      if (mounted) setState(() { _employees = opts; if (_employeeId == null && opts.length == 1) _employeeId = opts.first.id; });
    } catch (e) {
      if (mounted) { setState(() => _employees = const []); _toast(serverMsg(e)); }
    }
  }

  void _toast(String msg) => ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), backgroundColor: AppTheme.error));

  static String _iso(DateTime d) => '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

  Map<String, dynamic> _collect() {
    final out = <String, dynamic>{};
    for (final f in widget.set.spec.fields) {
      switch (f.type) {
        case 'FILE':
          out[f.code] = (_files[f.code] ?? const []).map((x) => x.id).toList();
        case 'BOOL':
          out[f.code] = _values[f.code] == true;
        case 'DATE':
          out[f.code] = _values[f.code] is DateTime ? _iso(_values[f.code] as DateTime) : _values[f.code];
        case 'SELECT':
          out[f.code] = _values[f.code];
        default:
          out[f.code] = _ctrls[f.code]!.text.trim();
      }
    }
    return out;
  }

  Future<void> _pickFile(String code) async {
    final f = await pickDocumentFile();
    if (f == null || !mounted) return;
    setState(() => _uploading = true);
    try {
      final up = await _repo.upload(widget.set.id!, f.bytes, f.filename);
      if (mounted) setState(() => (_files[code] ??= []).add(KpiFile(id: up.id, fieldCode: code, fileName: up.fileName, contentType: up.contentType, size: up.size)));
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _uploading = false);
    }
  }

  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    if (_employeeId == null) {
      _toast(serverKeyMsg('error.kpi.value_required|${s.kpiEmployee}'));
      return;
    }
    setState(() => _saving = true);
    try {
      final id = widget.entry?.id;
      if (id == null) {
        await _repo.createEntry(widget.set.id!, _employeeId!, _iso(_date), _collect());
      } else {
        await _repo.updateEntry(id, _employeeId!, _iso(_date), _collect());
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Widget _input(KpiField f, AppLocalizations s) {
    final label = f.required ? '${f.label} *' : f.label;
    switch (f.type) {
      case 'NUMBER':
      case 'MONEY':
      case 'PERCENT':
        return TextField(
          controller: _ctrls[f.code],
          keyboardType: const TextInputType.numberWithOptions(decimal: true),
          decoration: InputDecoration(labelText: label, suffixText: f.type == 'MONEY' ? currencySuffix() : (f.type == 'PERCENT' ? '%' : null)),
        );
      case 'TEXTAREA':
        return TextField(controller: _ctrls[f.code], minLines: 2, maxLines: 5, maxLength: 1000, decoration: InputDecoration(labelText: label, counterText: ''));
      case 'DATE':
        return DateField(
          label: label,
          value: _values[f.code] is DateTime ? _values[f.code] as DateTime : DateTime.tryParse('${_values[f.code] ?? ''}'),
          clearable: !f.required,
          onChanged: (d) => setState(() => _values[f.code] = d),
        );
      case 'BOOL':
        return SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(label), value: _values[f.code] == true, onChanged: (v) => setState(() => _values[f.code] = v));
      case 'SELECT':
        return SearchableSelectField<String>(
          label: label,
          value: _values[f.code] as String?,
          options: [for (final o in f.options) (id: o.label, label: o.label)],
          clearable: !f.required,
          onChanged: (v) => setState(() => _values[f.code] = v),
        );
      case 'FILE':
        final list = _files[f.code] ?? const <KpiFile>[];
        return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Text(label, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
          const SizedBox(height: 4),
          Wrap(spacing: 8, runSpacing: 6, children: [
            for (final x in list)
              InputChip(
                avatar: Icon(x.contentType.startsWith('image/') ? Icons.image_outlined : Icons.description_outlined, size: 16),
                label: Text(x.fileName, overflow: TextOverflow.ellipsis),
                onDeleted: _saving ? null : () => setState(() => list.remove(x)),
              ),
            ActionChip(
              avatar: _uploading
                  ? const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2))
                  : const Icon(Icons.attach_file, size: 16),
              label: Text(s.kpiAddFile),
              onPressed: _uploading || _saving ? null : () => _pickFile(f.code),
            ),
          ]),
        ]);
      default:
        return TextField(controller: _ctrls[f.code], maxLength: 1000, decoration: InputDecoration(labelText: label, counterText: ''));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(widget.entry == null ? s.kpiAddEntry : s.kpiEditEntry),
      content: SizedBox(
        width: 520,
        child: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            SearchableSelectField<int>(
              label: '${s.kpiEmployee} *',
              value: _employeeId,
              options: _employees ?? const [],
              loading: _employees == null,
              clearable: false,
              onChanged: widget.entry == null ? (v) => setState(() => _employeeId = v) : (_) {},
            ),
            const SizedBox(height: 12),
            DateField(label: '${s.kpiDate} *', value: _date, lastDate: companyToday(), onChanged: (d) => setState(() => _date = d ?? _date)),
            const SizedBox(height: 12),
            for (final f in widget.set.spec.fields) ...[_input(f, s), const SizedBox(height: 12)],
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving || _uploading ? null : _save,
          child: _saving
              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : Text(s.save),
        ),
      ],
    );
  }
}
