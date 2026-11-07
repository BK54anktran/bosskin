import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import '../../../data/models/piece.dart';
import '../../../data/repositories/piece_repository.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'piece_product_dialog.dart';

/// Danh mục sản phẩm / công đoạn + đơn giá hiện hành (PIECE_MANAGE).
class PieceProductsTab extends StatefulWidget {
  const PieceProductsTab({super.key});

  @override
  State<PieceProductsTab> createState() => _PieceProductsTabState();
}

class _PieceProductsTabState extends State<PieceProductsTab> {
  final _repo = PieceRepository();
  List<PieceProduct>? _items;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final l = await _repo.getProducts();
      if (mounted) setState(() { _items = l; _error = null; });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _edit([PieceProduct? p]) async {
    final ok = await showInstantDialog<bool>(context, (ctx) => PieceProductDialog(product: p), barrierDismissible: false);
    if (ok == true) _load();
  }

  Future<void> _delete(PieceProduct p) async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.pieceDeleteProductConfirm, confirmLabel: s.delete)) return;
    try {
      await _repo.deleteProduct(p.id);
      _load();
    } catch (err) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(err)), backgroundColor: AppTheme.error));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_error != null) return Center(child: Text(_error!, style: const TextStyle(color: AppTheme.error)));
    final items = _items;
    if (items == null) return const Center(child: CircularProgressIndicator());
    return ListView(padding: const EdgeInsets.all(16), children: [
      Align(
        alignment: Alignment.centerLeft,
        child: FilledButton.icon(onPressed: () => _edit(), icon: const Icon(Icons.add, size: 18), label: Text(s.pieceAddProduct)),
      ),
      const SizedBox(height: 12),
      if (items.isEmpty)
        EmptyState(icon: Icons.inventory_2_outlined, message: s.pieceNoProducts)
      else
        for (final p in items)
          Card(
            margin: const EdgeInsets.only(bottom: 8),
            child: ListTile(
              onTap: () => _edit(p),
              title: Row(children: [
                Flexible(child: Text(p.name, style: const TextStyle(fontWeight: FontWeight.w700), overflow: TextOverflow.ellipsis)),
                const SizedBox(width: 8),
                if (!p.active) StatusBadge(label: s.pieceInactive, color: AppTheme.textSecondary),
              ]),
              subtitle: Text(
                '${p.code} · ${p.currentPrice == null ? s.pieceNoPrice : '${formatMoney(p.currentPrice)}${currencySuffix()} / ${p.unit}'}',
                style: TextStyle(color: AppTheme.textSecondary, fontSize: 13),
              ),
              trailing: IconButton(tooltip: s.delete, onPressed: () => _delete(p), icon: const Icon(Icons.delete_outline, size: 20)),
            ),
          ),
    ]);
  }
}
