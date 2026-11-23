import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../../core/wh_permissions.dart';
import '../../../core/wh_routes.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';

/// Tồn kho: 5 cột mặc định (mã, tên, đơn vị, kho, số lượng), bộ chọn cột (nhớ theo máy), xem gộp theo hàng, lọc dưới mức / đang âm.
class StockScreen extends StatefulWidget {
  const StockScreen({super.key});

  @override
  State<StockScreen> createState() => _StockScreenState();
}

class _StockScreenState extends State<StockScreen> {
  static const _prefKey = 'wh_stock_columns';
  static const _optional = ['cost', 'value', 'min', 'group', 'kind'];
  final _search = TextEditingController();
  Set<String> _cols = {};
  List<Map<String, dynamic>> _rows = [], _warehouses = [];
  int _total = 0, _page = 0, _size = 50, _seq = 0;
  int? _warehouseId;
  String _filter = 'all';
  bool _byItem = false, _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    SharedPreferences.getInstance().then((p) {
      if (mounted) setState(() => _cols = (p.getStringList(_prefKey) ?? const []).toSet());
    }).catchError((_) {});
    WhApi.get('/warehouses', query: {'size': 200, 'active': true}).then((d) {
      if (mounted) setState(() => _warehouses = Map<String, dynamic>.from(d as Map).maps('content'));
    }).catchError((_) {});
    _load();
  }

  @override
  void dispose() {
    _search.dispose();
    super.dispose();
  }

  Future<void> _saveCols() async {
    try { (await SharedPreferences.getInstance()).setStringList(_prefKey, _cols.toList()); } catch (_) {}
  }

  Future<void> _load() async {
    final my = ++_seq;
    setState(() { _loading = true; _error = null; });
    try {
      final m = Map<String, dynamic>.from(await WhApi.get('/stock', query: {
        'warehouseId': _warehouseId, 'keyword': _search.text.trim(), 'belowMin': _filter == 'below' ? true : null, 'negative': _filter == 'negative' ? true : null,
        'groupBy': _byItem ? 'item' : 'warehouse', 'page': _page, 'size': _size}) as Map);
      if (!mounted || my != _seq) return;
      setState(() { _rows = m.maps('content'); _total = m.integer('totalElements') ?? 0; _loading = false; });
    } catch (e) {
      if (!mounted || my != _seq) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  void _ledger(Map<String, dynamic> r) {
    final wh = _byItem ? null : r.integer('warehouseId');
    context.go('${WhRoutes.ledger}?itemId=${r.integer('itemId')}${wh == null ? '' : '&warehouseId=$wh'}');
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    final cost = WhPerm.canSeeCost;
    final optional = [for (final o in _optional) if (cost || (o != 'cost' && o != 'value')) o];
    String label(String o) => switch (o) { 'cost' => s.whColAvgCost, 'value' => s.whColValue, 'min' => s.whColMinStatus, 'group' => s.whColGroup, _ => s.whColKind };
    final columns = <WhCol<Map<String, dynamic>>>[
      WhCol(s.whColCode, (r) => Text(r.text('itemCode'), style: const TextStyle(fontWeight: FontWeight.w600)), flex: 1.1),
      WhCol(s.whColName, (r) => Text(r.text('itemName'), overflow: TextOverflow.ellipsis), flex: 2.2),
      WhCol(s.whColUnit, (r) => Text(r.text('unit')), flex: .7),
      if (!_byItem) WhCol(s.whColWarehouse, (r) => Text(r.text('warehouseCode')), flex: 1),
      WhCol(s.whColQuantity, (r) => Text(whQty(r.dbl('quantity'), locale), style: TextStyle(fontWeight: FontWeight.w700, color: (r.dbl('quantity') ?? 0) < 0 ? AppTheme.error : null)), flex: 1.1, numeric: true),
      if (_cols.contains('cost') && cost) WhCol(s.whColAvgCost, (r) => Text(whMoney(r.dbl('avgCost'), locale)), flex: 1.1, numeric: true),
      if (_cols.contains('value') && cost) WhCol(s.whColValue, (r) => Text(whMoney(r.dbl('value'), locale)), flex: 1.3, numeric: true),
      if (_cols.contains('min')) WhCol(s.whColMinStatus, (r) => Row(mainAxisSize: MainAxisSize.min, children: [Text(whQty(r.dbl('minStock'), locale)), const SizedBox(width: 6), whStockStatusChip(s, r.text('status'))]), flex: 1.6),
      if (_cols.contains('group')) WhCol(s.whColGroup, (r) => Text(r.text('itemGroup')), flex: 1.1),
      if (_cols.contains('kind')) WhCol(s.whColKind, (r) => Text(r.text('kind') == 'PRODUCT' ? s.whKindProduct : s.whKindItem), flex: 1),
    ];
    return WhShell(
      title: s.whNavStock,
      selected: WhNav.stock,
      body: Column(children: [
        WhToolbar(children: [
          MenuAnchor(
            builder: (c, ctrl, _) => OutlinedButton.icon(onPressed: () => ctrl.isOpen ? ctrl.close() : ctrl.open(), icon: const Icon(Icons.view_column_outlined, size: 18), label: Text(s.whColumns)),
            menuChildren: [
              for (final o in optional)
                CheckboxMenuButton(closeOnActivate: false, value: _cols.contains(o), onChanged: (v) { setState(() => v == true ? _cols.add(o) : _cols.remove(o)); _saveCols(); }, child: Text(label(o))),
            ],
          ),
          FilterChip(label: Text(s.whGroupByItem), selected: _byItem, onSelected: (v) { _byItem = v; _page = 0; _load(); }),
          SizedBox(width: 190, child: DropdownButtonFormField<int?>(
            // ignore: deprecated_member_use
            value: _warehouseId, isExpanded: true,
            items: [DropdownMenuItem(value: null, child: Text(s.whAllWarehouses)), for (final w in _warehouses) DropdownMenuItem(value: w.integer('id'), child: Text('${w.text('code')} · ${w.text('name')}', overflow: TextOverflow.ellipsis))],
            onChanged: (v) { _warehouseId = v; _page = 0; _load(); },
          )),
          SizedBox(width: 190, child: DropdownButtonFormField<String>(
            // ignore: deprecated_member_use
            value: _filter, isExpanded: true,
            items: [DropdownMenuItem(value: 'all', child: Text(s.whFilterAll)), DropdownMenuItem(value: 'below', child: Text(s.whFilterBelowMin)), DropdownMenuItem(value: 'negative', child: Text(s.whFilterNegative))],
            onChanged: (v) { _filter = v ?? 'all'; _page = 0; _load(); },
          )),
          SizedBox(width: 220, child: SearchTextField(controller: _search, hint: s.whSearchItemHint, onChanged: (_) { _page = 0; _load(); }, onClear: () { _search.clear(); _page = 0; _load(); })),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whStockEmpty, onRetry: _load, onTap: _ledger,
            rowColor: (r) => (r.dbl('quantity') ?? 0) < 0 ? AppTheme.tint(AppTheme.error) : null,
            columns: columns,
            card: (ctx, r) => Row(children: [
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(r.text('itemName'), style: const TextStyle(fontWeight: FontWeight.w600)),
                Text([r.text('itemCode'), if (!_byItem) r.text('warehouseCode')].join(' · '), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                if (_cols.contains('value') && cost) Text('${s.whColValue}: ${whMoney(r.dbl('value'), locale)}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ])),
              Text('${whQty(r.dbl('quantity'), locale)} ${r.text('unit')}', style: TextStyle(fontWeight: FontWeight.w700, color: (r.dbl('quantity') ?? 0) < 0 ? AppTheme.error : null)),
            ]),
          ),
        ),
        PaginationBar(total: _total, page: _page, pageSize: _size, onPageSizeChanged: (v) { _size = v; _page = 0; _load(); }, onPrev: _page > 0 ? () { _page--; _load(); } : null, onNext: (_page + 1) * _size < _total ? () { _page++; _load(); } : null),
      ]),
    );
  }
}
