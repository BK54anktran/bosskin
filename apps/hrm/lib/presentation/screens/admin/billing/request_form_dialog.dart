import 'package:bosskin/data/repositories/billing_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/searchable_select_field.dart';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'billing_utils.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';

/// Một dòng dịch vụ đang nhập.
class _Line {
  String? itemCode; // null = nhập tay
  final name = TextEditingController();
  final seats = TextEditingController(text: '1');
  final price = TextEditingController(text: '0');
  final months = TextEditingController(text: '1');

  _Line();
  _Line.from(Map<String, dynamic> l) {
    itemCode = l['itemCode'] as String?;
    name.text = l['name'] as String? ?? '';
    seats.text = '${l['seats'] ?? 1}';
    price.text = '${l['unitPrice'] ?? 0}';
    months.text = '${l['months'] ?? 1}';
  }

  int get amount => billingInt(seats.text) * billingInt(price.text) * billingInt(months.text);

  void dispose() {
    name.dispose();
    seats.dispose();
    price.dispose();
    months.dispose();
  }
}

/// Lập / sửa phiếu nháp. Trả về phiếu đã lưu (Map) hoặc null khi huỷ.
class RequestFormDialog extends StatefulWidget {
  final BillingRepository repo;
  final List<Map<String, dynamic>> items; // bảng giá
  final List<Map<String, dynamic>> plans; // mọi công ty (kèm gói) để chọn khách
  final Map<String, dynamic>? existing;
  const RequestFormDialog({super.key, required this.repo, required this.items, required this.plans, this.existing});

  @override
  State<RequestFormDialog> createState() => _RequestFormDialogState();
}

class _RequestFormDialogState extends State<RequestFormDialog> {
  late int? _companyId = (widget.existing?['companyRefId'] as num?)?.toInt();
  late final _name = TextEditingController(text: widget.existing?['customerName'] as String? ?? '');
  late final _tax = TextEditingController(text: widget.existing?['customerTaxCode'] as String? ?? '');
  late final _addr = TextEditingController(text: widget.existing?['customerAddress'] as String? ?? '');
  late final _note = TextEditingController(text: widget.existing?['note'] as String? ?? '');
  late DateTime _issue = billingParseDate(widget.existing?['issueDate'] as String?) ?? DateTime.now();
  late DateTime? _due = billingParseDate(widget.existing?['dueDate'] as String?) ?? (widget.existing == null ? DateTime.now().add(const Duration(days: 7)) : null);
  late DateTime? _from = billingParseDate(widget.existing?['periodFrom'] as String?);
  late DateTime? _to = billingParseDate(widget.existing?['periodTo'] as String?);
  late int _taxPercent = (widget.existing?['taxPercent'] as num?)?.toInt() ?? 10;
  late final List<_Line> _lines = [
    for (final l in (widget.existing?['lines'] as List? ?? const []).cast<Map<String, dynamic>>()) _Line.from(l),
  ];
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    if (_lines.isEmpty) _lines.add(_Line());
  }

  @override
  void dispose() {
    _name.dispose();
    _tax.dispose();
    _addr.dispose();
    _note.dispose();
    for (final l in _lines) { l.dispose(); }
    super.dispose();
  }

  int get _subtotal => _lines.fold(0, (a, l) => a + l.amount);
  int get _taxAmount => (_subtotal * _taxPercent + 50) ~/ 100;

  void _pickCompany(int? id) {
    final prev = _plan(_companyId);
    final company = _plan(id);
    setState(() {
      _companyId = id;
      if (company != null) {
        if (_name.text.trim().isEmpty || _name.text == prev?['companyName']) _name.text = company['companyName'] as String? ?? '';
      }
    });
  }

  Map<String, dynamic>? _plan(int? id) {
    if (id == null) return null;
    for (final p in widget.plans) {
      if ((p['companyId'] as num?)?.toInt() == id) return p;
    }
    return null;
  }

  void _pickItem(_Line l, String? code) {
    setState(() {
      l.itemCode = code;
      if (code == null) return;
      final it = widget.items.firstWhere((i) => i['code'] == code, orElse: () => const {});
      if (it.isEmpty) return;
      l.name.text = it['name'] as String? ?? '';
      l.price.text = '${it['unitPrice'] ?? 0}';
    });
  }

  Future<void> _save() async {
    final body = <String, dynamic>{
      if (_companyId != null) 'companyRefId': _companyId,
      'customerName': _name.text.trim(),
      'customerTaxCode': _tax.text.trim(),
      'customerAddress': _addr.text.trim(),
      'issueDate': billingIsoDate(_issue),
      if (_due != null) 'dueDate': billingIsoDate(_due!),
      if (_from != null) 'periodFrom': billingIsoDate(_from!),
      if (_to != null) 'periodTo': billingIsoDate(_to!),
      'taxPercent': _taxPercent,
      'note': _note.text.trim(),
      'lines': [
        for (final l in _lines)
          {'itemCode': l.itemCode, 'name': l.name.text.trim(), 'seats': billingInt(l.seats.text), 'unitPrice': billingInt(l.price.text), 'months': billingInt(l.months.text)},
      ],
    };
    setState(() => _saving = true);
    try {
      final saved = widget.existing == null
          ? await widget.repo.createRequest(body)
          : await widget.repo.updateRequest((widget.existing!['id'] as num).toInt(), body);
      if (mounted) Navigator.pop(context, saved);
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e))));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final activeItems = widget.items.where((i) => i['active'] == true).toList();
    return AlertDialog(
      title: Text(widget.existing == null ? s.billingNew : s.billingEditRequest),
      content: SizedBox(
        width: 640,
        child: SingleChildScrollView(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            const SizedBox(height: FormSpacing.field),
            SearchableSelectField<int?>(
              label: s.billingCompanyPick,
              value: _companyId,
              clearable: false,
              options: [
                (id: null, label: s.billingCompanyOutside),
                for (final p in widget.plans) (id: (p['companyId'] as num).toInt(), label: '${p['companyName']} (${p['companyCode']})'),
              ],
              onChanged: _pickCompany,
            ),
            const SizedBox(height: 12),
            TextField(controller: _name, maxLength: 200, decoration: InputDecoration(labelText: s.billingCustomerName, isDense: true, counterText: '')),
            const SizedBox(height: 12),
            TextField(controller: _tax, maxLength: 30, decoration: InputDecoration(labelText: s.billingTaxCode, isDense: true, counterText: '')),
            const SizedBox(height: 12),
            TextField(controller: _addr, maxLength: 300, decoration: InputDecoration(labelText: s.billingAddress, isDense: true, counterText: '')),
            const SizedBox(height: 12),
            Row(children: [
              Expanded(child: DateField(label: s.billingIssueDate, value: _issue, onChanged: (d) => setState(() => _issue = d ?? _issue))),
              const SizedBox(width: 12),
              Expanded(child: DateField(label: s.billingDueDate, value: _due, onChanged: (d) => setState(() => _due = d), clearable: true)),
            ]),
            const SizedBox(height: 12),
            Row(children: [
              Expanded(child: DateField(label: s.billingPeriodFrom, value: _from, onChanged: (d) => setState(() => _from = d), clearable: true)),
              const SizedBox(width: 12),
              Expanded(child: DateField(label: s.billingPeriodTo, value: _to, onChanged: (d) => setState(() => _to = d), clearable: true)),
            ]),
            const SizedBox(height: 16),
            Text(s.billingLines, style: TextStyle(fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
            const SizedBox(height: 8),
            for (var i = 0; i < _lines.length; i++) _lineCard(s, i, activeItems),
            Align(
              alignment: Alignment.centerLeft,
              child: TextButton.icon(onPressed: () => setState(() => _lines.add(_Line())), icon: const Icon(Icons.add, size: 18), label: Text(s.billingAddLine)),
            ),
            const SizedBox(height: FormSpacing.field),
            AppDropdown<int>(
              value: _taxPercent,
              label: s.billingTaxPercent,
              items: [for (final p in billingTaxPercents) DropdownMenuItem(value: p, child: Text('$p%'))],
              onChanged: (v) => setState(() => _taxPercent = v ?? _taxPercent),
            ),
            const SizedBox(height: 12),
            _totalRow(s.billingSubtotal, billingMoney(_subtotal)),
            _totalRow(s.billingTax(_taxPercent), billingMoney(_taxAmount)),
            _totalRow(s.billingTotal, billingMoney(_subtotal + _taxAmount), bold: true),
            const SizedBox(height: 12),
            TextField(controller: _note, maxLength: 500, maxLines: 2, decoration: InputDecoration(labelText: s.billingNote, isDense: true, counterText: '')),
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(onPressed: _saving ? null : _save, child: Text(s.save)),
      ],
    );
  }

  Widget _totalRow(String label, String value, {bool bold = false}) {
    final style = TextStyle(fontSize: bold ? 15 : 13, fontWeight: bold ? FontWeight.w700 : FontWeight.w400, color: AppTheme.textPrimary);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 2),
      child: Row(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [Text(label, style: style), Text(value, style: style)]),
    );
  }

  Widget _lineCard(AppLocalizations s, int i, List<Map<String, dynamic>> activeItems) {
    final l = _lines[i];
    final numFmt = [FilteringTextInputFormatter.digitsOnly];
    return Container(
      margin: const EdgeInsets.only(bottom: 10),
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(12)),
      child: Column(children: [
        Row(children: [
          Expanded(
            child: AppDropdown<String?>(
              value: l.itemCode,
              label: s.billingLineItem,
              items: [
                DropdownMenuItem<String?>(value: null, child: Text(s.billingLineCustom)),
                for (final it in activeItems) DropdownMenuItem<String?>(value: it['code'] as String, child: Text(it['name'] as String? ?? '', overflow: TextOverflow.ellipsis)),
              ],
              onChanged: (v) => _pickItem(l, v),
            ),
          ),
          IconButton(
            onPressed: _lines.length > 1 ? () => setState(() { _lines.removeAt(i).dispose(); }) : null,
            icon: const Icon(Icons.delete_outline, size: 20),
            color: AppTheme.error,
          ),
        ]),
        const SizedBox(height: 10),
        TextField(controller: l.name, maxLength: 150, decoration: InputDecoration(labelText: s.billingLineName, isDense: true, counterText: '')),
        const SizedBox(height: 10),
        Row(children: [
          Expanded(child: TextField(controller: l.seats, keyboardType: TextInputType.number, inputFormatters: numFmt, onChanged: (_) => setState(() {}), decoration: InputDecoration(labelText: s.billingLineSeats, isDense: true))),
          const SizedBox(width: 10),
          Expanded(flex: 2, child: TextField(controller: l.price, keyboardType: TextInputType.number, inputFormatters: numFmt, onChanged: (_) => setState(() {}), decoration: InputDecoration(labelText: s.billingLineUnitPrice, isDense: true))),
          const SizedBox(width: 10),
          Expanded(child: TextField(controller: l.months, keyboardType: TextInputType.number, inputFormatters: numFmt, onChanged: (_) => setState(() {}), decoration: InputDecoration(labelText: s.billingLineMonths, isDense: true))),
        ]),
        const SizedBox(height: 8),
        Align(
          alignment: Alignment.centerRight,
          child: Text('${s.billingLineAmount}: ${billingMoney(l.amount)}', style: TextStyle(fontWeight: FontWeight.w600, color: AppTheme.textPrimary)),
        ),
      ]),
    );
  }
}
