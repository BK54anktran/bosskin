import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:flutter/material.dart';

import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_ui.dart';

/// Hộp thêm / sửa kho: mã, tên, địa chỉ, loại, ghi chú, ngừng dùng và chọn người được gán kho.
class WarehouseDialog extends StatefulWidget {
  final int? warehouseId;
  final List<Map<String, dynamic>> types;
  const WarehouseDialog({super.key, this.warehouseId, required this.types});

  @override
  State<WarehouseDialog> createState() => _WarehouseDialogState();
}

class _WarehouseDialogState extends State<WarehouseDialog> {
  final _code = TextEditingController(), _name = TextEditingController(), _address = TextEditingController(), _note = TextEditingController(), _userSearch = TextEditingController();
  int? _typeId;
  bool _active = true, _loading = true, _saving = false;
  List<Map<String, dynamic>> _users = [];
  final Set<int> _members = {};

  bool get _editing => widget.warehouseId != null;

  @override
  void initState() {
    super.initState();
    _init();
  }

  Future<void> _init() async {
    try {
      _users = [for (final e in await WhApi.get('/warehouses/user-options') as List) Map<String, dynamic>.from(e as Map)];
      if (_editing) {
        final w = Map<String, dynamic>.from(await WhApi.get('/warehouses/${widget.warehouseId}') as Map);
        _code.text = w.text('code'); _name.text = w.text('name'); _address.text = w.text('address'); _note.text = w.text('note');
        _typeId = w.integer('typeId'); _active = w.flag('active');
        for (final m in await WhApi.get('/warehouses/${widget.warehouseId}/members') as List) {
          _members.add(Map<String, dynamic>.from(m as Map).integer('userId')!);
        }
      }
      if (mounted) setState(() => _loading = false);
    } catch (e) {
      if (mounted) { whError(context, e); Navigator.pop(context); }
    }
  }

  Future<void> _save() async {
    final s = WarehouseLocalizations.of(context);
    if (_code.text.trim().isEmpty || _name.text.trim().isEmpty) { whToast(context, s.whRequiredFields); return; }
    setState(() => _saving = true);
    try {
      final body = {'code': _code.text.trim().toUpperCase(), 'name': _name.text.trim(), 'address': _address.text.trim().isEmpty ? null : _address.text.trim(),
        'typeId': _typeId, 'note': _note.text.trim().isEmpty ? null : _note.text.trim(), 'active': _active};
      final saved = Map<String, dynamic>.from((_editing ? await WhApi.put('/warehouses/${widget.warehouseId}', body: body) : await WhApi.post('/warehouses', body: body)) as Map);
      await WhApi.put('/warehouses/${saved.integer('id')}/members', body: {'userIds': _members.toList()});
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) { setState(() => _saving = false); whError(context, e); }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    final kw = _userSearch.text.trim().toLowerCase();
    final users = _users.where((u) => kw.isEmpty || u.text('email').toLowerCase().contains(kw) || u.text('name').toLowerCase().contains(kw)).toList();
    return WhDialog(
      title: _editing ? s.whWarehouseEditTitle : s.whWarehouseNewTitle,
      actions: [TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(core.cancel)), FilledButton(onPressed: _saving || _loading ? null : _save, child: Text(core.save))],
      child: _loading
          ? const Padding(padding: EdgeInsets.all(32), child: Center(child: CircularProgressIndicator()))
          : Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              const SizedBox(height: 8),
              LayoutBuilder(builder: (context, c) {
                final two = c.maxWidth > 480;
                final w = two ? (c.maxWidth - 16) / 2 : c.maxWidth;
                return Wrap(spacing: 16, runSpacing: 16, children: [
                  SizedBox(width: w, child: TextField(controller: _code, enabled: !_editing, decoration: InputDecoration(labelText: s.whFieldCode))),
                  SizedBox(width: w, child: TextField(controller: _name, decoration: InputDecoration(labelText: s.whFieldName))),
                  SizedBox(width: w, child: DropdownButtonFormField<int?>(
                    // ignore: deprecated_member_use
                    value: _typeId, isExpanded: true, decoration: InputDecoration(labelText: s.whFieldWarehouseType),
                    items: [DropdownMenuItem(value: null, child: Text(s.whNoType)), for (final t in widget.types.where((t) => t.flag('active') || t.integer('id') == _typeId)) DropdownMenuItem(value: t.integer('id'), child: Text(t.text('name')))],
                    onChanged: (v) => setState(() => _typeId = v),
                  )),
                  SizedBox(width: w, child: TextField(controller: _address, decoration: InputDecoration(labelText: s.whFieldAddress))),
                ]);
              }),
              whGap,
              TextField(controller: _note, maxLength: 255, decoration: InputDecoration(labelText: s.whFieldNote, counterText: '')),
              if (_editing) SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.whInactiveLabel), value: !_active, onChanged: (v) => setState(() => _active = !v)),
              whGap,
              Text(s.whMembersTitle, style: TextStyle(fontWeight: FontWeight.w600, color: AppTheme.accent)),
              const SizedBox(height: 8),
              TextField(controller: _userSearch, onChanged: (_) => setState(() {}), decoration: InputDecoration(hintText: s.whUserSearch, prefixIcon: const Icon(Icons.search, size: 18))),
              const SizedBox(height: 8),
              ConstrainedBox(
                constraints: const BoxConstraints(maxHeight: 220),
                child: Container(
                  decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(8)),
                  child: ListView(shrinkWrap: true, children: [
                    for (final u in users)
                      CheckboxListTile(
                        dense: true, controlAffinity: ListTileControlAffinity.leading,
                        title: Text(u.text('name').isEmpty ? u.text('email') : u.text('name')), subtitle: u.text('name').isEmpty ? null : Text(u.text('email')),
                        value: _members.contains(u.integer('id')),
                        onChanged: (v) => setState(() => v == true ? _members.add(u.integer('id')!) : _members.remove(u.integer('id'))),
                      ),
                  ]),
                ),
              ),
            ]),
    );
  }
}

/// Quản lý loại kho do công ty tự tạo: thêm, sửa tên, ngừng dùng.
class WarehouseTypesDialog extends StatefulWidget {
  const WarehouseTypesDialog({super.key});

  @override
  State<WarehouseTypesDialog> createState() => _WarehouseTypesDialogState();
}

class _WarehouseTypesDialogState extends State<WarehouseTypesDialog> {
  List<Map<String, dynamic>> _types = [];
  final _code = TextEditingController(), _name = TextEditingController();
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final t = await WhApi.get('/warehouse-types') as List;
      if (mounted) setState(() { _types = [for (final e in t) Map<String, dynamic>.from(e as Map)]; _loading = false; });
    } catch (e) {
      if (mounted) { whError(context, e); setState(() => _loading = false); }
    }
  }

  Future<void> _add() async {
    if (_code.text.trim().isEmpty || _name.text.trim().isEmpty) return;
    try {
      await WhApi.post('/warehouse-types', body: {'code': _code.text.trim().toUpperCase(), 'name': _name.text.trim(), 'active': true});
      _code.clear(); _name.clear();
      await _load();
      if (mounted) whToast(context, WarehouseLocalizations.of(context).whSaved);
    } catch (e) { if (mounted) whError(context, e); }
  }

  Future<void> _toggle(Map<String, dynamic> t) async {
    try {
      await WhApi.patch('/warehouse-types/${t.integer('id')}/active', body: {'active': !t.flag('active')});
      await _load();
    } catch (e) { if (mounted) whError(context, e); }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    return WhDialog(
      title: s.whTypesManage, width: 520,
      actions: [FilledButton(onPressed: () => Navigator.pop(context), child: Text(s.whClose))],
      child: _loading
          ? const Padding(padding: EdgeInsets.all(32), child: Center(child: CircularProgressIndicator()))
          : Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              const SizedBox(height: 8),
              for (final t in _types)
                ListTile(
                  dense: true, contentPadding: EdgeInsets.zero,
                  title: Text(t.text('name'), style: TextStyle(color: t.flag('active') ? null : AppTheme.textMuted)), subtitle: Text(t.text('code')),
                  trailing: TextButton(onPressed: () => _toggle(t), child: Text(t.flag('active') ? s.whDeactivate : s.whActivate)),
                ),
              whGap,
              Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                SizedBox(width: 130, child: TextField(controller: _code, decoration: InputDecoration(labelText: s.whTypeCode))),
                const SizedBox(width: 10),
                Expanded(child: TextField(controller: _name, decoration: InputDecoration(labelText: s.whTypeName))),
                const SizedBox(width: 10),
                FilledButton(onPressed: _add, child: Text(s.whTypeAdd)),
              ]),
            ]),
    );
  }
}
