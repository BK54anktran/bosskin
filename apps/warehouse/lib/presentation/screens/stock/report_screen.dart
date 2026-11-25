import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:flutter/material.dart';

import '../../../core/wh_permissions.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';

/// Báo cáo Nhập – Xuất – Tồn theo kỳ (từ sổ kho): theo kho × hàng hoặc gộp theo hàng; giá trị chỉ khi có quyền xem giá vốn.
class ReportScreen extends StatefulWidget {
  const ReportScreen({super.key});

  @override
  State<ReportScreen> createState() => _ReportScreenState();
}

class _ReportScreenState extends State<ReportScreen> {
  final _search = TextEditingController();
  List<Map<String, dynamic>> _rows = [], _warehouses = [];
  Map<String, dynamic> _totals = {};
  int _total = 0, _page = 0, _size = 50, _seq = 0;
  int? _warehouseId;
  DateTime _from = DateTime(DateTime.now().year, DateTime.now().month, 1), _to = DateTime.now();
  bool _byItem = false, _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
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

  Future<void> _load() async {
    final my = ++_seq;
    setState(() { _loading = true; _error = null; });
    try {
      final m = Map<String, dynamic>.from(await WhApi.get('/stock/report', query: {
        'from': whIsoDate(_from), 'to': whIsoDate(_to), 'warehouseId': _warehouseId, 'keyword': _search.text.trim(),
        'groupBy': _byItem ? 'item' : 'warehouse', 'page': _page, 'size': _size}) as Map);
      if (!mounted || my != _seq) return;
      final rows = Map<String, dynamic>.from(m['rows'] as Map);
      setState(() { _rows = rows.maps('content'); _total = rows.integer('totalElements') ?? 0; _totals = Map<String, dynamic>.from((m['totals'] as Map?) ?? const {}); _loading = false; });
    } catch (e) {
      if (!mounted || my != _seq) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    final cost = WhPerm.canSeeCost;
    Widget qty(Map<String, dynamic> r, String k, {bool bold = false}) => Text(whQty(r.dbl(k), locale), style: TextStyle(fontWeight: bold ? FontWeight.w700 : null, color: (r.dbl(k) ?? 0) < 0 ? AppTheme.error : null));
    Widget money(Map<String, dynamic> r, String k) => Text(whMoney(r.dbl(k), locale));
    final columns = <WhCol<Map<String, dynamic>>>[
      WhCol(s.whColName, (r) => Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
        Text(r.text('itemName'), style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis),
        Text([r.text('itemCode'), r.text('unit'), if (!_byItem) r.text('warehouseCode')].join(' · '), style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
      ]), flex: 2.6),
      WhCol(s.whColOpening, (r) => qty(r, 'openingQty'), numeric: true),
      WhCol(s.whColInQty, (r) => qty(r, 'inQty'), numeric: true),
      WhCol(s.whColOutQty, (r) => qty(r, 'outQty'), numeric: true),
      WhCol(s.whColClosing, (r) => qty(r, 'closingQty', bold: true), numeric: true),
      if (cost) WhCol(s.whColOpeningValue, (r) => money(r, 'openingValue'), flex: 1.2, numeric: true),
      if (cost) WhCol(s.whColInValue, (r) => money(r, 'inValue'), flex: 1.2, numeric: true),
      if (cost) WhCol(s.whColOutValue, (r) => money(r, 'outValue'), flex: 1.2, numeric: true),
      if (cost) WhCol(s.whColClosingValue, (r) => money(r, 'closingValue'), flex: 1.2, numeric: true),
    ];
    return WhShell(
      title: s.whNavReport,
      selected: WhNav.report,
      body: Column(children: [
        WhToolbar(children: [
          WhDateButton(label: s.whFrom, value: _from, onChanged: (d) { _from = d; _page = 0; _load(); }),
          WhDateButton(label: s.whTo, value: _to, onChanged: (d) { _to = d; _page = 0; _load(); }),
          FilterChip(label: Text(s.whGroupByItem), selected: _byItem, onSelected: (v) { _byItem = v; _page = 0; _load(); }),
          SizedBox(width: 190, child: DropdownButtonFormField<int?>(
            // ignore: deprecated_member_use
            value: _warehouseId, isExpanded: true,
            items: [DropdownMenuItem(value: null, child: Text(s.whAllWarehouses)), for (final w in _warehouses) DropdownMenuItem(value: w.integer('id'), child: Text('${w.text('code')} · ${w.text('name')}', overflow: TextOverflow.ellipsis))],
            onChanged: (v) { _warehouseId = v; _page = 0; _load(); },
          )),
          SizedBox(width: 220, child: SearchTextField(controller: _search, hint: s.whSearchItemHint, onChanged: (_) { _page = 0; _load(); }, onClear: () { _search.clear(); _page = 0; _load(); })),
        ]),
        if (_rows.isNotEmpty) Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 0),
          child: Wrap(spacing: 20, runSpacing: 4, children: [
            Text(s.whReportTotals, style: const TextStyle(fontWeight: FontWeight.w700)),
            Text('${s.whColOpening} ${whQty(_totals.dbl('openingQty'), locale)}'),
            Text('${s.whColInQty} ${whQty(_totals.dbl('inQty'), locale)}'),
            Text('${s.whColOutQty} ${whQty(_totals.dbl('outQty'), locale)}'),
            Text('${s.whColClosing} ${whQty(_totals.dbl('closingQty'), locale)}', style: const TextStyle(fontWeight: FontWeight.w700)),
            if (cost) Text('${s.whColClosingValue} ${whMoney(_totals.dbl('closingValue'), locale)}', style: const TextStyle(fontWeight: FontWeight.w700)),
          ]),
        ),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whReportEmpty, onRetry: _load,
            columns: columns,
            card: (ctx, r) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text(r.text('itemName'), style: const TextStyle(fontWeight: FontWeight.w600)),
              Text([r.text('itemCode'), r.text('unit'), if (!_byItem) r.text('warehouseCode')].join(' · '), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              const SizedBox(height: 4),
              Text('${s.whColOpening} ${whQty(r.dbl('openingQty'), locale)} · ${s.whColInQty} ${whQty(r.dbl('inQty'), locale)} · ${s.whColOutQty} ${whQty(r.dbl('outQty'), locale)}', style: const TextStyle(fontSize: 12)),
              Text('${s.whColClosing} ${whQty(r.dbl('closingQty'), locale)}${cost ? ' · ${whMoney(r.dbl('closingValue'), locale)}' : ''}', style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w700)),
            ]),
          ),
        ),
        PaginationBar(total: _total, page: _page, pageSize: _size, onPageSizeChanged: (v) { _size = v; _page = 0; _load(); }, onPrev: _page > 0 ? () { _page--; _load(); } : null, onNext: (_page + 1) * _size < _total ? () { _page++; _load(); } : null),
      ]),
    );
  }
}
