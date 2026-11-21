part of 'payroll_screen.dart';

class _PayslipDialog extends StatefulWidget {
  final Payroll payroll;
  const _PayslipDialog({required this.payroll});

  @override
  State<_PayslipDialog> createState() => _PayslipDialogState();
}

class _PayslipDialogState extends State<_PayslipDialog> {
  final _repo = PayrollRepository();
  final _formulaRepo = SalaryFormulaRepository();
  bool _exporting = false;
  bool _recalculating = false;

  Future<void> _recalculate() async {
    final s = AppLocalizations.of(context);
    final p = widget.payroll;
    int? formulaId;
    CustomFormulaSnapshot? customFormula;

    if (p.salaryGradeId != null) {
      List<SalaryFormula> formulas = [];
      try { formulas = await _formulaRepo.getAll(gradeId: p.salaryGradeId); } catch (_) {}
      if (!mounted) return;

      final hasCustom = p.customFormula != null;
      if (formulas.length > 1 || hasCustom) {
        final cutoff = DateTime(p.year, p.month, 1);
        final eligible = formulas
            .where((f) => !f.effectiveDate.isAfter(cutoff))
            .toList()
          ..sort((a, b) => b.effectiveDate.compareTo(a.effectiveDate));
        final defaultFormula = eligible.isNotEmpty ? eligible.first : (formulas.isNotEmpty ? formulas.first : null);

        final result = await showDialog<_FormulaPickResult>(
          context: context,
          builder: (ctx) => _PickFormulaDialog(
            formulas: formulas,
            initial: defaultFormula,
            customFormula: p.customFormula,
            year: p.year,
            month: p.month,
          ),
        );
        if (!mounted) return;
        if (result == null) return;
        if (result.isCustom) {
          customFormula = p.customFormula;
        } else {
          formulaId = result.formula?.id;
        }
      }
    }

    setState(() => _recalculating = true);
    try {
      if (customFormula != null) {
        await _repo.updateDraft(p.id, customFormula: customFormula);
      } else {
        await _repo.recalculate(p.id, formulaId: formulaId);
      }
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
            SnackBar(content: Text(s.payrollRecalculateDone)));
        Navigator.pop(context, true);
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
      }
    } finally {
      if (mounted) setState(() => _recalculating = false);
    }
  }

  Future<void> _exportThis() async {
    final s = AppLocalizations.of(context);
    setState(() => _exporting = true);
    try {
      final p = widget.payroll;
      final result = await _repo.exportPayslips(
        year: p.year,
        month: p.month,
        ids: [p.id],
      );
      await saveFileToDevice(result.bytes, result.filename);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(s.exportPayslipsSuccess)),
        );
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
              content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
        );
      }
    } finally {
      if (mounted) setState(() => _exporting = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final p = widget.payroll;
    final totalDed = p.totalDeduction;
    final formulaRest = p.formulaDeductionRemainder;

    return Dialog(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 480),
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(24),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              // Header
              Stack(children: [
                Text(s.payslip,
                    textAlign: TextAlign.center,
                    style: const TextStyle(
                        fontSize: 18, fontWeight: FontWeight.w700)),
                Positioned(top: 0, right: 0, child: _StatusChip(p.status)),
              ]),
              const SizedBox(height: 4),
              Text(
                '${p.employeeName} — ${formatPayrollPeriod(s, p.periodFrom, p.periodTo, p.month, p.year)}',
                textAlign: TextAlign.center,
                style: TextStyle(color: AppTheme.textSecondary),
              ),
              if (p.departmentName != null)
                Text(
                  '${p.departmentName}${p.positionName != null ? ' · ${p.positionName}' : ''}',
                  textAlign: TextAlign.center,
                  style: TextStyle(
                      fontSize: 12, color: AppTheme.textSecondary),
                ),
              const Divider(height: 24),
              // Attendance summary
              if (p.displayEntries.isNotEmpty)
                ...(p.displayEntries.values.toList()
                      ..sort((a, b) => a.sortOrder.compareTo(b.sortOrder)))
                    .map((e) => _Row(e.label, formatDisplayNumber(e.amount)))
              else ...[
                _Row(s.presentDays,
                    '${p.presentDays ?? '-'} / ${formatDays(p.standardWorkDays ?? 22)} ${s.daysSuffix}'),
                _Row(s.dayShiftHours,
                    '${(p.dayHours ?? 0).toStringAsFixed(1)} ${s.hourSuffix}'),
                _Row(s.nightShiftHours,
                    '${(p.nightHours ?? 0).toStringAsFixed(1)} ${s.hourSuffix}'),
                _Row(s.otDayShift, '${(p.dayOt ?? 0).toStringAsFixed(1)} ${s.hourSuffix}'),
                _Row(
                    s.otNightShift, '${(p.nightOt ?? 0).toStringAsFixed(1)} ${s.hourSuffix}'),
              ],
              const Divider(height: 20),
              // ── Mức lương cơ bản ──
              if (p.payType == 'HOURLY') ...[
                _Row(s.baseSalary, '${_fmt(p.baseSalary)}/${s.hourSuffix}'),
              ] else ...[
                _Row(s.baseSalaryMonthly, _fmt(p.baseSalary)),
                _Row(s.actualWorkDays,
                    '${p.presentDays ?? 0} / ${formatDays(p.standardWorkDays ?? 22)} ${s.daysSuffix}'),
              ],
              const SizedBox(height: 4),
              // ── Thu nhập (chỉ hiện nếu có) ──
              if (p.incomeEntries.isNotEmpty) ...[
                _PayslipSectionHeader(s.incomeSection, AppTheme.primary),
                ...(p.incomeEntries.values.toList()
                      ..sort((a, b) => a.sortOrder.compareTo(b.sortOrder)))
                    .map((e) => _Row(e.label, _fmt(e.amount))),
                const SizedBox(height: 4),
              ],
              // ── Trợ cấp (chỉ hiện nếu có) ──
              if (p.allowanceEntries.isNotEmpty) ...[
                _PayslipSectionHeader(s.allowanceSection, const Color(0xFF9C27B0)), // ui: ok
                ...(p.allowanceEntries.values.toList()
                      ..sort((a, b) => a.sortOrder.compareTo(b.sortOrder)))
                    .map((e) => _Row(e.label, _fmt(e.amount))),
                const SizedBox(height: 4),
              ],
              if (p.allowance > 0) _Row(s.allowance, _fmt(p.allowance)),
              if (p.bonus > 0) _Row(s.bonus, _fmt(p.bonus)),
              // ── Gross riêng ──
              const Divider(height: 16),
              _Row(s.grossSalary, _fmt(p.grossSalary),
                  bold: true, color: AppTheme.primary),
              const SizedBox(height: 8),
              // ── Khấu trừ ──
              _PayslipSectionHeader(s.deductionSection, AppTheme.error),
              ...p.customDeductions.values.map((d) =>
                  _Row(d.label, '-${_fmt(d.amount)}', color: AppTheme.error)),
              if (p.otherDeductions > 0)
                _Row(s.otherDeductions, '-${_fmt(p.otherDeductions)}',
                    color: AppTheme.error),
              if (formulaRest.abs() >= 1)
                _Row(s.formulaDeductionRest, '-${_fmt(formulaRest)}',
                    color: AppTheme.error),
              _Row(s.totalDeductions, '-${_fmt(totalDed)}',
                  bold: true, color: AppTheme.error),
              const Divider(height: 20),
              // Net
              _Row(s.netSalary, _fmt(p.netSalary),
                  bold: true,
                  large: true,
                  color: p.netSalary < 0 ? AppTheme.error : AppTheme.secondary),
              if (AuthService.instance.currentUser?.hasFeature('PAY_TAX_INS') ?? true)
                PayslipTaxInfo(payroll: p, showEmployerCost: true),
              const SizedBox(height: 8),
              if (p.note != null && p.note!.isNotEmpty)
                Text('${s.note}: ${p.note}',
                    style: TextStyle(
                        fontSize: 12, color: AppTheme.textSecondary)),
              const SizedBox(height: 4),
              const SizedBox(height: 16),
              // Actions
              Wrap(
                alignment: WrapAlignment.center,
                spacing: 8,
                runSpacing: 8,
                children: [
                  if (p.status == PayrollStatus.draft)
                    OutlinedButton.icon(
                      onPressed: _recalculating ? null : _recalculate,
                      icon: _recalculating
                          ? const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2))
                          : const Icon(Icons.refresh, size: 16),
                      label: Text(s.payrollRecalculateTooltip),
                    ),
                  OutlinedButton.icon(
                    onPressed: _exporting ? null : _exportThis,
                    icon: _exporting
                        ? const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2))
                        : const Icon(Icons.download_outlined, size: 16),
                    label: Text(s.exportPayslips),
                  ),
                  if (AuthService.instance.currentUser?.hasFeature('PDF_EXPORT') ?? true)
                  OutlinedButton.icon(
                    onPressed: () => downloadDocument(context, () => _repo.payslipPdfLink(p.id)),
                    icon: const Icon(Icons.picture_as_pdf_outlined, size: 16),
                    label: Text(s.downloadPdf),
                  ),
                ],
              ),
              const SizedBox(height: 4),
              Center(
                child: TextButton(
                  onPressed: () => Navigator.pop(context),
                  child: Text(s.close),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _PayslipSectionHeader extends StatelessWidget {
  final String title;
  final Color color;
  const _PayslipSectionHeader(this.title, this.color);

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.only(top: 4, bottom: 4),
        child: Row(children: [
          Container(
              width: 3,
              height: 14,
              color: color,
              margin: const EdgeInsets.only(right: 6)),
          Text(title,
              style: TextStyle(
                  fontSize: 11, fontWeight: FontWeight.w700, color: color)),
          const Expanded(child: Divider(indent: 8)),
        ]),
      );
}

// ─── Inline formula edit dialog — wrapper dùng FormulaEditorDialog ────────────

class _Row extends StatelessWidget {
  final String label, value;
  final bool bold, large;
  final Color? color;
  const _Row(this.label, this.value,
      {this.bold = false, this.large = false, this.color});

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.symmetric(vertical: 3),
        child: Row(
          children: [
            Expanded(
              child: Text(label,
                  style: TextStyle(
                      fontSize: large ? 15 : 13,
                      fontWeight: bold ? FontWeight.w700 : FontWeight.normal,
                      color: AppTheme.textPrimary)),
            ),
            Text(value,
                style: TextStyle(
                    fontSize: large ? 15 : 13,
                    fontWeight: bold ? FontWeight.w700 : FontWeight.w500,
                    color: color ?? AppTheme.textPrimary)),
          ],
        ),
      );
}
