import 'dart:async';

import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import '../../../data/models/piece.dart';
import '../../../data/repositories/piece_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import '../../widgets/department_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'piece_entry_dialog.dart';

/// Sản lượng theo kỳ: lọc ngày / trạng thái / phòng ban, ghi, sửa, xoá, duyệt / từ chối từng dòng hoặc hàng loạt.
class PieceEntriesTab extends StatefulWidget {
  const PieceEntriesTab({super.key});

  @override
  State<PieceEntriesTab> createState() => _PieceEntriesTabState();
}

class _PieceEntriesTabState extends State<PieceEntriesTab> {
  final _repo = PieceRepository();
  final _searchCtrl = TextEditingController();
  Timer? _debounce;
  DateTime _from = DateTime(companyToday().year, companyToday().month, 1);
  DateTime _to = companyToday();
  String? _status;
  int? _departmentId;
  List<DepartmentFlat> _depts = const [];
  List<PieceEntry> _items = const [];
  int _total = 0;
  double _pageAmount = 0;
  int _page = 0;
  int _size = 25;
  bool _loading = true;
  String? _error;

  bool _can(String p) => AuthService.instance.currentUser?.can(p) ?? false;
  bool get _viewAll => _can('PIECE_VIEW');
  bool get _canEdit => _can('PIECE_EDIT');
  bool get _canWrite => _can('PIECE_SELF') || _canEdit;

  static String _iso(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

  @override
  void initState() {
    super.initState();
    if (_viewAll) {
      DepartmentService.instance.getFlat(permission: 'PIECE_VIEW').then((d) {
        if (mounted) setState(() => _depts = d);
      }).catchError((_) {});
    }
    _load();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final p = await _repo.getEntries(
        from: _iso(_from), to: _iso(_to), status: _status, departmentId: _departmentId,
        keyword: _searchCtrl.text, page: _page, size: _size,
      );
      if (mounted) setState(() { _items = p.items; _total = p.total; _pageAmount = p.pageAmount; _loading = false; });
    } catch (e) {
      if (mounted) setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  void _toast(Object e) => ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));

  Future<void> _edit([PieceEntry? e]) async {
    final ok = await showInstantDialog<bool>(context, (ctx) => PieceEntryDialog(entry: e), barrierDismissible: false);
    if (ok == true) _load();
  }

  Future<void> _delete(PieceEntry e) async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.pieceDeleteEntryConfirm, confirmLabel: s.delete)) return;
    try {
      await _repo.deleteEntry(e.id);
      _load();
    } catch (err) {
      if (mounted) _toast(err);
    }
  }

  Future<void> _approve(PieceEntry e) async {
    try {
      await _repo.approve(e.id);
      _load();
    } catch (err) {
      if (mounted) _toast(err);
    }
  }

  Future<void> _reject(PieceEntry e) async {
    final s = AppLocalizations.of(context);
    final ctrl = TextEditingController();
    final ok = await showInstantDialog<bool>(
      context,
      (ctx) => AlertDialog(
        title: Text(s.pieceRejectTitle),
        content: SizedBox(
          width: 420,
          child: TextField(controller: ctrl, maxLength: 255, decoration: InputDecoration(labelText: s.pieceRejectReason, counterText: '')),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(s.reject)),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await _repo.reject(e.id, ctrl.text.trim());
      _load();
    } catch (err) {
      if (mounted) _toast(err);
    }
  }

  Future<void> _approveAll() async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.pieceApproveAllConfirm, confirmLabel: s.approve)) return;
    try {
      final r = await _repo.approveBulk(_iso(_from), _iso(_to));
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s.pieceApproveAllDone(r.approved, r.skipped))));
      _load();
    } catch (err) {
      if (mounted) _toast(err);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final df = DateFormat('dd/MM/yyyy');
    final fromField = DateField(label: s.fromDate, value: _from, onChanged: (d) { if (d != null) { _from = d; if (_to.isBefore(d)) _to = d; _page = 0; _load(); } });
    final toField = DateField(label: s.toDate, value: _to, onChanged: (d) { if (d != null) { _to = d; if (_from.isAfter(d)) _from = d; _page = 0; _load(); } });
    final statusField = AppDropdown<String?>(
      value: _status,
      label: s.status,
      items: [
        DropdownMenuItem(value: null, child: Text(s.all)),
        DropdownMenuItem(value: 'PENDING', child: Text(s.pending)),
        DropdownMenuItem(value: 'APPROVED', child: Text(s.approved)),
        DropdownMenuItem(value: 'REJECTED', child: Text(s.rejected)),
      ],
      onChanged: (v) { _status = v; _page = 0; _load(); },
    );
    final deptField = DepartmentPickerField(
      departments: _depts, value: _departmentId, label: s.departmentShort, allowAll: true,
      onChanged: (v) { _departmentId = v; _page = 0; _load(); },
    );
    final searchField = SearchTextField(
      controller: _searchCtrl,
      hint: s.pieceSearchEmployee,
      onChanged: (_) {
        _debounce?.cancel();
        _debounce = Timer(const Duration(milliseconds: 400), () { _page = 0; _load(); });
        setState(() {});
      },
      onClear: () { _searchCtrl.clear(); _page = 0; _load(); },
    );
    final addButton = _canWrite ? FilledButton.icon(onPressed: () => _edit(), icon: const Icon(Icons.add, size: 18), label: Text(s.pieceAddEntry)) : null;
    final approveAll = _canEdit
        ? OutlinedButton.icon(onPressed: _approveAll, icon: const Icon(Icons.done_all, size: 18), label: Text(s.pieceApproveAll))
        : null;
    final footer = (!_loading && _error == null && _items.isNotEmpty)
        ? Column(mainAxisSize: MainAxisSize.min, children: [
            Align(
              alignment: Alignment.centerRight,
              child: Padding(
                padding: const EdgeInsets.fromLTRB(16, 4, 16, 4),
                child: Text('${s.pieceAmount}: ${formatMoney(_pageAmount)}${currencySuffix()}', style: const TextStyle(fontWeight: FontWeight.w700)),
              ),
            ),
            PaginationBar(
              total: _total, page: _page, pageSize: _size,
              onPageSizeChanged: (v) { _size = v; _page = 0; _load(); },
              onPrev: _page > 0 ? () { _page--; _load(); } : null,
              onNext: (_page + 1) * _size < _total ? () { _page++; _load(); } : null,
            ),
          ])
        : const SizedBox.shrink();
    final list = ListView(padding: const EdgeInsets.all(16), children: [
      LayoutBuilder(builder: (context, c) {
        final narrow = c.maxWidth < 600;
        if (narrow) {
          return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            Row(children: [Expanded(child: fromField), const SizedBox(width: 8), Expanded(child: toField)]),
            const SizedBox(height: 12),
            Row(children: [
              Expanded(child: statusField),
              if (_viewAll) ...[const SizedBox(width: 8), Expanded(child: deptField)],
            ]),
            if (_viewAll) ...[const SizedBox(height: 12), searchField],
            if (addButton != null || approveAll != null) ...[
              const SizedBox(height: 12),
              Wrap(spacing: 8, runSpacing: 8, children: [if (addButton != null) addButton, if (approveAll != null) approveAll]),
            ],
          ]);
        }
        return Wrap(spacing: 8, runSpacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: [
          SizedBox(width: 170, child: fromField),
          SizedBox(width: 170, child: toField),
          SizedBox(width: 170, child: statusField),
          if (_viewAll) SizedBox(width: 230, child: deptField),
          if (_viewAll) SizedBox(width: 230, child: searchField),
          if (addButton != null) addButton,
          if (approveAll != null) approveAll,
        ]);
      }),
      const SizedBox(height: 12),
      if (_loading)
        const Padding(padding: EdgeInsets.all(32), child: Center(child: CircularProgressIndicator()))
      else if (_error != null)
        Padding(padding: const EdgeInsets.all(16), child: Text(_error!, style: const TextStyle(color: AppTheme.error)))
      else if (_items.isEmpty)
        EmptyState(icon: Icons.precision_manufacturing_outlined, message: s.pieceNoEntries)
      else ...[
        for (final e in _items) _EntryCard(entry: e, df: df, showEmployee: _viewAll || e.employeeName.isNotEmpty && _canEdit,
            onEdit: () => _edit(e), onDelete: () => _delete(e), onApprove: () => _approve(e), onReject: () => _reject(e)),
      ],
    ]);
    // thanh phân trang luôn nằm sát đáy màn hình, danh sách cuộn phía trên
    return Column(children: [Expanded(child: list), footer]);
  }
}

class _EntryCard extends StatelessWidget {
  final PieceEntry entry;
  final DateFormat df;
  final bool showEmployee;
  final VoidCallback onEdit, onDelete, onApprove, onReject;

  const _EntryCard({required this.entry, required this.df, required this.showEmployee, required this.onEdit, required this.onDelete, required this.onApprove, required this.onReject});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final e = entry;
    return Card(
      margin: const EdgeInsets.only(bottom: 8),
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                if (showEmployee) Text('${e.employeeName} · ${e.employeeCode}', style: const TextStyle(fontWeight: FontWeight.w700)),
                Text('${df.format(e.workDate)} · ${e.productName}', style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
              ]),
            ),
            const SizedBox(width: 8),
            Column(crossAxisAlignment: CrossAxisAlignment.end, children: [
              Text('${e.quantity} ${e.unit}', style: const TextStyle(fontWeight: FontWeight.w700)),
              Text(e.amount == null ? '—' : '${formatMoney(e.amount)}${currencySuffix()}', style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
            ]),
          ]),
          const SizedBox(height: 8),
          Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
            StatusBadge.requestStatus(e.status, CoreLocalizations.of(context)),
            if (e.note.isNotEmpty) Text(e.note, style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
            if (e.status == 'REJECTED' && e.rejectReason.isNotEmpty) Text(e.rejectReason, style: const TextStyle(color: AppTheme.error, fontSize: 12)),
            if (e.canReview && e.status != 'APPROVED')
              TextButton.icon(onPressed: onApprove, icon: const Icon(Icons.check, size: 16), label: Text(s.approve)),
            if (e.canReview && e.status != 'REJECTED')
              TextButton.icon(
                onPressed: onReject,
                icon: const Icon(Icons.close, size: 16),
                label: Text(s.reject),
                style: TextButton.styleFrom(foregroundColor: AppTheme.error),
              ),
            if (e.canEdit) IconButton(tooltip: s.edit, onPressed: onEdit, icon: const Icon(Icons.edit_outlined, size: 18), visualDensity: VisualDensity.compact),
            if (e.canEdit) IconButton(tooltip: s.delete, onPressed: onDelete, icon: const Icon(Icons.delete_outline, size: 18), visualDensity: VisualDensity.compact),
          ]),
        ]),
      ),
    );
  }
}
