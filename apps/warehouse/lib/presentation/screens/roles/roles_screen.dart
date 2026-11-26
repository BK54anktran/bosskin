import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:flutter/material.dart';

import '../../../core/wh_permissions.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';
import 'role_dialog.dart';

/// Phân quyền: danh sách vai trò của công ty, thêm / sửa / xoá, chọn quyền của Kho. Dùng API vai trò của lõi (`/api/v1/roles`).
class RolesScreen extends StatefulWidget {
  const RolesScreen({super.key});

  @override
  State<RolesScreen> createState() => _RolesScreenState();
}

class _RolesScreenState extends State<RolesScreen> {
  List<Map<String, dynamic>> _rows = [];
  bool _loading = true;
  String? _error;

  bool get _canManage => WhPerm.can('ROLE_MANAGE');

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final r = await ApiService.instance.dio.get('/roles');
      if (!mounted) return;
      setState(() { _rows = [for (final e in r.data as List) Map<String, dynamic>.from(e as Map)]; _loading = false; });
    } catch (e) {
      if (!mounted) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  Future<void> _open([Map<String, dynamic>? role]) async {
    final ok = await showInstantDialog<bool>(context, (_) => RoleDialog(role: role, readOnly: !_canManage || (role?.flag('system') ?? false)));
    if (ok == true) {
      _load();
      if (mounted) whToast(context, WarehouseLocalizations.of(context).whSaved);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    return WhShell(
      title: s.whNavRoles,
      selected: WhNav.roles,
      body: Column(children: [
        WhToolbar(children: [
          if (_canManage) FilledButton.icon(onPressed: () => _open(), icon: const Icon(Icons.add, size: 18), label: Text(s.whRoleAdd)),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whRolesEmpty, onRetry: _load, onTap: _open,
            columns: [
              WhCol(s.whRoleName, (r) => Text(r.text('name'), style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis), flex: 2),
              WhCol(s.whRoleDesc, (r) => Text(r.text('description'), overflow: TextOverflow.ellipsis), flex: 4),
              WhCol(s.whRolePermCount, (r) => Text('${(r['permissionCodes'] as List?)?.length ?? 0}'), flex: 1),
              WhCol('', (r) => r.flag('system') ? WhChip(s.whRoleSystem, AppTheme.textSecondary) : (r.flag('default') ? WhChip(s.whRoleDefault, AppTheme.accent) : const SizedBox.shrink()), flex: 1.2),
            ],
            card: (ctx, r) => Row(children: [
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(r.text('name'), style: const TextStyle(fontWeight: FontWeight.w600)),
                Text(r.text('description'), maxLines: 2, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ])),
              if (r.flag('system')) WhChip(s.whRoleSystem, AppTheme.textSecondary) else if (r.flag('default')) WhChip(s.whRoleDefault, AppTheme.accent),
            ]),
          ),
        ),
      ]),
    );
  }
}
