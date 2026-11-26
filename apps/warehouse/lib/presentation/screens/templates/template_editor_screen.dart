import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../core/wh_permissions.dart';
import '../../../core/wh_routes.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_item_picker_dialog.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';
import 'template_field_dialog.dart';

/// Sửa một mẫu phiếu: tab Thông tin (tên, mô tả, loại, dùng / ngừng), Hàng (thêm / bỏ ngay), Trường (sửa rồi lưu cùng Thông tin).
class TemplateEditorScreen extends StatefulWidget {
  final int id;
  const TemplateEditorScreen({super.key, required this.id});

  @override
  State<TemplateEditorScreen> createState() => _TemplateEditorScreenState();
}

class _TemplateEditorScreenState extends State<TemplateEditorScreen> {
  final _code = TextEditingController(), _name = TextEditingController(), _desc = TextEditingController();
  Map<String, dynamic>? _tpl;
  List<Map<String, dynamic>> _fields = [];
  String _docType = 'COUNT';
  bool _active = true, _dirty = false, _saving = false;
  String? _error;
  // tab Hàng
  List<Map<String, dynamic>> _items = [];
  int _total = 0, _page = 0, _size = 50;
  final Set<int> _sel = {};

  bool get _can => WhPerm.canManage;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _code.dispose();
    _name.dispose();
    _desc.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    try {
      final t = Map<String, dynamic>.from(await WhApi.get('/voucher-templates/${widget.id}') as Map);
      if (!mounted) return;
      setState(() { _tpl = t; _code.text = t.text('code'); _name.text = t.text('name'); _desc.text = t.text('description'); _docType = t.text('docType'); _active = t.flag('active'); _fields = t.maps('fields'); _dirty = false; });
      await _loadItems();
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _loadItems() async {
    try {
      final m = Map<String, dynamic>.from(await WhApi.get('/voucher-templates/${widget.id}/items', query: {'page': _page, 'size': _size}) as Map);
      if (mounted) setState(() { _items = m.maps('content'); _total = m.integer('totalElements') ?? 0; });
    } catch (e) {
      if (mounted) whError(context, e);
    }
  }

  Future<void> _save() async {
    final s = WarehouseLocalizations.of(context);
    if (_code.text.trim().isEmpty || _name.text.trim().isEmpty) { whToast(context, s.whTemplateCodeNameRequired); return; }
    setState(() => _saving = true);
    try {
      final body = {'code': _code.text.trim().toUpperCase(), 'name': _name.text.trim(), 'docType': _docType, 'description': _desc.text.trim().isEmpty ? null : _desc.text.trim(), 'active': _active, 'sortOrder': _tpl?.integer('sortOrder') ?? 0,
        'fields': [for (var i = 0; i < _fields.length; i++) {..._fields[i], 'sortOrder': i}]};
      final t = Map<String, dynamic>.from(await WhApi.put('/voucher-templates/${widget.id}', body: body) as Map);
      if (!mounted) return;
      setState(() { _tpl = t; _fields = t.maps('fields'); _dirty = false; _saving = false; });
      whToast(context, s.whTemplateSaved);
    } catch (e) {
      if (mounted) { setState(() => _saving = false); whError(context, e); }
    }
  }

  Future<void> _editField([int? index]) async {
    final r = await showInstantDialog<Map<String, dynamic>>(context, (_) => TemplateFieldDialog(field: index == null ? null : _fields[index]));
    if (r == null) return;
    setState(() { if (index == null) { _fields.add(r); } else { _fields[index] = r; } _dirty = true; });
  }

  Future<void> _addItems() async {
    final s = WarehouseLocalizations.of(context);
    final hits = await showWhItemPicker(context);
    if (hits == null || hits.isEmpty) return;
    try {
      final r = Map<String, dynamic>.from(await WhApi.post('/voucher-templates/${widget.id}/items', body: {'itemIds': [for (final h in hits) h.id]}) as Map);
      if (mounted) whToast(context, s.whTemplateItemsAdded(r.integer('added') ?? 0));
      await _loadItems();
    } catch (e) { if (mounted) whError(context, e); }
  }

  Future<void> _removeItems() async {
    try {
      await WhApi.delete('/voucher-templates/${widget.id}/items', body: {'itemIds': _sel.toList()});
      _sel.clear();
      await _loadItems();
    } catch (e) { if (mounted) whError(context, e); }
  }

  Future<void> _clone() async {
    try {
      final r = Map<String, dynamic>.from(await WhApi.post('/voucher-templates/${widget.id}/clone') as Map);
      if (mounted) context.go(WhRoutes.template(r.integer('id')!));
    } catch (e) { if (mounted) whError(context, e); }
  }

  Future<void> _delete() async {
    final s = WarehouseLocalizations.of(context);
    if (!await confirmDialog(context, message: s.whTemplateDeleteConfirm)) return;
    try {
      await WhApi.delete('/voucher-templates/${widget.id}');
      if (mounted) context.go(WhRoutes.templates);
    } catch (e) { if (mounted) whError(context, e); }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    final t = _tpl;
    return WhShell(
      title: t == null ? s.whNavTemplates : t.text('name'),
      selected: WhNav.templates,
      actions: [IconButton(tooltip: s.whBackToList, icon: const Icon(Icons.list_alt_outlined), onPressed: () => context.go(WhRoutes.templates))],
      body: t == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!, style: TextStyle(color: AppTheme.error)))
          : DefaultTabController(
              length: 3,
              child: Column(children: [
                TabBar(isScrollable: true, tabAlignment: TabAlignment.start, tabs: [Tab(text: s.whTemplateInfo), Tab(text: '${s.whTemplateItems} (${_total})'), Tab(text: '${s.whTemplateFields} (${_fields.length})')]),
                Expanded(child: TabBarView(children: [_info(s), _itemsTab(s), _fieldsTab(s)])),
                if (_can) Container(
                  color: AppTheme.surfaceAlt, padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
                  child: Row(children: [
                    if (_dirty) Text(s.whTemplateUnsaved, style: TextStyle(fontSize: 12, color: AppTheme.warning)),
                    const Spacer(),
                    FilledButton(onPressed: _saving ? null : _save, child: Text(core.save)),
                  ]),
                ),
              ]),
            ),
    );
  }

  Widget _info(WarehouseLocalizations s) => ListView(padding: const EdgeInsets.all(16), children: [
        Align(alignment: Alignment.centerLeft, child: ConstrainedBox(constraints: const BoxConstraints(maxWidth: 560), child: Column(children: [
          const SizedBox(height: 8),
          TextField(controller: _code, enabled: _can, textCapitalization: TextCapitalization.characters, onChanged: (_) => setState(() => _dirty = true), decoration: InputDecoration(labelText: s.whColCode)),
          whGap,
          TextField(controller: _name, enabled: _can, onChanged: (_) => setState(() => _dirty = true), decoration: InputDecoration(labelText: s.whTemplateName)),
          whGap,
          DropdownButtonFormField<String>(
            // ignore: deprecated_member_use
            value: _docType, isExpanded: true, decoration: InputDecoration(labelText: s.whTemplateDocType),
            items: [for (final x in const ['RECEIPT', 'ISSUE', 'TRANSFER', 'COUNT']) DropdownMenuItem(value: x, child: Text(whDocTypeLabel(s, x)))],
            onChanged: _can ? (v) => setState(() { _docType = v ?? _docType; _dirty = true; }) : null,
          ),
          whGap,
          TextField(controller: _desc, enabled: _can, minLines: 2, maxLines: 4, onChanged: (_) => setState(() => _dirty = true), decoration: InputDecoration(labelText: s.whTemplateDescription)),
          whGap,
          SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.whTemplateActive), value: _active, onChanged: _can ? (v) => setState(() { _active = v; _dirty = true; }) : null),
          if (_can) Row(children: [OutlinedButton(onPressed: _clone, child: Text(s.whTemplateClone)), const SizedBox(width: 8), TextButton(onPressed: _delete, child: Text(s.whTemplateDelete, style: TextStyle(color: AppTheme.error)))]),
        ]))),
      ]);

  Widget _itemsTab(WarehouseLocalizations s) => Column(children: [
        if (_can) WhToolbar(children: [
          FilledButton.icon(onPressed: _addItems, icon: const Icon(Icons.add, size: 18), label: Text(s.whTemplateAddItems)),
          if (_sel.isNotEmpty) OutlinedButton(onPressed: _removeItems, child: Text('${s.whTemplateRemoveItems} (${_sel.length})')),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _items, loading: false, error: null, emptyMessage: s.whTemplateItemsEmpty, onRetry: _loadItems,
            columns: [
              if (_can) WhCol('', (r) => Checkbox(value: _sel.contains(r.integer('itemId')), onChanged: (v) => setState(() { v == true ? _sel.add(r.integer('itemId')!) : _sel.remove(r.integer('itemId')); })), flex: .5),
              WhCol(s.whColCode, (r) => Text(r.text('itemCode'), style: const TextStyle(fontWeight: FontWeight.w600)), flex: 1.4),
              WhCol(s.whColName, (r) => Text(r.text('itemName'), overflow: TextOverflow.ellipsis), flex: 3),
              WhCol(s.whColUnit, (r) => Text(r.text('unit')), flex: 1),
            ],
            card: (ctx, r) => Row(children: [
              if (_can) Checkbox(value: _sel.contains(r.integer('itemId')), onChanged: (v) => setState(() { v == true ? _sel.add(r.integer('itemId')!) : _sel.remove(r.integer('itemId')); })),
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [Text(r.text('itemName'), style: const TextStyle(fontWeight: FontWeight.w600)), Text('${r.text('itemCode')} · ${r.text('unit')}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary))])),
            ]),
          ),
        ),
        PaginationBar(total: _total, page: _page, pageSize: _size, onPageSizeChanged: (v) { _size = v; _page = 0; _loadItems(); }, onPrev: _page > 0 ? () { _page--; _loadItems(); } : null, onNext: (_page + 1) * _size < _total ? () { _page++; _loadItems(); } : null),
      ]);

  String _typeLabel(WarehouseLocalizations s, String t) => switch (t) { 'NUMBER' => s.whFieldTypeNumber, 'DATE' => s.whFieldTypeDate, 'SELECT' => s.whFieldTypeSelect, 'BOOLEAN' => s.whFieldTypeBoolean, _ => s.whFieldTypeText };

  Widget _fieldsTab(WarehouseLocalizations s) => Column(children: [
        if (_can) WhToolbar(children: [FilledButton.icon(onPressed: () => _editField(), icon: const Icon(Icons.add, size: 18), label: Text(s.whFieldAdd))]),
        Expanded(
          child: _fields.isEmpty
              ? Center(child: Text(s.whFieldsEmpty, style: TextStyle(color: AppTheme.textSecondary)))
              : ListView.separated(
                  padding: const EdgeInsets.all(16), itemCount: _fields.length, separatorBuilder: (_, __) => const SizedBox(height: 8),
                  itemBuilder: (ctx, i) {
                    final f = _fields[i];
                    return Card(
                      margin: EdgeInsets.zero,
                      child: ListTile(
                        onTap: _can ? () => _editField(i) : null,
                        title: Text('${f.text('label')}${f.flag('required') ? ' *' : ''}', style: const TextStyle(fontWeight: FontWeight.w600)),
                        subtitle: Text('${f.text('code')} · ${_typeLabel(s, f.text('fieldType'))} · ${f.text('scope') == 'LINE' ? s.whFieldScopeLine : s.whFieldScopeHeader}'),
                        trailing: !_can ? null : Row(mainAxisSize: MainAxisSize.min, children: [
                          IconButton(tooltip: s.whFieldMoveUp, icon: const Icon(Icons.arrow_upward, size: 18), onPressed: i == 0 ? null : () => setState(() { _fields.insert(i - 1, _fields.removeAt(i)); _dirty = true; })),
                          IconButton(tooltip: s.whFieldMoveDown, icon: const Icon(Icons.arrow_downward, size: 18), onPressed: i == _fields.length - 1 ? null : () => setState(() { _fields.insert(i + 1, _fields.removeAt(i)); _dirty = true; })),
                          IconButton(tooltip: s.whTemplateRemoveItems, icon: Icon(Icons.close, size: 18, color: AppTheme.textMuted), onPressed: () => setState(() { _fields.removeAt(i); _dirty = true; })),
                        ]),
                      ),
                    );
                  },
                ),
        ),
      ]);
}
