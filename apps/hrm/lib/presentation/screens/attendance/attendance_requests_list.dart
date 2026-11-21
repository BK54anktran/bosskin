part of 'attendance_requests_screen.dart';

class _FilterPanel extends StatefulWidget {
  final TextEditingController searchCtrl;
  final String filterType;
  final DateTime? filterFrom;
  final DateTime? filterTo;
  final List<DepartmentFlat> departments;
  final int? filterDepartmentId;
  final bool otEnabled;
  final ValueChanged<String> onSearchChanged;
  final ValueChanged<String> onTypeChanged;
  final VoidCallback onPickFrom;
  final VoidCallback onPickTo;
  final ValueChanged<int?> onDepartmentChanged;
  final VoidCallback onClear;

  const _FilterPanel({
    required this.searchCtrl,
    required this.filterType,
    required this.filterFrom,
    required this.filterTo,
    required this.departments,
    required this.filterDepartmentId,
    this.otEnabled = true,
    required this.onSearchChanged,
    required this.onTypeChanged,
    required this.onPickFrom,
    required this.onPickTo,
    required this.onDepartmentChanged,
    required this.onClear,
  });

  @override
  State<_FilterPanel> createState() => _FilterPanelState();
}

class _FilterPanelState extends State<_FilterPanel> {
  bool _expanded = false;

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final dateFmt = DateFormat('dd/MM/yyyy', localeCode(context));
    final hasFilters = widget.searchCtrl.text.trim().isNotEmpty ||
        widget.filterType != 'ALL' ||
        widget.filterFrom != null ||
        widget.filterTo != null ||
        widget.filterDepartmentId != null;
    final isMobile = MediaQuery.of(context).size.width < 600;

    Widget dateButton({
      required String label,
      required DateTime? value,
      required VoidCallback onTap,
    }) {
      return InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(8),
        child: Container(
          width: 150,
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
          decoration: BoxDecoration(
            color: AppTheme.background,
            borderRadius: BorderRadius.circular(8),
            border: Border.all(color: AppTheme.border),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(label,
                  style: TextStyle(
                      fontSize: 11, color: AppTheme.textSecondary)),
              const SizedBox(height: 2),
              Text(
                value == null ? s.all : dateFmt.format(value),
                style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.w600,
                ),
              ),
            ],
          ),
        ),
      );
    }

    final advancedFilters = Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const SizedBox(height: 8),
        Wrap(
          spacing: 12,
          runSpacing: 8,
          children: [
            SizedBox(
              width: 180,
              child: DropdownButtonFormField<String>(
                initialValue: widget.filterType,
                isExpanded: true,
                decoration: InputDecoration(
                  labelText: s.requestType,
                  border: const OutlineInputBorder(),
                  isDense: true,
                ),
                items: [
                  DropdownMenuItem(value: 'ALL', child: Text(s.all)),
                  DropdownMenuItem(value: 'CHECK_IN', child: Text(s.checkIn)),
                  DropdownMenuItem(value: 'CHECK_OUT', child: Text(s.checkOut)),
                  if (widget.otEnabled)
                    DropdownMenuItem(value: 'OT', child: Text(s.overtime)),
                  DropdownMenuItem(value: 'EXTRA', child: Text(s.extraHours)),
                ],
                onChanged: (v) {
                  if (v != null) widget.onTypeChanged(v);
                },
              ),
            ),
            DepartmentPickerField(
              departments: widget.departments,
              value: widget.filterDepartmentId,
              allowAll: true,
              allLabel: s.all,
              label: s.department,
              compact: true,
              onChanged: widget.onDepartmentChanged,
            ),
          ],
        ),
        const SizedBox(height: 8),
        Wrap(
          spacing: 12,
          runSpacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            dateButton(label: s.fromDate, value: widget.filterFrom, onTap: widget.onPickFrom),
            dateButton(label: s.toDate, value: widget.filterTo, onTap: widget.onPickTo),
            TextButton.icon(
              onPressed: hasFilters ? widget.onClear : null,
              icon: const Icon(Icons.clear_all_outlined),
              label: Text(s.clearFilters),
            ),
          ],
        ),
      ],
    );

    return Container(
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: AppTheme.background,
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: AppTheme.border),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            children: [
              Expanded(
                child: SearchTextField(
                  controller: widget.searchCtrl,
                  onChanged: widget.onSearchChanged,
                  onClear: () => widget.onSearchChanged(''),
                ),
              ),
              if (isMobile) ...[
                const SizedBox(width: 8),
                Stack(
                  clipBehavior: Clip.none,
                  children: [
                    IconButton(
                      onPressed: () => setState(() => _expanded = !_expanded),
                      icon: Icon(
                        _expanded ? Icons.filter_list_off : Icons.filter_list,
                        color: hasFilters ? AppTheme.primary : AppTheme.textSecondary,
                      ),
                      tooltip: s.clearFilters,
                    ),
                    if (hasFilters && !_expanded)
                      Positioned(
                        right: 6,
                        top: 6,
                        child: Container(
                          width: 8,
                          height: 8,
                          decoration: const BoxDecoration(
                            color: AppTheme.primary,
                            shape: BoxShape.circle,
                          ),
                        ),
                      ),
                  ],
                ),
              ],
            ],
          ),
          if (!isMobile || _expanded) advancedFilters,
        ],
      ),
    );
  }
}

class _Badge extends StatelessWidget {
  final int count;
  const _Badge(this.count);

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 2),
      decoration: BoxDecoration(
        color: AppTheme.error,
        borderRadius: BorderRadius.circular(10),
      ),
      child: Text(
        '$count',
        style: const TextStyle(
          color: Colors.white,
          fontSize: 11,
          fontWeight: FontWeight.w700,
        ),
      ),
    );
  }
}

class _RequestList extends StatefulWidget {
  final List<AttendanceChangeRequest> requests;
  final bool canApprove;
  final bool acting;
  final int? currentEmployeeId;
  final Future<void> Function(AttendanceChangeRequest)? onApprove;
  final Future<void> Function(AttendanceChangeRequest)? onReject;
  final Future<void> Function(AttendanceChangeRequest)? onCancel;
  final String emptyMessage;

  final int total;
  final int page;
  final int pageSize;
  final ValueChanged<int> onPage;
  final ValueChanged<int> onPageSize;

  const _RequestList({
    required this.requests,
    required this.total,
    required this.page,
    required this.pageSize,
    required this.onPage,
    required this.onPageSize,
    required this.canApprove,
    required this.acting,
    required this.currentEmployeeId,
    this.onApprove,
    this.onReject,
    this.onCancel,
    required this.emptyMessage,
  });

  @override
  State<_RequestList> createState() => _RequestListState();
}

class _RequestListState extends State<_RequestList> {

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (widget.requests.isEmpty) {
      return EmptyState(message: widget.emptyMessage);
    }
    final paged = widget.requests;
    return Column(
      children: [
        Expanded(
          child: ListView.separated(
            padding: const EdgeInsets.fromLTRB(16, 12, 16, 16),
            itemCount: paged.length,
            separatorBuilder: (_, __) => const SizedBox(height: 12),
            itemBuilder: (_, i) {
              final r = paged[i];
        final statusColor = switch (r.status) {
          'APPROVED' => AppTheme.secondary,
          'REJECTED' => AppTheme.error,
          'CANCELLED' => AppTheme.textSecondary,
          _ => AppTheme.warning,
        };
        final statusLabel = switch (r.status) {
          'APPROVED' => s.approved,
          'REJECTED' => s.rejected,
          'CANCELLED' => s.cancelled,
          _ => s.pending,
        };
        final processedLabel = switch (r.status) {
          'APPROVED' => s.approve,
          'REJECTED' => s.rejected,
          'CANCELLED' => s.cancel,
          _ => s.processingBy,
        };
        final isOwner =
            widget.currentEmployeeId != null && widget.currentEmployeeId == r.employeeId;

        return Container(
          padding: const EdgeInsets.all(16),
          decoration: BoxDecoration(
            color: AppTheme.background,
            borderRadius: BorderRadius.circular(8),
            border: Border.all(color: AppTheme.border),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  CircleAvatar(
                    radius: 18,
                    backgroundColor: AppTheme.primary.withValues(alpha: 0.1),
                    child: Text(
                      r.employeeName[0].toUpperCase(),
                      style: const TextStyle(
                        color: AppTheme.primary,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                  ),
                  const SizedBox(width: 10),
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          r.employeeName,
                          style: const TextStyle(fontWeight: FontWeight.w700),
                        ),
                        Text(
                          '${r.departmentName} • ${_requestTypeLabel(s, r.requestType)}'
                          '${(r.requestType == 'OT' || r.requestType == 'EXTRA') && r.requestedOvertimePeriod != null ? ' • ${_periodLabel(s, r.requestedOvertimePeriod)}' : ''}'
                          '${r.requestType == 'OT' && r.requestedOvertimeScope != null ? ' • ${_scopeLabel(s, r.requestedOvertimeScope)}' : ''}',
                          style: TextStyle(
                            fontSize: 12,
                            color: AppTheme.textSecondary,
                          ),
                        ),
                      ],
                    ),
                  ),
                  Container(
                    padding:
                        const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                    decoration: BoxDecoration(
                      color: statusColor.withValues(alpha: 0.12),
                      borderRadius: BorderRadius.circular(8),
                    ),
                    child: Text(
                      statusLabel,
                      style: TextStyle(
                        fontSize: 11,
                        fontWeight: FontWeight.w600,
                        color: statusColor,
                      ),
                    ),
                  ),
                ],
              ),
              const SizedBox(height: 10),
              Text('${s.date}: ${r.requestDate}'),
              const SizedBox(height: 4),
              Text(_detailText(s, r)),
              const SizedBox(height: 4),
              Text(
                '${s.createdAt}: ${_formatDateTime(r.createdAt)}',
                style: TextStyle(color: AppTheme.textSecondary),
              ),
              const SizedBox(height: 4),
              Text(
                '${s.note}: ${(r.note != null && r.note!.trim().isNotEmpty) ? r.note : '-'}',
              ),
              if (r.status != 'PENDING' && r.processedAt != null) ...[
                const SizedBox(height: 4),
                Text(
                  '${r.status == 'APPROVED' ? s.approvedBy : s.rejectedBy}: ${r.processedByName ?? ''}'
                  ' • ${_formatDateTime(r.processedAt)}',
                  style: TextStyle(color: AppTheme.textSecondary),
                ),
              ],
              if (r.adminNote != null && r.adminNote!.trim().isNotEmpty) ...[
                const SizedBox(height: 6),
                Text(
                  '${s.response}: ${r.adminNote}',
                  style: TextStyle(color: AppTheme.textSecondary),
                ),
              ],
              if (widget.canApprove && r.status == 'PENDING') ...[
                const SizedBox(height: 12),
                Row(
                  children: [
                    Expanded(
                      child: FilledButton.icon(
                        onPressed: widget.acting ? null : () => widget.onApprove?.call(r),
                        icon: const Icon(Icons.check),
                        label: Text(s.approve),
                      ),
                    ),
                    const SizedBox(width: 10),
                    Expanded(
                      child: OutlinedButton.icon(
                        onPressed: widget.acting ? null : () => widget.onReject?.call(r),
                        icon: const Icon(Icons.close),
                        label: Text(s.reject),
                      ),
                    ),
                  ],
                ),
              ],
              if (isOwner && r.status == 'PENDING') ...[
                const SizedBox(height: 10),
                SizedBox(
                  width: double.infinity,
                  child: OutlinedButton.icon(
                    onPressed: widget.acting ? null : () => widget.onCancel?.call(r),
                    icon: const Icon(Icons.cancel_outlined),
                    label: Text(s.cancel),
                  ),
                ),
              ],
            ],
          ),
        );
      },
          ),
        ),
        PaginationBar(
          total: widget.total,
          page: widget.page,
          pageSize: widget.pageSize,
          onPageSizeChanged: widget.onPageSize,
          onPrev: widget.page > 0 ? () => widget.onPage(widget.page - 1) : null,
          onNext: (widget.page + 1) * widget.pageSize < widget.total ? () => widget.onPage(widget.page + 1) : null,
        ),
      ],
    );
  }

  String _detailText(AppLocalizations s, AttendanceChangeRequest r) {
    if (r.requestType == 'CHECK_IN') {
      return '${s.checkInRequest}: ${r.requestedCheckIn ?? ''}';
    }
    if (r.requestType == 'CHECK_OUT') {
      return '${s.checkOutRequest}: ${r.requestedCheckOut ?? ''}';
    }
    if (r.requestType == 'OT' && r.requestedOvertimeFrom != null) {
      return '${s.overtime}: ${r.requestedOvertimeFrom} – ${r.requestedOvertimeTo ?? ''}';
    }
    final minutes = r.requestedOvertimeMinutes ?? 0;
    final hh = minutes ~/ 60;
    final mm = minutes % 60;
    final duration = '${hh.toString().padLeft(2, '0')}:${mm.toString().padLeft(2, '0')}';
    final period = _periodLabel(s, r.requestedOvertimePeriod);
    if (r.requestType == 'EXTRA') {
      return '${s.extraHours}${period.isNotEmpty ? ' ($period)' : ''}: $duration';
    }
    final scope = _scopeLabel(s, r.requestedOvertimeScope);
    final tags = [
      if (period.isNotEmpty) period,
      if (scope.isNotEmpty) scope,
    ].join(' • ');
    return '${s.overtime}${tags.isNotEmpty ? ' ($tags)' : ''}: $duration';
  }
}
