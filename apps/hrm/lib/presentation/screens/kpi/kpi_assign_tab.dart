import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/kpi_utils.dart';
import '../../../data/models/kpi.dart';
import '../../../data/repositories/kpi_repository.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import '../../widgets/department_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import '../../../data/models/employee.dart';
import '../../../data/repositories/employee_repository.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';

/// Áp dụng bộ KPI cho nhân viên (khoảng ngày) và đặt mục tiêu từng người ở một tháng tính (quyền KPI_MANAGE).
class KpiAssignTab extends StatefulWidget {
  final List<KpiSet> sets;
  final KpiSet? selected;
  final ValueChanged<int?> onSelect;

  const KpiAssignTab({super.key, required this.sets, required this.selected, required this.onSelect});

  @override
  State<KpiAssignTab> createState() => _KpiAssignTabState();
}

class _KpiAssignTabState extends State<KpiAssignTab> {
  final _repo = KpiRepository();
  ({int year, int month})? _period;
  List<KpiAssignment>? _assignments;
  Map<int, Map<String, num>> _targets = {};
  String? _error;

  KpiSet? get _set => widget.selected;

  @override
  void initState() {
    super.initState();
    _resetPeriod();
  }

  @override
  void didUpdateWidget(covariant KpiAssignTab old) {
    super.didUpdateWidget(old);
    if (old.selected?.id != widget.selected?.id || old.selected?.version != widget.selected?.version) _resetPeriod();
  }

  List<({int year, int month})> _periods() {
    final set = _set;
    if (set == null) return const [];
    final now = companyToday();
    return [
      for (final y in [now.year + 1, now.year, now.year - 1])
        for (final m in set.calcMonths.reversed) (year: y, month: m),
    ];
  }

  void _resetPeriod() {
    final list = _periods();
    final now = companyToday();
    _period = list.where((p) => p.year * 12 + p.month <= now.year * 12 + now.month).firstOrNull ?? list.lastOrNull;
    _load();
  }

  Future<void> _load() async {
    final set = _set, p = _period;
    if (set == null || p == null) {
      if (mounted) setState(() { _assignments = const []; _targets = {}; });
      return;
    }
    try {
      final a = await _repo.getAssignments(set.id!);
      final t = await _repo.getTargets(set.id!, p.year, p.month);
      if (mounted) setState(() { _assignments = a; _targets = {for (final r in t) r.employeeId: r.targets}; _error = null; });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _assign() async {
    final set = _set;
    if (set == null) return;
    final ok = await showInstantDialog<bool>(context, (ctx) => _AssignDialog(setId: set.id!), barrierDismissible: false);
    if (ok == true) _load();
  }

  Future<void> _unassign(KpiAssignment a) async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.kpiUnassignConfirm(a.employeeName), confirmLabel: s.delete)) return;
    try {
      await _repo.unassign(a.id);
      _load();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    }
  }

  Future<void> _editTargets(KpiAssignment a) async {
    final set = _set, p = _period;
    if (set == null || p == null) return;
    final ok = await showInstantDialog<bool>(
      context,
      (ctx) => _TargetsDialog(set: set, employee: a, year: p.year, month: p.month, current: _targets[a.employeeId] ?? const {}),
      barrierDismissible: false,
    );
    if (ok == true) _load();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final set = _set;
    final periods = _periods();
    final df = DateFormat('dd/MM/yyyy');
    return ListView(padding: const EdgeInsets.all(16), children: [
      Wrap(spacing: 8, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
        SizedBox(
          width: 230,
          child: AppDropdown<int>(
            value: set?.id,
            label: s.kpiSelectSet,
            items: [for (final x in widget.sets) DropdownMenuItem(value: x.id, child: Text(x.name, overflow: TextOverflow.ellipsis))],
            onChanged: widget.onSelect,
          ),
        ),
        if (set != null)
          SizedBox(
            width: 190,
            child: AppDropdown<({int year, int month})>(
              value: periods.contains(_period) ? _period : null,
              label: s.kpiPeriod,
              items: [for (final p in periods) DropdownMenuItem(value: p, child: Text(s.kpiPeriodItem(p.month, p.year)))],
              onChanged: (v) { _period = v; _load(); },
            ),
          ),
        if (set != null) FilledButton.icon(onPressed: _assign, icon: const Icon(Icons.add, size: 18), label: Text(s.kpiAssignEmployee)),
      ]),
      const SizedBox(height: 12),
      if (_error != null) Text(_error!, style: const TextStyle(color: AppTheme.error)),
      if (set == null) EmptyState(icon: Icons.track_changes_outlined, message: s.kpiNoSets),
      if (set != null && _assignments != null && _assignments!.isEmpty) EmptyState(icon: Icons.groups_outlined, message: s.kpiNoAssignments),
      if (set != null)
        for (final a in _assignments ?? const <KpiAssignment>[])
          Card(
            margin: const EdgeInsets.only(bottom: 8),
            child: ListTile(
              onTap: set.spec.indicators.isEmpty ? null : () => _editTargets(a),
              title: Text('${a.employeeName} · ${a.employeeCode}', style: const TextStyle(fontWeight: FontWeight.w700)),
              subtitle: Wrap(spacing: 16, runSpacing: 2, children: [
                Text('${df.format(a.fromDate)} – ${a.toDate == null ? s.kpiUntilNow : df.format(a.toDate!)}'),
                for (final i in set.spec.indicators)
                  Text(
                    '${i.label}: ${_targets[a.employeeId]?[i.code] == null ? s.kpiTargetNotSet : kpiNum(_targets[a.employeeId]![i.code])}',
                    style: TextStyle(color: _targets[a.employeeId]?[i.code] == null ? AppTheme.warning : AppTheme.textSecondary),
                  ),
              ]),
              trailing: IconButton(icon: const Icon(Icons.delete_outline, color: AppTheme.error), onPressed: () => _unassign(a)),
            ),
          ),
    ]);
  }
}

class _AssignDialog extends StatefulWidget {
  final int setId;
  const _AssignDialog({required this.setId});

  @override
  State<_AssignDialog> createState() => _AssignDialogState();
}

class _AssignDialogState extends State<_AssignDialog> {
  final _repo = KpiRepository();
  final _searchCtrl = TextEditingController();
  List<Employee>? _employees;
  List<DepartmentFlat> _depts = const [];
  int? _deptId;
  final _selected = <int>{};
  DateTime _from = companyToday();
  DateTime? _to;
  bool _saving = false;

  static String _iso(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

  @override
  void initState() {
    super.initState();
    EmployeeRepository().getAllForPicker().then((l) {
      if (mounted) setState(() => _employees = l.where((e) => e.status != EmployeeStatus.inactive).toList()..sort((a, b) => a.fullName.compareTo(b.fullName)));
    }).catchError((_) {
      if (mounted) setState(() => _employees = const []);
    });
    DepartmentService.instance.getFlat(permission: 'KPI_MANAGE').then((d) {
      if (mounted) setState(() => _depts = d);
    }).catchError((_) {});
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  List<Employee> get _visible {
    final all = _employees ?? const <Employee>[];
    final ids = _deptId == null ? null : departmentWithChildren(_depts, _deptId!);
    final q = foldSearchText(_searchCtrl.text.trim());
    return [
      for (final e in all)
        if ((ids == null || ids.contains(e.departmentId)) && (q.isEmpty || foldSearchText('${e.fullName} ${e.employeeCode}').contains(q))) e,
    ];
  }

  Future<void> _save() async {
    if (_selected.isEmpty) return;
    final s = AppLocalizations.of(context);
    setState(() => _saving = true);
    try {
      final r = await _repo.assignBulk(widget.setId, _selected.toList(), _iso(_from), _to == null ? null : _iso(_to!));
      if (!mounted) return;
      if (r.skipped.isNotEmpty) {
        final names = r.skipped.map((x) => '${x.name.isEmpty ? x.code : x.name}: ${serverKeyMsg(x.error)}').join('\n');
        await showDialog<void>(
          context: context,
          builder: (ctx) => AlertDialog(
            title: Text(s.kpiAssignSkippedTitle(r.created.toString(), r.skipped.length.toString())),
            content: SingleChildScrollView(child: Text(names)),
            actions: [TextButton(onPressed: () => Navigator.pop(ctx), child: Text(s.close))],
          ),
        );
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final visible = _visible;
    final allChecked = visible.isNotEmpty && visible.every((e) => _selected.contains(e.id));
    return AlertDialog(
      title: Text(s.kpiAssignEmployee),
      content: SizedBox(
        width: 460,
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          DepartmentPickerField(
            departments: _depts, value: _deptId, label: s.departmentShort, allowAll: true,
            onChanged: (v) => setState(() => _deptId = v),
          ),
          const SizedBox(height: FormSpacing.field),
          SearchTextField(controller: _searchCtrl, hint: s.kpiSearchEmployee, onChanged: (_) => setState(() {}), onClear: () => setState(() => _searchCtrl.clear())),
          const SizedBox(height: 4),
          if (_employees == null)
            const Padding(padding: EdgeInsets.all(16), child: Center(child: CircularProgressIndicator()))
          else ...[
            CheckboxListTile(
              dense: true,
              contentPadding: EdgeInsets.zero,
              controlAffinity: ListTileControlAffinity.leading,
              title: Text(s.kpiSelectAllShown(visible.length.toString()), style: const TextStyle(fontWeight: FontWeight.w600)),
              secondary: Text(s.kpiSelectedCount(_selected.length.toString()), style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
              value: allChecked,
              onChanged: visible.isEmpty
                  ? null
                  : (v) => setState(() {
                        for (final e in visible) {
                          v == true ? _selected.add(e.id) : _selected.remove(e.id);
                        }
                      }),
            ),
            Divider(height: 1, color: AppTheme.border),
            ConstrainedBox(
              constraints: const BoxConstraints(maxHeight: 280),
              child: ListView.builder(
                shrinkWrap: true,
                itemCount: visible.length,
                itemBuilder: (_, i) {
                  final e = visible[i];
                  return CheckboxListTile(
                    dense: true,
                    contentPadding: EdgeInsets.zero,
                    controlAffinity: ListTileControlAffinity.leading,
                    title: Text(e.fullName, overflow: TextOverflow.ellipsis),
                    subtitle: Text('${e.employeeCode} · ${e.departmentName}', overflow: TextOverflow.ellipsis),
                    value: _selected.contains(e.id),
                    onChanged: (v) => setState(() => v == true ? _selected.add(e.id) : _selected.remove(e.id)),
                  );
                },
              ),
            ),
          ],
          const SizedBox(height: 12),
          Row(children: [
            Expanded(child: DateField(label: s.kpiFromDate, value: _from, onChanged: (d) => setState(() => _from = d ?? _from))),
            const SizedBox(width: 8),
            Expanded(child: DateField(label: s.kpiToDate, value: _to, clearable: true, firstDate: _from, onChanged: (d) => setState(() => _to = d))),
          ]),
        ]),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(onPressed: _saving || _selected.isEmpty ? null : _save, child: Text(s.save)),
      ],
    );
  }
}

class _TargetsDialog extends StatefulWidget {
  final KpiSet set;
  final KpiAssignment employee;
  final int year;
  final int month;
  final Map<String, num> current;
  const _TargetsDialog({required this.set, required this.employee, required this.year, required this.month, required this.current});

  @override
  State<_TargetsDialog> createState() => _TargetsDialogState();
}

class _TargetsDialogState extends State<_TargetsDialog> {
  final _repo = KpiRepository();
  final _ctrls = <String, TextEditingController>{};
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    for (final i in widget.set.spec.indicators) {
      final v = widget.current[i.code];
      _ctrls[i.code] = TextEditingController(text: v == null ? '' : v.toString());
    }
  }

  @override
  void dispose() {
    for (final c in _ctrls.values) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _save() async {
    setState(() => _saving = true);
    try {
      final body = <String, num?>{
        for (final e in _ctrls.entries) e.key: num.tryParse(e.value.text.trim().replaceAll(',', '.')),
      };
      await _repo.setTargets(widget.set.id!, widget.employee.employeeId, widget.year, widget.month, body);
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.kpiTargetsOf(widget.employee.employeeName)),
      content: SizedBox(
        width: 420,
        child: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            Text(s.kpiPeriodItem(widget.month, widget.year), style: TextStyle(color: AppTheme.textSecondary)),
            const SizedBox(height: 8),
            for (final i in widget.set.spec.indicators) ...[
              TextField(
                controller: _ctrls[i.code],
                keyboardType: const TextInputType.numberWithOptions(decimal: true),
                decoration: InputDecoration(labelText: i.label),
              ),
              const SizedBox(height: 12),
            ],
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(onPressed: _saving ? null : _save, child: Text(s.save)),
      ],
    );
  }
}
