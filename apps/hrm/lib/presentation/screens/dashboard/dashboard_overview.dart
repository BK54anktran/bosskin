part of 'dashboard_screen.dart';

class _OverviewBody extends StatelessWidget {
  final DashboardData? dayData;
  final bool dayLoading;
  final String? dayError;
  final DashboardKpiData? kpiData;
  final bool kpiLoading;
  final DashboardRiskData? riskData;
  final bool riskLoading;
  final AppLocalizations s;
  final VoidCallback onRetry;

  const _OverviewBody({
    required this.dayData,
    required this.dayLoading,
    required this.dayError,
    required this.kpiData,
    required this.kpiLoading,
    required this.riskData,
    required this.riskLoading,
    required this.s,
    required this.onRetry,
  });

  @override
  Widget build(BuildContext context) {
    if (dayLoading && dayData == null) return const _LoadingBody();
    if (dayError != null && dayData == null) {
      return _ErrorBody(message: s.dashboardErrorLoad, onRetry: onRetry);
    }
    if (dayData == null) return const _LoadingBody();
    final data = dayData!;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        const SetupProgressCard(),
        _KpiStrip(kpiData: kpiData, loading: kpiLoading, s: s),
        const SizedBox(height: CardSpacing.gap),
        _StatsGrid(stats: data.todayStats, s: s),
        const SizedBox(height: CardSpacing.gap),
        LayoutBuilder(builder: (context, constraints) {
          final wide = constraints.maxWidth > 700;
          // Biểu đồ tròn tự ẩn khi chưa có dữ liệu chấm công: bỏ luôn khoảng cách đi kèm (không thì hai khối cách nhau gấp đôi)
          final t = data.todayStats;
          final showDonut = t.present + t.onLeave + t.absent > 0;
          final right = Column(
            children: [
              if (showDonut) ...[
                _DayDonutChart(stats: t, s: s),
                const SizedBox(height: CardSpacing.gap),
              ],
              _RiskPanel(riskData: riskData, loading: riskLoading, s: s),
              const SizedBox(height: CardSpacing.gap),
              _RecentPayrollCard(payroll: data.recentPayroll, s: s),
            ],
          );
          if (wide) {
            return Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Expanded(flex: 3, child: _AttendanceTodayCard(rows: data.todayAttendance, s: s)),
                const SizedBox(width: 20),
                Expanded(flex: 2, child: right),
              ],
            );
          }
          return Column(children: [
            _AttendanceTodayCard(rows: data.todayAttendance, s: s),
            const SizedBox(height: CardSpacing.gap),
            right,
          ]);
        }),
      ],
    );
  }
}

// ── KPI strip ─────────────────────────────────────────────────────────────────

class _KpiStrip extends StatelessWidget {
  final DashboardKpiData? kpiData;
  final bool loading;
  final AppLocalizations s;
  const _KpiStrip({required this.kpiData, required this.loading, required this.s});

  @override
  Widget build(BuildContext context) {
    if (loading && kpiData == null) {
      return const SizedBox(height: 72, child: Center(child: CircularProgressIndicator(strokeWidth: 2)));
    }
    final d = kpiData;
    if (d == null) return const SizedBox.shrink();

    final hiresChange = d.newHiresThisMonth - d.newHiresLastMonth;
    final fmtCompact = moneyCompactFormat();
    final attrPct = '${d.attritionRate.toStringAsFixed(1)}%';
    final attendPct = '${d.todayAttendanceRate.toStringAsFixed(0)}%';

    return LayoutBuilder(builder: (context, constraints) {
      final isNarrow = constraints.maxWidth < 600;
      return Wrap(
        spacing: 12,
        runSpacing: 12,
        children: [
          _KpiCard(
            label: s.dashboardKpiNewHires,
            value: d.newHiresThisMonth.toString(),
            sub: hiresChange == 0
                ? s.dashboardKpiNoChange
                : '${hiresChange > 0 ? '+' : ''}$hiresChange ${s.dashboardKpiVsLastMonth}',
            subColor: hiresChange > 0 ? AppTheme.secondary : hiresChange < 0 ? AppTheme.error : AppTheme.textSecondary,
            icon: Icons.person_add_outlined,
            color: AppTheme.secondary,
            minWidth: isNarrow ? (constraints.maxWidth - 12) / 2 : (constraints.maxWidth - 48) / 5,
          ),
          _KpiCard(
            label: s.dashboardKpiResigned,
            value: d.resignedThisMonth.toString(),
            sub: s.dashboardKpiThisMonth,
            subColor: d.resignedThisMonth > 0 ? AppTheme.error : AppTheme.textSecondary,
            icon: Icons.logout_outlined,
            color: d.resignedThisMonth > 0 ? AppTheme.error : AppTheme.textSecondary,
            minWidth: isNarrow ? (constraints.maxWidth - 12) / 2 : (constraints.maxWidth - 48) / 5,
          ),
          _KpiCard(
            label: s.dashboardKpiAttritionRate,
            value: attrPct,
            sub: s.dashboardKpiThisMonth,
            subColor: AppTheme.textSecondary,
            icon: Icons.trending_down_outlined,
            color: d.attritionRate > 5 ? AppTheme.error : AppTheme.warning,
            minWidth: isNarrow ? (constraints.maxWidth - 12) / 2 : (constraints.maxWidth - 48) / 5,
          ),
          _KpiCard(
            label: s.dashboardKpiAttendanceRate,
            value: attendPct,
            sub: s.today,
            subColor: AppTheme.textSecondary,
            icon: Icons.how_to_reg_outlined,
            color: d.todayAttendanceRate >= 80 ? AppTheme.secondary : AppTheme.warning,
            minWidth: isNarrow ? (constraints.maxWidth - 12) / 2 : (constraints.maxWidth - 48) / 5,
          ),
          _KpiCard(
            label: s.dashboardKpiCurrentPayroll,
            value: d.currentMonthPayroll > 0 ? fmtCompact.format(d.currentMonthPayroll) : '—',
            // Kỳ gần nhất đã chốt + trạng thái theo ngôn ngữ (trước đây hiện thô "DRAFT")
            sub: d.currentMonthPayrollMonth == null
                ? ''
                : '${d.currentMonthPayrollMonth}/${d.currentMonthPayrollYear} · ${switch (d.currentMonthPayrollStatus) {
                    'PAID' => s.payrollStatusPaid,
                    'APPROVED' => s.payrollStatusApproved,
                    _ => s.payrollStatusDraft,
                  }}',
            subColor: AppTheme.textSecondary,
            icon: Icons.payments_outlined,
            color: AppTheme.primary,
            minWidth: isNarrow ? constraints.maxWidth : (constraints.maxWidth - 48) / 5,
          ),
        ],
      );
    });
  }
}

class _KpiCard extends StatelessWidget {
  final String label, value, sub;
  final Color color, subColor;
  final IconData icon;
  final double minWidth;
  const _KpiCard({
    required this.label,
    required this.value,
    required this.sub,
    required this.color,
    required this.subColor,
    required this.icon,
    required this.minWidth,
  });

  @override
  Widget build(BuildContext context) {
    return ConstrainedBox(
      constraints: BoxConstraints(minWidth: minWidth),
      child: Card(margin: EdgeInsets.zero, 
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              Container(
                width: 38, height: 38,
                decoration: BoxDecoration(
                  color: color.withValues(alpha: 0.1),
                  borderRadius: BorderRadius.circular(9),
                ),
                child: Icon(icon, color: color, size: 20),
              ),
              const SizedBox(width: 12),
              Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisSize: MainAxisSize.min,
                children: [
                  Text(value,
                      style: TextStyle(fontSize: 22, fontWeight: FontWeight.w700, color: color)),
                  Text(label,
                      style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                  if (sub.isNotEmpty)
                    Text(sub, style: TextStyle(fontSize: 11, color: subColor)),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

// ── Risk panel ────────────────────────────────────────────────────────────────

class _RiskPanel extends StatelessWidget {
  final DashboardRiskData? riskData;
  final bool loading;
  final AppLocalizations s;
  const _RiskPanel({required this.riskData, required this.loading, required this.s});

  @override
  Widget build(BuildContext context) {
    return Card(margin: EdgeInsets.zero, 
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                const Icon(Icons.warning_amber_rounded, size: 18, color: AppTheme.warning),
                const SizedBox(width: 8),
                Text(s.dashboardRisks,
                    style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600)),
                if (riskData != null && riskData!.totalWarnings > 0) ...[
                  const Spacer(),
                  Container(
                    padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                    decoration: BoxDecoration(
                      color: AppTheme.error.withValues(alpha: 0.1),
                      borderRadius: BorderRadius.circular(12),
                    ),
                    child: Text('${riskData!.totalWarnings}',
                        style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w700, color: AppTheme.error)),
                  ),
                ],
              ],
            ),
            const SizedBox(height: 12),
            if (loading && riskData == null)
              const Center(child: SizedBox(height: 32, width: 32, child: CircularProgressIndicator(strokeWidth: 2)))
            else if (riskData == null || riskData!.totalWarnings == 0)
              Row(children: [
                const Icon(Icons.check_circle_outline, size: 16, color: AppTheme.secondary),
                const SizedBox(width: 8),
                Text(s.dashboardRisksNoWarnings,
                    style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
              ])
            else ...[
              if (riskData!.repeatedLate.isNotEmpty)
                _RiskSection(
                  icon: Icons.schedule_outlined,
                  color: AppTheme.warning,
                  title: s.dashboardRisksRepeatedLate,
                  count: riskData!.repeatedLate.length,
                  items: riskData!.repeatedLate.take(3).map((r) =>
                      '${r.employeeName} — ${s.dashboardRisksTimeThisMonth(r.lateDaysThisMonth)}').toList(),
                ),
              if (riskData!.missingCheckout.isNotEmpty)
                _RiskSection(
                  icon: Icons.exit_to_app_outlined,
                  color: AppTheme.error,
                  title: s.dashboardRisksMissingCheckout,
                  count: riskData!.missingCheckout.length,
                  items: riskData!.missingCheckout.take(3).map((r) =>
                      r.checkInTime != null
                          ? '${r.employeeName} — ${s.dashboardRisksCheckedInAt(r.checkInTime!)}'
                          : r.employeeName).toList(),
                ),
              if (riskData!.probationEnding.isNotEmpty)
                _RiskSection(
                  icon: Icons.timer_outlined,
                  color: AppTheme.primary,
                  title: s.dashboardRisksProbationEnding,
                  count: riskData!.probationEnding.length,
                  items: riskData!.probationEnding.take(3).map((r) =>
                      '${r.employeeName} — ${s.dashboardRisksDaysLeft(r.daysLeft)}').toList(),
                ),
              if (riskData!.contractExpiring.isNotEmpty)
                _RiskSection(
                  icon: Icons.event_busy_outlined,
                  color: AppTheme.warning,
                  title: s.dashboardRisksContractExpiring,
                  count: riskData!.contractExpiring.length,
                  items: riskData!.contractExpiring.take(3).map((r) =>
                      '${r.employeeName} (${r.contractNo}) — ${r.daysLeft >= 0 ? s.contractDaysLeft(r.daysLeft) : s.contractOverdue(-r.daysLeft)}').toList(),
                ),
              if (riskData!.noContract.isNotEmpty)
                _RiskSection(
                  icon: Icons.description_outlined,
                  color: AppTheme.warning,
                  title: s.dashboardRisksNoContract,
                  count: riskData!.noContract.length,
                  items: riskData!.noContract.take(3).map((r) => r.employeeName).toList(),
                ),
              if (riskData!.documentExpiring.isNotEmpty)
                _RiskSection(
                  icon: Icons.folder_shared_outlined,
                  color: AppTheme.warning,
                  title: s.dashboardRisksDocumentExpiring,
                  count: riskData!.documentExpiring.length,
                  items: riskData!.documentExpiring.take(3).map((r) =>
                      '${r.employeeName} (${r.typeName}) — ${r.daysLeft >= 0 ? s.contractDaysLeft(r.daysLeft) : s.contractOverdue(-r.daysLeft)}').toList(),
                ),
              if (riskData!.noSalaryGrade.isNotEmpty)
                _RiskSection(
                  icon: Icons.money_off_outlined,
                  color: AppTheme.error,
                  title: s.dashboardRisksNoSalaryGrade,
                  count: riskData!.noSalaryGrade.length,
                  items: riskData!.noSalaryGrade.take(3).map((r) => r.employeeName).toList(),
                ),
            ],
          ],
        ),
      ),
    );
  }
}

class _RiskSection extends StatelessWidget {
  final IconData icon;
  final Color color;
  final String title;
  final int count;
  final List<String> items;
  const _RiskSection({
    required this.icon,
    required this.color,
    required this.title,
    required this.count,
    required this.items,
  });

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Icon(icon, size: 14, color: color),
              const SizedBox(width: 6),
              Expanded(
                child: Text(title,
                    style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: color)),
              ),
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
                decoration: BoxDecoration(
                  color: color.withValues(alpha: 0.1),
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Text('$count', style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700, color: color)),
              ),
            ],
          ),
          ...items.map((name) => Padding(
                padding: const EdgeInsets.only(left: 20, top: 3),
                child: Text(name,
                    style: TextStyle(fontSize: 11, color: AppTheme.textSecondary),
                    maxLines: 1, overflow: TextOverflow.ellipsis),
              )),
        ],
      ),
    );
  }
}

// ── Attendance tab ────────────────────────────────────────────────────────────

class _RecentPayrollCard extends StatelessWidget {
  final DashboardRecentPayroll? payroll;
  final AppLocalizations s;
  const _RecentPayrollCard({required this.payroll, required this.s});

  String _statusLabel(String status) => switch (status) {
        'PAID' => s.dashboardPayrollPaid,
        'APPROVED' => s.dashboardPayrollApproved,
        _ => s.dashboardPayrollDraft,
      };

  Color _statusColor(String status) => switch (status) {
        'PAID' => AppTheme.secondary,
        'APPROVED' => AppTheme.primary,
        _ => AppTheme.warning,
      };

  @override
  Widget build(BuildContext context) {
    final currencyFmt = moneyCurrencyFormat();
    return Card(margin: EdgeInsets.zero, 
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.recentPayroll, style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600)),
            const SizedBox(height: 4),
            if (payroll != null)
              Text(DateFormat.yMMMM(s.localeName).format(DateTime(payroll!.year, payroll!.month)),
                  style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            const SizedBox(height: 16),
            if (payroll == null)
              Center(child: Text(s.dashboardNoPayroll,
                  style: TextStyle(color: AppTheme.textSecondary)))
            else ...[
              _buildStat(s.totalSalary, currencyFmt.format(payroll!.totalNetSalary), AppTheme.primary),
              const Divider(height: 24),
              _buildStat(s.employeeCount, payroll!.employeeCount.toString(), AppTheme.secondary),
              const Divider(height: 24),
              _buildStat(s.status, _statusLabel(payroll!.status), _statusColor(payroll!.status)),
            ],
          ],
        ),
      ),
    );
  }

  Widget _buildStat(String label, String value, Color color) => Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          Text(label, style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
          Text(value, style: TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: color)),
        ],
      );
}

// ── Month / Year pickers ──────────────────────────────────────────────────────
