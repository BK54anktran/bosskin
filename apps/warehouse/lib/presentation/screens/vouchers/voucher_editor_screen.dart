import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../core/wh_permissions.dart';
import '../../../core/wh_routes.dart';
import '../../../data/models/wh_item_hit.dart';
import '../../../data/wh_api.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_item_picker_dialog.dart';
import '../../widgets/wh_item_search_field.dart';
import '../../widgets/wh_labels.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';
import 'count_adjust_dialog.dart';
import 'voucher_field_editor.dart';
import 'voucher_paste_dialog.dart';

/// Màn lập / xem một phiếu (đầy đủ, hàng nghìn dòng): đầu phiếu + trường tuỳ chọn, bảng dòng phân trang ở server nhập ngay trên bảng,
/// bốn cách thêm dòng (ô tìm / quét mã vạch, chọn từ danh sách, dán), tổng kết, ghi sổ / huỷ / xoá nháp.
class VoucherEditorScreen extends StatefulWidget {
  final int id;
  const VoucherEditorScreen({super.key, required this.id});

  @override
  State<VoucherEditorScreen> createState() => _VoucherEditorScreenState();
}

class _VoucherEditorScreenState extends State<VoucherEditorScreen> {
  final _searchFocus = FocusNode();
  final _keyword = TextEditingController(), _counterparty = TextEditingController(), _reason = TextEditingController();
  Map<String, dynamic>? _v;
  Map<String, dynamic> _sum = {};
  List<Map<String, dynamic>> _lines = [];
  int _total = 0, _page = 0, _size = 50, _seq = 0;
  bool _uncounted = false, _busy = false;
  int? _focusLineId;
  String? _error;

  @override
  void initState() {
    super.initState();
    _loadAll();
  }

  @override
  void dispose() {
    _searchFocus.dispose();
    _keyword.dispose();
    _counterparty.dispose();
    _reason.dispose();
    super.dispose();
  }

  bool get _draft => _v != null && _v!.text('status') == 'DRAFT' && _v!.flag('canEdit');
  String get _type => _v?.text('docType') ?? '';
  List<Map<String, dynamic>> _fields(String scope) => (_v?.maps('fields') ?? const []).where((f) => f.text('scope') == scope).toList();

  Future<void> _loadVoucher() async {
    try {
      final v = Map<String, dynamic>.from(await WhApi.get('/documents/${widget.id}') as Map);
      if (!mounted) return;
      setState(() { _v = v; _counterparty.text = v.text('counterparty'); _reason.text = v.text('reason'); });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _loadLines({bool summary = true}) async {
    final my = ++_seq;
    try {
      final m = Map<String, dynamic>.from(await WhApi.get('/documents/${widget.id}/lines', query: {'page': _page, 'size': _size, 'keyword': _keyword.text.trim(), 'uncounted': _uncounted}) as Map);
      final sum = summary ? Map<String, dynamic>.from(await WhApi.get('/documents/${widget.id}/lines/summary') as Map) : _sum;
      if (!mounted || my != _seq) return;
      setState(() { _lines = m.maps('content'); _total = m.integer('totalElements') ?? 0; _sum = sum; });
    } catch (e) {
      if (mounted) whError(context, e);
    }
  }

  Future<void> _loadAll() async {
    await _loadVoucher();
    await _loadLines();
  }

  Future<void> _run(Future<void> Function() job) async {
    setState(() => _busy = true);
    try { await job(); } catch (e) { if (mounted) whError(context, e); }
    if (mounted) setState(() => _busy = false);
  }

  Future<void> _addItems(List<int> ids, {bool focusLast = false}) => _run(() async {
        final r = Map<String, dynamic>.from(await WhApi.post('/documents/${widget.id}/lines', body: {'lines': [for (final id in ids) {'itemId': id}]}) as Map);
        final count = r.integer('lineCount') ?? 0;
        _page = count == 0 ? 0 : (count - 1) ~/ _size;
        await _loadVoucher();
        await _loadLines();
        if (focusLast && ids.length == 1) {
          final l = _lines.where((x) => x.integer('itemId') == ids.first).toList();
          if (l.isNotEmpty && mounted) setState(() => _focusLineId = l.first.integer('id'));
        }
      });

  Future<void> _patchLine(Map<String, dynamic> line, Map<String, dynamic> body) async {
    try {
      await WhApi.patch('/documents/${widget.id}/lines/${line.integer('id')}', body: body);
      await _loadLines();
    } catch (e) {
      if (mounted) { whError(context, e); await _loadLines(); }
    }
  }

  Future<void> _deleteLine(Map<String, dynamic> line) => _run(() async {
        await WhApi.delete('/documents/${widget.id}/lines/${line.integer('id')}');
        await _loadVoucher();
        await _loadLines();
      });

  Future<void> _saveHeader() async {
    if (!_draft) return;
    try {
      await WhApi.put('/documents/${widget.id}', body: {'docDate': _v!.str('docDate'), 'warehouseId': _v!.integer('warehouseId'), 'toWarehouseId': _v!.integer('toWarehouseId'), 'counterparty': _counterparty.text, 'reason': _reason.text});
    } catch (e) { if (mounted) whError(context, e); }
  }

  Future<void> _setDate(DateTime d) async {
    _v!['docDate'] = whIsoDate(d);
    setState(() {});
    await _saveHeader();
  }

  Future<void> _saveHeaderField(String code, dynamic value) async {
    try {
      final v = Map<String, dynamic>.from(await WhApi.put('/documents/${widget.id}/fields', body: {'values': {code: value}}) as Map);
      if (mounted) setState(() => _v = v);
    } catch (e) { if (mounted) whError(context, e); }
  }

  Future<void> _post() async {
    final s = WarehouseLocalizations.of(context);
    if (!await confirmDialog(context, message: s.whConfirmPost)) return;
    await _run(() async {
      await WhApi.post('/documents/${widget.id}/post');
      if (mounted) whToast(context, s.whPostedOk);
      await _loadAll();
    });
  }

  Future<void> _cancel() async {
    final s = WarehouseLocalizations.of(context);
    if (!await confirmDialog(context, message: s.whConfirmCancel)) return;
    await _run(() async {
      final r = Map<String, dynamic>.from(await WhApi.post('/documents/${widget.id}/cancel') as Map);
      if (mounted) whToast(context, s.whCancelledOk);
      await _loadAll();
      final rev = r['reversal'];
      if (rev is Map && mounted) context.go(WhRoutes.voucher(Map<String, dynamic>.from(rev).integer('id')!));
    });
  }

  Future<void> _adjust() async {
    final id = await showInstantDialog<int>(context, (_) => CountAdjustDialog(countId: widget.id));
    if (id != null && mounted) context.go(WhRoutes.voucher(id));
  }

  Future<void> _delete() async {
    final s = WarehouseLocalizations.of(context);
    if (!await confirmDialog(context, message: s.whConfirmDelete)) return;
    await _run(() async {
      await WhApi.delete('/documents/${widget.id}');
      if (mounted) context.go(WhRoutes.vouchers);
    });
  }

  Future<void> _print() async {
    final s = WarehouseLocalizations.of(context);
    setState(() => _busy = true);
    try {
      final link = Map<String, dynamic>.from(await WhApi.get('/documents/${widget.id}/pdf-link') as Map);
      await saveFileToDevice(await WhApi.fetchLink(link), '${link['fileName']}');
    } catch (e) {
      if (mounted) whToast(context, '${s.whPrintFailed}: ${serverMsg(e)}');
    }
    if (mounted) setState(() => _busy = false);
  }

  Future<void> _pick() async {
    final hits = await showWhItemPicker(context, excludeIds: {for (final l in _lines) l.integer('itemId')!});
    if (hits != null && hits.isNotEmpty) await _addItems([for (final h in hits) h.id]);
  }

  Future<void> _paste() async {
    final ok = await showInstantDialog<bool>(context, (_) => VoucherPasteDialog(docId: widget.id, withCost: _type == 'RECEIPT'));
    if (ok == true) { await _loadVoucher(); await _loadLines(); }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    final v = _v;
    final title = v == null ? s.whNavVouchers : '${whDocTypeLabel(s, _type)} ${v.text('docNo')}';
    return WhShell(
      title: title,
      selected: WhNav.vouchers,
      actions: [IconButton(tooltip: s.whBackToList, icon: const Icon(Icons.list_alt_outlined), onPressed: () => context.go(WhRoutes.vouchers))],
      body: v == null
          ? Center(child: _error == null ? const CircularProgressIndicator() : Text(_error!, style: TextStyle(color: AppTheme.error)))
          : Column(children: [
              Expanded(child: ListView(padding: const EdgeInsets.all(16), children: [_header(s, v, locale), const SizedBox(height: 12), if (_draft) _toolbar(s), if (_draft) const SizedBox(height: 12), _linesArea(s, locale)])),
              _footer(s, locale),
              PaginationBar(total: _total, page: _page, pageSize: _size, onPageSizeChanged: (n) { _size = n; _page = 0; _loadLines(summary: false); }, onPrev: _page > 0 ? () { _page--; _loadLines(summary: false); } : null, onNext: (_page + 1) * _size < _total ? () { _page++; _loadLines(summary: false); } : null),
            ]),
    );
  }

  Widget _header(WarehouseLocalizations s, Map<String, dynamic> v, String locale) {
    final headerFields = _fields('HEADER');
    final values = Map<String, dynamic>.from((v['headerValues'] as Map?) ?? const {});
    return Card(
      margin: EdgeInsets.zero,
      child: Padding(padding: const EdgeInsets.all(16), child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Wrap(spacing: 10, runSpacing: 10, crossAxisAlignment: WrapCrossAlignment.center, children: [
          whStatusChip(s, v.str('status')),
          if (v.text('templateName').isNotEmpty) Text(s.whVoucherFromTemplate(v.text('templateName')), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
          if (v.integer('reversesId') != null) Text(s.whVoucherReversalOf(v.integer('reversesId')!.toString()), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
          const SizedBox(width: 12),
          OutlinedButton.icon(onPressed: _busy ? null : _print, icon: const Icon(Icons.print_outlined, size: 18), label: Text(s.whPrint)),
          if (_draft && WhPerm.canPost) FilledButton.icon(onPressed: _busy ? null : _post, icon: const Icon(Icons.check, size: 18), label: Text(s.whPost)),
          if (_draft) TextButton(onPressed: _busy ? null : _delete, child: Text(s.whDeleteVoucher, style: TextStyle(color: AppTheme.error))),
          if (_type == 'COUNT' && v.text('status') == 'POSTED' && WhPerm.canEdit) OutlinedButton(onPressed: _busy ? null : _adjust, child: Text(s.whAdjustVariance)),
          if (v.text('status') == 'POSTED' && v.flag('canPost') && v.integer('reversesId') == null) OutlinedButton(onPressed: _busy ? null : _cancel, child: Text(s.whCancelVoucher)),
        ]),
        const SizedBox(height: 16),
        Wrap(spacing: 16, runSpacing: 16, children: [
          (_draft ? WhDateButton(label: s.whVoucherDate, value: DateTime.tryParse(v.text('docDate')), lastDate: DateTime.now(), onChanged: _setDate) : _info(s.whVoucherDate, Text(whDate(v.str('docDate'), locale)))),
          _info(v.text('toWarehouseName').isEmpty ? s.whVoucherWarehouse : s.whVoucherFromWarehouse, Text(v.text('warehouseName'))),
          if (v.text('toWarehouseName').isNotEmpty) _info(s.whVoucherToWarehouse, Text(v.text('toWarehouseName'))),
          SizedBox(width: 240, child: TextField(controller: _counterparty, enabled: _draft, onEditingComplete: _saveHeader, onTapOutside: (_) => _saveHeader(), decoration: InputDecoration(labelText: s.whVoucherCounterparty))),
          SizedBox(width: 280, child: TextField(controller: _reason, enabled: _draft, onEditingComplete: _saveHeader, onTapOutside: (_) => _saveHeader(), decoration: InputDecoration(labelText: s.whVoucherReason))),
          for (final f in headerFields) SizedBox(width: 240, child: VoucherFieldEditor(def: f, value: values[f.text('code')], enabled: _draft, onChanged: (x) => _saveHeaderField(f.text('code'), x))),
        ]),
      ])),
    );
  }

  Widget _info(String label, Widget child) => Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [Text(label, style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)), const SizedBox(height: 4), child]);

  Widget _toolbar(WarehouseLocalizations s) => Wrap(spacing: 10, runSpacing: 10, crossAxisAlignment: WrapCrossAlignment.center, children: [
        SizedBox(width: 340, child: WhItemSearchField(focusNode: _searchFocus, warehouseId: _v!.integer('warehouseId'), hint: s.whAddLineHint, onSelected: (WhItemHit h) => _addItems([h.id], focusLast: true))),
        OutlinedButton.icon(onPressed: _pick, icon: const Icon(Icons.checklist, size: 18), label: Text(s.whPickFromList)),
        OutlinedButton.icon(onPressed: _paste, icon: const Icon(Icons.content_paste, size: 18), label: Text(s.whPasteExcel)),
        if (_type == 'COUNT') FilterChip(label: Text(s.whOnlyUncounted), selected: _uncounted, onSelected: (v) { _uncounted = v; _page = 0; _loadLines(summary: false); }),
        SizedBox(width: 200, child: TextField(controller: _keyword, onChanged: (_) { _page = 0; _loadLines(summary: false); }, decoration: InputDecoration(hintText: s.whSearchItemHint, prefixIcon: const Icon(Icons.filter_list, size: 18)))),
      ]);

  Widget _footer(WarehouseLocalizations s, String locale) {
    final neg = _sum.integer('negativeCount') ?? 0, unc = _sum.integer('uncountedCount') ?? 0;
    return Container(
      width: double.infinity, color: AppTheme.surfaceAlt, padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
      child: Wrap(spacing: 16, runSpacing: 4, children: [
        Text(s.whSummaryLines(_sum.integer('lineCount') ?? _total), style: const TextStyle(fontWeight: FontWeight.w600)),
        Text(s.whSummaryTotal(whQty(_sum.dbl('totalQuantity'), locale))),
        if (neg > 0) Text(s.whSummaryNegative(neg), style: TextStyle(color: AppTheme.warning, fontWeight: FontWeight.w600)),
        if (unc > 0) Text(s.whSummaryUncounted(unc), style: TextStyle(color: AppTheme.textSecondary)),
      ]),
    );
  }

  Widget _linesArea(WarehouseLocalizations s, String locale) {
    if (_lines.isEmpty) return Padding(padding: const EdgeInsets.all(32), child: Center(child: Text(s.whNoResults, style: TextStyle(color: AppTheme.textSecondary))));
    final lineFields = _fields('LINE');
    final withCost = _type == 'RECEIPT' && (WhPerm.canSeeCost || _draft);
    return LayoutBuilder(builder: (context, c) {
      final wide = c.maxWidth >= 760;
      return Container(
        decoration: BoxDecoration(color: AppTheme.background, borderRadius: BorderRadius.circular(10), border: Border.all(color: AppTheme.border)),
        clipBehavior: Clip.antiAlias,
        child: Column(children: [
          if (wide) _lineHeader(s, lineFields, withCost),
          for (var i = 0; i < _lines.length; i++) ...[
            if (i > 0 || wide) Divider(height: 1, color: AppTheme.border),
            _LineRow(key: ValueKey('${_lines[i]['id']}'), line: _lines[i], index: _page * _size + i + 1, wide: wide, draft: _draft, type: _type, withCost: withCost, lineFields: lineFields, locale: locale,
                autofocus: _focusLineId == _lines[i].integer('id'), onPatch: (b) => _patchLine(_lines[i], b), onDelete: () => _deleteLine(_lines[i]), onDone: () => _searchFocus.requestFocus()),
          ],
        ]),
      );
    });
  }

  Widget _lineHeader(WarehouseLocalizations s, List<Map<String, dynamic>> lineFields, bool withCost) {
    Widget h(String t, {int flex = 1, bool right = false, bool input = false}) => Expanded(flex: flex, child: Padding(padding: EdgeInsets.only(left: input ? 8 : 0, right: input && right ? 12 : 0), child: Text(t, textAlign: right ? TextAlign.right : TextAlign.left, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.textSecondary))));
    return Container(
      color: AppTheme.surfaceAlt, padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
      child: Row(children: [
        SizedBox(width: 36, child: Text('#', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary))), h(s.whColCode, flex: 12), h(s.whColName, flex: 26), h(s.whColUnit, flex: 7),
        if (_type != 'COUNT') h(s.whColStock, flex: 11, right: true) else h(s.whColBookQty, flex: 11, right: true),
        h(_type == 'COUNT' ? s.whColCountedQty : s.whColQuantity, flex: 14, right: true, input: true),
        if (withCost) h(s.whColUnitPrice, flex: 13, right: true, input: true),
        for (final f in lineFields) h(f.text('label'), flex: 14, input: true),
        const SizedBox(width: 40),
      ]),
    );
  }
}

/// Một dòng hàng: bảng (desktop) hoặc thẻ (điện thoại); số lượng, đơn giá, trường dòng sửa ngay trên dòng, lưu khi rời ô / Enter.
class _LineRow extends StatefulWidget {
  final Map<String, dynamic> line;
  final int index;
  final bool wide, draft, withCost, autofocus;
  final String type, locale;
  final List<Map<String, dynamic>> lineFields;
  final void Function(Map<String, dynamic> body) onPatch;
  final VoidCallback onDelete, onDone;
  const _LineRow({super.key, required this.line, required this.index, required this.wide, required this.draft, required this.type, required this.withCost, required this.lineFields, required this.locale, required this.autofocus, required this.onPatch, required this.onDelete, required this.onDone});

  @override
  State<_LineRow> createState() => _LineRowState();
}

class _LineRowState extends State<_LineRow> {
  late final TextEditingController _qty = TextEditingController(text: _fmt(widget.line.dbl('quantity')));
  late final TextEditingController _cost = TextEditingController(text: _fmt(widget.line.dbl('unitCost')));
  final FocusNode _qtyFocus = FocusNode(), _costFocus = FocusNode();

  String _fmt(double? v) => v == null ? '' : (v == v.roundToDouble() ? v.toInt().toString() : v.toString());

  @override
  void initState() {
    super.initState();
    _qtyFocus.addListener(() { if (!_qtyFocus.hasFocus) _commitQty(); });
    _costFocus.addListener(() { if (!_costFocus.hasFocus) _commitCost(); });
    if (widget.autofocus) WidgetsBinding.instance.addPostFrameCallback((_) => _qtyFocus.requestFocus());
  }

  @override
  void didUpdateWidget(covariant _LineRow old) {
    super.didUpdateWidget(old);
    if (!_qtyFocus.hasFocus && _fmt(widget.line.dbl('quantity')) != _qty.text.trim()) _qty.text = _fmt(widget.line.dbl('quantity'));
    if (!_costFocus.hasFocus && _fmt(widget.line.dbl('unitCost')) != _cost.text.trim()) _cost.text = _fmt(widget.line.dbl('unitCost'));
  }

  @override
  void dispose() {
    _qty.dispose(); _cost.dispose(); _qtyFocus.dispose(); _costFocus.dispose();
    super.dispose();
  }

  num? _num(String t) => t.trim().isEmpty ? null : num.tryParse(t.trim().replaceAll(',', '.'));

  void _commitQty() {
    final n = _num(_qty.text);
    if (_fmt(n?.toDouble()) == _fmt(widget.line.dbl('quantity'))) return;
    widget.onPatch({'quantity': n});
  }

  void _commitCost() {
    final n = _num(_cost.text);
    if (_fmt(n?.toDouble()) == _fmt(widget.line.dbl('unitCost'))) return;
    widget.onPatch({'unitCost': n});
  }

  Widget _num_(TextEditingController c, FocusNode f, {required VoidCallback onSubmit, bool last = false}) => SizedBox(
        width: widget.wide ? null : 110,
        child: TextField(controller: c, focusNode: f, enabled: widget.draft, keyboardType: TextInputType.number, textAlign: TextAlign.right, textInputAction: last ? TextInputAction.done : TextInputAction.next,
            onSubmitted: (_) { onSubmit(); last ? widget.onDone() : FocusScope.of(context).nextFocus(); }),
      );

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final l = widget.line;
    final neg = l.flag('willBeNegative');
    final parts = l.maps('parts');
    final isCount = widget.type == 'COUNT';
    final fieldVals = Map<String, dynamic>.from((l['fields'] as Map?) ?? const {});
    final stockText = l.dbl('stock') == null ? '' : whQty(l.dbl('stock'), widget.locale);
    final bookText = whQty(l.dbl('bookQuantity'), widget.locale);
    final partsLine = parts.isEmpty ? null : parts.map((p) => '${p.text('itemName')} ${whQty(p.dbl('quantity'), widget.locale)} ${p.text('unit')}').join(' · ');
    final bg = neg ? AppTheme.tint(AppTheme.warning) : null;
    final nameCol = Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      Text(l.text('itemName'), overflow: TextOverflow.ellipsis, style: const TextStyle(fontWeight: FontWeight.w600)),
      if (partsLine != null) Text('↳ $partsLine', style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
      if (neg) Text(s.whWillBeNegative, style: TextStyle(fontSize: 11, color: AppTheme.warning, fontWeight: FontWeight.w600)),
    ]);
    final del = widget.draft ? IconButton(tooltip: s.whLineDeleteTitle, icon: Icon(Icons.close, size: 18, color: AppTheme.textMuted), onPressed: widget.onDelete) : const SizedBox(width: 40);
    if (!widget.wide) {
      return Container(
        color: bg, padding: const EdgeInsets.all(12),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [Expanded(child: nameCol), del]),
          Text('${l.text('itemCode')} · ${l.text('unit')}${isCount ? (bookText.isEmpty ? '' : ' · ${s.whColBookQty} $bookText') : (stockText.isEmpty ? '' : ' · ${s.whColStock.toLowerCase()} $stockText')}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
          const SizedBox(height: 8),
          Wrap(spacing: 10, runSpacing: 10, crossAxisAlignment: WrapCrossAlignment.center, children: [
            _num_(_qty, _qtyFocus, onSubmit: _commitQty, last: !widget.withCost && widget.lineFields.isEmpty),
            if (widget.withCost) _num_(_cost, _costFocus, onSubmit: _commitCost, last: widget.lineFields.isEmpty),
            for (final f in widget.lineFields) SizedBox(width: 180, child: VoucherFieldEditor(def: f, value: fieldVals[f.text('code')], enabled: widget.draft, compact: true, onChanged: (x) => widget.onPatch({'fields': {f.text('code'): x}}))),
          ]),
        ]),
      );
    }
    return Container(
      color: bg, padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
      child: Row(crossAxisAlignment: CrossAxisAlignment.center, children: [
        SizedBox(width: 36, child: Text('${widget.index}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary))),
        Expanded(flex: 12, child: Text(l.text('itemCode'), style: const TextStyle(fontWeight: FontWeight.w600))),
        Expanded(flex: 26, child: nameCol),
        Expanded(flex: 7, child: Text(l.text('unit'))),
        Expanded(flex: 11, child: Text(isCount ? bookText : stockText, textAlign: TextAlign.right, style: TextStyle(color: (l.dbl('stock') ?? 0) < 0 ? AppTheme.error : null))),
        Expanded(flex: 14, child: Padding(padding: const EdgeInsets.only(left: 8), child: _num_(_qty, _qtyFocus, onSubmit: _commitQty, last: !widget.withCost && widget.lineFields.isEmpty))),
        if (widget.withCost) Expanded(flex: 13, child: Padding(padding: const EdgeInsets.only(left: 8), child: _num_(_cost, _costFocus, onSubmit: _commitCost, last: widget.lineFields.isEmpty))),
        for (final f in widget.lineFields) Expanded(flex: 14, child: Padding(padding: const EdgeInsets.only(left: 8), child: VoucherFieldEditor(def: f, value: fieldVals[f.text('code')], enabled: widget.draft, compact: true, onChanged: (x) => widget.onPatch({'fields': {f.text('code'): x}})))),
        SizedBox(width: 40, child: del),
      ]),
    );
  }
}
