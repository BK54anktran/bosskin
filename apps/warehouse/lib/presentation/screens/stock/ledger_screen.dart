import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../core/wh_permissions.dart';
import '../../../core/wh_routes.dart';
import '../../../data/models/wh_item_hit.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_item_search_field.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';

/// Thẻ kho của MỘT hàng: tồn đầu kỳ, từng phát sinh (nhập / xuất / chuyển) theo thứ tự ghi sổ, tồn cuối kỳ.
class LedgerScreen extends StatefulWidget {
  final int? itemId;
  final int? warehouseId;
  const LedgerScreen({super.key, this.itemId, this.warehouseId});

  @override
  State<LedgerScreen> createState() => _LedgerScreenState();
}

class _LedgerScreenState extends State<LedgerScreen> {
  List<Map<String, dynamic>> _rows = [], _warehouses = [];
  Map<String, dynamic>? _item;
  double _opening = 0, _closing = 0;
  int _total = 0, _page = 0, _size = 50, _seq = 0;
  int? _warehouseId;
  DateTime? _from, _to;
  bool _loading = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _warehouseId = widget.warehouseId;
    WhApi.get('/warehouses', query: {'size': 200}).then((d) {
      if (mounted) setState(() => _warehouses = Map<String, dynamic>.from(d as Map).maps('content'));
    }).catchError((_) {});
    if (widget.itemId != null) _load();
  }

  Future<void> _load() async {
    final id = widget.itemId;
    if (id == null) return;
    final my = ++_seq;
    setState(() { _loading = true; _error = null; });
    try {
      final m = Map<String, dynamic>.from(await WhApi.get('/stock/ledger', query: {
        'itemId': id, 'warehouseId': _warehouseId, 'from': _from == null ? null : whIsoDate(_from!), 'to': _to == null ? null : whIsoDate(_to!), 'page': _page, 'size': _size}) as Map);
      if (!mounted || my != _seq) return;
      final entries = Map<String, dynamic>.from(m['entries'] as Map);
      setState(() {
        _item = Map<String, dynamic>.from(m['item'] as Map);
        _opening = m.dbl('opening') ?? 0; _closing = m.dbl('closing') ?? 0;
        _rows = entries.maps('content'); _total = entries.integer('totalElements') ?? 0; _loading = false;
      });
    } catch (e) {
      if (!mounted || my != _seq) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  void _pick(WhItemHit h) => context.go('${WhRoutes.ledger}?itemId=${h.id}${_warehouseId == null ? '' : '&warehouseId=$_warehouseId'}');

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    final cost = WhPerm.canSeeCost;
    String desc(Map<String, dynamic> r) => [r.text('description'), if (r.text('forProduct').isNotEmpty) s.whForProduct(r.text('forProduct'))].where((x) => x.isNotEmpty).join(' · ');
    return WhShell(
      title: s.whLedgerTitle,
      selected: WhNav.stock,
      body: Column(children: [
        WhToolbar(children: [
          SizedBox(width: 280, child: WhItemSearchField(clearOnSelect: true, hint: _item == null ? s.whPickItemFirst : '${_item!.text('code')} · ${_item!.text('name')}', warehouseId: _warehouseId, onSelected: _pick)),
          SizedBox(width: 190, child: DropdownButtonFormField<int?>(
            // ignore: deprecated_member_use
            // Danh sách kho tải sau khi mở màn: chưa có kho đang chọn trong danh sách thì tạm hiện "Tất cả kho" (tránh lỗi DropdownButton)
            value: _warehouses.any((w) => w.integer('id') == _warehouseId) ? _warehouseId : null, isExpanded: true,
            items: [DropdownMenuItem(value: null, child: Text(s.whAllWarehouses)), for (final w in _warehouses) DropdownMenuItem(value: w.integer('id'), child: Text('${w.text('code')} · ${w.text('name')}', overflow: TextOverflow.ellipsis))],
            onChanged: (v) { _warehouseId = v; _page = 0; _load(); },
          )),
          WhDateButton(label: s.whFrom, value: _from, onChanged: (d) { _from = d; _page = 0; _load(); }),
          WhDateButton(label: s.whTo, value: _to, onChanged: (d) { _to = d; _page = 0; _load(); }),
        ]),
        if (widget.itemId == null) Expanded(child: Center(child: Text(s.whPickItemFirst, style: TextStyle(color: AppTheme.textSecondary))))
        else ...[
          Padding(padding: const EdgeInsets.fromLTRB(16, 12, 16, 0), child: Row(children: [
            Expanded(child: Text('${s.whLedgerOpening}: ${whQty(_opening, locale)} ${_item?.text('unit') ?? ''}', style: const TextStyle(fontWeight: FontWeight.w600))),
            Text('${s.whLedgerClosing}: ${whQty(_closing, locale)}', style: const TextStyle(fontWeight: FontWeight.w600)),
          ])),
          Expanded(
            child: WhList<Map<String, dynamic>>(
              rows: _rows, loading: _loading, error: _error, emptyMessage: s.whNoResults, onRetry: _load,
              onTap: (r) => context.go(WhRoutes.voucher(r.integer('docId')!)),
              columns: [
                WhCol(s.whColDate, (r) => Text(whDate(r.str('docDate'), locale)), flex: 1),
                WhCol(s.whColDocNo, (r) => Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [Text(r.text('docNo'), style: const TextStyle(fontWeight: FontWeight.w600)), Text(whDocTypeShort(s, r.str('docType')), style: TextStyle(fontSize: 11, color: AppTheme.textSecondary))]), flex: 1.4),
                WhCol(s.whColDescription, (r) => Text(desc(r), overflow: TextOverflow.ellipsis, maxLines: 2), flex: 2.4),
                WhCol(s.whColWarehouse, (r) => Text(r.text('warehouseCode')), flex: .9),
                WhCol(s.whColIn, (r) => Text(whQty(r.dbl('inQty'), locale)), flex: .9, numeric: true),
                WhCol(s.whColOut, (r) => Text(whQty(r.dbl('outQty'), locale)), flex: .9, numeric: true),
                WhCol(s.whColBalance, (r) => Text(whQty(r.dbl('balanceAfter'), locale), style: TextStyle(fontWeight: FontWeight.w600, color: (r.dbl('balanceAfter') ?? 0) < 0 ? AppTheme.error : null)), flex: 1, numeric: true),
                if (cost) WhCol(s.whColUnitPrice, (r) => Text(whMoney(r.dbl('unitCost'), locale)), flex: 1, numeric: true),
                if (cost) WhCol(s.whColValue, (r) => Text(whMoney(r.dbl('value'), locale)), flex: 1.1, numeric: true),
                WhCol(s.whColPostedBy, (r) => Text('${r.text('createdByName')}\n${whDateTime(r.str('postedAt'), locale)}', style: const TextStyle(fontSize: 12)), flex: 1.6),
              ],
              card: (ctx, r) => Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text('${whDate(r.str('docDate'), locale)} · ${r.text('docNo')}', style: const TextStyle(fontWeight: FontWeight.w600)),
                  Text('${whDocTypeShort(s, r.str('docType'))} ${whQty(r.dbl('inQty') ?? r.dbl('outQty'), locale)} · ${desc(r)}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                ])),
                Text(whQty(r.dbl('balanceAfter'), locale), style: const TextStyle(fontWeight: FontWeight.w700)),
              ]),
            ),
          ),
          PaginationBar(total: _total, page: _page, pageSize: _size, onPageSizeChanged: (v) { _size = v; _page = 0; _load(); }, onPrev: _page > 0 ? () { _page--; _load(); } : null, onNext: (_page + 1) * _size < _total ? () { _page++; _load(); } : null),
        ],
      ]),
    );
  }
}
