import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:flutter/material.dart';

import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_ui.dart';

/// Điều chỉnh chênh lệch tồn từ một phiếu tồn đã ghi sổ: xem số đếm so với tồn sổ sách hiện tại, rồi sinh phiếu nhập (thừa) / xuất (thiếu) nháp.
/// Trả id phiếu nháp đầu tiên được tạo (để mở xem lại và ghi sổ), null nếu đóng mà không tạo.
class CountAdjustDialog extends StatefulWidget {
  final int countId;
  const CountAdjustDialog({super.key, required this.countId});

  @override
  State<CountAdjustDialog> createState() => _CountAdjustDialogState();
}

class _CountAdjustDialogState extends State<CountAdjustDialog> {
  List<Map<String, dynamic>> _lines = [];
  bool _loading = true, _busy = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    WhApi.get('/documents/${widget.countId}/adjust-preview').then((d) {
      if (!mounted) return;
      setState(() { _lines = Map<String, dynamic>.from(d as Map).maps('lines').where((l) => (l.dbl('variance') ?? 0) != 0 || l.flag('alreadyAdjusted')).toList(); _loading = false; });
    }).catchError((e) {
      if (mounted) setState(() { _error = serverMsg(e); _loading = false; });
    });
  }

  bool get _canCreate => _lines.any((l) => !l.flag('alreadyAdjusted') && (l.dbl('variance') ?? 0) != 0);

  Future<void> _create() async {
    final s = WarehouseLocalizations.of(context);
    setState(() => _busy = true);
    try {
      final r = Map<String, dynamic>.from(await WhApi.post('/documents/${widget.countId}/adjust', body: <String, dynamic>{}) as Map);
      final first = (r['receipt'] ?? r['issue']) as Map?;
      if (!mounted) return;
      whToast(context, s.whAdjustCreatedOk);
      Navigator.pop(context, first == null ? null : Map<String, dynamic>.from(first).integer('id'));
    } catch (e) {
      if (mounted) { setState(() => _busy = false); whError(context, e); }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    final head = TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.textSecondary);
    Widget cell(String t, {bool right = false, TextStyle? style}) => Padding(padding: const EdgeInsets.symmetric(vertical: 8, horizontal: 4), child: Text(t, textAlign: right ? TextAlign.right : TextAlign.left, style: style));
    return WhDialog(
      title: s.whAdjustVariance,
      width: 720,
      actions: [
        TextButton(onPressed: _busy ? null : () => Navigator.pop(context), child: Text(s.whCancel)),
        FilledButton(onPressed: _busy || !_canCreate ? null : _create, child: Text(s.whAdjustCreate)),
      ],
      child: _loading
          ? const Padding(padding: EdgeInsets.all(24), child: Center(child: CircularProgressIndicator()))
          : _error != null
              ? Text(_error!, style: TextStyle(color: AppTheme.error))
              : _lines.isEmpty
                  ? Padding(padding: const EdgeInsets.all(16), child: Text(s.whAdjustNone))
                  : Table(columnWidths: const {0: FlexColumnWidth(3), 1: FlexColumnWidth(1.2), 2: FlexColumnWidth(1.2), 3: FlexColumnWidth(1.3)}, children: [
                      TableRow(children: [cell(s.whColName, style: head), cell(s.whAdjustColCounted, right: true, style: head), cell(s.whAdjustColBook, right: true, style: head), cell(s.whAdjustColVariance, right: true, style: head)]),
                      for (final l in _lines)
                        TableRow(children: [
                          cell('${l.text('itemName')} · ${l.text('itemCode')}'),
                          cell(whQty(l.dbl('counted'), locale), right: true),
                          cell(whQty(l.dbl('currentBook'), locale), right: true),
                          Padding(padding: const EdgeInsets.symmetric(vertical: 6, horizontal: 4), child: Align(alignment: Alignment.centerRight, child: l.flag('alreadyAdjusted')
                              ? WhChip(s.whAdjustAlready, AppTheme.textSecondary)
                              : Text('${(l.dbl('variance') ?? 0) > 0 ? '+' : ''}${whQty(l.dbl('variance'), locale)}', style: TextStyle(fontWeight: FontWeight.w700, color: (l.dbl('variance') ?? 0) < 0 ? AppTheme.error : AppTheme.success)))),
                        ]),
                    ]),
    );
  }
}
