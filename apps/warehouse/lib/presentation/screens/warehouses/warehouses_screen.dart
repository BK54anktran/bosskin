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
import 'warehouse_dialog.dart';

/// Kho: danh sách (lọc theo loại), thêm / sửa, gán người, quản lý loại kho.
class WarehousesScreen extends StatefulWidget {
  const WarehousesScreen({super.key});

  @override
  State<WarehousesScreen> createState() => _WarehousesScreenState();
}

class _WarehousesScreenState extends State<WarehousesScreen> {
  final _search = TextEditingController();
  List<Map<String, dynamic>> _rows = [];
  List<Map<String, dynamic>> _types = [];
  int _total = 0, _page = 0, _size = 50, _seq = 0;
  int? _typeId;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _loadTypes();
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
    _search.dispose();
    super.dispose();
  }

  Future<void> _loadTypes() async {
    try {
      final t = await WhApi.get('/warehouse-types') as List;
      if (mounted) setState(() => _types = [for (final e in t) Map<String, dynamic>.from(e as Map)]);
    } catch (_) {}
  }

  Future<void> _load() async {
    final my = ++_seq;
    setState(() { _loading = true; _error = null; });
    try {
      final m = Map<String, dynamic>.from(await WhApi.get('/warehouses', query: {'typeId': _typeId, 'keyword': _search.text.trim(), 'page': _page, 'size': _size}) as Map);
      if (!mounted || my != _seq) return;
      final sel = WhScope.instance.selected;
      final rows = sel == null ? m.maps('content') : m.maps('content').where((w) => w.integer('id') == sel).toList();
      setState(() { _rows = rows; _total = sel == null ? (m.integer('totalElements') ?? 0) : rows.length; _loading = false; });
    } catch (e) {
      if (!mounted || my != _seq) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  Future<void> _open([Map<String, dynamic>? w]) async {
    final ok = await showInstantDialog<bool>(context, (_) => WarehouseDialog(warehouseId: w?.integer('id'), types: _types));
    if (ok == true) {
      _load();
      WhScope.instance.reload();
      if (mounted) whToast(context, WarehouseLocalizations.of(context).whSaved);
    }
  }

  Future<void> _manageTypes() async {
    await showInstantDialog<void>(context, (_) => const WarehouseTypesDialog());
    await _loadTypes();
    _load();
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final manage = WhPerm.canManage;
    return WhShell(
      title: s.whNavWarehouses,
      selected: WhNav.warehouses,
      body: Column(children: [
        WhToolbar(children: [
          if (manage) FilledButton.icon(onPressed: () => _open(), icon: const Icon(Icons.add, size: 18), label: Text(s.whWarehouseAdd)),
          if (manage) OutlinedButton(onPressed: _manageTypes, child: Text(s.whTypesManage)),
          SizedBox(
            width: 200,
            child: DropdownButtonFormField<int?>(
              // ignore: deprecated_member_use
              value: _typeId, isExpanded: true,
              items: [DropdownMenuItem(value: null, child: Text(s.whAllTypes)), for (final t in _types) DropdownMenuItem(value: t.integer('id'), child: Text(t.text('name'), overflow: TextOverflow.ellipsis))],
              onChanged: (v) { _typeId = v; _page = 0; _load(); },
            ),
          ),
          SizedBox(width: 240, child: SearchTextField(controller: _search, onChanged: (_) { _page = 0; _load(); }, onClear: () { _search.clear(); _page = 0; _load(); })),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whWarehousesEmpty, onRetry: _load, onTap: manage ? _open : null,
            columns: [
              WhCol(s.whColCode, (r) => Text(r.text('code'), style: const TextStyle(fontWeight: FontWeight.w600)), flex: 1),
              WhCol(s.whColName, (r) => Text(r.text('name'), overflow: TextOverflow.ellipsis), flex: 2),
              WhCol(s.whColType, (r) => r.text('typeName').isEmpty ? const SizedBox.shrink() : WhChip(r.text('typeName'), AppTheme.textSecondary), flex: 1.4),
              WhCol(s.whColAddress, (r) => Text(r.text('address'), overflow: TextOverflow.ellipsis), flex: 2),
              WhCol(s.whMembers, (r) => Text(s.whMemberCount(r.integer('memberCount') ?? 0)), flex: 1),
              WhCol('', (r) => r.flag('active') ? const SizedBox.shrink() : WhChip(s.whInactiveLabel, AppTheme.textMuted), flex: .9),
            ],
            card: (ctx, r) => Row(children: [
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(r.text('name'), style: const TextStyle(fontWeight: FontWeight.w600)),
                Text([r.text('code'), r.text('address')].where((x) => x.isNotEmpty).join(' · '), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ])),
              if (r.text('typeName').isNotEmpty) WhChip(r.text('typeName'), AppTheme.textSecondary),
              if (!r.flag('active')) Padding(padding: const EdgeInsets.only(left: 6), child: WhChip(s.whInactiveLabel, AppTheme.textMuted)),
            ]),
          ),
        ),
        PaginationBar(total: _total, page: _page, pageSize: _size, onPageSizeChanged: (v) { _size = v; _page = 0; _load(); }, onPrev: _page > 0 ? () { _page--; _load(); } : null, onNext: (_page + 1) * _size < _total ? () { _page++; _load(); } : null),
      ]),
    );
  }
}
