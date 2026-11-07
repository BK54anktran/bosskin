import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/kpi_utils.dart';
import '../../../data/models/kpi.dart';
import '../../../data/repositories/kpi_repository.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';

class _FieldRow {
  final label = TextEditingController();
  final code = TextEditingController();
  final options = TextEditingController();
  String type;
  String agg;
  bool required;
  bool codeEdited;
  _FieldRow({String? label, String? code, this.type = 'NUMBER', this.agg = 'SUM', this.required = false, String? options, this.codeEdited = false}) {
    this.label.text = label ?? '';
    this.code.text = code ?? '';
    this.options.text = options ?? '';
  }
  void dispose() {
    label.dispose();
    code.dispose();
    options.dispose();
  }
}

class _IndicatorRow {
  final label = TextEditingController();
  final code = TextEditingController();
  final weight = TextEditingController();
  String? field;
  String agg;
  String direction;
  bool codeEdited;
  _IndicatorRow({String? label, String? code, this.field, this.agg = 'SUM', this.direction = 'HIGHER', num? weight, this.codeEdited = false}) {
    this.label.text = label ?? '';
    this.code.text = code ?? '';
    this.weight.text = weight == null ? '' : weight.toString();
  }
  void dispose() {
    label.dispose();
    code.dispose();
    weight.dispose();
  }
}

class _ScaleRow {
  final from = TextEditingController();
  final factor = TextEditingController();
  final label = TextEditingController();
  _ScaleRow({num? from, num? factor, String? label}) {
    this.from.text = from?.toString() ?? '';
    this.factor.text = factor?.toString() ?? '';
    this.label.text = label ?? '';
  }
  void dispose() {
    from.dispose();
    factor.dispose();
    label.dispose();
  }
}

/// Dựng / sửa bộ KPI: thông tin chung, Nội dung (trường), Mục tiêu (chỉ tiêu + thang), vai trò xem / ghi. Trả true khi đã lưu.
class KpiSetDialog extends StatefulWidget {
  final KpiSet? set;
  const KpiSetDialog({super.key, this.set});

  @override
  State<KpiSetDialog> createState() => _KpiSetDialogState();
}

class _KpiSetDialogState extends State<KpiSetDialog> {
  final _repo = KpiRepository();
  final _code = TextEditingController();
  final _name = TextEditingController();
  final _cap = TextEditingController(text: '150');
  final _fields = <_FieldRow>[];
  final _indicators = <_IndicatorRow>[];
  final _scale = <_ScaleRow>[];
  String _periodType = 'QUARTERLY';
  final _months = <int>{3, 6, 9, 12};
  bool _active = true;
  bool _selfEntry = false;
  final _viewRoles = <int>{};
  final _writeRoles = <int>{};
  List<KpiRoleOption> _roles = const [];
  bool _saving = false;

  bool get _locked => widget.set != null;

  @override
  void initState() {
    super.initState();
    final x = widget.set;
    if (x != null) {
      _code.text = x.code;
      _name.text = x.name;
      _periodType = x.periodType;
      _months..clear()..addAll(x.calcMonths);
      _active = x.active;
      _selfEntry = x.selfEntry;
      _viewRoles.addAll(x.viewRoleIds);
      _writeRoles.addAll(x.writeRoleIds);
      _cap.text = x.spec.capPercent.toString();
      for (final f in x.spec.fields) {
        _fields.add(_FieldRow(
          label: f.label, code: f.code, type: f.type, agg: f.agg, required: f.required, codeEdited: true,
          options: f.options.map((o) => '${o.label}=${o.value}').join('\n'),
        ));
      }
      for (final i in x.spec.indicators) {
        _indicators.add(_IndicatorRow(label: i.label, code: i.code, field: i.field, agg: i.agg, direction: i.direction, weight: i.weight, codeEdited: true));
      }
      for (final st in x.spec.scale) {
        _scale.add(_ScaleRow(from: st.from, factor: st.factor, label: st.label));
      }
    } else {
      _fields.add(_FieldRow());
    }
    _repo.getRoleOptions().then((r) { if (mounted) setState(() => _roles = r); }).catchError((e) { if (mounted) _toast(serverMsg(e)); });
  }

  @override
  void dispose() {
    _code.dispose();
    _name.dispose();
    _cap.dispose();
    for (final f in _fields) { f.dispose(); }
    for (final i in _indicators) { i.dispose(); }
    for (final st in _scale) { st.dispose(); }
    super.dispose();
  }

  void _toast(String msg) => ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), backgroundColor: AppTheme.error));

  void _setPeriod(String t) {
    _periodType = t;
    _months
      ..clear()
      ..addAll(switch (t) {
        'MONTHLY' => List.generate(12, (i) => i + 1),
        'QUARTERLY' => [3, 6, 9, 12],
        _ => [12],
      });
  }

  num? _n(TextEditingController c) => num.tryParse(c.text.trim().replaceAll(',', '.'));

  Future<void> _save() async {
    if (_name.text.trim().isEmpty || _code.text.trim().isEmpty) {
      _toast(serverKeyMsg('error.kpi.code_invalid'));
      return;
    }
    final fields = <KpiField>[];
    for (final f in _fields) {
      final opts = <KpiOption>[];
      if (f.type == 'SELECT') {
        for (final line in f.options.text.split('\n')) {
          final t = line.trim();
          if (t.isEmpty) continue;
          final i = t.lastIndexOf('=');
          opts.add(i < 0 ? KpiOption(label: t) : KpiOption(label: t.substring(0, i).trim(), value: num.tryParse(t.substring(i + 1).trim()) ?? 0));
        }
      }
      fields.add(KpiField(code: f.code.text.trim().toUpperCase(), label: f.label.text.trim(), type: f.type, required: f.required, agg: f.agg, options: opts));
    }
    final indicators = [
      for (final i in _indicators)
        KpiIndicator(code: i.code.text.trim().toUpperCase(), label: i.label.text.trim(), field: i.field ?? '', agg: i.agg, weight: _n(i.weight) ?? 0, direction: i.direction),
    ];
    final scale = [
      for (final st in _scale) KpiScaleStep(from: _n(st.from) ?? 0, factor: _n(st.factor) ?? 0, label: st.label.text.trim()),
    ];
    final set = KpiSet(
      id: widget.set?.id,
      code: _code.text.trim().toUpperCase(),
      name: _name.text.trim(),
      periodType: _periodType,
      calcMonths: _months.toList()..sort(),
      active: _active,
      selfEntry: _selfEntry,
      viewRoleIds: _viewRoles.toList(),
      writeRoleIds: _writeRoles.toList(),
      spec: KpiSpec(fields: fields, indicators: indicators, scale: scale, capPercent: _n(_cap) ?? 150),
    );
    setState(() => _saving = true);
    try {
      if (widget.set == null) {
        await _repo.createSet(set);
      } else {
        await _repo.updateSet(widget.set!.id!, set);
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Widget _gap([double h = 8]) => SizedBox(height: h);

  Widget _title(String text) => Padding(padding: const EdgeInsets.only(top: 12, bottom: 6), child: Text(text, style: const TextStyle(fontWeight: FontWeight.w700)));

  Widget _fieldCard(int i, AppLocalizations s) {
    final f = _fields[i];
    final numeric = kpiNumericTypes.contains(f.type) || f.type == 'BOOL' || f.type == 'SELECT';
    return Card(
      margin: const EdgeInsets.only(bottom: 8),
      child: Padding(
        padding: const EdgeInsets.all(10),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Row(children: [
            Expanded(
              child: TextField(
                controller: f.label,
                decoration: InputDecoration(labelText: s.kpiFieldLabel, isDense: true),
                onChanged: (v) { if (!f.codeEdited && !_locked) setState(() => f.code.text = kpiCodeFrom(v)); },
              ),
            ),
            IconButton(
              icon: const Icon(Icons.delete_outline, color: AppTheme.error),
              onPressed: _fields.length <= 1 ? null : () => setState(() { _fields.removeAt(i).dispose(); }),
            ),
          ]),
          _gap(),
          Wrap(spacing: 8, runSpacing: 8, children: [
            SizedBox(
              width: 150,
              child: TextField(
                controller: f.code,
                enabled: !(_locked && f.codeEdited),
                decoration: InputDecoration(labelText: s.kpiFieldCode, isDense: true),
                onChanged: (_) => f.codeEdited = true,
              ),
            ),
            SizedBox(
              width: 150,
              child: AppDropdown<String>(
                value: f.type,
                label: s.kpiFieldType,
                items: [for (final t in kpiFieldTypes) DropdownMenuItem(value: t, child: Text(kpiTypeLabel(s, t)))],
                onChanged: (v) => setState(() => f.type = v ?? f.type),
              ),
            ),
            if (numeric)
              SizedBox(
                width: 150,
                child: AppDropdown<String>(
                  value: f.agg,
                  label: s.kpiFieldAgg,
                  items: [for (final a in kpiAggs) DropdownMenuItem(value: a, child: Text(kpiAggLabel(s, a)))],
                  onChanged: (v) => setState(() => f.agg = v ?? f.agg),
                ),
              ),
            FilterChip(label: Text(s.kpiRequired), selected: f.required, onSelected: (v) => setState(() => f.required = v)),
          ]),
          if (f.type == 'SELECT') ...[
            _gap(),
            TextField(controller: f.options, minLines: 2, maxLines: 6, decoration: InputDecoration(labelText: s.kpiOptionsLabel, isDense: true)),
          ],
        ]),
      ),
    );
  }

  Widget _indicatorCard(int i, AppLocalizations s) {
    final x = _indicators[i];
    final numericFields = _fields.where((f) => kpiNumericTypes.contains(f.type) || f.type == 'BOOL' || f.type == 'SELECT').toList();
    final codes = numericFields.map((f) => f.code.text.trim().toUpperCase()).where((c) => c.isNotEmpty).toList();
    return Card(
      margin: const EdgeInsets.only(bottom: 8),
      child: Padding(
        padding: const EdgeInsets.all(10),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Row(children: [
            Expanded(
              child: TextField(
                controller: x.label,
                decoration: InputDecoration(labelText: s.kpiIndicatorLabel, isDense: true),
                onChanged: (v) { if (!x.codeEdited && !_locked) setState(() => x.code.text = kpiCodeFrom(v)); },
              ),
            ),
            IconButton(icon: const Icon(Icons.delete_outline, color: AppTheme.error), onPressed: () => setState(() { _indicators.removeAt(i).dispose(); })),
          ]),
          _gap(),
          Wrap(spacing: 8, runSpacing: 8, children: [
            SizedBox(
              width: 130,
              child: TextField(controller: x.code, enabled: !(_locked && x.codeEdited), decoration: InputDecoration(labelText: s.kpiIndicatorCode, isDense: true), onChanged: (_) => x.codeEdited = true),
            ),
            SizedBox(
              width: 170,
              child: AppDropdown<String>(
                value: codes.contains(x.field) ? x.field : null,
                label: s.kpiIndicatorField,
                items: [for (final c in codes) DropdownMenuItem(value: c, child: Text(c, overflow: TextOverflow.ellipsis))],
                onChanged: (v) => setState(() => x.field = v),
              ),
            ),
            SizedBox(
              width: 130,
              child: AppDropdown<String>(
                value: x.agg,
                label: s.kpiFieldAgg,
                items: [for (final a in kpiAggs) DropdownMenuItem(value: a, child: Text(kpiAggLabel(s, a)))],
                onChanged: (v) => setState(() => x.agg = v ?? x.agg),
              ),
            ),
            SizedBox(
              width: 120,
              child: TextField(controller: x.weight, keyboardType: const TextInputType.numberWithOptions(decimal: true), decoration: InputDecoration(labelText: s.kpiWeight, isDense: true)),
            ),
            SizedBox(
              width: 140,
              child: AppDropdown<String>(
                value: x.direction,
                label: s.kpiDirection,
                items: [
                  DropdownMenuItem(value: 'HIGHER', child: Text(s.kpiHigherBetter)),
                  DropdownMenuItem(value: 'LOWER', child: Text(s.kpiLowerBetter)),
                ],
                onChanged: (v) => setState(() => x.direction = v ?? x.direction),
              ),
            ),
          ]),
        ]),
      ),
    );
  }

  Widget _scaleRow(int i, AppLocalizations s) {
    final x = _scale[i];
    return Padding(
      padding: const EdgeInsets.only(bottom: 8),
      child: Wrap(spacing: 8, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
        SizedBox(width: 130, child: TextField(controller: x.from, keyboardType: const TextInputType.numberWithOptions(decimal: true), decoration: InputDecoration(labelText: s.kpiScaleFrom, isDense: true))),
        SizedBox(width: 100, child: TextField(controller: x.factor, keyboardType: const TextInputType.numberWithOptions(decimal: true), decoration: InputDecoration(labelText: s.kpiScaleFactor, isDense: true))),
        SizedBox(width: 120, child: TextField(controller: x.label, decoration: InputDecoration(labelText: s.kpiScaleLabel, isDense: true))),
        IconButton(icon: const Icon(Icons.delete_outline, color: AppTheme.error), onPressed: () => setState(() { _scale.removeAt(i).dispose(); })),
      ]),
    );
  }

  Widget _roleList(String label, Set<int> selected) => ExpansionTile(
        tilePadding: EdgeInsets.zero,
        title: Text(label, style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
        trailing: Text(selected.isEmpty ? '' : '${selected.length}', style: const TextStyle(fontWeight: FontWeight.w700)),
        children: [
          for (final r in _roles)
            CheckboxListTile(
              contentPadding: EdgeInsets.zero,
              controlAffinity: ListTileControlAffinity.trailing,
              title: Text(r.name),
              subtitle: r.description.isEmpty ? null : Text(r.description),
              value: selected.contains(r.id),
              onChanged: (v) => setState(() => v == true ? selected.add(r.id) : selected.remove(r.id)),
            ),
        ],
      );

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final monthOptions = switch (_periodType) {
      'QUARTERLY' => [3, 6, 9, 12],
      'YEARLY' => [12],
      _ => List.generate(12, (i) => i + 1),
    };
    return AlertDialog(
      title: Text(widget.set == null ? s.kpiAddSet : widget.set!.name),
      content: SizedBox(
        width: 680,
        child: SingleChildScrollView(
          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            const SizedBox(height: 6),
            Wrap(spacing: 8, runSpacing: 8, children: [
              SizedBox(width: 160, child: TextField(controller: _code, enabled: !_locked, maxLength: 20, decoration: InputDecoration(labelText: '${s.kpiSetCode} *', counterText: ''))),
              SizedBox(width: 300, child: TextField(controller: _name, maxLength: 120, decoration: InputDecoration(labelText: '${s.kpiSetName} *', counterText: ''))),
            ]),
            _gap(),
            Wrap(spacing: 8, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
              SizedBox(
                width: 160,
                child: AppDropdown<String>(
                  value: _periodType,
                  label: s.kpiPeriodType,
                  items: [for (final t in kpiPeriodTypes) DropdownMenuItem(value: t, child: Text(kpiPeriodLabel(s, t)))],
                  onChanged: (v) => setState(() => _setPeriod(v ?? _periodType)),
                ),
              ),
              if (_periodType != 'MONTHLY')
                for (final m in monthOptions)
                  FilterChip(
                    label: Text('$m'),
                    selected: _months.contains(m),
                    onSelected: _periodType == 'YEARLY' ? null : (v) => setState(() => v ? _months.add(m) : _months.remove(m)),
                  ),
            ]),
            SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.kpiActive), value: _active, onChanged: (v) => setState(() => _active = v)),
            SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.kpiSelfEntry), value: _selfEntry, onChanged: (v) => setState(() => _selfEntry = v)),
            _title(s.kpiSectionFields),
            for (var i = 0; i < _fields.length; i++) _fieldCard(i, s),
            Align(
              alignment: Alignment.centerLeft,
              child: TextButton.icon(
                onPressed: _fields.length >= 40 ? null : () => setState(() => _fields.add(_FieldRow())),
                icon: const Icon(Icons.add, size: 18),
                label: Text(s.kpiAddField),
              ),
            ),
            const Divider(),
            _title(s.kpiSectionIndicators),
            for (var i = 0; i < _indicators.length; i++) _indicatorCard(i, s),
            Align(
              alignment: Alignment.centerLeft,
              child: TextButton.icon(
                onPressed: () => setState(() => _indicators.add(_IndicatorRow())),
                icon: const Icon(Icons.add, size: 18),
                label: Text(s.kpiAddIndicator),
              ),
            ),
            SizedBox(width: 200, child: TextField(controller: _cap, keyboardType: const TextInputType.numberWithOptions(decimal: true), decoration: InputDecoration(labelText: s.kpiCapPercent, isDense: true))),
            _title(s.kpiSectionScale),
            for (var i = 0; i < _scale.length; i++) _scaleRow(i, s),
            Align(
              alignment: Alignment.centerLeft,
              child: TextButton.icon(
                onPressed: () => setState(() => _scale.add(_ScaleRow())),
                icon: const Icon(Icons.add, size: 18),
                label: Text(s.kpiAddScaleStep),
              ),
            ),
            const Divider(),
            _roleList(s.kpiViewRoles, _viewRoles),
            _roleList(s.kpiWriteRoles, _writeRoles),
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: _saving
              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : Text(s.save),
        ),
      ],
    );
  }
}
