import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../data/models/piece.dart';
import '../../../data/repositories/piece_repository.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/searchable_select_field.dart';

/// Ghi / sửa một bản ghi sản lượng. Trả true khi đã lưu.
class PieceEntryDialog extends StatefulWidget {
  final PieceEntry? entry;
  const PieceEntryDialog({super.key, this.entry});

  @override
  State<PieceEntryDialog> createState() => _PieceEntryDialogState();
}

class _PieceEntryDialogState extends State<PieceEntryDialog> {
  final _repo = PieceRepository();
  final _qtyCtrl = TextEditingController();
  final _noteCtrl = TextEditingController();
  List<PieceEmployeeOption>? _employees;
  List<PieceProduct>? _products;
  int? _employeeId;
  int? _productId;
  DateTime _date = companyToday();
  bool _saving = false;

  @override
  void initState() {
    super.initState();
    final e = widget.entry;
    if (e != null) {
      _employeeId = e.employeeId;
      _productId = e.productId;
      _date = e.workDate;
      _qtyCtrl.text = '${e.quantity}';
      _noteCtrl.text = e.note;
    }
    _load();
  }

  @override
  void dispose() {
    _qtyCtrl.dispose();
    _noteCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    try {
      final r = await Future.wait([_repo.getEmployees(), _repo.getProducts()]);
      if (!mounted) return;
      final emps = r[0] as List<PieceEmployeeOption>;
      final prods = (r[1] as List<PieceProduct>).where((p) => p.active || p.id == _productId).toList();
      setState(() {
        _employees = emps;
        _products = prods;
        if (_employeeId == null && emps.length == 1) _employeeId = emps.first.id;
      });
    } catch (e) {
      if (mounted) {
        setState(() { _employees = const []; _products = const []; });
        _toast(serverMsg(e));
      }
    }
  }

  void _toast(String msg) => ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(msg), backgroundColor: AppTheme.error));

  static String _iso(DateTime d) => '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    final qty = int.tryParse(_qtyCtrl.text.trim());
    if (_employeeId == null || _productId == null || qty == null || qty <= 0) {
      _toast(s.pieceFillAll);
      return;
    }
    setState(() => _saving = true);
    try {
      final note = _noteCtrl.text.trim().isEmpty ? null : _noteCtrl.text.trim();
      if (widget.entry == null) {
        await _repo.createEntry(_employeeId!, _iso(_date), _productId!, qty, note);
      } else {
        await _repo.updateEntry(widget.entry!.id, _employeeId!, _iso(_date), _productId!, qty, note);
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      _toast(serverMsg(e));
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final loading = _employees == null || _products == null;
    return AlertDialog(
      title: Text(widget.entry == null ? s.pieceAddEntry : s.pieceEditEntry),
      content: SizedBox(
        width: 480,
        child: SingleChildScrollView(
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            SearchableSelectField<int>(
              label: '${s.employee} *',
              value: _employeeId,
              options: [for (final e in _employees ?? const <PieceEmployeeOption>[]) (id: e.id, label: '${e.name} · ${e.code}')],
              loading: loading,
              clearable: false,
              onChanged: widget.entry == null ? (v) => setState(() => _employeeId = v) : (_) {},
            ),
            if (_employees != null && _employees!.isEmpty)
              Padding(
                padding: const EdgeInsets.only(top: 6),
                child: Text(s.pieceNoEmployees, style: const TextStyle(color: AppTheme.warning, fontSize: 12)),
              ),
            const SizedBox(height: 12),
            DateField(label: '${s.date} *', value: _date, lastDate: companyToday(), onChanged: (d) => setState(() => _date = d ?? _date)),
            const SizedBox(height: 12),
            SearchableSelectField<int>(
              label: '${s.pieceProduct} *',
              value: _productId,
              options: [for (final p in _products ?? const <PieceProduct>[]) (id: p.id, label: '${p.name} · ${p.code}')],
              loading: loading,
              clearable: false,
              onChanged: (v) => setState(() => _productId = v),
            ),
            const SizedBox(height: 12),
            TextField(
              controller: _qtyCtrl,
              keyboardType: TextInputType.number,
              decoration: InputDecoration(
                labelText: '${s.pieceQuantity} *',
                suffixText: _products?.where((p) => p.id == _productId).firstOrNull?.unit,
              ),
            ),
            const SizedBox(height: 12),
            TextField(controller: _noteCtrl, maxLength: 255, decoration: InputDecoration(labelText: s.note, counterText: '')),
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving || loading ? null : _save,
          child: _saving
              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : Text(s.save),
        ),
      ],
    );
  }
}
