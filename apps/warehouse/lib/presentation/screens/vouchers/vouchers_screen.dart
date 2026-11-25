import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../core/wh_permissions.dart';
import '../../../core/wh_routes.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';
import 'voucher_create_dialog.dart';

/// Danh sách phiếu: lọc loại / trạng thái / kho / từ khoá, phân trang ở server; bấm một phiếu để mở màn lập / xem phiếu.
class VouchersScreen extends StatefulWidget {
  const VouchersScreen({super.key});

  @override
  State<VouchersScreen> createState() => _VouchersScreenState();
}

class _VouchersScreenState extends State<VouchersScreen> {
  final _search = TextEditingController();
  List<Map<String, dynamic>> _rows = [], _warehouses = [];
  int _total = 0, _page = 0, _size = 50, _seq = 0;
  int? _warehouseId;
  String? _type, _status;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    WhApi.get('/warehouses', query: {'size': 200}).then((d) {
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
      final m = Map<String, dynamic>.from(await WhApi.get('/documents', query: {'type': _type, 'status': _status, 'warehouseId': _warehouseId, 'keyword': _search.text.trim(), 'page': _page, 'size': _size}) as Map);
      if (!mounted || my != _seq) return;
      setState(() { _rows = m.maps('content'); _total = m.integer('totalElements') ?? 0; _loading = false; });
    } catch (e) {
      if (!mounted || my != _seq) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  Future<void> _create() async {
    final id = await showInstantDialog<int>(context, (_) => VoucherCreateDialog(warehouses: _warehouses.where((w) => w.flag('active')).toList()));
    if (id != null && mounted) context.go(WhRoutes.voucher(id));
  }

  Widget _dropdown<T>(T? value, List<DropdownMenuItem<T?>> items, ValueChanged<T?> onChanged, double width) => SizedBox(
        width: width,
        child: DropdownButtonFormField<T?>(
          // ignore: deprecated_member_use
          value: value, isExpanded: true, items: items, onChanged: (v) { onChanged(v); _page = 0; _load(); }),
      );

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    return WhShell(
      title: s.whNavVouchers,
      selected: WhNav.vouchers,
      body: Column(children: [
        WhToolbar(children: [
          if (WhPerm.canEdit) FilledButton.icon(onPressed: _create, icon: const Icon(Icons.add, size: 18), label: Text(s.whVoucherNew)),
          _dropdown<String>(_type, [DropdownMenuItem(value: null, child: Text(s.whAllTypesFilter)), for (final t in const ['RECEIPT', 'ISSUE', 'TRANSFER', 'COUNT']) DropdownMenuItem(value: t, child: Text(whDocTypeLabel(s, t)))], (v) => _type = v, 180),
          _dropdown<String>(_status, [DropdownMenuItem(value: null, child: Text(s.whAllStatuses)), DropdownMenuItem(value: 'DRAFT', child: Text(s.whStatusDraft)), DropdownMenuItem(value: 'POSTED', child: Text(s.whStatusPosted)), DropdownMenuItem(value: 'CANCELLED', child: Text(s.whStatusCancelled))], (v) => _status = v, 170),
          _dropdown<int>(_warehouseId, [DropdownMenuItem(value: null, child: Text(s.whAllWarehouses)), for (final w in _warehouses) DropdownMenuItem(value: w.integer('id'), child: Text('${w.text('code')} · ${w.text('name')}', overflow: TextOverflow.ellipsis))], (v) => _warehouseId = v, 190),
          SizedBox(width: 200, child: SearchTextField(controller: _search, onChanged: (_) { _page = 0; _load(); }, onClear: () { _search.clear(); _page = 0; _load(); })),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whVouchersEmpty, onRetry: _load,
            onTap: (r) => context.go(WhRoutes.voucher(r.integer('id')!)),
            columns: [
              WhCol(s.whColDocNo, (r) => Text(r.text('docNo'), style: const TextStyle(fontWeight: FontWeight.w600)), flex: 1.4),
              WhCol(s.whVoucherType, (r) => Text(whDocTypeShort(s, r.str('docType'))), flex: .8),
              WhCol(s.whColDate, (r) => Text(whDate(r.str('docDate'), locale)), flex: 1),
              WhCol(s.whColWarehouse, (r) => Text(r.text('toWarehouseName').isEmpty ? r.text('warehouseName') : '${r.text('warehouseName')} → ${r.text('toWarehouseName')}', overflow: TextOverflow.ellipsis), flex: 2),
              WhCol(s.whColCounterparty, (r) => Text([r.text('counterparty'), r.text('reason')].where((x) => x.isNotEmpty).join(' · '), overflow: TextOverflow.ellipsis), flex: 2.2),
              WhCol(s.whColLines, (r) => Text('${r.integer('lineCount') ?? 0}'), flex: .7, numeric: true),
              WhCol(s.whColStatus, (r) => whStatusChip(s, r.str('status')), flex: 1.2),
            ],
            card: (ctx, r) => Row(children: [
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text('${r.text('docNo')} · ${whDocTypeShort(s, r.str('docType'))}', style: const TextStyle(fontWeight: FontWeight.w600)),
                Text('${whDate(r.str('docDate'), locale)} · ${r.text('warehouseName')}${r.text('toWarehouseName').isEmpty ? '' : ' → ${r.text('toWarehouseName')}'}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                if (r.text('counterparty').isNotEmpty || r.text('reason').isNotEmpty) Text([r.text('counterparty'), r.text('reason')].where((x) => x.isNotEmpty).join(' · '), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ])),
              whStatusChip(s, r.str('status')),
            ]),
          ),
        ),
        PaginationBar(total: _total, page: _page, pageSize: _size, onPageSizeChanged: (v) { _size = v; _page = 0; _load(); }, onPrev: _page > 0 ? () { _page--; _load(); } : null, onNext: (_page + 1) * _size < _total ? () { _page++; _load(); } : null),
      ]),
    );
  }
}
