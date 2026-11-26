import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'package:flutter/material.dart';

import '../../../core/wh_perm_labels.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_ui.dart';

/// Thêm / sửa vai trò: tên, mô tả, quyền của Kho + quyền hệ thống. Quyền của module khác mà vai trò đang có được giữ nguyên khi lưu.
class RoleDialog extends StatefulWidget {
  final Map<String, dynamic>? role;
  final bool readOnly;
  const RoleDialog({super.key, this.role, this.readOnly = false});

  @override
  State<RoleDialog> createState() => _RoleDialogState();
}

class _RoleDialogState extends State<RoleDialog> {
  final _name = TextEditingController();
  final _desc = TextEditingController();
  final Set<String> _codes = {};
  bool _saving = false;

  bool get _editing => widget.role != null;
  bool get _protected => widget.role?.flag('default') ?? false;

  @override
  void initState() {
    super.initState();
    final r = widget.role;
    if (r != null) {
      _name.text = r.text('name');
      _desc.text = r.text('description');
      _codes.addAll([for (final c in (r['permissionCodes'] as List? ?? const [])) '$c']);
    }
  }

  @override
  void dispose() {
    _name.dispose();
    _desc.dispose();
    super.dispose();
  }

  /// Quyền Xem là điều kiện của mọi quyền khác trong nhóm Kho: cấp quyền khác thì tự thêm Xem; bỏ Xem thì bỏ cả các quyền còn lại.
  void _toggle(String code, bool on) {
    final warehouse = whPermGroups.first.$2;
    if (on) {
      _codes.add(code);
      if (warehouse.contains(code)) _codes.add('WAREHOUSE_VIEW');
    } else {
      _codes.remove(code);
      if (code == 'WAREHOUSE_VIEW') _codes.removeAll(warehouse);
    }
  }

  Future<void> _save() async {
    final s = WarehouseLocalizations.of(context);
    if (_name.text.trim().isEmpty) { whToast(context, s.whRoleNameRequired); return; }
    setState(() => _saving = true);
    try {
      final body = {
        'name': _name.text.trim(),
        'description': _desc.text.trim(),
        'permissions': _codes.toList(),
        'roleViewAllCompany': widget.role?['roleViewAllCompany'] ?? true,
        'roleViewDepartmentId': widget.role?['roleViewDepartmentId'],
      };
      if (_editing) {
        await ApiService.instance.dio.put('/roles/${widget.role!['id']}', data: body);
      } else {
        await ApiService.instance.dio.post('/roles', data: body);
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) { setState(() => _saving = false); whError(context, e); }
    }
  }

  Future<void> _delete() async {
    final s = WarehouseLocalizations.of(context);
    if (!await confirmDialog(context, message: s.whRoleDeleteConfirm)) return;
    setState(() => _saving = true);
    try {
      await ApiService.instance.dio.delete('/roles/${widget.role!['id']}');
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) { setState(() => _saving = false); whError(context, e); }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    final ro = widget.readOnly;
    return WhDialog(
      title: _editing ? s.whRoleEditTitle : s.whRoleNewTitle,
      actions: [
        if (_editing && !ro && !_protected) TextButton(onPressed: _saving ? null : _delete, child: Text(core.delete)),
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(ro ? s.whClose : core.cancel)),
        if (!ro) FilledButton(onPressed: _saving ? null : _save, child: Text(core.save)),
      ],
      child: FormColumn(children: [
        TextField(controller: _name, enabled: !ro, maxLength: 100, decoration: InputDecoration(labelText: s.whRoleName, counterText: '')),
        TextField(controller: _desc, enabled: !ro, maxLength: 255, decoration: InputDecoration(labelText: s.whRoleDesc, counterText: '')),
        for (final g in whPermGroups) ...[
          Text(whPermGroupLabel(s, g.$1), style: const TextStyle(fontWeight: FontWeight.w600)),
          for (final code in g.$2)
            CheckboxListTile(
              dense: true,
              contentPadding: EdgeInsets.zero,
              controlAffinity: ListTileControlAffinity.leading,
              value: _codes.contains(code),
              title: Text(whPermLabel(s, code), style: const TextStyle(fontSize: 13)),
              onChanged: ro ? null : (v) => setState(() => _toggle(code, v == true)),
            ),
        ],
      ]),
    );
  }
}
