import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:flutter/material.dart';

import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_ui.dart';

/// Hộp lập phiếu mới: loại, kho (và kho nhận), ngày, đối tác, lý do, mẫu phiếu. Trả id phiếu nháp vừa tạo.
class VoucherCreateDialog extends StatefulWidget {
  final List<Map<String, dynamic>> warehouses;
  const VoucherCreateDialog({super.key, required this.warehouses});

  @override
  State<VoucherCreateDialog> createState() => _VoucherCreateDialogState();
}

class _VoucherCreateDialogState extends State<VoucherCreateDialog> {
  String _type = 'RECEIPT';
  int? _warehouseId, _toId, _templateId;
  DateTime _date = DateTime.now();
  final _counterparty = TextEditingController(), _reason = TextEditingController();
  List<Map<String, dynamic>> _templates = [];
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    if (widget.warehouses.isNotEmpty) _warehouseId = widget.warehouses.first.integer('id');
    _loadTemplates();
  }

  Future<void> _loadTemplates() async {
    try {
      final t = await WhApi.get('/voucher-templates', query: {'docType': _type, 'active': true}) as List;
      if (mounted) setState(() { _templates = [for (final e in t) Map<String, dynamic>.from(e as Map)]; _templateId = null; });
    } catch (_) {}
  }

  Future<void> _create() async {
    final s = WarehouseLocalizations.of(context);
    if (_warehouseId == null || (_type == 'TRANSFER' && (_toId == null || _toId == _warehouseId))) { whToast(context, s.whRequiredFields); return; }
    setState(() => _saving = true);
    try {
      final d = Map<String, dynamic>.from(await WhApi.post('/documents', body: {
        'docType': _type, 'warehouseId': _warehouseId, 'toWarehouseId': _type == 'TRANSFER' ? _toId : null, 'docDate': whIsoDate(_date),
        'counterparty': _counterparty.text.trim().isEmpty ? null : _counterparty.text.trim(), 'reason': _reason.text.trim().isEmpty ? null : _reason.text.trim(), 'templateId': _templateId}) as Map);
      if (mounted) Navigator.pop(context, d.integer('id'));
    } catch (e) {
      if (mounted) { setState(() => _saving = false); whError(context, e); }
    }
  }

  DropdownButtonFormField<int?> _whDropdown(String label, int? value, ValueChanged<int?> onChanged) => DropdownButtonFormField<int?>(
        // ignore: deprecated_member_use
        value: value, isExpanded: true, decoration: InputDecoration(labelText: label),
        items: [for (final w in widget.warehouses) DropdownMenuItem(value: w.integer('id'), child: Text('${w.text('code')} · ${w.text('name')}', overflow: TextOverflow.ellipsis))],
        onChanged: onChanged,
      );

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    return WhDialog(
      title: s.whVoucherNewTitle, width: 560,
      actions: [TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(core.cancel)), FilledButton(onPressed: _saving ? null : _create, child: Text(s.whVoucherCreate))],
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        const SizedBox(height: 8),
        SegmentedButton<String>(
          segments: [for (final t in const ['RECEIPT', 'ISSUE', 'TRANSFER', 'COUNT']) ButtonSegment(value: t, label: Text(whDocTypeShort(s, t)))],
          selected: {_type},
          onSelectionChanged: (v) { setState(() => _type = v.first); _loadTemplates(); },
        ),
        whGap,
        _whDropdown(_type == 'TRANSFER' ? s.whVoucherFromWarehouse : s.whVoucherWarehouse, _warehouseId, (v) => setState(() => _warehouseId = v)),
        if (_type == 'TRANSFER') ...[whGap, _whDropdown(s.whVoucherToWarehouse, _toId, (v) => setState(() => _toId = v))],
        whGap,
        Align(alignment: Alignment.centerLeft, child: WhDateButton(label: s.whVoucherDate, value: _date, lastDate: DateTime.now(), onChanged: (d) => setState(() => _date = d))),
        whGap,
        TextField(controller: _counterparty, decoration: InputDecoration(labelText: s.whVoucherCounterparty)),
        whGap,
        TextField(controller: _reason, decoration: InputDecoration(labelText: s.whVoucherReason)),
        if (_templates.isNotEmpty) ...[
          whGap,
          DropdownButtonFormField<int?>(
            // ignore: deprecated_member_use
            value: _templateId, isExpanded: true, decoration: InputDecoration(labelText: s.whVoucherTemplate),
            items: [DropdownMenuItem(value: null, child: Text(s.whNoTemplate)), for (final t in _templates) DropdownMenuItem(value: t.integer('id'), child: Text(t.text('name'), overflow: TextOverflow.ellipsis))],
            onChanged: (v) => setState(() => _templateId = v),
          ),
        ],
      ]),
    );
  }
}
