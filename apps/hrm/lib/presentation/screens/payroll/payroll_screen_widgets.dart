part of 'payroll_screen.dart';

class _FilterBar extends StatelessWidget {
  final int year, month;
  final List<DepartmentFlat> depts;
  final int? deptId;
  final String? status;
  final bool canCreate;
  final bool exportingPayslips;
  final int selectedCount;
  final void Function(int y, int m, int? d, String? st) onChanged;
  final VoidCallback onGenerate;
  final VoidCallback onExportPayslips;
  final VoidCallback onClearSelection;

  const _FilterBar({
    required this.year,
    required this.month,
    required this.depts,
    this.deptId,
    this.status,
    required this.canCreate,
    required this.exportingPayslips,
    required this.selectedCount,
    required this.onChanged,
    required this.onGenerate,
    required this.onExportPayslips,
    required this.onClearSelection,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isMobile = MediaQuery.of(context).size.width < 600;

    final monthRaw = DropdownButtonFormField<int>(
      initialValue: month,
      isExpanded: true,
      decoration: InputDecoration(labelText: s.month, isDense: true),
      items: List.generate(
          12,
          (i) => DropdownMenuItem(
              value: i + 1, child: Text(s.monthLabel(i + 1)))),
      onChanged: (v) => onChanged(year, v ?? month, deptId, status),
    );
    final yearRaw = TextFormField(
      initialValue: year.toString(),
      decoration: InputDecoration(labelText: s.year, isDense: true),
      keyboardType: TextInputType.number,
      onFieldSubmitted: (v) {
        final y = int.tryParse(v);
        if (y != null && y > 2000) onChanged(y, month, deptId, status);
      },
    );
    final statusRaw = DropdownButtonFormField<String?>(
      initialValue: status,
      isExpanded: true,
      decoration: InputDecoration(labelText: s.status, isDense: true),
      items: [
        DropdownMenuItem(value: null, child: Text(s.all)),
        DropdownMenuItem(value: 'DRAFT', child: Text(s.payrollStatusDraft)),
        DropdownMenuItem(
            value: 'APPROVED', child: Text(s.payrollStatusApproved)),
        DropdownMenuItem(value: 'PAID', child: Text(s.payrollStatusPaid)),
      ],
      onChanged: (v) => onChanged(year, month, deptId, v),
    );
    final deptRaw = depts.isNotEmpty
        ? DepartmentPickerField(
            departments: depts,
            value: deptId,
            label: s.department,
            allowAll: true,
            compact: true,
            onChanged: (v) => onChanged(year, month, v, status),
          )
        : null;

    final monthField = SizedBox(width: 130, child: monthRaw);
    final yearField = SizedBox(width: 90, child: yearRaw);
    final statusField = SizedBox(width: 140, child: statusRaw);
    final deptField = deptRaw != null ? SizedBox(width: 180, child: deptRaw) : null;

    final generateBtn = canCreate
        ? FilledButton.icon(
            onPressed: onGenerate,
            icon: const Icon(Icons.add, size: 16),
            label: Text(s.payrollGenerateBtn),
          )
        : null;

    // Nút export phiếu: khi có selection thì "Xuất phiếu (N)", không thì "Xuất phiếu"
    final exportPayslipsBtn = PermissionGuard(
      permission: 'payroll.view',
      child: selectedCount > 0
          ? Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                OutlinedButton.icon(
                  onPressed: exportingPayslips ? null : onExportPayslips,
                  icon: exportingPayslips
                      ? const SizedBox(
                          width: 14,
                          height: 14,
                          child: CircularProgressIndicator(strokeWidth: 2))
                      : const Icon(Icons.receipt_long_outlined, size: 18),
                  label: Text(s.exportPayslipsSelected(selectedCount)),
                ),
                const SizedBox(width: 4),
                IconButton(
                  onPressed: onClearSelection,
                  icon: const Icon(Icons.close, size: 16),
                  tooltip: s.quickFillClearSelection,
                  visualDensity: VisualDensity.compact,
                ),
              ],
            )
          : OutlinedButton.icon(
              onPressed: exportingPayslips ? null : onExportPayslips,
              icon: exportingPayslips
                  ? const SizedBox(
                      width: 14,
                      height: 14,
                      child: CircularProgressIndicator(strokeWidth: 2))
                  : const Icon(Icons.receipt_long_outlined, size: 18),
              label: Text(s.exportPayslips),
            ),
    );

    return Container(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
      color: AppTheme.background,
      child: isMobile
          // Điện thoại gọn 2 hàng: [Tháng | Năm | ＋ | ⋯] và [Trạng thái | Phòng ban]; xuất phiếu nằm trong ⋯
          ? Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Row(
                  children: [
                    Expanded(flex: 3, child: monthRaw),
                    const SizedBox(width: 8),
                    Expanded(flex: 2, child: yearRaw),
                    if (canCreate) ...[
                      const SizedBox(width: 4),
                      IconButton.filled(
                        tooltip: s.payrollGenerateBtn,
                        onPressed: onGenerate,
                        icon: const Icon(Icons.add, size: 20),
                      ),
                    ],
                    PermissionGuard(
                      permission: 'payroll.view',
                      child: ActionsMenuButton(items: [
                        ActionMenuItem(
                          icon: Icons.receipt_long_outlined,
                          label: selectedCount > 0
                              ? s.exportPayslipsSelected(selectedCount)
                              : s.exportPayslips,
                          onTap: onExportPayslips,
                          loading: exportingPayslips,
                        ),
                        if (selectedCount > 0)
                          ActionMenuItem(
                            icon: Icons.close,
                            label: s.quickFillClearSelection,
                            onTap: onClearSelection,
                          ),
                      ]),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(child: statusRaw),
                    if (deptRaw != null) ...[
                      const SizedBox(width: 8),
                      Expanded(child: deptRaw),
                    ],
                  ],
                ),
              ],
            )
          : Row(
              children: [
                monthField,
                const SizedBox(width: 8),
                yearField,
                if (deptField != null) ...[
                  const SizedBox(width: 8),
                  deptField,
                ],
                const SizedBox(width: 8),
                statusField,
                const Spacer(),
                exportPayslipsBtn,
                if (generateBtn != null) ...[
                  const SizedBox(width: 8),
                  generateBtn,
                ],
              ],
            ),
    );
  }
}

// ─── Payroll card ──────────────────────────────────────────────────────────────

class _PayrollCard extends StatelessWidget {
  final Payroll payroll;
  final bool canApprove, canPay, canEdit;
  final bool selected;
  final VoidCallback onView, onEdit, onApprove, onPay, onDelete, onRecalculate, onQuickAdd;
  final VoidCallback onToggleSelect;

  const _PayrollCard({
    required this.payroll,
    required this.canApprove,
    required this.canPay,
    required this.canEdit,
    required this.selected,
    required this.onView,
    required this.onEdit,
    required this.onApprove,
    required this.onPay,
    required this.onDelete,
    required this.onRecalculate,
    required this.onQuickAdd,
    required this.onToggleSelect,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final p = payroll;
    return Card(
      margin: EdgeInsets.zero,
      child: InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: onView,
        child: Padding(
          padding: const EdgeInsets.all(14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(p.employeeName,
                            style: const TextStyle(
                                fontWeight: FontWeight.w700, fontSize: 15)),
                        Row(
                          children: [
                            if (p.departmentName != null)
                              Text(p.departmentName!,
                                  style: TextStyle(
                                      fontSize: 12,
                                      color: AppTheme.textSecondary)),
                            if (p.salaryGradeCode != null) ...[
                              if (p.departmentName != null)
                                Text(' · ',
                                    style: TextStyle(
                                        fontSize: 12,
                                        color: AppTheme.textSecondary)),
                              Text(
                                  '${p.salaryGradeCode} — ${p.salaryGradeName}',
                                  style: const TextStyle(
                                      fontSize: 12, color: AppTheme.primary)),
                            ],
                          ],
                        ),
                      ],
                    ),
                  ),
                  _StatusChip(p.status),
                  const SizedBox(width: 4),
                  InkWell(
                    onTap: onToggleSelect,
                    borderRadius: BorderRadius.circular(4),
                    child: IgnorePointer(
                      child: Checkbox(
                        value: selected,
                        onChanged: (_) {},
                        visualDensity: VisualDensity.compact,
                        materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                      ),
                    ),
                  ),
                  if (p.status == PayrollStatus.draft && canEdit)
                    PopupMenuButton<String>(
                      tooltip: s.moreActions,
                      icon: const Icon(Icons.more_vert),
                      onSelected: (v) {
                        switch (v) {
                          case 'edit': onEdit();
                          case 'recalculate': onRecalculate();
                          case 'quickAdd': onQuickAdd();
                          case 'delete': onDelete();
                        }
                      },
                      itemBuilder: (_) => [
                        PopupMenuItem(value: 'quickAdd', child: Text(s.payQuickAddItem)),
                        PopupMenuItem(value: 'edit', child: Text(s.payrollEdit)),
                        PopupMenuItem(value: 'recalculate', child: Text(s.payrollRecalculateTooltip)),
                        PopupMenuItem(value: 'delete', child: Text(s.delete, style: const TextStyle(color: AppTheme.error))),
                      ],
                    ),
                ],
              ),
              const SizedBox(height: 10),
              Row(
                children: [
                  _InfoTile(label: s.baseSalary, value: _fmt(p.baseSalary)),
                  const SizedBox(width: 16),
                  _InfoTile(label: s.grossSalary, value: _fmt(p.grossSalary)),
                  const SizedBox(width: 16),
                  _InfoTile(
                      label: s.netSalary,
                      value: _fmt(p.netSalary),
                      valueStyle: TextStyle(
                          fontWeight: FontWeight.w700,
                          color: p.netSalary < 0
                              ? AppTheme.error
                              : AppTheme.secondary,
                          fontSize: 14)),
                ],
              ),
              if (p.presentDays != null) ...[
                const SizedBox(height: 6),
                Text(
                  '${s.presentDays}: ${p.presentDays}/${formatDays(p.standardWorkDays ?? 22)}'
                  '   ${s.dayShiftHours}: ${(p.dayHours ?? 0).toStringAsFixed(1)}h'
                  '   ${s.nightShiftHours}: ${(p.nightHours ?? 0).toStringAsFixed(1)}h'
                  '   ${s.otDayShift}: ${(p.dayOt ?? 0).toStringAsFixed(1)}h'
                  '   ${s.otNightShift}: ${(p.nightOt ?? 0).toStringAsFixed(1)}h',
                  style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                ),
              ],
              if ((p.status == PayrollStatus.draft && canEdit) || (p.status == PayrollStatus.approved && canPay)) ...[
                const SizedBox(height: 10),
                Row(
                  mainAxisAlignment: MainAxisAlignment.end,
                  children: [
                    if (p.status == PayrollStatus.draft && canEdit) ...[
                      FilledButton(
                          onPressed: canApprove ? onApprove : null,
                          child: Text(s.payrollApprove)),
                    ],
                    if (p.status == PayrollStatus.approved && canPay)
                      FilledButton(onPressed: onPay, child: Text(s.payrollPay)),
                  ],
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

class _InfoTile extends StatelessWidget {
  final String label, value;
  final TextStyle? valueStyle;
  const _InfoTile({required this.label, required this.value, this.valueStyle});

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label,
              style:
                  TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
          Text(value,
              style:
                  valueStyle ?? const TextStyle(fontWeight: FontWeight.w600)),
        ],
      );
}

class _StatusChip extends StatelessWidget {
  final PayrollStatus status;
  const _StatusChip(this.status);

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final (label, color) = switch (status) {
      PayrollStatus.approved => (s.payrollStatusApproved, AppTheme.primary),
      PayrollStatus.paid => (s.payrollStatusPaid, AppTheme.secondary),
      _ => (s.payrollStatusDraft, AppTheme.warning),
    };
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(20),
      ),
      child: Text(label,
          style: TextStyle(
              fontSize: 12, fontWeight: FontWeight.w600, color: color)),
    );
  }
}

// ─── Pick formula dialog ───────────────────────────────────────────────────────
