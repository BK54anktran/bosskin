import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:flutter/material.dart';

import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';

/// Mức dùng thực tế theo kỳ: so các phiếu tồn (đếm) với nhập / xuất đã ghi nhận, kèm cảnh báo.
class UsageScreen extends StatefulWidget {
  const UsageScreen({super.key});

  @override
  State<UsageScreen> createState() => _UsageScreenState();
}

class _UsageScreenState extends State<UsageScreen> {
  List<Map<String, dynamic>> _rows = [], _warehouses = [];
  int? _warehouseId;
  DateTime _from = DateTime.now().subtract(const Duration(days: 30)), _to = DateTime.now();
  String _group = 'month';
  bool _onlyWarnings = false, _loading = false;
  String? _error;
  int _seq = 0;

  @override
  void initState() {
    super.initState();
    WhApi.get('/warehouses', query: {'size': 200, 'active': true}).then((d) {
      final w = Map<String, dynamic>.from(d as Map).maps('content');
      if (!mounted) return;
      setState(() { _warehouses = w; if (w.isNotEmpty) _warehouseId = w.first.integer('id'); });
      _load();
    }).catchError((_) {});
  }

  Future<void> _load() async {
    if (_warehouseId == null) return;
    final my = ++_seq;
    setState(() { _loading = true; _error = null; });
    try {
      final q = {'warehouseId': _warehouseId, 'from': whIsoDate(_from), 'to': whIsoDate(_to), if (!_onlyWarnings) 'groupBy': _group};
      final list = await WhApi.get(_onlyWarnings ? '/stock/count-warnings' : '/stock/usage', query: q) as List;
      if (!mounted || my != _seq) return;
      setState(() { _rows = [for (final e in list) Map<String, dynamic>.from(e as Map)]; _loading = false; });
    } catch (e) {
      if (!mounted || my != _seq) return;
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  Widget _warn(WarehouseLocalizations s, String? w) => switch (w) {
        'NEGATIVE_USAGE' => WhChip(s.whWarnNegative, AppTheme.error),
        'UNRECORDED_HIGH' => WhChip(s.whWarnUnrecorded, AppTheme.warning),
        'NO_COUNT' => WhChip(s.whWarnNoCount, AppTheme.textSecondary),
        _ => WhChip(s.whStatusOk, AppTheme.success),
      };

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    String period(Map<String, dynamic> r) => r.text('periodFrom') == r.text('periodTo') ? whDate(r.str('periodFrom'), locale) : '${whDate(r.str('periodFrom'), locale)} – ${whDate(r.str('periodTo'), locale)}';
    final groups = {'day': s.whGroupDay, 'week': s.whGroupWeek, 'month': s.whGroupMonth, 'quarter': s.whGroupQuarter, 'year': s.whGroupYear};
    return WhShell(
      title: s.whUsageTitle,
      selected: WhNav.usage,
      body: Column(children: [
        WhToolbar(children: [
          SizedBox(width: 200, child: DropdownButtonFormField<int?>(
            // ignore: deprecated_member_use
            value: _warehouseId, isExpanded: true,
            items: [for (final w in _warehouses) DropdownMenuItem(value: w.integer('id'), child: Text('${w.text('code')} · ${w.text('name')}', overflow: TextOverflow.ellipsis))],
            onChanged: (v) { _warehouseId = v; _load(); },
          )),
          WhDateButton(label: s.whFrom, value: _from, onChanged: (d) { _from = d; _load(); }),
          WhDateButton(label: s.whTo, value: _to, onChanged: (d) { _to = d; _load(); }),
          if (!_onlyWarnings) SizedBox(width: 150, child: DropdownButtonFormField<String>(
            // ignore: deprecated_member_use
            value: _group, isExpanded: true, decoration: InputDecoration(labelText: s.whGroupBy),
            items: [for (final e in groups.entries) DropdownMenuItem(value: e.key, child: Text(e.value))],
            onChanged: (v) { _group = v ?? 'month'; _load(); },
          )),
          FilterChip(label: Text(s.whOnlyWarnings), selected: _onlyWarnings, onSelected: (v) { _onlyWarnings = v; _load(); }),
        ]),
        Expanded(
          child: WhList<Map<String, dynamic>>(
            rows: _rows, loading: _loading, error: _error, emptyMessage: s.whUsageEmpty, onRetry: _load,
            columns: [
              WhCol(s.whColName, (r) => Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [Text(r.text('itemName'), style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis), Text('${r.text('itemCode')} · ${period(r)}', style: TextStyle(fontSize: 11, color: AppTheme.textSecondary))]), flex: 2.4),
              WhCol(s.whColCountOpening, (r) => Text(whQty(r.dbl('countOpening'), locale)), flex: 1, numeric: true),
              WhCol(s.whColReceived, (r) => Text(whQty(r.dbl('received'), locale)), flex: 1, numeric: true),
              WhCol(s.whColCountClosing, (r) => Text(whQty(r.dbl('countClosing'), locale)), flex: 1, numeric: true),
              WhCol(s.whColActualUsage, (r) => Text(whQty(r.dbl('actualUsage'), locale), style: const TextStyle(fontWeight: FontWeight.w700)), flex: 1, numeric: true),
              WhCol(s.whColRecorded, (r) => Text(whQty(r.dbl('recorded'), locale)), flex: 1, numeric: true),
              WhCol(s.whColUnrecorded, (r) => Text(whQty(r.dbl('unrecorded'), locale)), flex: 1.1, numeric: true),
              WhCol(s.whColWarning, (r) => _warn(s, r.str('warning')), flex: 2),
            ],
            card: (ctx, r) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Row(children: [Expanded(child: Text(r.text('itemName'), style: const TextStyle(fontWeight: FontWeight.w600))), _warn(s, r.str('warning'))]),
              Text('${r.text('itemCode')} · ${period(r)}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              if (r.dbl('actualUsage') != null) ...[
                const SizedBox(height: 4),
                Text('${s.whColCountOpening} ${whQty(r.dbl('countOpening'), locale)} → ${whQty(r.dbl('countClosing'), locale)} · ${s.whColReceived} ${whQty(r.dbl('received'), locale)}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                Text('${s.whColActualUsage} ${whQty(r.dbl('actualUsage'), locale)} · ${s.whColRecorded} ${whQty(r.dbl('recorded'), locale)} · ${s.whColUnrecorded} ${whQty(r.dbl('unrecorded'), locale)}', style: const TextStyle(fontSize: 12)),
              ],
            ]),
          ),
        ),
      ]),
    );
  }
}
