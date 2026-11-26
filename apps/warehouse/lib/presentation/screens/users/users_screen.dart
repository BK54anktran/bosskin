import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:flutter/material.dart';

import '../../../core/wh_permissions.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';
import 'user_dialog.dart';

/// Quản lý tài khoản: danh sách người dùng của công ty, thêm tài khoản, gán vai trò, khoá / mở, đặt lại mật khẩu, gỡ 2FA. Dùng API người dùng của lõi (`/api/v1/users`).
class UsersScreen extends StatefulWidget {
  const UsersScreen({super.key});

  @override
  State<UsersScreen> createState() => _UsersScreenState();
}

class _UsersScreenState extends State<UsersScreen> {
  List<Map<String, dynamic>> _rows = [];
  List<Map<String, dynamic>> _roles = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final dio = ApiService.instance.dio;
      final res = await Future.wait([dio.get('/users'), dio.get('/roles')]);
      if (!mounted) return;
      setState(() {
        _rows = [for (final e in res[0].data as List) Map<String, dynamic>.from(e as Map)];
        _roles = [for (final e in res[1].data as List) Map<String, dynamic>.from(e as Map)];
        _loading = false;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  Future<void> _open([Map<String, dynamic>? user]) async {
    final ok = await showInstantDialog<bool>(context, (_) => UserDialog(user: user, roles: _roles));
    if (ok == true) {
      _load();
      if (mounted) whToast(context, WarehouseLocalizations.of(context).whSaved);
    }
  }

  String _roleNames(Map<String, dynamic> u) => [for (final r in (u['roles'] as List? ?? const [])) '${(r as Map)['name']}'].join(', ');

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final statusChip = (Map<String, dynamic> u) => u.flag('enabled') ? WhChip(s.whUserEnabled, AppTheme.accent) : WhChip(s.whUserDisabled, AppTheme.textMuted);
    return WhShell(
      title: s.whNavUsers,
      selected: WhNav.users,
      body: Column(children: [
        WhToolbar(children: [
          if (WhPerm.can('USER_MANAGE')) FilledButton.icon(onPressed: () => _open(), icon: const Icon(Icons.add, size: 18), label: Text(s.whUserAdd)),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whUsersEmpty, onRetry: _load, onTap: _open,
            columns: [
              WhCol(s.whUserEmail, (r) => Text(r.text('email'), style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis), flex: 3),
              WhCol(s.whUserName, (r) => Text(r.text('fullName'), overflow: TextOverflow.ellipsis), flex: 2),
              WhCol(s.whUserRoles, (r) => Text(_roleNames(r), overflow: TextOverflow.ellipsis), flex: 3),
              WhCol(s.whUser2fa, (r) => r.flag('totpEnabled') ? Icon(Icons.verified_user_outlined, size: 18, color: AppTheme.accent) : const SizedBox.shrink(), flex: .8),
              WhCol(s.whUserStatus, statusChip, flex: 1.2),
            ],
            card: (ctx, r) => Row(children: [
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(r.text('email'), style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis),
                Text(_roleNames(r), maxLines: 2, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ])),
              statusChip(r),
            ]),
          ),
        ),
      ]),
    );
  }
}
