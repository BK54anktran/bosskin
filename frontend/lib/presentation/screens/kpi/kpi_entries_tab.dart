import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:intl/intl.dart';

import '../../../core/theme/app_theme.dart';
import '../../../core/utils/company_currency_utils.dart';
import '../../../core/utils/dialog_utils.dart';
import '../../../core/utils/error_utils.dart';
import '../../../core/utils/kpi_utils.dart';
import '../../../data/models/kpi.dart';
import '../../../data/repositories/kpi_repository.dart';
import '../../../data/services/auth_service.dart';
import '../../widgets/app_dropdown.dart';
import '../../widgets/document_widgets.dart';
import '../../widgets/empty_state.dart';
import '../../widgets/pagination_bar.dart';
import '../../widgets/searchable_select_field.dart';
import '../../widgets/status_badge.dart';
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
    _resetPeriod();
  }

  @override
  void didUpdateWidget(covariant KpiEntriesTab old) {
    super.didUpdateWidget(old);
    if (old.selected?.id != widget.selected?.id || old.selected?.version != widget.selected?.version) {
      _employeeId = null;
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
      final res = await _repo.getResults(set.id!, p.year, p.month);
      final from = res.from ?? DateTime(p.year, p.month, 1);
      final to = res.to ?? DateTime(p.year, p.month + 1, 0);
      String iso(DateTime d) => DateFormat('yyyy-MM-dd').format(d);
      final page = await _repo.getEntries(set.id!, from: iso(from), to: iso(to), employeeId: _employeeId, page: _page, size: _size);
      if (mounted) setState(() { _results = res; _entries = page.items; _total = page.total; _loading = false; });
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
    final employees = <({int id, String label})>[
      for (final r in _results?.rows ?? const <KpiResultRow>[]) (id: r.employeeId, label: '${r.employeeName} · ${r.employeeCode}'),
    ];
    return ListView(padding: const EdgeInsets.all(16), children: [
      Wrap(spacing: 8, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
        SizedBox(
          width: 230,
          child: AppDropdown<int>(
            value: set?.id,
            label: s.kpiSelectSet,
            items: [for (final x in widget.sets) DropdownMenuItem(value: x.id, child: Text(x.name, overflow: TextOverflow.ellipsis))],
            onChanged: widget.onSelect,
          ),
        ),
        if (set != null)
          SizedBox(
            width: 190,
            child: AppDropdown<({int year, int month})>(
              value: periods.contains(_period) ? _period : null,
              label: s.kpiPeriod,
              items: [for (final p in periods) DropdownMenuItem(value: p, child: Text(s.kpiPeriodItem(p.month, p.year)))],
              onChanged: (v) { _period = v; _page = 0; _load(); },
            ),
          ),
        if (set != null)
          SizedBox(
            width: 230,
            child: SearchableSelectField<int>(
              label: s.kpiEmployee,
              value: _employeeId,
              options: employees,
              onChanged: (v) { _employeeId = v; _page = 0; _load(); },
            ),
          ),
        if (set != null && (set.canWrite || canManage) && set.active)
          FilledButton.icon(onPressed: () => _edit(), icon: const Icon(Icons.add, size: 18), label: Text(s.kpiAddEntry)),
      ]),
      const SizedBox(height: 12),
      if (_error != null) Text(_error!, style: const TextStyle(color: AppTheme.error)),
      if (set == null) EmptyState(icon: Icons.track_changes_outlined, message: s.kpiNoSets),
      if (set != null && _loading && _results == null) const Center(child: Padding(padding: EdgeInsets.all(24), child: CircularProgressIndicator())),
      if (set != null && _results != null) ...[
        if (_results!.rows.isEmpty) EmptyState(icon: Icons.groups_outlined, message: s.kpiNoResults) else _cards(s),
        const SizedBox(height: 12),
        _entriesList(s, set),
      ],
    ]);
  }

  Widget _cards(AppLocalizations s) {
    return LayoutBuilder(builder: (context, c) {
      final w = c.maxWidth < 700 ? c.maxWidth : 340.0;
      return Wrap(spacing: 12, runSpacing: 12, children: [
        for (final r in _results!.rows)
          SizedBox(
            width: w,
            child: Card(
              margin: EdgeInsets.zero,
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text.rich(TextSpan(children: [
                    TextSpan(text: r.employeeName, style: const TextStyle(fontWeight: FontWeight.w700)),
                    TextSpan(
                      text: ' · ${r.employeeCode}${r.departmentName == null ? '' : ' · ${r.departmentName}'}',
                      style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                    ),
                  ])),
                  const SizedBox(height: 4),
                  Wrap(spacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
                    Text('${kpiNum(r.score.round())}%', style: const TextStyle(fontSize: 26, fontWeight: FontWeight.w700, color: AppTheme.primary)),
                    StatusBadge(
                      label: r.grade == null || r.grade!.isEmpty
                          ? s.kpiBelowScale(kpiNum(r.factor))
                          : s.kpiGradeFactor(r.grade!, kpiNum(r.factor)),
                      color: r.grade == null ? AppTheme.textMuted : AppTheme.primary,
                      fontSize: 12,
                    ),
                  ]),
                  const SizedBox(height: 6),
                  for (final i in r.indicators) ...[
                    Text(
                      i.missingTarget
                          ? s.kpiIndicatorNoTarget(i.label)
                          : s.kpiIndicatorProgress(i.label, kpiNum(i.actual), kpiNum(i.target), kpiNum(i.completion.round())),
                      style: TextStyle(fontSize: 12.5, color: i.missingTarget ? AppTheme.warning : AppTheme.textSecondary),
                    ),
                    Padding(
                      padding: const EdgeInsets.only(top: 2, bottom: 6),
                      child: LinearProgressIndicator(value: (i.completion / 100).clamp(0, 1).toDouble(), minHeight: 6, borderRadius: BorderRadius.circular(3)),
                    ),
                  ],
                ]),
              ),
            ),
          ),
      ]);
    });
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
      PaginationBar(
        total: _total,
        page: _page,
        pageSize: _size,
        onPageSizeChanged: (v) { _size = v; _page = 0; _load(); },
        onPrev: _page > 0 ? () { _page--; _load(); } : null,
        onNext: (_page + 1) * _size < _total ? () { _page++; _load(); } : null,
      ),
    ]);
  }
}
