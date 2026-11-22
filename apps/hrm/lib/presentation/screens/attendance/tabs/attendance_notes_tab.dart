import 'dart:async';

import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:bosskin/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import '../../../../data/models/punch_note.dart';
import '../../../../data/repositories/attendance_repository.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';

/// Tab "Ghi chú" ở Chấm công: các ghi chú nhân viên nhập lúc chấm vào / ra, lọc theo khoảng ngày và tên / mã nhân viên.
class AttendanceNotesTab extends StatefulWidget {
  const AttendanceNotesTab({super.key});

  @override
  State<AttendanceNotesTab> createState() => _AttendanceNotesTabState();
}

class _AttendanceNotesTabState extends State<AttendanceNotesTab> with AutomaticKeepAliveClientMixin {
  @override
  bool get wantKeepAlive => true;

  final _repo = AttendanceRepository();
  final _searchCtrl = TextEditingController();
  Timer? _debounce;

  late DateTime _from;
  late DateTime _to;
  int _page = 0;
  int _pageSize = 20;
  int _total = 0;
  String _status = 'ALL';
  List<PunchNote> _rows = [];
  bool _loading = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    final today = companyToday();
    _to = today;
    _from = today.subtract(const Duration(days: 6));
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
      final r = await _repo.getPunchNotes(
        from: _from, to: _to, keyword: _searchCtrl.text, status: _status, page: _page, size: _pageSize);
      if (!mounted) return;
      setState(() { _rows = r.rows; _total = r.total; _loading = false; });
    } catch (e) {
      if (mounted) setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  /// V101: tính năng "Xử lý ghi chú" do system admin bật cho công ty → hiện trạng thái; có quyền ATTENDANCE_NOTE_HANDLE mới đổi được.
  bool get _handlingOn => AuthService.instance.currentUser?.hasFeature('ATT_NOTE_HANDLE') ?? false;
  bool get _canHandle => _handlingOn && (AuthService.instance.currentUser?.can('ATTENDANCE_NOTE_HANDLE') ?? false);

  Future<void> _markHandled(PunchNote n) async {
    final s = AppLocalizations.of(context);
    final ctrl = TextEditingController();
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text(s.attendanceNotesMarkDone),
        content: SizedBox(
          width: 420,
          child: SingleChildScrollView(
            child: FormColumn(children: [
              TextField(
                controller: ctrl,
                autofocus: true,
                minLines: 2,
                maxLines: 4,
                maxLength: 500,
                decoration: InputDecoration(labelText: s.attendanceNotesHandleNoteLabel),
              ),
            ]),
          ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(s.confirm)),
        ],
      ),
    );
    final text = ctrl.text;
    ctrl.dispose();
    if (ok != true) return;
    try {
      await _repo.handleNote(n.attendanceId, isCheckIn: n.isCheckIn, note: text);
      if (mounted) _load();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e))));
    }
  }

  Future<void> _unmarkHandled(PunchNote n) async {
    try {
      await _repo.unhandleNote(n.attendanceId, isCheckIn: n.isCheckIn);
      if (mounted) _load();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e))));
    }
  }

  void _refilter() {
    _page = 0;
    _load();
  }

  void _onFrom(DateTime? d) {
    if (d == null) return;
    _from = d;
    if (_to.isBefore(d)) _to = d;
    _refilter();
  }

  void _onTo(DateTime? d) {
    if (d == null) return;
    _to = d;
    if (_from.isAfter(d)) _from = d;
    _refilter();
  }

  void _onSearch(String _) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 400), _refilter);
  }

  @override
  Widget build(BuildContext context) {
    super.build(context);
    final s = AppLocalizations.of(context);
    return Column(children: [
      Container(
        color: AppTheme.background,
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
        child: LayoutBuilder(builder: (context, c) {
          final from = DateField(label: s.fromDate, value: _from, onChanged: _onFrom);
          final to = DateField(label: s.toDate, value: _to, onChanged: _onTo);
          final search = SearchTextField(
            controller: _searchCtrl,
            hint: s.attendanceNotesSearchHint,
            onChanged: (v) { setState(() {}); _onSearch(v); },
            onClear: () { _searchCtrl.clear(); setState(() {}); _refilter(); },
          );
          final statusDd = !_handlingOn ? null : AppDropdown<String>(
            value: _status,
            label: s.attendanceNotesColStatus,
            items: [
              DropdownMenuItem(value: 'ALL', child: Text(s.attendanceNotesStatusAll)),
              DropdownMenuItem(value: 'OPEN', child: Text(s.attendanceNotesStatusOpen)),
              DropdownMenuItem(value: 'DONE', child: Text(s.attendanceNotesStatusDone)),
            ],
            onChanged: (v) {
              if (v == null) return;
              _status = v;
              _refilter();
            },
          );
          if (c.maxWidth < 600) {
            return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              Row(children: [Expanded(child: from), const SizedBox(width: 12), Expanded(child: to)]),
              if (statusDd != null) ...[const SizedBox(height: 12), statusDd],
              const SizedBox(height: 12),
              search,
            ]);
          }
          return Row(children: [
            SizedBox(width: 170, child: from),
            const SizedBox(width: 12),
            SizedBox(width: 170, child: to),
            if (statusDd != null) ...[const SizedBox(width: 12), SizedBox(width: 170, child: statusDd)],
            const SizedBox(width: 12),
            Expanded(child: search),
          ]);
        }),
      ),
      Divider(height: 1, color: AppTheme.border),
      Expanded(child: _body(s)),
      PaginationBar(
        total: _total,
        page: _page,
        pageSize: _pageSize,
        onPageSizeChanged: (v) { _pageSize = v; _refilter(); },
        onPrev: _page > 0 ? () { _page--; _load(); } : null,
        onNext: (_page + 1) * _pageSize < _total ? () { _page++; _load(); } : null,
      ),
    ]);
  }

  Widget _body(AppLocalizations s) {
    if (_loading && _rows.isEmpty) return const Center(child: CircularProgressIndicator());
    if (_error != null) return Center(child: Text(_error!, style: TextStyle(color: AppTheme.textSecondary)));
    if (_rows.isEmpty) return EmptyState(icon: Icons.sticky_note_2_outlined, message: s.attendanceNotesEmpty);
    return LayoutBuilder(builder: (context, c) {
      final narrow = c.maxWidth < 700;
      final dateFmt = DateFormat('dd/MM/yyyy');
      final timeFmt = DateFormat('HH:mm');
      Widget kind(PunchNote n) => StatusBadge(
            label: n.isCheckIn ? s.checkIn : s.checkOut,
            color: n.isCheckIn ? AppTheme.success : AppTheme.warning,
          );
      Widget status(PunchNote n) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            StatusBadge(
              label: n.handled ? s.attendanceNotesStatusDone : s.attendanceNotesStatusOpen,
              color: n.handled ? AppTheme.success : AppTheme.warning,
            ),
            if (n.handled && n.handledByName != null) ...[
              const SizedBox(height: 4),
              Text(
                s.attendanceNotesHandledBy(n.handledByName!, n.handledAt == null ? '' : DateFormat('dd/MM HH:mm').format(n.handledAt!)),
                style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
              ),
            ],
          ]);
      Widget action(PunchNote n) => !_canHandle
          ? const SizedBox.shrink()
          : n.handled
              ? IconButton(
                  tooltip: s.attendanceNotesUndo,
                  icon: const Icon(Icons.undo),
                  onPressed: () => _unmarkHandled(n),
                )
              : IconButton(
                  tooltip: s.attendanceNotesMarkDone,
                  icon: Icon(Icons.task_alt, color: AppTheme.success),
                  onPressed: () => _markHandled(n),
                );
      Widget noteText(PunchNote n) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(n.note),
            if (n.handled && (n.handleNote ?? '').isNotEmpty) ...[
              const SizedBox(height: 4),
              Text(n.handleNote!, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            ],
          ]);
      Widget who(PunchNote n) => Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(n.employeeFullName, style: const TextStyle(fontWeight: FontWeight.w600)),
            Text('${n.employeeCode} · ${n.departmentName}',
                style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
          ]);
      if (narrow) {
        return ListView.separated(
          padding: const EdgeInsets.all(12),
          itemCount: _rows.length,
          separatorBuilder: (_, __) => const SizedBox(height: 8),
          itemBuilder: (_, i) {
            final n = _rows[i];
            return Container(
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: AppTheme.background,
                border: Border.all(color: AppTheme.border),
                borderRadius: BorderRadius.circular(10),
              ),
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Expanded(child: who(n)),
                  const SizedBox(width: 8),
                  Column(crossAxisAlignment: CrossAxisAlignment.end, children: [
                    Text(dateFmt.format(n.date), style: const TextStyle(fontWeight: FontWeight.w500)),
                    const SizedBox(height: 4),
                    Row(mainAxisSize: MainAxisSize.min, children: [
                      kind(n),
                      const SizedBox(width: 6),
                      Text(n.time == null ? '—' : timeFmt.format(n.time!)),
                    ]),
                  ]),
                ]),
                const SizedBox(height: 8),
                noteText(n),
                if (_handlingOn) ...[
                  const SizedBox(height: 8),
                  Row(children: [Expanded(child: status(n)), action(n)]),
                ],
              ]),
            );
          },
        );
      }
      return Column(children: [
        Container(
          color: AppTheme.surfaceAlt,
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
          child: Row(children: [
            Expanded(flex: 4, child: _head(s.employee)),
            Expanded(flex: 2, child: _head(s.date)),
            Expanded(flex: 2, child: _head(s.attendanceNotesColKind)),
            Expanded(flex: 1, child: _head(s.attendanceNotesColTime)),
            Expanded(flex: 6, child: _head(s.note)),
            if (_handlingOn) ...[
              Expanded(flex: 3, child: _head(s.attendanceNotesColStatus)),
              const SizedBox(width: 40),
            ],
          ]),
        ),
        Expanded(
          child: ListView.separated(
            itemCount: _rows.length,
            separatorBuilder: (_, __) => Divider(height: 1, color: AppTheme.border),
            itemBuilder: (_, i) {
              final n = _rows[i];
              return Container(
                color: AppTheme.background,
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
                child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Expanded(flex: 4, child: who(n)),
                  Expanded(flex: 2, child: Text(dateFmt.format(n.date))),
                  Expanded(flex: 2, child: Align(alignment: Alignment.centerLeft, child: kind(n))),
                  Expanded(flex: 1, child: Text(n.time == null ? '—' : timeFmt.format(n.time!))),
                  Expanded(flex: 6, child: noteText(n)),
                  if (_handlingOn) ...[
                    Expanded(flex: 3, child: status(n)),
                    SizedBox(width: 40, child: action(n)),
                  ],
                ]),
              );
            },
          ),
        ),
      ]);
    });
  }

  Widget _head(String t) => Text(t,
      style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.textSecondary));
}
