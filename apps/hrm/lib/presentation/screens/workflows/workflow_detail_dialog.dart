import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/workflow_utils.dart';
import '../../../data/models/workflow.dart';
import '../../../data/repositories/workflow_repository.dart';
import '../../widgets/document_widgets.dart' show downloadDocument;
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'workflow_form_dialog.dart';

/// Chi tiết một đơn: nội dung, tệp, đường đi, lịch sử và các nút xử lý. Trả true khi đơn đã đổi.
class WorkflowDetailDialog extends StatefulWidget {
  final int requestId;
  const WorkflowDetailDialog({super.key, required this.requestId});

  @override
  State<WorkflowDetailDialog> createState() => _WorkflowDetailDialogState();
}

class _WorkflowDetailDialogState extends State<WorkflowDetailDialog> {
  final _repo = WorkflowRepository();
  WorkflowDetail? _d;
  String? _error;
  bool _busy = false;
  bool _changed = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final d = await _repo.getRequest(widget.requestId);
      if (mounted) setState(() => _d = d);
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  void _toast(String msg, {bool ok = false}) =>
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), backgroundColor: ok ? AppTheme.secondary : AppTheme.error));

  /// Hộp ghi chú rồi gọi hành động; [noteRequired] cho "yêu cầu bổ sung".
  Future<void> _act(String action, String title, {bool noteRequired = false}) async {
    final s = AppLocalizations.of(context);
    final ctrl = TextEditingController();
    final ok = await showInstantDialog<bool>(
      context,
      (ctx) => AlertDialog(
        title: Text(title),
        content: SizedBox(
          width: 420,
          child: TextField(controller: ctrl, minLines: 2, maxLines: 5, maxLength: 1000, decoration: InputDecoration(labelText: s.wfNoteLabel)),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(title),
          ),
        ],
      ),
    );
    if (ok != true || !mounted) return;
    if (noteRequired && ctrl.text.trim().isEmpty) {
      _toast(serverKeyMsg('error.workflow.note_required'));
      return;
    }
    setState(() => _busy = true);
    try {
      final d = await _repo.act(widget.requestId, action, note: ctrl.text.trim().isEmpty ? null : ctrl.text.trim());
      _changed = true;
      if (mounted) setState(() => _d = d);
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _resubmit() async {
    final d = _d!;
    final ok = await showInstantDialog<bool>(
      context,
      (ctx) => WorkflowFormDialog(
        title: d.templateName,
        fields: d.fields,
        requestId: d.id,
        initialValues: d.values,
        initialFiles: d.files,
      ),
    );
    if (ok == true) {
      _changed = true;
      await _load();
    }
  }

  Future<void> _retry() async {
    setState(() => _busy = true);
    try {
      final d = await _repo.act(widget.requestId, 'retry-action');
      _changed = true;
      if (mounted) setState(() => _d = d);
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _cancel() async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.wfCancelConfirm, confirmLabel: s.wfCancelRequest)) return;
    setState(() => _busy = true);
    try {
      final d = await _repo.act(widget.requestId, 'cancel');
      _changed = true;
      if (mounted) setState(() => _d = d);
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final d = _d;
    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop) Navigator.pop(context, _changed);
      },
      child: AlertDialog(
        title: Text(d?.templateName ?? s.wfTitle),
        content: SizedBox(
          width: 560,
          child: _error != null
              ? Text(_error!, style: const TextStyle(color: AppTheme.error))
              : d == null
                  ? const SizedBox(height: 80, child: Center(child: CircularProgressIndicator()))
                  : SingleChildScrollView(child: _body(d, s)),
        ),
        actions: [
          if (d != null && d.canCancel)
            TextButton(onPressed: _busy ? null : _cancel, child: Text(s.wfCancelRequest, style: const TextStyle(color: AppTheme.error))),
          if (d != null && d.canRetry) FilledButton(onPressed: _busy ? null : _retry, child: Text(s.wfRetryAction)),
          if (d != null && d.canResubmit) FilledButton(onPressed: _busy ? null : _resubmit, child: Text(s.wfResubmit)),
          if (d != null && d.canAct) ...[
            OutlinedButton(onPressed: _busy ? null : () => _act('request-info', s.wfRequestInfo, noteRequired: true), child: Text(s.wfRequestInfo)),
            OutlinedButton(onPressed: _busy ? null : () => _act('reject', s.wfReject), child: Text(s.wfReject)),
            FilledButton(onPressed: _busy ? null : () => _act('approve', s.wfApprove), child: Text(s.wfApprove)),
          ],
          TextButton(onPressed: () => Navigator.pop(context, _changed), child: Text(s.close)),
        ],
      ),
    );
  }

  Widget _body(WorkflowDetail d, AppLocalizations s) {
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
        StatusBadge(label: workflowStatusLabel(s, d.status), color: workflowStatusColor(d.status)),
        Text('${d.requesterName} · ${workflowDateTime(d.createdAt)}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
      ]),
      const SizedBox(height: 12),
      for (final f in d.fields.where((f) => f.type != 'FILE'))
        Padding(
          padding: const EdgeInsets.only(bottom: 8),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(f.label, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            Text(workflowValueText(s, f, d.values, d.valueLabels), style: const TextStyle(fontSize: 14)),
          ]),
        ),
      if (d.files.isNotEmpty) ...[
        Text(s.wfFiles, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
        const SizedBox(height: 4),
        Wrap(spacing: 8, runSpacing: 6, children: [
          for (final x in d.files)
            ActionChip(
              avatar: Icon(x.contentType.startsWith('image/') ? Icons.image_outlined : Icons.description_outlined, size: 16),
              label: Text(x.fileName, overflow: TextOverflow.ellipsis),
              onPressed: () => downloadDocument(context, () => _repo.fileLink(x.id)),
            ),
        ]),
        const SizedBox(height: 8),
      ],
      const Divider(height: 24),
      Text(s.wfPath, style: const TextStyle(fontWeight: FontWeight.w700)),
      const SizedBox(height: 6),
      for (var i = 0; i < d.steps.length; i++) _stepRow(d.steps[i], i, s),
      if (d.actions.isNotEmpty) ...[
        const Divider(height: 24),
        Text(s.wfHistory, style: const TextStyle(fontWeight: FontWeight.w700)),
        const SizedBox(height: 6),
        for (final a in d.actions)
          Padding(
            padding: const EdgeInsets.only(bottom: 6),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text('${workflowActionLabel(s, a.action)} · ${a.actorName} · ${workflowDateTime(a.at)}', style: const TextStyle(fontSize: 13)),
              if (a.note != null)
                Text(a.action == 'ACTION_FAILED' ? serverKeyMsg(a.note!) : a.note!,
                    style: TextStyle(fontSize: 12, color: a.action == 'ACTION_FAILED' ? AppTheme.error : AppTheme.textSecondary)),
            ]),
          ),
      ],
    ]);
  }

  Widget _stepRow(WorkflowStepView st, int i, AppLocalizations s) {
    var (icon, color) = switch (st.state) {
      'DONE' => (Icons.check_circle, AppTheme.secondary),
      'CURRENT' => (Icons.radio_button_checked, AppTheme.primary),
      'REJECTED' => (Icons.cancel, AppTheme.error),
      'FAILED' => (Icons.error, AppTheme.error),
      'CANCELLED' => (Icons.block, AppTheme.textMuted),
      _ => (Icons.radio_button_unchecked, AppTheme.textMuted),
    };
    if (st.type == 'ACTION' && st.state == 'DONE') icon = Icons.bolt;
    return Padding(
      padding: const EdgeInsets.only(bottom: 6),
      child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Icon(icon, size: 18, color: color),
        const SizedBox(width: 8),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('${i + 1}. ${st.name}', style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600)),
            if (st.type == 'ACTION') Text(workflowActionKindLabel(s, st.action), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            if (st.approvers.isNotEmpty && st.state != 'WAITING')
              Text(st.approvers.join(', '), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
          ]),
        ),
      ]),
    );
  }
}
