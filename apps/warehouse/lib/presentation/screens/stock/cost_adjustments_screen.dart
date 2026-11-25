import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../core/wh_routes.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';

/// Điều chỉnh giá vốn hàng xuất khi nhập bù (xuất vượt tồn dùng giá tạm, nhập về giá thật thì ghi chênh lệch). Chỉ người xem được giá vốn.
class CostAdjustmentsScreen extends StatefulWidget {
  const CostAdjustmentsScreen({super.key});

  @override
  State<CostAdjustmentsScreen> createState() => _CostAdjustmentsScreenState();
}

class _CostAdjustmentsScreenState extends State<CostAdjustmentsScreen> {
  List<Map<String, dynamic>> _rows = [], _warehouses = [];
  int _total = 0, _page = 0, _size = 50, _seq = 0;
  int? _warehouseId;
  DateTime? _from, _to;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    WhApi.get('/warehouses', query: {'size': 200, 'active': true}).then((d) {
      if (mounted) setState(() => _warehouses = Map<String, dynamic>.from(d as Map).maps('content'));
    }).catchError((_) {});
    _load();
  }

  Future<void> _load() async {
    final my = ++_seq;
    setState(() { _loading = true; _error = null; });
    try {
      final m = Map<String, dynamic>.from(await WhApi.get('/stock/cost-adjustments', query: {
        'warehouseId': _warehouseId, 'from': _from == null ? null : whIsoDate(_from!), 'to': _to == null ? null : whIsoDate(_to!), 'page': _page, 'size': _size}) as Map);
      if (!mounted || my != _seq) return;
      setState(() { _rows = m.maps('content'); _total = m.integer('totalElements') ?? 0; _loading = false; });
    } catch (e) {
      if (!mounted || my != _seq) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    Widget delta(Map<String, dynamic> r) {
      final v = r.dbl('deltaValue') ?? 0;
      return Text('${v > 0 ? '+' : ''}${whMoney(v, locale)}', style: TextStyle(fontWeight: FontWeight.w700, color: v < 0 ? AppTheme.error : AppTheme.success));
    }
    Widget doc(Map<String, dynamic> r, String idKey, String noKey) => r.integer(idKey) == null
        ? (r.text('kind') == 'REVERSAL' ? WhChip(s.whCostAdjustReversal, AppTheme.textSecondary) : const SizedBox.shrink())
        : InkWell(onTap: () => context.go(WhRoutes.voucher(r.integer(idKey)!)), child: Text(r.text(noKey), style: TextStyle(fontWeight: FontWeight.w600, color: AppTheme.primary)));
    return WhShell(
      title: s.whNavCostAdjust,
      selected: WhNav.costAdjust,
      body: Column(children: [
        WhToolbar(children: [
          SizedBox(width: 190, child: DropdownButtonFormField<int?>(
            // ignore: deprecated_member_use
            value: _warehouseId, isExpanded: true,
            items: [DropdownMenuItem(value: null, child: Text(s.whAllWarehouses)), for (final w in _warehouses) DropdownMenuItem(value: w.integer('id'), child: Text('${w.text('code')} · ${w.text('name')}', overflow: TextOverflow.ellipsis))],
            onChanged: (v) { _warehouseId = v; _page = 0; _load(); },
          )),
          WhDateButton(label: s.whFrom, value: _from, onChanged: (d) { _from = d; _page = 0; _load(); }),
          WhDateButton(label: s.whTo, value: _to, onChanged: (d) { _to = d; _page = 0; _load(); }),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whCostAdjustEmpty, onRetry: _load,
            columns: [
              WhCol(s.whColDate, (r) => Text(whDate(r.str('createdAt'), locale)), flex: 1),
              WhCol(s.whColName, (r) => Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
                Text(r.text('itemName'), style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis),
                Text('${r.text('itemCode')} · ${r.text('warehouseCode')}', style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
              ]), flex: 2.0),
              WhCol(s.whColIssueDoc, (r) => doc(r, 'issueDocId', 'issueDocNo'), flex: 1.4),
              WhCol(s.whColReceiptDoc, (r) => doc(r, 'receiptDocId', 'receiptDocNo'), flex: 2.1),
              WhCol(s.whColQuantity, (r) => Text(whQty(r.dbl('quantity'), locale)), flex: 1, numeric: true),
              WhCol(s.whColProvCost, (r) => Text(whMoney(r.dbl('provisionalCost'), locale)), flex: 1, numeric: true),
              WhCol(s.whColActualCost, (r) => Text(whMoney(r.dbl('actualCost'), locale)), flex: 1, numeric: true),
              WhCol(s.whColDelta, delta, flex: 1.3, numeric: true),
            ],
            card: (ctx, r) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Row(children: [Expanded(child: Text(r.text('itemName'), style: const TextStyle(fontWeight: FontWeight.w600))), delta(r)]),
              Text('${r.text('itemCode')} · ${r.text('warehouseCode')} · ${whDate(r.str('createdAt'), locale)}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              const SizedBox(height: 4),
              Text(r.text('kind') == 'REVERSAL'
                  ? '${r.text('issueDocNo')} · ${s.whCostAdjustReversal}'
                  : '${r.text('issueDocNo')} → ${r.text('receiptDocNo')} · ${whQty(r.dbl('quantity'), locale)} x (${whMoney(r.dbl('provisionalCost'), locale)} → ${whMoney(r.dbl('actualCost'), locale)})', style: const TextStyle(fontSize: 12)),
            ]),
          ),
        ),
        PaginationBar(total: _total, page: _page, pageSize: _size, onPageSizeChanged: (v) { _size = v; _page = 0; _load(); }, onPrev: _page > 0 ? () { _page--; _load(); } : null, onNext: (_page + 1) * _size < _total ? () { _page++; _load(); } : null),
      ]),
    );
  }
}
