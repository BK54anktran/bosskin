part of 'dashboard_screen.dart';

class _AttendanceBody extends StatelessWidget {
  final DashboardRangeData? data;
  final bool loading;
  final String? error;
  final _AttendancePeriod period;
  final DateTime rangeFrom, rangeTo, month;
  final int cutoffDay;
  final AppLocalizations s;
  final ValueChanged<_AttendancePeriod> onPeriodChanged;
  final VoidCallback onPickMonth, onPickRangeFrom, onPickRangeTo, onRetry, onAutoLoad;

  const _AttendanceBody({
    required this.data,
    required this.loading,
    required this.error,
    required this.period,
    required this.rangeFrom,
    required this.rangeTo,
    required this.month,
    required this.cutoffDay,
    required this.s,
    required this.onPeriodChanged,
    required this.onPickMonth,
    required this.onPickRangeFrom,
    required this.onPickRangeTo,
    required this.onRetry,
    required this.onAutoLoad,
  });

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _PeriodBar(
          period: period, rangeFrom: rangeFrom, rangeTo: rangeTo, month: month, cutoffDay: cutoffDay, s: s,
          onPeriodChanged: onPeriodChanged, onPickMonth: onPickMonth,
          onPickRangeFrom: onPickRangeFrom, onPickRangeTo: onPickRangeTo,
        ),
        const SizedBox(height: 16),
        // Content
        if (loading && data == null)
          const _LoadingBody()
        else if (error != null && data == null)
          _ErrorBody(message: s.dashboardErrorLoad, onRetry: onRetry)
        else if (data == null)
          _AutoLoad(onLoad: onAutoLoad)
        else
          _RangeBody(data: data!, s: s),
      ],
    );
  }
}

/// Thanh chọn mốc thời gian dùng chung cho tab Chấm công và Phân tích: 7 ngày qua · tháng · khoảng tuỳ chọn.
class _PeriodBar extends StatelessWidget {
  final _AttendancePeriod period;
  final DateTime rangeFrom, rangeTo, month;
  final int cutoffDay;
  final AppLocalizations s;
  final ValueChanged<_AttendancePeriod> onPeriodChanged;
  final VoidCallback onPickMonth, onPickRangeFrom, onPickRangeTo;

  const _PeriodBar({
    required this.period,
    required this.rangeFrom,
    required this.rangeTo,
    required this.month,
    required this.cutoffDay,
    required this.s,
    required this.onPeriodChanged,
    required this.onPickMonth,
    required this.onPickRangeFrom,
    required this.onPickRangeTo,
  });

  String _monthLabel() {
    if (cutoffDay <= 1) return DateFormat('MM/yyyy').format(month);
    final prev = DateTime(month.year, month.month - 1);
    final maxPrev = DateTime(prev.year, prev.month + 1, 0).day;
    final from = DateTime(prev.year, prev.month, cutoffDay.clamp(1, maxPrev));
    final maxCur = DateTime(month.year, month.month + 1, 0).day;
    final to = DateTime(month.year, month.month, (cutoffDay - 1).clamp(1, maxCur));
    return '${DateFormat('dd/MM').format(from)} → ${DateFormat('dd/MM/yyyy').format(to)}';
  }

  Widget _pill(String label, bool selected, VoidCallback onTap) => MouseRegion(
        cursor: SystemMouseCursors.click,
        child: GestureDetector(
          onTap: onTap,
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
            decoration: BoxDecoration(
              color: selected ? AppTheme.primary : Colors.transparent,
              border: Border.all(color: selected ? AppTheme.primary : AppTheme.textMuted),
              borderRadius: BorderRadius.circular(20),
            ),
            child: Text(label,
                style: TextStyle(
                    fontSize: 13,
                    fontWeight: FontWeight.w500,
                    color: selected ? Colors.white : AppTheme.textPrimary)),
          ),
        ),
      );

  Widget _datePill(String label, VoidCallback onTap) => MouseRegion(
        cursor: SystemMouseCursors.click,
        child: GestureDetector(
          onTap: onTap,
          child: Container(
            padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
            decoration: BoxDecoration(
              border: Border.all(color: AppTheme.textMuted),
              borderRadius: BorderRadius.circular(8),
            ),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                const Icon(Icons.calendar_today_outlined, size: 14),
                const SizedBox(width: 5),
                Text(label, style: const TextStyle(fontSize: 13)),
              ],
            ),
          ),
        ),
      );

  @override
  Widget build(BuildContext context) {
    return Wrap(
      spacing: 8,
      runSpacing: 8,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        _pill(s.dashboardAttendancePeriodWeek, period == _AttendancePeriod.week,
            () => onPeriodChanged(_AttendancePeriod.week)),
        _pill(_monthLabel(), period == _AttendancePeriod.month,
            period == _AttendancePeriod.month ? onPickMonth : () => onPeriodChanged(_AttendancePeriod.month)),
        _pill(s.dashboardAttendancePeriodCustom, period == _AttendancePeriod.custom,
            () => onPeriodChanged(_AttendancePeriod.custom)),
        if (period == _AttendancePeriod.custom) ...[
          _datePill(DateFormat('dd/MM/yyyy').format(rangeFrom), onPickRangeFrom),
          Text('→', style: TextStyle(color: AppTheme.textSecondary)),
          _datePill(DateFormat('dd/MM/yyyy').format(rangeTo), onPickRangeTo),
        ],
      ],
    );
  }
}

// ── Loading / Error ───────────────────────────────────────────────────────────

class _LoadingBody extends StatelessWidget {
  const _LoadingBody();
  @override
  Widget build(BuildContext context) => const SizedBox(
        height: 300,
        child: Center(child: CircularProgressIndicator()),
      );
}

class _AutoLoad extends StatefulWidget {
  final VoidCallback onLoad;
  const _AutoLoad({required this.onLoad});
  @override
  State<_AutoLoad> createState() => _AutoLoadState();
}

class _AutoLoadState extends State<_AutoLoad> {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) => widget.onLoad());
  }

  @override
  Widget build(BuildContext context) => const SizedBox(
        height: 300,
        child: Center(child: CircularProgressIndicator()),
      );
}

class _ErrorBody extends StatelessWidget {
  final String message;
  final VoidCallback onRetry;
  const _ErrorBody({required this.message, required this.onRetry});
  @override
  Widget build(BuildContext context) => SizedBox(
        height: 300,
        child: Center(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.error_outline, size: 48, color: AppTheme.error),
              const SizedBox(height: 12),
              Text(message, style: TextStyle(color: AppTheme.textSecondary)),
              const SizedBox(height: 16),
              OutlinedButton(
                onPressed: onRetry,
                child: Text(AppLocalizations.of(context).retry),
              ),
            ],
          ),
        ),
      );
}

// ── Donut chart (overview) ────────────────────────────────────────────────────

class _DayDonutChart extends StatelessWidget {
  final DashboardTodayStats stats;
  final AppLocalizations s;
  const _DayDonutChart({required this.stats, required this.s});

  @override
  Widget build(BuildContext context) {
    final present = stats.present.toDouble();
    final onLeave = stats.onLeave.toDouble();
    final absent  = stats.absent.toDouble();
    final total   = present + onLeave + absent;
    if (total == 0) return const SizedBox.shrink();

    final sections = [
      if (present > 0) PieChartSectionData(
        value: present, color: AppTheme.secondary,
        title: present.toInt().toString(),
        titleStyle: const TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: Colors.white),
        radius: 52,
      ),
      if (onLeave > 0) PieChartSectionData(
        value: onLeave, color: AppTheme.warning,
        title: onLeave.toInt().toString(),
        titleStyle: const TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: Colors.white),
        radius: 52,
      ),
      if (absent > 0) PieChartSectionData(
        value: absent, color: AppTheme.error,
        title: absent.toInt().toString(),
        titleStyle: const TextStyle(fontSize: 12, fontWeight: FontWeight.w700, color: Colors.white),
        radius: 52,
      ),
    ];

    return Card(margin: EdgeInsets.zero, 
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.statistics, style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600)),
            const SizedBox(height: 16),
            SizedBox(
              height: 160,
              child: Row(
                children: [
                  Expanded(
                    child: PieChart(PieChartData(
                      sections: sections, centerSpaceRadius: 36, sectionsSpace: 2)),
                  ),
                  const SizedBox(width: 16),
                  Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      _legend(AppTheme.secondary, s.present),
                      const SizedBox(height: 8),
                      _legend(AppTheme.warning, s.dashboardOnLeave),
                      const SizedBox(height: 8),
                      _legend(AppTheme.error, s.absent),
                    ],
                  ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _legend(Color color, String label) => Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Container(width: 10, height: 10, decoration: BoxDecoration(color: color, shape: BoxShape.circle)),
          const SizedBox(width: 6),
          Text(label, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
        ],
      );
}

// ── Daily trend line chart (attendance tab) ───────────────────────────────────

class _RangeDailyLineChart extends StatelessWidget {
  final List<DashboardRangeDailyPoint> trend;
  final AppLocalizations s;
  const _RangeDailyLineChart({required this.trend, required this.s});

  @override
  Widget build(BuildContext context) {
    if (trend.isEmpty) return const SizedBox.shrink();
    final maxY = trend
        .map((d) => d.present + d.late + d.absent + d.onLeave)
        .fold(0, (a, b) => a > b ? a : b)
        .toDouble();
    if (maxY == 0) return const SizedBox.shrink();

    final presentSpots = trend.asMap().entries
        .map((e) => FlSpot(e.key.toDouble(), (e.value.present + e.value.late).toDouble()))
        .toList();
    final lateSpots = trend.asMap().entries
        .map((e) => FlSpot(e.key.toDouble(), e.value.late.toDouble()))
        .toList();
    final absentSpots = trend.asMap().entries
        .map((e) => FlSpot(e.key.toDouble(), e.value.absent.toDouble()))
        .toList();

    LineChartBarData makeLine(List<FlSpot> spots, Color color, {bool dashed = false}) =>
        LineChartBarData(
          spots: spots, isCurved: true, curveSmoothness: 0.3, color: color, barWidth: 2,
          dashArray: dashed ? [5, 3] : null,
          dotData: const FlDotData(show: false), belowBarData: BarAreaData(show: false),
        );

    Widget legendDot(Color color, String label) => Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Container(width: 10, height: 10, decoration: BoxDecoration(color: color, shape: BoxShape.circle)),
            const SizedBox(width: 6),
            Text(label, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
          ],
        );

    return Card(margin: EdgeInsets.zero, 
      child: Padding(
        padding: const EdgeInsets.fromLTRB(20, 20, 20, 12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.dashboardRangeTotalWorkDays,
                style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600)),
            const SizedBox(height: 16),
            LayoutBuilder(builder: (context, constraints) {
              final step = trend.isEmpty ? 1 : ((trend.length / ((constraints.maxWidth - 28) / 28)).ceil()).clamp(1, trend.length);
              return SizedBox(
                height: 200,
                child: LineChart(LineChartData(
                  minX: 0, maxX: (trend.length - 1).toDouble(),
                  minY: 0, maxY: (maxY * 1.25).ceilToDouble(),
                  clipData: const FlClipData.all(),
                  gridData: FlGridData(
                    drawVerticalLine: false,
                    getDrawingHorizontalLine: (_) => FlLine(color: AppTheme.surfaceAlt, strokeWidth: 1),
                  ),
                  borderData: FlBorderData(show: false),
                  titlesData: FlTitlesData(
                    bottomTitles: AxisTitles(sideTitles: SideTitles(
                      showTitles: true, reservedSize: 28, interval: 1,
                      getTitlesWidget: (v, _) {
                        final i = v.toInt();
                        if (i < 0 || i >= trend.length || i % step != 0) return const SizedBox.shrink();
                        return Padding(
                          padding: const EdgeInsets.only(top: 4),
                          child: Text(DateFormat('dd/MM').format(trend[i].date),
                              style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                        );
                      },
                    )),
                    leftTitles: AxisTitles(sideTitles: SideTitles(
                      showTitles: true, reservedSize: 28,
                      getTitlesWidget: (v, _) => Text(v.toInt().toString(),
                          style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                    )),
                    topTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
                    rightTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
                  ),
                  lineTouchData: LineTouchData(
                    touchTooltipData: LineTouchTooltipData(
                      getTooltipItems: (touchedSpots) => touchedSpots.map((spot) {
                        if (spot.barIndex != 0) return null;
                        final i = spot.spotIndex;
                        if (i < 0 || i >= trend.length) return null;
                        final d = trend[i];
                        return LineTooltipItem(
                          '${DateFormat('dd/MM/yyyy').format(d.date)}\n'
                          '${s.present}: ${d.present + d.late}\n'
                          '${s.dashboardRangeTotalLate}: ${d.late}\n'
                          '${s.dashboardRangeTotalAbsent}: ${d.absent}',
                          const TextStyle(color: Colors.white, fontSize: 11, height: 1.5),
                        );
                      }).toList(),
                    ),
                  ),
                  lineBarsData: [
                    makeLine(presentSpots, AppTheme.secondary),
                    makeLine(lateSpots, AppTheme.warning, dashed: true),
                    makeLine(absentSpots, AppTheme.error, dashed: true),
                  ],
                )),
              );
            }),
            const SizedBox(height: 8),
            Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                legendDot(AppTheme.secondary, s.present),
                const SizedBox(width: 16),
                legendDot(AppTheme.warning, s.dashboardRangeTotalLate),
                const SizedBox(width: 16),
                legendDot(AppTheme.error, s.dashboardRangeTotalAbsent),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

// ── Range body (attendance tab content) ──────────────────────────────────────

class _RangeBody extends StatelessWidget {
  final DashboardRangeData data;
  final AppLocalizations s;
  const _RangeBody({required this.data, required this.s});

  @override
  Widget build(BuildContext context) {
    final stats = data.stats;
    final items = [
      _StatItem(s.employees, stats.totalEmployees.toString(), Icons.people_outline, AppTheme.primary),
      _StatItem(s.dashboardRangeTotalWorkDays, stats.totalWorkDays.toString(), Icons.check_circle_outline, AppTheme.secondary),
      _StatItem(s.dashboardRangeTotalLate, stats.totalLateDays.toString(), Icons.schedule_outlined, AppTheme.warning),
      _StatItem(s.dashboardRangeTotalAbsent, stats.totalAbsentDays.toString(), Icons.cancel_outlined, AppTheme.error),
    ];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _StatsGridRaw(items: items),
        const SizedBox(height: CardSpacing.gap),
        _RangeDailyLineChart(trend: data.dailyTrend, s: s),
        const SizedBox(height: CardSpacing.gap),
        Card(margin: EdgeInsets.zero, 
          child: Padding(
            padding: const EdgeInsets.all(20),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (data.rows.isEmpty)
                  Center(
                    child: Padding(
                      padding: const EdgeInsets.symmetric(vertical: 16),
                      child: Text(s.dashboardRangeNoData,
                          style: TextStyle(color: AppTheme.textSecondary)),
                    ),
                  )
                else ...[
                  _RangeTableHeader(s: s),
                  const Divider(height: 8),
                  ...data.rows.map((r) => _RangeTableRow(row: r, s: s)),
                ],
              ],
            ),
          ),
        ),
      ],
    );
  }
}

class _RangeTableHeader extends StatelessWidget {
  final AppLocalizations s;
  const _RangeTableHeader({required this.s});

  Widget _headerCell(String text) => Text(text,
      textAlign: TextAlign.center,
      style: TextStyle(fontSize: 11, fontWeight: FontWeight.w600, color: AppTheme.textSecondary));

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.symmetric(vertical: 6),
        child: Row(
          children: [
            Expanded(flex: 3,
                child: Text(s.employees,
                    style: TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: AppTheme.textPrimary))),
            Expanded(flex: 1, child: _headerCell(s.dashboardRangePresent)),
            Expanded(flex: 1, child: _headerCell(s.dashboardRangeTotalLate)),
            Expanded(flex: 1, child: _headerCell(s.dashboardRangeTotalAbsent)),
            Expanded(flex: 1, child: _headerCell(s.dashboardRangeTotalLeave)),
          ],
        ),
      );
}

class _RangeTableRow extends StatelessWidget {
  final DashboardRangeEmployeeRow row;
  final AppLocalizations s;
  const _RangeTableRow({required this.row, required this.s});

  @override
  Widget build(BuildContext context) {
    final nameInitial = row.employeeName.isNotEmpty ? row.employeeName[0].toUpperCase() : '?';
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 7),
      child: Row(
        children: [
          Expanded(
            flex: 3,
            child: Row(
              children: [
                CircleAvatar(
                  radius: 16,
                  backgroundColor: AppTheme.primary.withValues(alpha: 0.1),
                  child: Text(nameInitial,
                      style: const TextStyle(color: AppTheme.primary, fontWeight: FontWeight.w600, fontSize: 12)),
                ),
                const SizedBox(width: 10),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(row.employeeName,
                          style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w500),
                          maxLines: 1, overflow: TextOverflow.ellipsis),
                      if (row.departmentName != null)
                        Text(row.departmentName!,
                            style: TextStyle(fontSize: 11, color: AppTheme.textSecondary),
                            maxLines: 1, overflow: TextOverflow.ellipsis),
                    ],
                  ),
                ),
              ],
            ),
          ),
          Expanded(flex: 1, child: _numCell(row.presentDays.toString(), AppTheme.secondary)),
          Expanded(flex: 1, child: _numCell(row.lateDays.toString(), row.lateDays > 0 ? AppTheme.warning : AppTheme.textSecondary)),
          Expanded(flex: 1, child: _numCell(row.absentDays.toString(), row.absentDays > 0 ? AppTheme.error : AppTheme.textSecondary)),
          Expanded(flex: 1, child: _numCell(row.leaveDays.toString(), AppTheme.textSecondary)),
        ],
      ),
    );
  }

  Widget _numCell(String text, Color color) => Text(text,
      textAlign: TextAlign.center,
      style: TextStyle(fontSize: 13, fontWeight: FontWeight.w600, color: color));
}

// ── Stats grids ───────────────────────────────────────────────────────────────

class _StatsGrid extends StatelessWidget {
  final DashboardTodayStats stats;
  final AppLocalizations s;
  const _StatsGrid({required this.stats, required this.s});

  @override
  Widget build(BuildContext context) {
    final items = [
      _StatItem(s.employees, stats.totalEmployees.toString(), Icons.people_outline, AppTheme.primary),
      _StatItem(s.present, stats.present.toString(), Icons.check_circle_outline, AppTheme.secondary),
      _StatItem(s.dashboardOnLeave, stats.onLeave.toString(), Icons.beach_access_outlined, AppTheme.warning),
      _StatItem(s.absent, stats.absent.toString(), Icons.cancel_outlined, AppTheme.error),
    ];
    return _StatsGridRaw(items: items);
  }
}

class _StatsGridRaw extends StatelessWidget {
  final List<_StatItem> items;
  const _StatsGridRaw({required this.items});

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(builder: (context, constraints) {
      final isNarrow = constraints.maxWidth < 500;
      final crossCount = isNarrow ? 2 : 4;
      final cardWidth = (constraints.maxWidth - CardSpacing.gap * (crossCount - 1)) / crossCount;
      const cardHeight = 88.0;
      return GridView.count(
        crossAxisCount: crossCount,
        crossAxisSpacing: CardSpacing.gap, mainAxisSpacing: CardSpacing.gap,
        shrinkWrap: true, physics: const NeverScrollableScrollPhysics(),
        childAspectRatio: cardWidth / cardHeight,
        children: items.map(_buildCard).toList(),
      );
    });
  }

  Widget _buildCard(_StatItem item) => Card(margin: EdgeInsets.zero, 
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
          child: Row(
            children: [
              Container(
                width: 44, height: 44,
                decoration: BoxDecoration(
                  color: item.color.withValues(alpha: 0.1),
                  borderRadius: BorderRadius.circular(10),
                ),
                child: Icon(item.icon, color: item.color, size: 22),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                    Text(item.value,
                        maxLines: 1, overflow: TextOverflow.ellipsis,
                        style: TextStyle(fontSize: 22, fontWeight: FontWeight.w700, color: item.color)),
                    Text(item.label,
                        maxLines: 2, overflow: TextOverflow.ellipsis,
                        style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                  ],
                ),
              ),
            ],
          ),
        ),
      );
}

class _StatItem {
  final String label, value;
  final IconData icon;
  final Color color;
  const _StatItem(this.label, this.value, this.icon, this.color);
}

// ── Attendance today card ─────────────────────────────────────────────────────

class _AttendanceTodayCard extends StatelessWidget {
  final List<DashboardAttendanceRow> rows;
  final AppLocalizations s;
  const _AttendanceTodayCard({required this.rows, required this.s});

  @override
  Widget build(BuildContext context) {
    return Card(margin: EdgeInsets.zero, 
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.todayAttendance, style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600)),
            const SizedBox(height: 8),
            if (rows.isEmpty)
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 16),
                child: Center(child: Text(s.dashboardNoAttendance,
                    style: TextStyle(color: AppTheme.textSecondary))),
              )
            else
              ...rows.map((r) => _AttendanceRow(row: r, s: s)),
          ],
        ),
      ),
    );
  }
}

class _AttendanceRow extends StatelessWidget {
  final DashboardAttendanceRow row;
  final AppLocalizations s;
  const _AttendanceRow({required this.row, required this.s});

  @override
  Widget build(BuildContext context) {
    final timeFmt = DateFormat('HH:mm');
    final checkInStr = row.checkIn != null ? timeFmt.format(row.checkIn!) : null;
    final checkOutStr = row.checkOut != null ? timeFmt.format(row.checkOut!) : null;
    final nameInitial = row.employeeName.isNotEmpty ? row.employeeName[0].toUpperCase() : '?';

    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 9),
      child: Row(
        children: [
          CircleAvatar(
            radius: 18,
            backgroundColor: AppTheme.primary.withValues(alpha: 0.1),
            child: Text(nameInitial,
                style: const TextStyle(color: AppTheme.primary, fontWeight: FontWeight.w600)),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(row.employeeName,
                    style: TextStyle(fontSize: 13, fontWeight: FontWeight.w500, color: AppTheme.textPrimary)),
                Text(row.departmentName ?? '',
                    style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
              ],
            ),
          ),
          Column(
            crossAxisAlignment: CrossAxisAlignment.end,
            children: [
              if (checkInStr != null)
                Text(s.dashboardCheckIn(checkInStr),
                    style: TextStyle(fontSize: 12, color: row.late ? AppTheme.error : AppTheme.secondary))
              else
                Text(s.dashboardNotCheckedIn,
                    style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              if (checkOutStr != null)
                Text(s.dashboardCheckOut(checkOutStr),
                    style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            ],
          ),
        ],
      ),
    );
  }
}

// ── Recent payroll card ───────────────────────────────────────────────────────

class _MonthPickerDialog extends StatefulWidget {
  final int initialYear, initialMonth;
  final AppLocalizations s;
  const _MonthPickerDialog({required this.initialYear, required this.initialMonth, required this.s});
  @override
  State<_MonthPickerDialog> createState() => _MonthPickerDialogState();
}

class _MonthPickerDialogState extends State<_MonthPickerDialog> {
  late int _year, _month;
  @override
  void initState() {
    super.initState();
    _year = widget.initialYear;
    _month = widget.initialMonth;
  }

  @override
  Widget build(BuildContext context) {
    final now = companyNow();
    return AlertDialog(
      title: Row(
        mainAxisAlignment: MainAxisAlignment.spaceBetween,
        children: [
          IconButton(icon: const Icon(Icons.chevron_left), onPressed: () => setState(() => _year--)),
          Text('$_year', style: const TextStyle(fontWeight: FontWeight.w600)),
          IconButton(
            icon: const Icon(Icons.chevron_right),
            onPressed: _year < now.year ? () => setState(() => _year++) : null,
          ),
        ],
      ),
      content: SizedBox(
        width: 280,
        child: GridView.builder(
          shrinkWrap: true, itemCount: 12,
          gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
            crossAxisCount: 4, childAspectRatio: 1.4, mainAxisSpacing: 8, crossAxisSpacing: 8),
          itemBuilder: (_, i) {
            final m = i + 1;
            final isFuture = _year == now.year && m > now.month;
            final isSelected = m == _month;
            return InkWell(
              borderRadius: BorderRadius.circular(8),
              onTap: isFuture ? null : () => setState(() => _month = m),
              child: Container(
                decoration: BoxDecoration(
                  color: isSelected ? AppTheme.primary : Colors.transparent,
                  borderRadius: BorderRadius.circular(8),
                ),
                child: Center(
                  child: Text(
                    DateFormat.MMM(localeCode(context)).format(DateTime(2000, m)),
                    style: TextStyle(
                      fontSize: 12,
                      fontWeight: isSelected ? FontWeight.w700 : FontWeight.w400,
                      color: isSelected ? Colors.white : isFuture ? AppTheme.textSecondary : AppTheme.textPrimary,
                    ),
                  ),
                ),
              ),
            );
          },
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(widget.s.cancel)),
        FilledButton(onPressed: () => Navigator.pop(context, DateTime(_year, _month)), child: Text(widget.s.apply)),
      ],
    );
  }
}
