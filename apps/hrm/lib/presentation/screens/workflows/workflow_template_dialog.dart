import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/workflow_utils.dart';
import '../../../data/models/workflow.dart';
import '../../../data/repositories/workflow_repository.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/searchable_select_field.dart';

class _FieldRow {
  final String key;
  final TextEditingController label;
  final TextEditingController options;
  String type;
  String source;
  bool required;

  _FieldRow({required this.key, String label = '', this.type = 'TEXT', this.required = false, String options = '', this.source = 'CUSTOM'})
      : label = TextEditingController(text: label),
        options = TextEditingController(text: options);

  void dispose() {
    label.dispose();
    options.dispose();
  }
}

class _StepRow {
  final TextEditingController name;
  String kind;
  int level;
  int? roleId;
  int? userId;

  /// Bước hành động: ACTION + mã hành động + khoá ô nhân viên / giá trị mới / ngày hiệu lực.
  final bool isAction;
  String action;
  String? empKey;
  String? valueKey;
  String? dateKey;

  _StepRow({
    String name = '',
    this.kind = 'DIRECT_MANAGER',
    this.level = 2,
    this.roleId,
    this.userId,
    this.isAction = false,
    this.action = 'SET_SALARY_GRADE',
    this.empKey,
    this.valueKey,
    this.dateKey,
  }) : name = TextEditingController(text: name);

  void dispose() => name.dispose();
}

/// Trình dựng quy trình: tên, biểu mẫu (các ô) và chuỗi duyệt. Trả true khi đã lưu.
class WorkflowTemplateDialog extends StatefulWidget {
  final WorkflowTemplate? template;
  const WorkflowTemplateDialog({super.key, this.template});

  @override
  State<WorkflowTemplateDialog> createState() => _WorkflowTemplateDialogState();
}

class _WorkflowTemplateDialogState extends State<WorkflowTemplateDialog> {
  final _repo = WorkflowRepository();
  final _name = TextEditingController();
  final _desc = TextEditingController();
  final _fields = <_FieldRow>[];
  final _steps = <_StepRow>[];
  bool _active = true;
  final _submitRoles = <int>{};
  final _viewRoles = <int>{};
  bool _saving = false;
  List<({int id, String name, String description})> _roles = const [];
  List<({int id, String name, String description})> _users = const [];
  int _nextKey = 1;

  @override
  void initState() {
    super.initState();
    final t = widget.template;
    if (t != null) {
      _name.text = t.name;
      _desc.text = t.description ?? '';
      _active = t.active;
      _submitRoles.addAll(t.submitRoleIds);
      _viewRoles.addAll(t.viewRoleIds);
      for (final f in t.fields) {
        _fields.add(_FieldRow(key: f.key, label: f.label, type: f.type, required: f.required, options: f.options.join('\n'), source: f.source));
        final n = int.tryParse(f.key.replaceAll(RegExp(r'[^0-9]'), ''));
        if (n != null && n >= _nextKey) _nextKey = n + 1;
      }
      for (final st in t.steps) {
        _steps.add(_StepRow(
          name: st.name,
          kind: st.kind,
          level: st.level ?? 2,
          roleId: st.roleId,
          userId: st.userId,
          isAction: st.isAction,
          action: st.action ?? 'SET_SALARY_GRADE',
          empKey: st.params['employee'],
          valueKey: st.params['value'],
          dateKey: st.params['date'],
        ));
      }
    } else {
      _fields.add(_FieldRow(key: 'f${_nextKey++}'));
      _steps.add(_StepRow());
    }
    _loadOptions();
  }

  Future<void> _loadOptions() async {
    try {
      final o = await _repo.getApproverOptions();
      if (mounted) setState(() { _roles = o.roles; _users = o.users; });
    } catch (e) {
      if (mounted) _toast(serverMsg(e));
    }
  }

  @override
  void dispose() {
    _name.dispose();
    _desc.dispose();
    for (final f in _fields) {
      f.dispose();
    }
    for (final st in _steps) {
      st.dispose();
    }
    super.dispose();
  }

  void _toast(String msg) => ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), backgroundColor: AppTheme.error));

  void _move<T>(List<T> list, int i, int delta) {
    final j = i + delta;
    if (j < 0 || j >= list.length) return;
    setState(() => list.insert(j, list.removeAt(i)));
  }

  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    if (_name.text.trim().isEmpty) {
      _toast(s.wfNameRequired);
      return;
    }
    for (final f in _fields) {
      if (f.label.text.trim().isEmpty) {
        _toast(s.wfFieldNameRequired);
        return;
      }
    }
    for (var i = 0; i < _steps.length; i++) {
      final st = _steps[i];
      final missing = st.name.text.trim().isEmpty ||
          (!st.isAction && st.kind == 'ROLE' && st.roleId == null) ||
          (!st.isAction && st.kind == 'USER' && st.userId == null);
      if (missing) {
        _toast(serverKeyMsg('error.workflow.step_invalid|${i + 1}'));
        return;
      }
      if (st.isAction && (st.empKey == null || st.valueKey == null || st.dateKey == null)) {
        _toast(serverKeyMsg('error.workflow.action_invalid|${i + 1}'));
        return;
      }
    }
    final t = WorkflowTemplate(
      name: _name.text.trim(),
      description: _desc.text.trim().isEmpty ? null : _desc.text.trim(),
      active: _active,
      submitRoleIds: _submitRoles.toList(),
      viewRoleIds: _viewRoles.toList(),
      fields: [
        for (final f in _fields)
          WorkflowField(
            key: f.key,
            label: f.label.text.trim(),
            type: f.type,
            required: f.required,
            source: f.type == 'SELECT' ? f.source : 'CUSTOM',
            options: f.type == 'SELECT' && f.source == 'CUSTOM'
                ? f.options.text.split('\n').map((e) => e.trim()).where((e) => e.isNotEmpty).toList()
                : const [],
          ),
      ],
      steps: [
        for (final st in _steps)
          st.isAction
              ? WorkflowStep(
                  name: st.name.text.trim(),
                  type: 'ACTION',
                  action: st.action,
                  params: {'employee': st.empKey!, 'value': st.valueKey!, 'date': st.dateKey!},
                )
              : WorkflowStep(name: st.name.text.trim(), kind: st.kind, level: st.level, roleId: st.roleId, userId: st.userId),
      ],
    );
    setState(() => _saving = true);
    try {
      final id = widget.template?.id;
      if (id == null) {
        await _repo.createTemplate(t);
      } else {
        await _repo.updateTemplate(id, t);
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Widget _roleChips(String label, Set<int> selected) => ExpansionTile(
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
    return AlertDialog(
      title: Text(widget.template == null ? s.wfAddTemplate : widget.template!.name),
      content: SizedBox(
        width: 640,
        child: SingleChildScrollView(
          child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            TextField(controller: _name, maxLength: 120, decoration: InputDecoration(labelText: '${s.wfTplName} *', counterText: '')),
            TextField(controller: _desc, maxLength: 500, decoration: InputDecoration(labelText: s.wfTplDescription, counterText: '')),
            SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.wfTplActive), value: _active, onChanged: (v) => setState(() => _active = v)),
            const SizedBox(height: 4),
            _roleChips(s.wfTplSubmitRoles, _submitRoles),
            _roleChips(s.wfTplViewRoles, _viewRoles),
            const Divider(),
            Text(s.wfSectionFields, style: const TextStyle(fontWeight: FontWeight.w700)),
            const SizedBox(height: 8),
            for (var i = 0; i < _fields.length; i++) _fieldCard(i, s),
            Align(
              alignment: Alignment.centerLeft,
              child: TextButton.icon(
                onPressed: _fields.length >= 30 ? null : () => setState(() => _fields.add(_FieldRow(key: 'f${_nextKey++}'))),
                icon: const Icon(Icons.add, size: 18),
                label: Text(s.wfAddField),
              ),
            ),
            const Divider(),
            Text(s.wfSectionSteps, style: const TextStyle(fontWeight: FontWeight.w700)),
            const SizedBox(height: 8),
            for (var i = 0; i < _steps.length; i++) _stepCard(i, s),
            Wrap(spacing: 8, children: [
              TextButton.icon(
                onPressed: _steps.length >= 10 ? null : () => setState(() => _steps.add(_StepRow())),
                icon: const Icon(Icons.add, size: 18),
                label: Text(s.wfAddStep),
              ),
              TextButton.icon(
                onPressed: _steps.length >= 10 || _steps.every((x) => x.isAction)
                    ? null
                    : () => setState(() => _steps.add(_StepRow(isAction: true))),
                icon: const Icon(Icons.bolt, size: 18),
                label: Text(s.wfAddAction),
              ),
            ]),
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

  Widget _rowActions(List<dynamic> list, int i) => Row(mainAxisSize: MainAxisSize.min, children: [
        IconButton(visualDensity: VisualDensity.compact, icon: const Icon(Icons.arrow_upward, size: 18), onPressed: i == 0 ? null : () => _move(list, i, -1)),
        IconButton(visualDensity: VisualDensity.compact, icon: const Icon(Icons.arrow_downward, size: 18), onPressed: i == list.length - 1 ? null : () => _move(list, i, 1)),
        IconButton(
          visualDensity: VisualDensity.compact,
          icon: const Icon(Icons.delete_outline, size: 18, color: AppTheme.error),
          onPressed: list.length <= 1 ? null : () => setState(() => list.removeAt(i)),
        ),
      ]);

  Widget _fieldCard(int i, AppLocalizations s) {
    final f = _fields[i];
    return Card(
      margin: const EdgeInsets.only(bottom: 8),
      child: Padding(
        padding: const EdgeInsets.all(10),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Row(children: [
            Expanded(child: TextField(controller: f.label, maxLength: 100, decoration: InputDecoration(labelText: s.wfFieldLabel, counterText: ''))),
            _rowActions(_fields, i),
          ]),
          const SizedBox(height: 8),
          Wrap(spacing: 12, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
            SizedBox(
              width: 200,
              child: AppDropdown<String>(
                value: f.type,
                label: s.wfFieldType,
                items: workflowFieldTypes.map((t) => DropdownMenuItem(value: t, child: Text(workflowFieldTypeLabel(s, t)))).toList(),
                onChanged: (v) => setState(() => f.type = v ?? 'TEXT'),
              ),
            ),
            FilterChip(label: Text(s.wfFieldRequired), selected: f.required, onSelected: (v) => setState(() => f.required = v)),
          ]),
          if (f.type == 'SELECT') ...[
            const SizedBox(height: 8),
            SizedBox(
              width: 260,
              child: AppDropdown<String>(
                value: f.source,
                label: s.wfSource,
                items: workflowSelectSources.map((x) => DropdownMenuItem(value: x, child: Text(workflowSourceLabel(s, x)))).toList(),
                onChanged: (v) => setState(() => f.source = v ?? 'CUSTOM'),
              ),
            ),
            if (f.source == 'CUSTOM') ...[
              const SizedBox(height: 8),
              TextField(controller: f.options, minLines: 2, maxLines: 6, decoration: InputDecoration(labelText: s.wfFieldOptions)),
            ],
          ],
        ]),
      ),
    );
  }

  /// Ô của biểu mẫu (khoá + nhãn) có thể gán cho tham số của bước hành động.
  List<DropdownMenuItem<String>> _fieldItems(bool Function(_FieldRow) test) =>
      [for (final f in _fields.where(test)) DropdownMenuItem(value: f.key, child: Text(f.label.text.trim().isEmpty ? f.key : f.label.text.trim(), overflow: TextOverflow.ellipsis))];

  Widget _actionCard(int i, AppLocalizations s) {
    final st = _steps[i];
    final source = workflowActionKinds[st.action];
    final emp = _fieldItems((f) => f.type == 'EMPLOYEE');
    final val = _fieldItems((f) => f.type == 'SELECT' && f.source == source);
    final date = _fieldItems((f) => f.type == 'DATE');
    String? pick(String? key, List<DropdownMenuItem<String>> items) => items.any((x) => x.value == key) ? key : null;
    return Card(
      margin: const EdgeInsets.only(bottom: 8),
      child: Padding(
        padding: const EdgeInsets.all(10),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Row(children: [
            const CircleAvatar(radius: 11, backgroundColor: AppTheme.secondary, child: Icon(Icons.bolt, size: 14, color: Colors.white)),
            const SizedBox(width: 8),
            Expanded(child: TextField(controller: st.name, maxLength: 100, decoration: InputDecoration(labelText: s.wfStepName, counterText: ''))),
            _rowActions(_steps, i),
          ]),
          const SizedBox(height: 8),
          Wrap(spacing: 12, runSpacing: 8, children: [
            SizedBox(
              width: 220,
              child: AppDropdown<String>(
                value: st.action,
                label: s.wfActionKind,
                items: workflowActionKinds.keys.map((k) => DropdownMenuItem(value: k, child: Text(workflowActionKindLabel(s, k)))).toList(),
                onChanged: (v) => setState(() {
                  st.action = v ?? 'SET_SALARY_GRADE';
                  st.valueKey = null;
                }),
              ),
            ),
            SizedBox(
              width: 220,
              child: AppDropdown<String>(
                value: pick(st.empKey, emp),
                label: s.wfActEmployeeField,
                items: emp,
                onChanged: (v) => setState(() => st.empKey = v),
              ),
            ),
            SizedBox(
              width: 220,
              child: AppDropdown<String>(
                value: pick(st.valueKey, val),
                label: s.wfActValueField,
                items: val,
                onChanged: (v) => setState(() => st.valueKey = v),
              ),
            ),
            SizedBox(
              width: 220,
              child: AppDropdown<String>(
                value: pick(st.dateKey, date),
                label: s.wfActDateField,
                items: date,
                onChanged: (v) => setState(() => st.dateKey = v),
              ),
            ),
          ]),
        ]),
      ),
    );
  }

  Widget _stepCard(int i, AppLocalizations s) {
    final st = _steps[i];
    if (st.isAction) return _actionCard(i, s);
    return Card(
      margin: const EdgeInsets.only(bottom: 8),
      child: Padding(
        padding: const EdgeInsets.all(10),
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Row(children: [
            CircleAvatar(radius: 11, backgroundColor: AppTheme.primary, child: Text('${i + 1}', style: const TextStyle(fontSize: 11, color: Colors.white))),
            const SizedBox(width: 8),
            Expanded(child: TextField(controller: st.name, maxLength: 100, decoration: InputDecoration(labelText: s.wfStepName, counterText: ''))),
            _rowActions(_steps, i),
          ]),
          const SizedBox(height: 8),
          Wrap(spacing: 12, runSpacing: 8, children: [
            SizedBox(
              width: 220,
              child: AppDropdown<String>(
                value: st.kind,
                label: s.wfStepKind,
                items: workflowStepKinds.map((k) => DropdownMenuItem(value: k, child: Text(workflowStepKindLabel(s, k)))).toList(),
                onChanged: (v) => setState(() => st.kind = v ?? 'DIRECT_MANAGER'),
              ),
            ),
            if (st.kind == 'MANAGER_LEVEL')
              SizedBox(
                width: 160,
                child: AppDropdown<int>(
                  value: st.level,
                  label: s.wfStepLevel,
                  items: [2, 3, 4, 5].map((n) => DropdownMenuItem(value: n, child: Text('$n'))).toList(),
                  onChanged: (v) => setState(() => st.level = v ?? 2),
                ),
              ),
            if (st.kind == 'ROLE')
              SizedBox(
                width: 260,
                child: SearchableSelectField<int>(
                  label: s.wfStepRole,
                  value: _roles.any((r) => r.id == st.roleId) ? st.roleId : null,
                  options: [for (final r in _roles) (id: r.id, label: r.name)],
                  clearable: false,
                  onChanged: (v) => setState(() => st.roleId = v),
                ),
              ),
            if (st.kind == 'USER')
              SizedBox(
                width: 320,
                child: SearchableSelectField<int>(
                  label: s.wfStepUser,
                  value: _users.any((u) => u.id == st.userId) ? st.userId : null,
                  options: [for (final u in _users) (id: u.id, label: u.name)],
                  clearable: false,
                  onChanged: (v) => setState(() => st.userId = v),
                ),
              ),
          ]),
        ]),
      ),
    );
  }
}
