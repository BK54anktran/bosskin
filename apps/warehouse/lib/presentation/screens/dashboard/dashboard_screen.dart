import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../core/wh_routes.dart';
import '../../../core/wh_scope.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';

/// Tổng quan: số mặt hàng, số kho, phiếu nháp, hàng dưới mức tối thiểu và hàng đang âm (trong phạm vi kho của người xem).
class DashboardScreen extends StatefulWidget {
  const DashboardScreen({super.key});

  @override
  State<DashboardScreen> createState() => _DashboardScreenState();
}

class _DashboardScreenState extends State<DashboardScreen> {
  Map<String, dynamic>? _data;
  String? _error;

  @override
  void initState() {
    super.initState();
    WhScope.instance.addListener(_load);
    _load();
  }

  @override
  void dispose() {
    WhScope.instance.removeListener(_load);
    super.dispose();
  }

  Future<void> _load() async {
    if (!mounted) return;
    try {
      final d = Map<String, dynamic>.from(await WhApi.get('/overview', query: {'warehouseId': WhScope.instance.selected}) as Map);
      if (mounted) setState(() { _data = d; _error = null; });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    final d = _data;
    Widget kpi(String label, int? v, VoidCallback? onTap) => Expanded(
          child: Card(
            margin: EdgeInsets.zero,
            child: InkWell(
              borderRadius: BorderRadius.circular(12), onTap: onTap,
              child: Padding(padding: const EdgeInsets.all(16), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(label, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                const SizedBox(height: 4),
                Text('${v ?? '—'}', style: const TextStyle(fontSize: 28, fontWeight: FontWeight.w700)),
              ])),
            ),
          ),
        );
    Widget list(String title, List<Map<String, dynamic>> rows, Color color) => SpacedCard(
          child: Padding(padding: const EdgeInsets.all(16), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Row(children: [Text(title, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)), const SizedBox(width: 8), if (rows.isNotEmpty) WhChip('${rows.length}', color)]),
            const SizedBox(height: 8),
            if (rows.isEmpty) Padding(padding: const EdgeInsets.symmetric(vertical: 8), child: Text(s.whDashNothing, style: TextStyle(color: AppTheme.textSecondary))),
            for (final r in rows)
              InkWell(
                onTap: () => context.go('${WhRoutes.ledger}?itemId=${r.integer('itemId')}'),
                child: Padding(padding: const EdgeInsets.symmetric(vertical: 8), child: Row(children: [
                  Expanded(child: Text('${r.text('itemName')} · ${r.text('warehouseCode')}', overflow: TextOverflow.ellipsis)),
                  Text(r.dbl('minStock') == null ? '${whQty(r.dbl('quantity'), locale)} ${r.text('unit')}' : '${whQty(r.dbl('quantity'), locale)} / ${whQty(r.dbl('minStock'), locale)} ${r.text('unit')}', style: TextStyle(fontWeight: FontWeight.w700, color: (r.dbl('quantity') ?? 0) < 0 ? AppTheme.error : null)),
                ])),
              ),
          ])),
        );
    return WhShell(
      title: s.whNavDashboard,
      selected: WhNav.dashboard,
      body: d == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!, style: TextStyle(color: AppTheme.error)))
          : ListView(padding: const EdgeInsets.all(16), children: [
              Row(children: [
                kpi(s.whDashItems, d.integer('itemCount'), () => context.go(WhRoutes.items)), const SizedBox(width: CardSpacing.gap),
                kpi(s.whDashWarehouses, d.integer('warehouseCount'), () => context.go(WhRoutes.warehouses)), const SizedBox(width: CardSpacing.gap),
                kpi(s.whDashDrafts, d.integer('draftCount'), () => context.go(WhRoutes.vouchers)),
              ]),
              const SizedBox(height: CardSpacing.gap),
              LayoutBuilder(builder: (context, c) {
                final below = list(s.whDashBelowMin, d.maps('belowMin'), AppTheme.warning);
                final neg = list(s.whDashNegative, d.maps('negative'), AppTheme.error);
                return c.maxWidth >= 700 ? Row(crossAxisAlignment: CrossAxisAlignment.start, children: [Expanded(child: below), const SizedBox(width: CardSpacing.gap), Expanded(child: neg)]) : Column(children: [below, neg]);
              }),
            ]),
    );
  }
}
