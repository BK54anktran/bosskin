import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:flutter/material.dart';

import '../../../core/wh_permissions.dart';
import '../../../core/wh_scope.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';
import 'item_dialog.dart';

/// Hàng hoá: hai tab Sản phẩm / Vật tư, tìm kiếm, phân trang ở server, hộp thêm / sửa (mã khác, định mức).
class ItemsScreen extends StatefulWidget {
  const ItemsScreen({super.key});

  @override
  State<ItemsScreen> createState() => _ItemsScreenState();
}

class _ItemsScreenState extends State<ItemsScreen> with SingleTickerProviderStateMixin {
  late final TabController _tabs = TabController(length: 2, vsync: this)..addListener(() {
      if (!_tabs.indexIsChanging) {
        _page = 0;
        _load();
      }
    });
  final _search = TextEditingController();
  List<Map<String, dynamic>> _rows = [];
  int _total = 0;
  int _page = 0;
  int _size = 50;
  bool _loading = true;
  bool _showInactive = false;
  String? _error;
  int _seq = 0;

  String get _kind => _tabs.index == 0 ? 'PRODUCT' : 'ITEM';

  @override
  void initState() {
    super.initState();
    WhScope.instance.addListener(_onScope);
    _load();
  }

  void _onScope() {
    if (!mounted) return;
    _page = 0;
    _load();
  }

  @override
  void dispose() {
    WhScope.instance.removeListener(_onScope);
    _tabs.dispose();
    _search.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final my = ++_seq;
    setState(() { _loading = true; _error = null; });
    try {
      final data = await WhApi.get('/items', query: {'kind': _kind, 'keyword': _search.text.trim(), 'active': _showInactive ? null : true, 'warehouseId': WhScope.instance.selected, 'page': _page, 'size': _size});
      if (!mounted || my != _seq) return;
      final m = Map<String, dynamic>.from(data as Map);
      setState(() { _rows = m.maps('content'); _total = m.integer('totalElements') ?? 0; _loading = false; });
    } catch (e) {
      if (!mounted || my != _seq) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  Future<void> _open([Map<String, dynamic>? item]) async {
    final saved = await showInstantDialog<bool>(context, (_) => ItemDialog(itemId: item?.integer('id'), initialKind: _kind));
    if (saved == true) {
      _load();
      if (mounted) whToast(context, WarehouseLocalizations.of(context).whSaved);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final canManage = WhPerm.canManage;
    return WhShell(
      title: s.whNavItems,
      selected: WhNav.items,
      body: Column(children: [
        Material(color: AppTheme.surface, child: TabBar(controller: _tabs, isScrollable: true, tabAlignment: TabAlignment.start, tabs: [Tab(text: s.whKindProduct), Tab(text: s.whKindItem)])),
        WhToolbar(children: [
          if (canManage) FilledButton.icon(onPressed: () => _open(), icon: const Icon(Icons.add, size: 18), label: Text(s.whItemAdd)),
          SizedBox(width: 260, child: SearchTextField(controller: _search, hint: s.whSearchItemHint, onChanged: (_) { _page = 0; _load(); }, onClear: () { _search.clear(); _page = 0; _load(); })),
          FilterChip(label: Text(s.whShowInactive), selected: _showInactive, onSelected: (v) { _showInactive = v; _page = 0; _load(); }),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whItemsEmpty, onRetry: _load,
            onTap: canManage ? _open : null,
            columns: [
              WhCol(s.whColCode, (r) => Text(r.text('code'), style: const TextStyle(fontWeight: FontWeight.w600)), flex: 1.1),
              WhCol(s.whColName, (r) => Text(r.text('name'), overflow: TextOverflow.ellipsis), flex: 2.2),
              WhCol(s.whColUnit, (r) => Text(r.text('unit')), flex: .7),
              WhCol(s.whColGroup, (r) => Text(r.text('itemGroup'), overflow: TextOverflow.ellipsis), flex: 1.2),
              if (WhScope.instance.selected != null) WhCol(s.whColStockInWarehouse, (r) => Text(r['stock'] == null ? '' : whQty(r.dbl('stock'))), flex: 1, numeric: true),
              WhCol(s.whColMinStock, (r) => Text(whQty(r.dbl('minStock'))), flex: 1, numeric: true),
              if (_kind == 'PRODUCT') WhCol(s.whFieldKind, (r) => WhChip(r.flag('hasBom') ? s.whItemHasBom : s.whItemNoBom, r.flag('hasBom') ? AppTheme.accent : AppTheme.textSecondary), flex: 1.1),
              WhCol('', (r) => r.flag('active') ? const SizedBox.shrink() : WhChip(s.whInactiveLabel, AppTheme.textMuted), flex: .9),
            ],
            card: (ctx, r) => Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(r.text('name'), style: const TextStyle(fontWeight: FontWeight.w600)),
                const SizedBox(height: 2),
                Text([r.text('code'), r.text('unit'), r.text('itemGroup')].where((x) => x.isNotEmpty).join(' · '), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ])),
              if (_kind == 'PRODUCT') WhChip(r.flag('hasBom') ? s.whItemHasBom : s.whItemNoBom, r.flag('hasBom') ? AppTheme.accent : AppTheme.textSecondary),
              if (!r.flag('active')) Padding(padding: const EdgeInsets.only(left: 6), child: WhChip(s.whInactiveLabel, AppTheme.textMuted)),
            ]),
          ),
        ),
        PaginationBar(total: _total, page: _page, pageSize: _size, onPageSizeChanged: (v) { _size = v; _page = 0; _load(); }, onPrev: _page > 0 ? () { _page--; _load(); } : null, onNext: (_page + 1) * _size < _total ? () { _page++; _load(); } : null),
      ]),
    );
  }
}
