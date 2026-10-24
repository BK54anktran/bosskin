import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/utils/dialog_utils.dart';
import '../../../core/utils/error_utils.dart';
import '../../../core/utils/workflow_utils.dart';
import '../../../data/models/workflow.dart';
import '../../../data/repositories/workflow_repository.dart';
import '../../../data/services/auth_service.dart';
import '../../widgets/empty_state.dart';
import '../../widgets/pagination_bar.dart';
import '../../widgets/status_badge.dart';
import 'workflow_detail_dialog.dart';
import 'workflow_form_dialog.dart';

/// Đơn theo quy trình tự tạo: đơn của tôi, chờ tôi duyệt, tất cả đơn (WORKFLOW_MANAGE) + tạo đơn mới.
class WorkflowRequestsScreen extends StatefulWidget {
  const WorkflowRequestsScreen({super.key});

  @override
  State<WorkflowRequestsScreen> createState() => _WorkflowRequestsScreenState();
}

class _WorkflowRequestsScreenState extends State<WorkflowRequestsScreen> {
  final _repo = WorkflowRepository();
  late String _scope;
  WorkflowPage? _data;
  String? _error;
  int _page = 0;
  int _size = 20;

  bool get _canSubmit => AuthService.instance.currentUser?.can('WORKFLOW_SUBMIT') ?? false;
  bool get _canManage => AuthService.instance.currentUser?.can('WORKFLOW_MANAGE') ?? false;

  @override
  void initState() {
    super.initState();
    _scope = _canSubmit ? 'mine' : 'pending';
    _load(firstOpen: true);
  }

  /// [firstOpen]: người duyệt chưa gửi đơn nào mà có đơn chờ duyệt thì mở thẳng tab "Chờ tôi duyệt".
  Future<void> _load({bool firstOpen = false}) async {
    try {
      var d = await _repo.getRequests(scope: _scope, page: _page, size: _size);
      if (firstOpen && _scope == 'mine' && d.total == 0) {
        final p = await _repo.getRequests(scope: 'pending', page: 0, size: _size);
        if (p.total > 0) {
          d = p;
          _scope = 'pending';
        }
      }
      if (mounted) setState(() { _data = d; _error = null; });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  void _setScope(String scope) {
    setState(() { _scope = scope; _page = 0; _data = null; });
    _load();
  }

  Future<void> _create() async {
    final s = AppLocalizations.of(context);
    List<WorkflowTemplate> templates;
    try {
      templates = await _repo.getTemplates(forSubmit: true);
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
      return;
    }
    if (!mounted) return;
    if (templates.isEmpty) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s.wfNoTemplates)));
      return;
    }
    final t = await showInstantDialog<WorkflowTemplate>(
      context,
      (ctx) => SimpleDialog(
        title: Text(s.wfPickTemplate),
        children: [
          for (final x in templates)
            SimpleDialogOption(
              onPressed: () => Navigator.pop(ctx, x),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(x.name, style: const TextStyle(fontWeight: FontWeight.w600)),
                if (x.description != null) Text(x.description!, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ]),
            ),
        ],
      ),
    );
    if (t == null || !mounted) return;
    final ok = await showInstantDialog<bool>(
      context,
      (ctx) => WorkflowFormDialog(templateId: t.id, title: t.name, fields: t.fields),
      barrierDismissible: false,
    );
    if (ok == true) {
      _scope = 'mine';
      _page = 0;
      _load();
    }
  }

  Future<void> _open(WorkflowSummary r) async {
    final changed = await showInstantDialog<bool>(context, (ctx) => WorkflowDetailDialog(requestId: r.id));
    if (changed == true) _load();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final data = _data;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
        child: Wrap(spacing: 8, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
          if (_canSubmit) ChoiceChip(label: Text(s.wfTabMine), selected: _scope == 'mine', onSelected: (_) => _setScope('mine')),
          ChoiceChip(label: Text(s.wfTabPending), selected: _scope == 'pending', onSelected: (_) => _setScope('pending')),
          if (_canManage) ChoiceChip(label: Text(s.wfTabAll), selected: _scope == 'all', onSelected: (_) => _setScope('all')),
          if (_canSubmit) FilledButton.icon(onPressed: _create, icon: const Icon(Icons.add, size: 18), label: Text(s.wfCreate)),
        ]),
      ),
      Expanded(
        child: _error != null
            ? Center(child: Text(_error!, style: const TextStyle(color: AppTheme.error)))
            : data == null
                ? const Center(child: CircularProgressIndicator())
                : data.items.isEmpty
                    ? EmptyState(
                        icon: Icons.assignment_turned_in_outlined,
                        message: switch (_scope) { 'pending' => s.wfEmptyPending, 'all' => s.wfEmptyAll, _ => s.wfEmptyMine })
                    : RefreshIndicator(
                        onRefresh: _load,
                        child: ListView(padding: const EdgeInsets.all(16), children: [for (final r in data.items) _card(r, s)]),
                      ),
      ),
      if (data != null && data.total > 0)
        PaginationBar(
          total: data.total,
          page: _page,
          pageSize: _size,
          onPageSizeChanged: (v) { _size = v; _page = 0; _load(); },
          onPrev: _page > 0 ? () { _page--; _load(); } : null,
          onNext: (_page + 1) * _size < data.total ? () { _page++; _load(); } : null,
        ),
    ]);
  }

  Widget _card(WorkflowSummary r, AppLocalizations s) {
    final mine = _scope == 'mine';
    return Card(
      margin: const EdgeInsets.only(bottom: 8),
      child: ListTile(
        onTap: () => _open(r),
        title: Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
          Text(r.templateName, style: const TextStyle(fontWeight: FontWeight.w700)),
          StatusBadge(label: workflowStatusLabel(s, r.status), color: workflowStatusColor(r.status)),
        ]),
        subtitle: Text([
          if (!mine) r.requesterName,
          if (r.status == 'PENDING' && r.currentStepName != null) s.wfStepOf(r.currentStep + 1, r.stepCount, r.currentStepName!),
          workflowDateTime(r.createdAt),
        ].join(' · ')),
        trailing: const Icon(Icons.chevron_right),
      ),
    );
  }
}
