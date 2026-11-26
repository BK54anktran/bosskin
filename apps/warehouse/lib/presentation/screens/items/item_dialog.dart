import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:flutter/material.dart';

import '../../../data/models/wh_item_hit.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_item_search_field.dart';
import '../../widgets/wh_ui.dart';

class _CodeRow {
  String type;
  final TextEditingController code;
  final TextEditingController supplier;
  _CodeRow(this.type, String code, String supplier) : code = TextEditingController(text: code), supplier = TextEditingController(text: supplier);
}

class _BomRow {
  final int itemId;
  final String label;
  final TextEditingController qty;
  _BomRow(this.itemId, this.label, String qty) : qty = TextEditingController(text: qty);
}

/// Hộp thêm / sửa hàng: thông tin, mã khác (nhiều mã), định mức vật tư (chỉ sản phẩm), ngừng dùng. Trả true khi đã lưu.
class ItemDialog extends StatefulWidget {
  final int? itemId;
  final String initialKind;
  const ItemDialog({super.key, this.itemId, required this.initialKind});

  @override
  State<ItemDialog> createState() => _ItemDialogState();
}

class _ItemDialogState extends State<ItemDialog> {
  final _code = TextEditingController();
  final _name = TextEditingController();
  final _unit = TextEditingController();
  final _group = TextEditingController();
  final _min = TextEditingController();
  final _price = TextEditingController();
  final _desc = TextEditingController();
  late String _kind = widget.initialKind;
  bool _active = true;
  bool _ownStock = false;
  bool _hasBomLoaded = false;
  bool _loading = true;
  bool _saving = false;
  final List<_CodeRow> _codes = [];
  final List<_BomRow> _bom = [];

  bool get _editing => widget.itemId != null;

  @override
  void initState() {
    super.initState();
    _editing ? _loadExisting() : setState(() => _loading = false);
  }

  Future<void> _loadExisting() async {
    try {
      final it = Map<String, dynamic>.from(await WhApi.get('/items/${widget.itemId}') as Map);
      _code.text = it.text('code'); _name.text = it.text('name'); _unit.text = it.text('unit'); _group.text = it.text('itemGroup');
      _min.text = whQty(it.dbl('minStock')); _price.text = it.dbl('purchasePrice')?.toString() ?? ''; _desc.text = it.text('description');
      _kind = it.text('kind'); _active = it.flag('active'); _hasBomLoaded = it.flag('hasBom'); _ownStock = it.flag('ownStock');
      for (final c in it.maps('codes')) _codes.add(_CodeRow(c.text('codeType'), c.text('code'), c.text('supplier')));
      if (_kind == 'PRODUCT') {
        final bom = await WhApi.get('/items/${widget.itemId}/bom') as List;
        for (final b in bom) { final m = Map<String, dynamic>.from(b as Map); _bom.add(_BomRow(m.integer('itemId')!, '${m.text('itemCode')} · ${m.text('itemName')}', '${m.dbl('quantity') ?? ''}')); }
      }
      if (mounted) setState(() => _loading = false);
    } catch (e) {
      if (mounted) { whError(context, e); Navigator.pop(context); }
    }
  }

  num? _num(TextEditingController c) => c.text.trim().isEmpty ? null : num.tryParse(c.text.trim().replaceAll(',', '.'));

  Future<void> _save() async {
    final s = WarehouseLocalizations.of(context);
    if (_code.text.trim().isEmpty || _name.text.trim().isEmpty || _unit.text.trim().isEmpty) { whToast(context, s.whRequiredFields); return; }
    setState(() => _saving = true);
    try {
      final body = {'code': _code.text.trim().toUpperCase(), 'name': _name.text.trim(), 'unit': _unit.text.trim(), 'kind': _kind, 'itemGroup': _group.text.trim().isEmpty ? null : _group.text.trim(),
        'minStock': _kind == 'PRODUCT' && _bom.isNotEmpty && !_ownStock ? null : _num(_min), 'purchasePrice': _num(_price), 'description': _desc.text.trim().isEmpty ? null : _desc.text.trim(), 'active': _active, 'ownStock': _kind == 'PRODUCT' && _ownStock};
      final saved = Map<String, dynamic>.from((_editing ? await WhApi.put('/items/${widget.itemId}', body: body) : await WhApi.post('/items', body: body)) as Map);
      final id = saved.integer('id')!;
      await WhApi.put('/items/$id/codes', body: {'codes': [for (final c in _codes) if (c.code.text.trim().isNotEmpty) {'codeType': c.type, 'code': c.code.text.trim(), 'supplier': c.type == 'SUPPLIER' ? c.supplier.text.trim() : null}]});
      if (_kind == 'PRODUCT') {
        await WhApi.put('/items/$id/bom', body: {'lines': [for (final b in _bom) {'itemId': b.itemId, 'quantity': _num(b.qty) ?? 0}]});
      }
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
      title: _editing ? s.whItemEditTitle : s.whItemNewTitle,
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(core.cancel)),
        FilledButton(onPressed: _saving || _loading ? null : _save, child: Text(core.save)),
      ],
      child: _loading
          ? const Padding(padding: EdgeInsets.all(32), child: Center(child: CircularProgressIndicator()))
          : Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              const SizedBox(height: 8),
              if (!_editing)
                SegmentedButton<String>(
                  segments: [ButtonSegment(value: 'PRODUCT', label: Text(s.whKindProduct)), ButtonSegment(value: 'ITEM', label: Text(s.whKindItem))],
                  selected: {_kind},
                  onSelectionChanged: (v) => setState(() { _kind = v.first; if (_kind == 'ITEM') _bom.clear(); }),
                ),
              if (!_editing) whGap,
              LayoutBuilder(builder: (context, c) {
                final two = c.maxWidth > 480;
                Widget f(TextEditingController ctrl, String label, {bool enabled = true, TextInputType? type}) => TextField(controller: ctrl, enabled: enabled, keyboardType: type, decoration: InputDecoration(labelText: label));
                final fields = [
                  f(_code, s.whFieldCode, enabled: !_editing), f(_name, s.whFieldName), f(_unit, s.whFieldUnit), f(_group, s.whFieldGroup),
                  f(_price, s.whFieldPurchasePrice, type: TextInputType.number), if (!(_kind == 'PRODUCT' && _bom.isNotEmpty)) f(_min, s.whFieldMinStock, type: TextInputType.number),
                ];
                return Wrap(spacing: 16, runSpacing: 16, children: [for (final w in fields) SizedBox(width: two ? (c.maxWidth - 16) / 2 : c.maxWidth, child: w)]);
              }),
              whGap,
              TextField(controller: _desc, maxLength: 255, decoration: InputDecoration(labelText: s.whFieldDescription, counterText: '')),
              if (_editing) SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.whInactiveLabel), value: !_active, onChanged: (v) => setState(() => _active = !v)),
              whGap,
              Text(s.whItemOtherCodes, style: TextStyle(fontWeight: FontWeight.w600, color: AppTheme.accent)),
              const SizedBox(height: 8),
              for (final c in _codes) Padding(padding: const EdgeInsets.only(bottom: 12), child: _codeRow(c, s)),
              TextButton.icon(onPressed: () => setState(() => _codes.add(_CodeRow('SUPPLIER', '', ''))), icon: const Icon(Icons.add, size: 18), label: Text(s.whCodeAdd)),
              if (_kind == 'PRODUCT') ...[
                SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.whItemOwnStock), value: _ownStock, onChanged: (v) => setState(() => _ownStock = v)),
                whGap,
                Text(s.whItemBom, style: TextStyle(fontWeight: FontWeight.w600, color: AppTheme.accent)),
                const SizedBox(height: 8),
                for (final b in _bom)
                  Padding(padding: const EdgeInsets.only(bottom: 10), child: Row(children: [
                    Expanded(child: Text(b.label, overflow: TextOverflow.ellipsis)),
                    SizedBox(width: 110, child: TextField(controller: b.qty, keyboardType: TextInputType.number, decoration: InputDecoration(labelText: s.whFieldQuantity))),
                    IconButton(icon: const Icon(Icons.delete_outline, size: 20), onPressed: () => setState(() => _bom.remove(b))),
                  ])),
                WhItemSearchField(kind: 'ITEM', hint: s.whBomAdd, excludeIds: {for (final b in _bom) b.itemId}, onSelected: (WhItemHit h) => setState(() => _bom.add(_BomRow(h.id, '${h.code} · ${h.name}', '1')))),
              ],
              if (_hasBomLoaded && _kind == 'PRODUCT' && _bom.isEmpty) const SizedBox.shrink(),
            ]),
    );
  }

  Widget _codeRow(_CodeRow c, WarehouseLocalizations s) => LayoutBuilder(builder: (context, k) {
        final narrow = k.maxWidth < 480;
        final type = DropdownButtonFormField<String>(
          // ignore: deprecated_member_use
          value: c.type, isExpanded: true,
          items: [DropdownMenuItem(value: 'SUPPLIER', child: Text(s.whCodeSupplier)), DropdownMenuItem(value: 'BARCODE', child: Text(s.whCodeBarcode))],
          onChanged: (v) => setState(() => c.type = v ?? 'SUPPLIER'),
        );
        final code = TextField(controller: c.code, decoration: InputDecoration(labelText: c.type == 'BARCODE' ? s.whCodeBarcode : s.whCodeSupplier));
        final sup = TextField(controller: c.supplier, decoration: InputDecoration(labelText: s.whFieldSupplierName));
        final del = IconButton(icon: const Icon(Icons.delete_outline, size: 20), onPressed: () => setState(() => _codes.remove(c)));
        if (narrow) {
          return Column(children: [type, const SizedBox(height: 12), code, if (c.type == 'SUPPLIER') ...[const SizedBox(height: 12), sup], Align(alignment: Alignment.centerRight, child: del)]);
        }
        return Row(children: [SizedBox(width: 170, child: type), const SizedBox(width: 10), Expanded(child: code), const SizedBox(width: 10), Expanded(child: c.type == 'SUPPLIER' ? sup : const SizedBox.shrink()), del]);
      });
}
