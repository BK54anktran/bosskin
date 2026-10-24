import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/utils/error_utils.dart';
import '../../../core/utils/file_picker_utils.dart';
import '../../../data/models/workflow.dart';
import '../../../data/repositories/workflow_repository.dart';
import '../../widgets/app_dropdown.dart';
import '../../widgets/date_field.dart';
import '../../widgets/manager_dropdown.dart';

/// Điền và gửi đơn theo mẫu (hoặc sửa và gửi lại khi được yêu cầu bổ sung). Trả true khi đã gửi.
class WorkflowFormDialog extends StatefulWidget {
  final int? templateId;
  final String title;
  final List<WorkflowField> fields;

  /// Gửi lại: id đơn + giá trị / tệp đang có.
  final int? requestId;
  final Map<String, dynamic> initialValues;
  final List<WorkflowFile> initialFiles;

  const WorkflowFormDialog({
    super.key,
    this.templateId,
    required this.title,
    required this.fields,
    this.requestId,
    this.initialValues = const {},
    this.initialFiles = const [],
  });

  @override
  State<WorkflowFormDialog> createState() => _WorkflowFormDialogState();
}

class _WorkflowFormDialogState extends State<WorkflowFormDialog> {
  final _repo = WorkflowRepository();
  final _ctrls = <String, TextEditingController>{};
  final _values = <String, dynamic>{};
  final _files = <String, List<WorkflowFile>>{};
  bool _saving = false;
  bool _uploading = false;

  @override
  void initState() {
    super.initState();
    for (final f in widget.fields) {
      final v = widget.initialValues[f.key];
      switch (f.type) {
        case 'TEXT':
        case 'TEXTAREA':
        case 'NUMBER':
        case 'MONEY':
          _ctrls[f.key] = TextEditingController(text: v == null ? '' : _plain(v));
        case 'FILE':
          _files[f.key] = widget.initialFiles.where((x) => x.fieldKey == f.key).toList();
        default:
          if (v != null) _values[f.key] = v;
      }
    }
  }

  static String _plain(dynamic v) {
    if (v is num && v == v.roundToDouble()) return v.toInt().toString();
    return v.toString();
  }

  @override
  void dispose() {
    for (final c in _ctrls.values) {
      c.dispose();
    }
    super.dispose();
  }

  Map<String, dynamic> _collect() {
    final out = <String, dynamic>{};
    for (final f in widget.fields) {
      switch (f.type) {
        case 'TEXT':
        case 'TEXTAREA':
        case 'NUMBER':
        case 'MONEY':
          out[f.key] = _ctrls[f.key]!.text.trim();
        case 'FILE':
          out[f.key] = (_files[f.key] ?? const []).map((x) => x.id).toList();
        case 'BOOL':
          out[f.key] = _values[f.key] == true;
        default:
          out[f.key] = _values[f.key];
      }
    }
    return out;
  }

  Future<void> _pickFile(String key) async {
    final f = await pickDocumentFile();
    if (f == null || !mounted) return;
    setState(() => _uploading = true);
    try {
      final up = await _repo.upload(f.bytes, f.filename);
      if (mounted) setState(() => (_files[key] ??= []).add(WorkflowFile(id: up.id, fieldKey: key, fileName: up.fileName, contentType: up.contentType, size: up.size)));
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _uploading = false);
    }
  }

  void _toast(String msg) => ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), backgroundColor: AppTheme.error));

  Future<void> _send() async {
    setState(() => _saving = true);
    try {
      if (widget.requestId != null) {
        await _repo.resubmit(widget.requestId!, _collect());
      } else {
        await _repo.submit(widget.templateId!, _collect());
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Widget _input(WorkflowField f, AppLocalizations s) {
    final label = f.required ? '${f.label} *' : f.label;
    switch (f.type) {
      case 'TEXT':
      case 'TEXTAREA':
        return TextField(
          controller: _ctrls[f.key],
          minLines: f.type == 'TEXTAREA' ? 3 : 1,
          maxLines: f.type == 'TEXTAREA' ? 6 : 1,
          decoration: InputDecoration(labelText: label),
        );
      case 'NUMBER':
      case 'MONEY':
        return TextField(
          controller: _ctrls[f.key],
          keyboardType: const TextInputType.numberWithOptions(decimal: true),
          decoration: InputDecoration(labelText: label),
        );
      case 'DATE':
        final cur = _values[f.key] == null ? null : DateTime.tryParse(_values[f.key].toString());
        return DateField(
          label: label,
          value: cur,
          clearable: !f.required,
          onChanged: (d) => setState(() => _values[f.key] = d == null ? null : _iso(d)),
        );
      case 'SELECT':
        return AppDropdown<String>(
          value: _values[f.key] as String?,
          label: label,
          items: f.options.map((o) => DropdownMenuItem(value: o, child: Text(o))).toList(),
          onChanged: (v) => setState(() => _values[f.key] = v),
        );
      case 'BOOL':
        return SwitchListTile(
          contentPadding: EdgeInsets.zero,
          title: Text(label),
          value: _values[f.key] == true,
          onChanged: (v) => setState(() => _values[f.key] = v),
        );
      case 'EMPLOYEE':
        return ManagerDropdown(
          value: (_values[f.key] as num?)?.toInt(),
          label: label,
          allowNone: !f.required,
          onChanged: (v) => setState(() => _values[f.key] = v),
        );
      default:
        final list = _files[f.key] ?? const <WorkflowFile>[];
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
              label: Text(s.wfAddFile),
              onPressed: _uploading || _saving ? null : () => _pickFile(f.key),
            ),
          ]),
        ]);
    }
  }

  static String _iso(DateTime d) => '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(widget.title),
      content: SizedBox(
        width: 520,
        child: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            for (final f in widget.fields) ...[_input(f, s), const SizedBox(height: 12)],
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving || _uploading ? null : _send,
          child: _saving
              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : Text(widget.requestId != null ? s.wfResubmit : s.wfSubmit),
        ),
      ],
    );
  }
}
