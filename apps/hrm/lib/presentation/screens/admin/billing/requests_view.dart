import 'package:bosskin/data/repositories/billing_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'package:flutter/material.dart';

import 'billing_table.dart';
import 'billing_utils.dart';
import 'request_detail_dialog.dart';
import 'request_form_dialog.dart';

/// Danh sách đề nghị thanh toán: tổng hợp, tìm kiếm, lọc trạng thái, lập phiếu mới.
class RequestsView extends StatefulWidget {
  final BillingRepository repo;
  final Map<String, dynamic> summary;
  final List<Map<String, dynamic>> items;
  final List<Map<String, dynamic>> plans;
  final Future<void> Function() onChanged; // tải lại tổng hợp / bảng giá / gói của trang cha
  const RequestsView({super.key, required this.repo, required this.summary, required this.items, required this.plans, required this.onChanged});

  @override
  State<RequestsView> createState() => _RequestsViewState();
}

class _RequestsViewState extends State<RequestsView> {
  final _searchCtrl = TextEditingController();
  List<Map<String, dynamic>> _rows = [];
  int _total = 0, _page = 0, _pageSize = 20;
  String? _status;
  String? _sort; // khoá cột đang sắp xếp (null = mới nhất trước)
  bool _asc = true;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final data = await widget.repo.getRequests(status: _status, q: _searchCtrl.text.trim(), page: _page, size: _pageSize, sort: _sort, asc: _asc);
      if (!mounted) return;
      setState(() {
        _rows = (data['content'] as List).cast<Map<String, dynamic>>();
        _total = (data['totalElements'] as num?)?.toInt() ?? _rows.length;
      });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _afterChange() async {
    await _load();
    await widget.onChanged();
  }

  Future<void> _open(int id) async {
    await showDialog<void>(context: context, builder: (_) => RequestDetailDialog(repo: widget.repo, id: id, items: widget.items, plans: widget.plans));
    if (mounted) _afterChange();
  }

  Future<void> _create() async {
    final saved = await showDialog<Map<String, dynamic>>(
        context: context, builder: (_) => RequestFormDialog(repo: widget.repo, items: widget.items, plans: widget.plans));
    if (saved == null || !mounted) return;
    await _afterChange();
    if (mounted) _open((saved['id'] as num).toInt());
  }

  Widget _summary(AppLocalizations s, bool wide) {
    final cards = [
      _SummaryCard(label: s.billingSumOutstanding, value: billingMoney(widget.summary['outstandingTotal'] as num?), sub: s.billingCount((widget.summary['sentCount'] as num?)?.toInt() ?? 0), color: AppTheme.primary),
      _SummaryCard(label: s.billingSumOverdue, value: billingMoney(widget.summary['overdueTotal'] as num?), sub: s.billingCount((widget.summary['overdueCount'] as num?)?.toInt() ?? 0), color: AppTheme.error),
      _SummaryCard(label: s.billingSumPaid, value: billingMoney(widget.summary['paidTotal'] as num?), sub: s.billingCount((widget.summary['paidCount'] as num?)?.toInt() ?? 0), color: AppTheme.secondary),
      _SummaryCard(label: s.billingSumDraft, value: '${widget.summary['draftCount'] ?? 0}', sub: null, color: AppTheme.textSecondary),
    ];
    if (wide) {
      return IntrinsicHeight(
        child: Row(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          for (var i = 0; i < cards.length; i++) ...[
            if (i > 0) const SizedBox(width: 12),
            Expanded(child: cards[i]),
          ],
        ]),
      );
    }
    return LayoutBuilder(builder: (context, c) {
      final w = (c.maxWidth - 12) / 2;
      return Wrap(spacing: 12, runSpacing: 12, children: [for (final card in cards) SizedBox(width: w, child: card)]);
    });
  }

  Widget _search(AppLocalizations s) => SearchTextField(
        controller: _searchCtrl,
        hint: s.billingSearchHint,
        onChanged: (_) { _page = 0; _load(); },
        onClear: () { _page = 0; _load(); },
      );

  List<Widget> _chips(AppLocalizations s) => [
        ChoiceChip(label: Text(s.all), selected: _status == null, onSelected: (_) { setState(() { _status = null; _page = 0; }); _load(); }),
        for (final st in billingStatuses)
          ChoiceChip(label: Text(billingStatusLabel(st, s)), selected: _status == st, onSelected: (_) { setState(() { _status = st; _page = 0; }); _load(); }),
      ];

  Widget _newButton(AppLocalizations s) => MouseRegion(
        cursor: SystemMouseCursors.click,
        child: FilledButton.icon(onPressed: _create, icon: const Icon(Icons.add, size: 18), label: Text(s.billingNew)),
      );

  void _sortBy(String key) {
    setState(() {
      if (_sort == key) {
        _asc = !_asc;
      } else {
        _sort = key;
        _asc = true;
      }
      _page = 0;
    });
    _load();
  }

  Widget _table(AppLocalizations s) {
    Widget txt(String v, {bool bold = false, Color? color}) =>
        Text(v, style: TextStyle(fontSize: 14, fontWeight: bold ? FontWeight.w700 : FontWeight.w400, color: color ?? AppTheme.textPrimary), overflow: TextOverflow.ellipsis);
    return BillingTable(
      columns: [
        BillingColumn(s.billingColNumber, 2, sortKey: 'number'),
        BillingColumn(s.billingCustomer, 4, sortKey: 'customer'),
        BillingColumn(s.billingColPeriod, 4, sortKey: 'period'),
        BillingColumn(s.billingDueDate, 3, sortKey: 'due'),
        BillingColumn(s.status, 2, sortKey: 'status'),
        BillingColumn(s.billingTotal, 2, right: true, sortKey: 'total'),
      ],
      sortKey: _sort,
      sortAsc: _asc,
      onSort: _sortBy,
      rows: [
        for (final r in _rows)
          () {
            final st = r['status'] as String? ?? 'DRAFT';
            final from = r['periodFrom'] as String?, to = r['periodTo'] as String?, due = r['dueDate'] as String?;
            final overdue = r['overdue'] == true;
            final daysToDue = (r['daysToDue'] as num?)?.toInt();
            return <Widget>[
              txt(r['number'] as String? ?? '—', bold: r['number'] != null, color: r['number'] == null ? AppTheme.textMuted : null),
              txt(r['customerName'] as String? ?? ''),
              txt(from != null && to != null ? '${billingDate(from)} – ${billingDate(to)}' : '—', color: AppTheme.textSecondary),
              txt(due == null ? '—' : '${billingDate(due)}${daysToDue != null ? ' · ${billingDaysText(daysToDue, s)}' : ''}',
                  color: overdue ? AppTheme.error : AppTheme.textSecondary),
              StatusBadge(label: billingStatusLabel(st, s), color: billingStatusColor(st)),
              txt(billingMoney(r['total'] as num?), bold: true),
            ];
          }(),
      ],
      onTap: (i) => _open((_rows[i]['id'] as num).toInt()),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return LayoutBuilder(builder: (context, box) {
      final wide = box.maxWidth >= billingWideBreakpoint;
      return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(24, 16, 24, 8),
          child: _summary(s, wide),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(24, 8, 24, 12),
          child: wide
              ? Row(children: [
                  SizedBox(width: 320, child: _search(s)),
                  const SizedBox(width: 16),
                  Expanded(child: Wrap(spacing: 8, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: _chips(s))),
                  const SizedBox(width: 16),
                  _newButton(s),
                ])
              : Wrap(spacing: 12, runSpacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: [
                  SizedBox(width: 320, child: _search(s)),
                  ..._chips(s),
                  _newButton(s),
                ]),
        ),
        Expanded(
          child: _loading
              ? const Center(child: CircularProgressIndicator())
              : _error != null
                  ? EmptyState(icon: Icons.error_outline, message: _error!, actionLabel: s.retry, onAction: _load)
                  : _rows.isEmpty
                      ? EmptyState(icon: Icons.request_quote_outlined, message: s.billingEmpty)
                      : RefreshIndicator(
                          onRefresh: _load,
                          child: wide
                              ? ListView(padding: const EdgeInsets.fromLTRB(24, 0, 24, 24), children: [_table(s)])
                              : ListView.separated(
                                  padding: const EdgeInsets.fromLTRB(24, 8, 24, 24),
                                  itemCount: _rows.length,
                                  separatorBuilder: (_, __) => const SizedBox(height: 10),
                                  itemBuilder: (_, i) => _RequestCard(row: _rows[i], onTap: () => _open((_rows[i]['id'] as num).toInt())),
                                ),
                        ),
        ),
        PaginationBar(
          total: _total,
          page: _page,
          pageSize: _pageSize,
          onPageSizeChanged: (v) { setState(() { _pageSize = v; _page = 0; }); _load(); },
          onPrev: _page > 0 ? () { setState(() => _page--); _load(); } : null,
          onNext: (_page + 1) * _pageSize < _total ? () { setState(() => _page++); _load(); } : null,
        ),
      ]);
    });
  }
}

class _SummaryCard extends StatelessWidget {
  final String label, value;
  final String? sub;
  final Color color;
  const _SummaryCard({required this.label, required this.value, required this.sub, required this.color});

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
      decoration: BoxDecoration(
        color: AppTheme.background,
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: AppTheme.border),
      ),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, mainAxisSize: MainAxisSize.min, children: [
        Text(label, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
        const SizedBox(height: 2),
        Text(value, style: TextStyle(fontSize: 17, fontWeight: FontWeight.w700, color: color)),
        if (sub != null) Text(sub!, style: TextStyle(fontSize: 12, color: AppTheme.textMuted)),
      ]),
    );
  }
}

class _RequestCard extends StatelessWidget {
  final Map<String, dynamic> row;
  final VoidCallback onTap;
  const _RequestCard({required this.row, required this.onTap});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final st = row['status'] as String? ?? 'DRAFT';
    final number = row['number'] as String?;
    final overdue = row['overdue'] == true;
    final daysToDue = (row['daysToDue'] as num?)?.toInt();
    final from = row['periodFrom'] as String?, to = row['periodTo'] as String?;
    final due = row['dueDate'] as String?;
    final small = TextStyle(fontSize: 13, color: AppTheme.textSecondary);
    return Card(
      elevation: 0,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12), side: BorderSide(color: AppTheme.border)),
      child: InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
                  if (number != null) Text(number, style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15, color: AppTheme.textPrimary)),
                  StatusBadge(label: billingStatusLabel(st, s), color: billingStatusColor(st)),
                  if (overdue) StatusBadge(label: s.billingSumOverdue, color: AppTheme.error),
                ]),
                const SizedBox(height: 4),
                Text(row['customerName'] as String? ?? '', style: TextStyle(fontSize: 14, color: AppTheme.textPrimary)),
                const SizedBox(height: 4),
                Wrap(spacing: 16, runSpacing: 2, children: [
                  if (from != null && to != null) Text(s.billingPeriodLine(billingDate(from), billingDate(to)), style: small),
                  if (due != null) Text('${s.billingDueOn(billingDate(due))}${daysToDue != null ? ' · ${billingDaysText(daysToDue, s)}' : ''}',
                      style: small.copyWith(color: overdue ? AppTheme.error : AppTheme.textSecondary)),
                ]),
              ]),
            ),
            const SizedBox(width: 12),
            Text(billingMoney(row['total'] as num?), style: TextStyle(fontWeight: FontWeight.w700, fontSize: 15, color: AppTheme.textPrimary)),
          ]),
        ),
      ),
    );
  }
}
