import 'dart:async';

import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/kpi_utils.dart';
import '../../../data/models/kpi.dart';
import '../../../data/repositories/kpi_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import '../../widgets/document_widgets.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import '../../widgets/department_picker_field.dart';
import '../../widgets/percent_ring.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'kpi_entry_dialog.dart';

/// Bản ghi + kết quả KPI theo kỳ: thẻ điểm từng người, bảng bản ghi trong khoảng ngày của kỳ.
class KpiEntriesTab extends StatefulWidget {
  final List<KpiSet> sets;
  final KpiSet? selected;
  final ValueChanged<int?> onSelect;

  const KpiEntriesTab({super.key, required this.sets, required this.selected, required this.onSelect});

  @override
  State<KpiEntriesTab> createState() => _KpiEntriesTabState();
}

class _KpiEntriesTabState extends State<KpiEntriesTab> {
  final _repo = KpiRepository();
  ({int year, int month})? _period;
  int? _employeeId;
  String? _employeeName;
  int? _departmentId;
  List<DepartmentFlat> _depts = const [];
  final _searchCtrl = TextEditingController();
  Timer? _debounce;
  bool _showEntries = false;
  int? _openRow;
  int _page = 0;
  int _size = 25;
  KpiResultPage? _results;
  List<KpiEntry> _entries = const [];
  int _total = 0;
  bool _loading = false;
  String? _error;

  KpiSet? get _set => widget.selected;
  @override
  void initState() {
    super.initState();
    DepartmentService.instance.getFlat(permission: 'KPI_VIEW').then((d) {
      if (mounted) setState(() => _depts = d);
    }).catchError((_) {});
    _resetPeriod();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _searchCtrl.dispose();
    super.dispose();
  }

  @override
  void didUpdateWidget(covariant KpiEntriesTab old) {
    super.didUpdateWidget(old);
    if (old.selected?.id != widget.selected?.id || old.selected?.version != widget.selected?.version) {
      _employeeId = null;
      _employeeName = null;
      _openRow = null;
      _page = 0;
      _resetPeriod();
    }
  }

  List<({int year, int month})> _periods() {
    final set = _set;
    if (set == null) return const [];
    final now = companyToday();
    final out = <({int year, int month})>[];
    for (final y in [now.year, now.year - 1]) {
      for (final m in set.calcMonths.reversed) {
        out.add((year: y, month: m));
      }
    }
    return out;
  }

  void _resetPeriod() {
    final list = _periods();
    final now = companyToday();
    _period = list.where((p) => p.year * 12 + p.month <= now.year * 12 + now.month).firstOrNull ?? list.lastOrNull;
    _load();
  }

  Future<void> _load() async {
    final set = _set, p = _period;
    if (set == null || p == null) {
      if (mounted) setState(() { _results = null; _entries = const []; _total = 0; });
      return;
    }
    setState(() { _loading = true; _error = null; });
    try {
      final keyword = _searchCtrl.text;
      if (!_showEntries) {
        final res = await _repo.getResults(set.id!, p.year, p.month, departmentId: _departmentId, keyword: keyword, page: _page, size: _size);
        if (mounted) setState(() { _results = res; _total = res.total; _loading = false; });
      } else {
        final res = _results ?? await _repo.getResults(set.id!, p.year, p.month, size: 1);
        final from = res.from ?? DateTime(p.year, p.month, 1);
        final to = res.to ?? DateTime(p.year, p.month + 1, 0);
        String iso(DateTime d) => DateFormat('yyyy-MM-dd').format(d);
        final page = await _repo.getEntries(set.id!, from: iso(from), to: iso(to), employeeId: _employeeId, departmentId: _departmentId, keyword: keyword, page: _page, size: _size);
        if (mounted) setState(() { _results = res; _entries = page.items; _total = page.total; _loading = false; });
      }
    } catch (e) {
      if (mounted) setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  Future<void> _edit([KpiEntry? e]) async {
    final set = _set;
    if (set == null) return;
    final ok = await showInstantDialog<bool>(context, (ctx) => KpiEntryDialog(set: set, entry: e), barrierDismissible: false);
    if (ok == true) _load();
  }

  Future<void> _delete(KpiEntry e) async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.kpiDeleteEntryConfirm, confirmLabel: s.delete)) return;
    try {
      await _repo.deleteEntry(e.id);
      _load();
    } catch (err) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(err)), backgroundColor: AppTheme.error));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final set = _set;
    final user = AuthService.instance.currentUser;
    final canManage = user?.can('KPI_MANAGE') ?? false;
    final periods = _periods();
    final list = ListView(padding: const EdgeInsets.all(16), children: [
      LayoutBuilder(builder: (context, c) {
        final narrow = c.maxWidth < 600;
        final setField = AppDropdown<int>(
          value: set?.id,
          label: s.kpiSelectSet,
          items: [for (final x in widget.sets) DropdownMenuItem(value: x.id, child: Text(x.name, overflow: TextOverflow.ellipsis))],
          onChanged: widget.onSelect,
        );
        final periodField = AppDropdown<({int year, int month})>(
          value: periods.contains(_period) ? _period : null,
          label: s.kpiPeriod,
          items: [for (final p in periods) DropdownMenuItem(value: p, child: Text(s.kpiPeriodItem(p.month, p.year)))],
          onChanged: (v) { _period = v; _page = 0; _results = null; _load(); },
        );
        final deptField = DepartmentPickerField(
          departments: _depts, value: _departmentId, label: s.departmentShort, allowAll: true,
          onChanged: (v) { _departmentId = v; _page = 0; _openRow = null; _load(); },
        );
        final searchField = SearchTextField(
          controller: _searchCtrl,
          hint: s.kpiSearchEmployee,
          onChanged: (_) {
            _debounce?.cancel();
            _debounce = Timer(const Duration(milliseconds: 400), () { _page = 0; _openRow = null; _load(); });
            setState(() {});
          },
          onClear: () { _searchCtrl.clear(); _page = 0; _load(); },
        );
        final addButton = (set != null && (set.canWrite || canManage) && set.active)
            ? FilledButton.icon(onPressed: () => _edit(), icon: const Icon(Icons.add, size: 18), label: Text(s.kpiAddEntry))
            : null;
        if (set == null) return setField;
        if (narrow) {
          return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            Row(children: [Expanded(child: setField), const SizedBox(width: 8), Expanded(child: periodField)]),
            const SizedBox(height: 12),
            Row(children: [Expanded(child: deptField), const SizedBox(width: 8), Expanded(child: searchField)]),
            if (addButton != null) ...[const SizedBox(height: 12), addButton],
          ]);
        }
        return Wrap(spacing: 8, runSpacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: [
          SizedBox(width: 230, child: setField),
          SizedBox(width: 190, child: periodField),
          SizedBox(width: 230, child: deptField),
          SizedBox(width: 230, child: searchField),
          if (addButton != null) addButton,
        ]);
      }),
      if (set != null) ...[
        const SizedBox(height: 12),
        SegmentedButton<bool>(
          showSelectedIcon: false,
          segments: [
            ButtonSegment(value: false, label: Text(s.kpiViewResults)),
            ButtonSegment(value: true, label: Text(s.kpiViewEntries)),
          ],
          selected: {_showEntries},
          onSelectionChanged: (v) { _showEntries = v.first; _page = 0; _results = _showEntries ? _results : null; _load(); },
        ),
      ],
      const SizedBox(height: 12),
      if (_error != null) Text(_error!, style: const TextStyle(color: AppTheme.error)),
      if (set == null) EmptyState(icon: Icons.track_changes_outlined, message: s.kpiNoSets),
      if (set != null && _loading && _results == null) const Center(child: Padding(padding: EdgeInsets.all(24), child: CircularProgressIndicator())),
      if (set != null && _results != null) ...[
        if (_showEntries) ...[
          if (_employeeId != null)
            Align(
              alignment: Alignment.centerLeft,
              child: Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: InputChip(
                  label: Text(s.kpiFilterEmployee(_employeeName ?? '')),
                  onDeleted: () { _employeeId = null; _employeeName = null; _page = 0; _load(); },
                ),
              ),
            ),
          _entriesList(s, set),
        ] else if (_results!.total == 0)
          EmptyState(icon: Icons.groups_outlined, message: s.kpiNoResults)
        else
          _resultList(s),
      ],
    ]);
    // thanh phân trang luôn nằm sát đáy màn hình, danh sách cuộn phía trên
    final showBar = set != null && _results != null && (_showEntries ? _entries.isNotEmpty : _results!.total > 0);
    return Column(children: [
      Expanded(child: list),
      if (showBar)
        PaginationBar(
          total: _total,
          page: _page,
          pageSize: _size,
          onPageSizeChanged: (v) { _size = v; _page = 0; _load(); },
          onPrev: _page > 0 ? () { _page--; _openRow = null; _load(); } : null,
          onNext: (_page + 1) * _size < _total ? () { _page++; _openRow = null; _load(); } : null,
        ),
    ]);
  }

  Color _scoreColor(KpiResultRow r) {
    if (r.missingTarget) return AppTheme.textMuted;
    if (r.score >= 100) return AppTheme.success;
    if (r.score >= 60) return AppTheme.warning;
    return AppTheme.error;
  }

  Widget _chip(String text, Color color) => Container(
        padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 3),
        decoration: BoxDecoration(color: AppTheme.tint(color), borderRadius: BorderRadius.circular(10)),
        child: Text(text, style: TextStyle(fontSize: 12, color: color, fontWeight: FontWeight.w600)),
      );

  Widget _resultList(AppLocalizations s) {
    final r0 = _results!;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Wrap(spacing: 6, runSpacing: 6, children: [
        _chip(s.kpiSummaryHigh(kpiNum(r0.high)), AppTheme.success),
        _chip(s.kpiSummaryMid(kpiNum(r0.mid)), AppTheme.warning),
        _chip(s.kpiSummaryLow(kpiNum(r0.low)), AppTheme.error),
        if (r0.noTarget > 0) _chip(s.kpiSummaryNoTarget(kpiNum(r0.noTarget)), AppTheme.textMuted),
      ]),
      const SizedBox(height: 4),
      for (final r in r0.rows) _resultRow(s, r),
    ]);
  }

  Widget _resultRow(AppLocalizations s, KpiResultRow r) {
    final open = _openRow == r.employeeId;
    final color = _scoreColor(r);
    final sub = '${r.employeeCode}${r.departmentName == null ? '' : ' · ${r.departmentName}'}';
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      MouseRegion(
        cursor: SystemMouseCursors.click,
        child: InkWell(
          onTap: () => setState(() => _openRow = open ? null : r.employeeId),
          child: Padding(
            padding: const EdgeInsets.symmetric(vertical: 8, horizontal: 4),
            child: Row(children: [
              PercentRing(percent: r.score, color: color, text: r.missingTarget ? '—' : '${kpiNum(r.score.round())}%'),
              const SizedBox(width: 12),
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(r.employeeName, maxLines: 1, overflow: TextOverflow.ellipsis, style: const TextStyle(fontWeight: FontWeight.w600)),
                  Text.rich(
                    TextSpan(children: [
                      TextSpan(text: sub),
                      if (r.missingTarget) TextSpan(text: ' · ${s.kpiRowNoTarget}', style: const TextStyle(color: AppTheme.warning)),
                    ]),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                    style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                  ),
                ]),
              ),
              if (!r.missingTarget)
                StatusBadge(
                  label: r.grade == null || r.grade!.isEmpty ? kpiNum(r.factor) : '${r.grade} · ${kpiNum(r.factor)}',
                  color: r.grade == null || r.grade!.isEmpty ? AppTheme.textMuted : AppTheme.primary,
                  fontSize: 12,
                ),
            ]),
          ),
        ),
      ),
      if (open)
        Container(
          margin: const EdgeInsets.only(bottom: 8),
          padding: const EdgeInsets.fromLTRB(12, 10, 12, 4),
          decoration: BoxDecoration(color: AppTheme.surfaceAlt, borderRadius: BorderRadius.circular(12)),
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            for (final i in r.indicators) ...[
              Text(
                i.missingTarget
                    ? s.kpiIndicatorNoTarget(i.label)
                    : s.kpiIndicatorProgress(i.label, kpiNum(i.actual), kpiNum(i.target), kpiNum(i.completion.round())),
                style: TextStyle(fontSize: 12.5, color: i.missingTarget ? AppTheme.warning : AppTheme.textSecondary),
              ),
              Padding(
                padding: const EdgeInsets.only(top: 2, bottom: 8),
                child: LinearProgressIndicator(
                  value: (i.completion / 100).clamp(0, 1).toDouble(),
                  minHeight: 5,
                  borderRadius: BorderRadius.circular(3),
                  color: i.completion >= 100 ? AppTheme.success : (i.completion >= 60 ? AppTheme.warning : AppTheme.error),
                  backgroundColor: AppTheme.border,
                ),
              ),
            ],
            Align(
              alignment: Alignment.centerRight,
              child: TextButton(
                onPressed: () {
                  _employeeId = r.employeeId;
                  _employeeName = r.employeeName;
                  _showEntries = true;
                  _page = 0;
                  _openRow = null;
                  _load();
                },
                child: Text(s.kpiOpenEntries),
              ),
            ),
          ]),
        ),
      Divider(height: 1, color: AppTheme.border),
    ]);
  }

  Widget _entriesList(AppLocalizations s, KpiSet set) {
    if (_entries.isEmpty) return EmptyState(icon: Icons.list_alt_outlined, message: s.kpiNoEntries);
    final fields = set.spec.fields;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      for (final e in _entries)
        Card(
          margin: const EdgeInsets.only(bottom: 8),
          child: Padding(
            padding: const EdgeInsets.fromLTRB(12, 8, 4, 8),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text('${DateFormat('dd/MM/yyyy').format(e.entryDate)} · ${e.employeeName}', style: const TextStyle(fontWeight: FontWeight.w700)),
                  const SizedBox(height: 4),
                  Wrap(spacing: 16, runSpacing: 2, children: [
                    for (final f in fields)
                      if (f.type != 'FILE' && e.values[f.code] != null && e.values[f.code].toString().isNotEmpty)
                        Text('${f.label}: ${kpiValueText(s, f, e.values[f.code])}', style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
                  ]),
                  if (e.files.isNotEmpty)
                    Padding(
                      padding: const EdgeInsets.only(top: 4),
                      child: Wrap(spacing: 6, runSpacing: 4, children: [
                        for (final f in e.files)
                          ActionChip(
                            avatar: Icon(f.contentType.startsWith('image/') ? Icons.image_outlined : Icons.description_outlined, size: 16),
                            label: Text(f.fileName, overflow: TextOverflow.ellipsis),
                            onPressed: () => downloadDocument(context, () => _repo.fileLink(f.id)),
                          ),
                      ]),
                    ),
                ]),
              ),
              if (e.canEdit) ...[
                IconButton(icon: const Icon(Icons.edit_outlined, size: 20), onPressed: () => _edit(e)),
                IconButton(icon: const Icon(Icons.delete_outline, size: 20, color: AppTheme.error), onPressed: () => _delete(e)),
              ],
            ]),
          ),
        ),
    ]);
  }
}
