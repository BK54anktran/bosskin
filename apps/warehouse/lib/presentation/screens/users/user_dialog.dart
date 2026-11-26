import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_ui.dart';

/// Thêm / sửa tài khoản: email + mật khẩu ban đầu (khi thêm), vai trò, khoá / mở, đặt lại mật khẩu, gỡ 2FA.
class UserDialog extends StatefulWidget {
  final Map<String, dynamic>? user;
  final List<Map<String, dynamic>> roles;
  const UserDialog({super.key, this.user, required this.roles});

  @override
  State<UserDialog> createState() => _UserDialogState();
}

class _UserDialogState extends State<UserDialog> {
  final _email = TextEditingController();
  final _password = TextEditingController();
  final Set<int> _roleIds = {};
  bool _enabled = true;
  bool _saving = false;

  bool get _editing => widget.user != null;
  int? get _id => (widget.user?['id'] as num?)?.toInt();

  @override
  void initState() {
    super.initState();
    final u = widget.user;
    if (u != null) {
      _email.text = u.text('email');
      _enabled = u.flag('enabled');
      for (final r in (u['roles'] as List? ?? const [])) {
        final id = ((r as Map)['id'] as num?)?.toInt();
        if (id != null) _roleIds.add(id);
      }
    }
  }

  @override
  void dispose() {
    _email.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    final s = WarehouseLocalizations.of(context);
    final dio = ApiService.instance.dio;
    if (!_editing && (_email.text.trim().isEmpty || _password.text.isEmpty)) { whToast(context, s.whUserFieldsRequired); return; }
    setState(() => _saving = true);
    try {
      if (_editing) {
        await dio.put('/users/$_id/roles', data: {'roleIds': _roleIds.toList()});
        if (_enabled != widget.user!.flag('enabled')) await dio.patch('/users/$_id/enabled', data: {'enabled': _enabled});
      } else {
        await dio.post('/users', data: {'email': _email.text.trim(), 'password': _password.text, 'roleIds': _roleIds.toList()});
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) { setState(() => _saving = false); whError(context, e); }
    }
  }

  Future<void> _reset() async {
    final s = WarehouseLocalizations.of(context);
    if (!await confirmDialog(context, message: s.whUserResetConfirm)) return;
    setState(() => _saving = true);
    try {
      final r = await ApiService.instance.dio.post('/users/$_id/reset-password');
      final pw = '${(r.data as Map)['password']}';
      if (!mounted) return;
      setState(() => _saving = false);
      await showDialog<void>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text(s.whUserResetPassword),
          content: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(s.whUserTempPassword),
            const SizedBox(height: 8),
            SelectableText(pw, style: const TextStyle(fontFamily: 'monospace', fontSize: 16, fontWeight: FontWeight.w600)),
            const SizedBox(height: 8),
            Text(s.whUserMustChange, style: const TextStyle(fontSize: 12)),
          ]),
          actions: [
            TextButton(onPressed: () => Clipboard.setData(ClipboardData(text: pw)), child: Text(s.whCopy)),
            FilledButton(onPressed: () => Navigator.pop(ctx), child: Text(s.whClose)),
          ],
        ),
      );
    } catch (e) {
      if (mounted) { setState(() => _saving = false); whError(context, e); }
    }
  }

  Future<void> _remove2fa() async {
    final s = WarehouseLocalizations.of(context);
    if (!await confirmDialog(context, message: s.whUserRemove2faConfirm)) return;
    setState(() => _saving = true);
    try {
      await ApiService.instance.dio.delete('/users/$_id/2fa');
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) { setState(() => _saving = false); whError(context, e); }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    return WhDialog(
      title: _editing ? s.whUserEditTitle : s.whUserNewTitle,
      width: 520,
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(core.cancel)),
        FilledButton(onPressed: _saving ? null : _save, child: Text(core.save)),
      ],
      child: FormColumn(children: [
        TextField(controller: _email, enabled: !_editing, decoration: InputDecoration(labelText: s.whUserEmail)),
        if (!_editing) TextField(controller: _password, obscureText: true, decoration: InputDecoration(labelText: s.whUserInitialPassword)),
        if (!_editing) Text(s.whUserMustChange, style: const TextStyle(fontSize: 12)),
        Text(s.whUserRoles, style: const TextStyle(fontWeight: FontWeight.w600)),
        for (final r in widget.roles)
          CheckboxListTile(
            dense: true,
            contentPadding: EdgeInsets.zero,
            controlAffinity: ListTileControlAffinity.leading,
            value: _roleIds.contains((r['id'] as num).toInt()),
            title: Text('${r['name']}'),
            onChanged: (v) => setState(() => v == true ? _roleIds.add((r['id'] as num).toInt()) : _roleIds.remove((r['id'] as num).toInt())),
          ),
        if (_editing) SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.whUserDisabledToggle), value: !_enabled, onChanged: (v) => setState(() => _enabled = !v)),
        if (_editing) Wrap(spacing: 8, runSpacing: 8, children: [
          OutlinedButton(onPressed: _saving ? null : _reset, child: Text(s.whUserResetPassword)),
          if (widget.user!.flag('totpEnabled')) OutlinedButton(onPressed: _saving ? null : _remove2fa, child: Text(s.whUserRemove2fa)),
        ]),
      ]),
    );
  }
}
