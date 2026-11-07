import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../data/models/workflow.dart';
import '../../../data/repositories/workflow_repository.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'workflow_template_dialog.dart';

/// Quản lý mẫu đơn và quy trình duyệt do công ty tự dựng (quyền WORKFLOW_MANAGE).
class WorkflowTemplatesScreen extends StatefulWidget {
  const WorkflowTemplatesScreen({super.key});

  @override
  State<WorkflowTemplatesScreen> createState() => _WorkflowTemplatesScreenState();
}

class _WorkflowTemplatesScreenState extends State<WorkflowTemplatesScreen> {
  final _repo = WorkflowRepository();
  List<WorkflowTemplate>? _items;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final l = await _repo.getTemplates();
      if (mounted) setState(() { _items = l; _error = null; });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _open([WorkflowTemplate? t]) async {
    final ok = await showInstantDialog<bool>(context, (ctx) => WorkflowTemplateDialog(template: t), barrierDismissible: false);
    if (ok == true) _load();
  }

  Future<void> _delete(WorkflowTemplate t) async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.wfDeleteTemplateConfirm(t.name), confirmLabel: s.delete)) return;
    try {
      await _repo.deleteTemplate(t.id!);
      _load();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_error != null) return Center(child: Text(_error!, style: const TextStyle(color: AppTheme.error)));
    final items = _items;
    if (items == null) return const Center(child: CircularProgressIndicator());
    return ListView(padding: const EdgeInsets.all(16), children: [
      Align(
        alignment: Alignment.centerLeft,
        child: FilledButton.icon(onPressed: () => _open(), icon: const Icon(Icons.add, size: 18), label: Text(s.wfAddTemplate)),
      ),
      const SizedBox(height: 12),
      if (items.isEmpty) EmptyState(icon: Icons.account_tree_outlined, message: s.wfTemplatesEmpty),
      for (final t in items)
        Card(
          margin: const EdgeInsets.only(bottom: 8),
          child: ListTile(
            onTap: () => _open(t),
            title: Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
              Text(t.name, style: const TextStyle(fontWeight: FontWeight.w700)),
              if (!t.active) StatusBadge(label: s.wfTplInactive, color: AppTheme.textMuted),
            ]),
            subtitle: Text([
              if (t.description != null) t.description!,
              '${s.wfFieldsCount(t.fields.length)} · ${s.wfStepsCount(t.steps.length)}',
            ].join('\n')),
            isThreeLine: t.description != null,
            trailing: IconButton(icon: const Icon(Icons.delete_outline, color: AppTheme.error), onPressed: () => _delete(t)),
          ),
        ),
    ]);
  }
}
