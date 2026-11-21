import '../../widgets/allowed_ips_field.dart';
import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import 'package:bosskin_core/data/services/position_service.dart';
import '../../widgets/department_picker_field.dart';
import '../../widgets/location_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'package:bosskin_core/presentation/widgets/permission_guard.dart';
import 'package:bosskin_core/data/services/auth_service.dart';

part 'department_screen_tile.dart';
part 'department_screen_dialogs.dart';

class DepartmentScreen extends StatefulWidget {
  const DepartmentScreen({super.key});

  @override
  State<DepartmentScreen> createState() => _DepartmentScreenState();
}

class _DepartmentScreenState extends State<DepartmentScreen> {
  List<DepartmentNode> _tree = [];
  List<DepartmentFlat> _flat = [];
  bool _allowRootCreate = true;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final results = await Future.wait([
        DepartmentService.instance.getTree(),
        DepartmentService.instance.getFlat(),
        DepartmentService.instance.getFlat(permission: 'ROLE_MANAGE'),
      ]);
      final scoped = results[1] as List<DepartmentFlat>;
      final full = results[2] as List<DepartmentFlat>;
      setState(() {
        _tree = results[0] as List<DepartmentNode>;
        _flat = scoped;
        _allowRootCreate = scoped.length >= full.length;
        _loading = false;
      });
    } catch (e) {
      setState(() {
        _error = serverMsg(e);
        _loading = false;
      });
    }
  }

  void _showForm({DepartmentNode? node, int? parentId}) {
    showInstantDialog(
      context,
      (_) => _DepartmentFormDialog(
        node: node,
        defaultParentId: parentId,
        flatList: _flat,
        allowRootCreate: _allowRootCreate,
        onSaved: _load,
      ),
    );
  }

  Future<void> _delete(DepartmentNode node) async {
    final s = AppLocalizations.of(context);
    final ok = await showInstantDialog<bool>(
      context,
      (ctx) => AlertDialog(
        title: Text(s.deleteDepartmentTitle),
        content: Text(s.deleteDepartmentPrompt(node.name)),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(s.cancel)),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: Colors.red),
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(s.delete),
          ),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await DepartmentService.instance.delete(node.id);
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: Colors.red),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 0),
          child: Row(
            children: [
              const Spacer(),
              PermissionGuard(
                permission: 'POSITION_MANAGE',
                child: Padding(
                  padding: const EdgeInsets.only(right: 8),
                  child: OutlinedButton.icon(
                    onPressed: () => showInstantDialog(context, (_) => const _PositionManagerDialog()),
                    icon: const Icon(Icons.work_outline, size: 18),
                    label: Text(s.commonPositions),
                  ),
                ),
              ),
              PermissionGuard(
                permission: 'DEPARTMENT_MANAGE',
                child: FilledButton.icon(
                  onPressed: () => _showForm(),
                  icon: const Icon(Icons.add, size: 18),
                  label: Text(s.addDepartment),
                ),
              ),
            ],
          ),
        ),
        Expanded(
          child: _loading
              ? const Center(child: CircularProgressIndicator())
              : _error != null
                  ? Center(
                      child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Text(_error!,
                            style: const TextStyle(color: Colors.red)),
                        const SizedBox(height: 12),
                        OutlinedButton(onPressed: _load, child: Text(s.retry)),
                      ],
                    ))
                  : _tree.isEmpty
                      ? _emptyState()
                      : RefreshIndicator(
                          onRefresh: _load,
                          child: ListView(
                            padding: const EdgeInsets.all(16),
                            children: _tree
                                .map((n) => _DepartmentTile(
                                      node: n,
                                      onAdd: (parentId) =>
                                          _showForm(parentId: parentId),
                                      onEdit: (n) => _showForm(node: n),
                                      onDelete: _delete,
                                    ))
                                .toList(),
                          ),
                        ),
        ),
      ],
    );
  }

  Widget _emptyState() {
    final s = AppLocalizations.of(context);
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(Icons.account_tree_outlined, size: 64, color: AppTheme.textMuted),
          const SizedBox(height: 16),
          Text(s.noDepartmentsYet,
              style: TextStyle(color: AppTheme.textSecondary, fontSize: 16)),
          const SizedBox(height: 12),
          FilledButton.icon(
            onPressed: () => _showForm(),
            icon: const Icon(Icons.add),
            label: Text(s.createFirstDepartment),
          ),
        ],
      ),
    );
  }
}

// ── Tree tile (đệ quy) ──────────────────────────────────────────────────────
