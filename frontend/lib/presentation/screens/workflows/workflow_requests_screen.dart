import 'dart:async';

import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/workflow_utils.dart';
import '../../../data/models/workflow.dart';
import '../../../data/repositories/workflow_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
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
  final _searchCtrl = TextEditingController();
  Timer? _debounce;
  String? _status;
  int? _templateId;
  List<WorkflowTemplate> _templates = [];

  bool get _canSubmit => AuthService.instance.currentUser?.can('WORKFLOW_SUBMIT') ?? false;
  bool get _canManage => AuthService.instance.currentUser?.can('WORKFLOW_VIEW') ?? false;

  @override
  void initState() {
    super.initState();
    _scope = _canSubmit ? 'mine' : 'pending';
    _load(firstOpen: true);
    _loadTemplates();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _loadTemplates() async {
    try {
      final t = await _repo.getTemplates(forSubmit: !_canManage);
      if (mounted) setState(() => _templates = t);
    } catch (_) {}
  }

  void _onFilterChanged() {
    _page = 0;
    _load();
  }

  /// [firstOpen]: người duyệt chưa gửi đơn nào mà có đơn chờ duyệt thì mở thẳng tab "Chờ tôi duyệt".
  Future<void> _load({bool firstOpen = false}) async {
    try {
      var d = await _repo.getRequests(scope: _scope, status: _scope == 'pending' ? null : _status, templateId: _templateId, keyword: _searchCtrl.text.trim(), page: _page, size: _size);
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
    setState(() { _scope = scope; _page = 0; _data = null; if (scope == 'pending') _status = null; });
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
        child: LayoutBuilder(builder: (context, c) {
          final search = SearchTextField(
            controller: _searchCtrl,
            hint: s.wfSearchHint,
            onChanged: (_) {
              setState(() {});
              _debounce?.cancel();
              _debounce = Timer(const Duration(milliseconds: 350), _onFilterChanged);
            },
            onClear: () { setState(() {}); _onFilterChanged(); },
          );
          final scope = AppDropdown<String>(
            value: _scope,
            label: s.wfFilterScope,
            items: [
              if (_canSubmit) DropdownMenuItem(value: 'mine', child: Text(s.wfTabMine)),
              DropdownMenuItem(value: 'pending', child: Text(s.wfTabPending)),
              if (_canManage) DropdownMenuItem(value: 'all', child: Text(s.wfTabAll)),
            ],
            onChanged: (v) { if (v != null) _setScope(v); },
          );
          final create = _canSubmit
              ? FilledButton.icon(onPressed: _create, icon: const Icon(Icons.add, size: 18), label: Text(s.wfCreate))
              : null;
          final status = AppDropdown<String?>(
            value: _status,
            label: s.wfFilterStatus,
            items: [
              DropdownMenuItem(value: null, child: Text(s.wfFilterAll)),
              for (final v in const ['PENDING', 'NEEDS_INFO', 'APPROVED', 'REJECTED', 'CANCELLED', 'ACTION_FAILED'])
                DropdownMenuItem(value: v, child: Text(workflowStatusLabel(s, v))),
            ],
            onChanged: (v) { setState(() => _status = v); _onFilterChanged(); },
          );
          final template = AppDropdown<int?>(
            value: _templates.any((t) => t.id == _templateId) ? _templateId : null,
            label: s.wfFilterTemplate,
            items: [
              DropdownMenuItem(value: null, child: Text(s.wfFilterAll)),
              for (final t in _templates) DropdownMenuItem(value: t.id, child: Text(t.name, overflow: TextOverflow.ellipsis)),
            ],
            onChanged: (v) { setState(() => _templateId = v); _onFilterChanged(); },
          );
          final showStatus = _scope != 'pending';
          if (c.maxWidth < 600) {
            return Column(children: [
              search,
              const SizedBox(height: 8),
              Row(children: [
                Expanded(child: scope),
                if (showStatus) ...[const SizedBox(width: 8), Expanded(child: status)],
              ]),
              const SizedBox(height: 8),
              Row(children: [
                Expanded(child: template),
                if (create != null) ...[const SizedBox(width: 8), create],
              ]),
            ]);
          }
          return Row(children: [
            Expanded(flex: 3, child: search),
            const SizedBox(width: 8),
            Expanded(flex: 2, child: scope),
            if (showStatus) ...[const SizedBox(width: 8), Expanded(flex: 2, child: status)],
            const SizedBox(width: 8),
            Expanded(flex: 2, child: template),
            if (create != null) ...[const SizedBox(width: 8), create],
          ]);
        }),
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
