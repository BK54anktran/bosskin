import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import '../../../data/models/piece.dart';
import '../../../data/repositories/piece_repository.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';

/// Thêm / sửa sản phẩm và các mốc đơn giá theo ngày hiệu lực. Trả true khi có thay đổi đã lưu.
class PieceProductDialog extends StatefulWidget {
  final PieceProduct? product;
  const PieceProductDialog({super.key, this.product});

  @override
  State<PieceProductDialog> createState() => _PieceProductDialogState();
}

class _PieceProductDialogState extends State<PieceProductDialog> {
  final _repo = PieceRepository();
  final _codeCtrl = TextEditingController();
  final _nameCtrl = TextEditingController();
  final _unitCtrl = TextEditingController();
  final _priceCtrl = TextEditingController();
  DateTime _from = companyToday();
  bool _active = true;
  bool _saving = false;
  bool _changed = false;
  PieceProduct? _product;

  @override
  void initState() {
    super.initState();
    _product = widget.product;
    final p = _product;
    if (p != null) {
      _codeCtrl.text = p.code;
      _nameCtrl.text = p.name;
      _unitCtrl.text = p.unit;
      _active = p.active;
    }
  }

  @override
  void dispose() {
    _codeCtrl.dispose();
    _nameCtrl.dispose();
    _unitCtrl.dispose();
    _priceCtrl.dispose();
    super.dispose();
  }

  void _toast(String msg) => ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), backgroundColor: AppTheme.error));

  static String _iso(DateTime d) => '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

  double? get _price => double.tryParse(_priceCtrl.text.replaceAll(',', '').trim());

  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    if (_codeCtrl.text.trim().isEmpty || _nameCtrl.text.trim().isEmpty || _unitCtrl.text.trim().isEmpty) {
      _toast(s.pieceFillAll);
      return;
    }
    setState(() => _saving = true);
    try {
      if (_product == null) {
        var p = await _repo.createProduct(_codeCtrl.text.trim(), _nameCtrl.text.trim(), _unitCtrl.text.trim(), _active);
        if (_price != null && _price! >= 0 && _priceCtrl.text.trim().isNotEmpty) p = await _repo.addPrice(p.id, _iso(_from), _price!);
      } else {
        await _repo.updateProduct(_product!.id, _nameCtrl.text.trim(), _unitCtrl.text.trim(), _active);
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Future<void> _addPrice() async {
    final price = _price;
    if (_product == null || price == null || price < 0) {
      _toast(AppLocalizations.of(context).pieceFillAll);
      return;
    }
    setState(() => _saving = true);
    try {
      final p = await _repo.addPrice(_product!.id, _iso(_from), price);
      setState(() { _product = p; _changed = true; _priceCtrl.clear(); });
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Future<void> _deletePrice(PiecePrice pr) async {
    setState(() => _saving = true);
    try {
      final p = await _repo.deletePrice(_product!.id, pr.id);
      setState(() { _product = p; _changed = true; });
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final df = DateFormat('dd/MM/yyyy');
    final isEdit = _product != null;
    final priceFields = Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Expanded(child: DateField(label: s.pieceEffectiveFrom, value: _from, onChanged: (d) => setState(() => _from = d ?? _from))),
      const SizedBox(width: 8),
      Expanded(
        child: TextField(
          controller: _priceCtrl,
          keyboardType: TextInputType.number,
          decoration: InputDecoration(labelText: s.piecePrice, suffixText: currencySuffix()),
        ),
      ),
    ]);
    return AlertDialog(
      title: Text(isEdit ? s.pieceEditProduct : s.pieceAddProduct),
      content: SizedBox(
        width: 480,
        child: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            TextField(controller: _codeCtrl, enabled: !isEdit, textCapitalization: TextCapitalization.characters, maxLength: 20, decoration: InputDecoration(labelText: '${s.pieceProductCode} *', counterText: '')),
            const SizedBox(height: 12),
            TextField(controller: _nameCtrl, maxLength: 120, decoration: InputDecoration(labelText: '${s.pieceProductName} *', counterText: '')),
            const SizedBox(height: 12),
            TextField(controller: _unitCtrl, maxLength: 20, decoration: InputDecoration(labelText: '${s.pieceProductUnit} *', counterText: '')),
            SwitchListTile(contentPadding: EdgeInsets.zero, title: Text(s.pieceProductActive), value: _active, onChanged: (v) => setState(() => _active = v)),
            const SizedBox(height: 4),
            Text(s.piecePrices, style: const TextStyle(fontWeight: FontWeight.w700)),
            const SizedBox(height: 8),
            if (isEdit)
              for (final pr in _product!.prices)
                ListTile(
                  dense: true,
                  contentPadding: EdgeInsets.zero,
                  title: Text('${formatMoney(pr.price)}${currencySuffix()} / ${_product!.unit}'),
                  subtitle: Text('${s.pieceEffectiveFrom}: ${df.format(pr.effectiveFrom)}'),
                  trailing: IconButton(tooltip: s.delete, onPressed: _saving ? null : () => _deletePrice(pr), icon: const Icon(Icons.delete_outline, size: 18)),
                ),
            priceFields,
            if (isEdit) ...[
              const SizedBox(height: 8),
              Align(alignment: Alignment.centerLeft, child: OutlinedButton.icon(onPressed: _saving ? null : _addPrice, icon: const Icon(Icons.add, size: 18), label: Text(s.pieceAddPrice))),
            ],
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context, _changed), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: _saving
              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : Text(s.save),
        ),
      ],
    );
  }
}
