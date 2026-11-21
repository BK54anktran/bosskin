part of 'dashboard_screen.dart';

class _AnalyticsBody extends StatelessWidget {
  final DashboardAnalyticsData data;
  final AppLocalizations s;
  const _AnalyticsBody({required this.data, required this.s});

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        _OverallStatsGrid(stats: data.overallStats, from: data.from, to: data.to, s: s),
        const SizedBox(height: CardSpacing.gap),
        _SalaryTrendChart(trend: data.salaryTrend, s: s),
        const SizedBox(height: CardSpacing.gap),
        _DailyTimelineChart(trend: data.attendanceTrend, s: s),
        const SizedBox(height: CardSpacing.gap),
        _TopLateCard(rows: data.topLate, s: s),
      ],
    );
  }
}

class _OverallStatsGrid extends StatelessWidget {
  final DashboardRangeStats stats;
  final DateTime from, to;
  final AppLocalizations s;
  const _OverallStatsGrid({required this.stats, required this.from, required this.to, required this.s});

  @override
  Widget build(BuildContext context) {
    final items = [
      _StatItem(s.employees, stats.totalEmployees.toString(), Icons.people_outline, AppTheme.primary),
      _StatItem(s.dashboardRangeTotalWorkDays, stats.totalWorkDays.toString(), Icons.check_circle_outline, AppTheme.secondary),
      _StatItem(s.dashboardRangeTotalLate, stats.totalLateDays.toString(), Icons.schedule_outlined, AppTheme.warning),
      _StatItem(s.dashboardRangeTotalAbsent, stats.totalAbsentDays.toString(), Icons.cancel_outlined, AppTheme.error),
    ];
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text('${s.dashboardAnalyticsOverall} ${DateFormat('dd/MM/yyyy').format(from)} → ${DateFormat('dd/MM/yyyy').format(to)}',
            style: TextStyle(fontSize: 14, fontWeight: FontWeight.w600, color: AppTheme.textPrimary)),
        const SizedBox(height: 10),
        _StatsGridRaw(items: items),
      ],
    );
  }
}

class _SalaryTrendChart extends StatelessWidget {
  final List<DashboardMonthlySalaryStat> trend;
  final AppLocalizations s;
  const _SalaryTrendChart({required this.trend, required this.s});

  @override
  Widget build(BuildContext context) {
    if (trend.isEmpty) return const SizedBox.shrink();
    final fmt = moneyCompactFormat(symbol: false);
    final maxY = trend.map((e) => e.totalNetSalary).fold(0.0, (a, b) => a > b ? a : b);
    if (maxY == 0) return const SizedBox.shrink();

    // Các tháng chạm khoảng đã chọn; một tháng thì đệm hai bên để điểm không dính mép
    final n = trend.length;
    final spots = [for (var i = 0; i < n; i++) FlSpot(i.toDouble(), trend[i].totalNetSalary)];

    return Card(margin: EdgeInsets.zero, 
      child: Padding(
        padding: const EdgeInsets.fromLTRB(20, 20, 20, 12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.dashboardAnalyticsSalaryTrend,
                style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600)),
            const SizedBox(height: 16),
            SizedBox(
              height: 200,
              child: LineChart(LineChartData(
                minX: n == 1 ? -0.5 : 0, maxX: n == 1 ? 0.5 : (n - 1).toDouble(), minY: 0, maxY: maxY * 1.2,
                gridData: FlGridData(
                  drawVerticalLine: false,
                  getDrawingHorizontalLine: (_) => FlLine(color: AppTheme.surfaceAlt, strokeWidth: 1),
                ),
                borderData: FlBorderData(show: false),
                titlesData: FlTitlesData(
                  bottomTitles: AxisTitles(sideTitles: SideTitles(
                    showTitles: true, reservedSize: 24, interval: 1,
                    getTitlesWidget: (v, _) {
                      final i = v.round();
                      if ((v - i).abs() > 0.01 || i < 0 || i >= n) return const SizedBox.shrink();
                      return Text(DateFormat('MM/yyyy').format(DateTime(trend[i].year == 0 ? DateTime.now().year : trend[i].year, trend[i].month)),
                          style: TextStyle(fontSize: 11, color: AppTheme.textSecondary));
                    },
                  )),
                  leftTitles: AxisTitles(sideTitles: SideTitles(
                    showTitles: true, reservedSize: 44,
                    getTitlesWidget: (v, _) => Text(fmt.format(v),
                        style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                  )),
                  topTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
                  rightTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
                ),
                lineTouchData: LineTouchData(
                  touchTooltipData: LineTouchTooltipData(
                    getTooltipItems: (spots) => spots.map((s) => LineTooltipItem(
                      moneyCurrencyFormat().format(s.y),
                      const TextStyle(color: Colors.white, fontSize: 11),
                    )).toList(),
                  ),
                ),
                lineBarsData: [
                  LineChartBarData(
                    spots: spots, isCurved: true, color: AppTheme.primary, barWidth: 2.5,
                    dotData: FlDotData(
                      getDotPainter: (spot, _, __, ___) => FlDotCirclePainter(
                        radius: 3.5, color: AppTheme.primary, strokeColor: Colors.white, strokeWidth: 1.5),
                    ),
                    belowBarData: BarAreaData(show: true, color: AppTheme.primary.withValues(alpha: 0.08)),
                  ),
                ],
              )),
            ),
          ],
        ),
      ),
    );
  }
}

class _DailyTimelineChart extends StatefulWidget {
  final List<DashboardDailyAttendanceStat> trend;
  final AppLocalizations s;
  const _DailyTimelineChart({required this.trend, required this.s});
  @override
  State<_DailyTimelineChart> createState() => _DailyTimelineChartState();
}

class _DailyTimelineChartState extends State<_DailyTimelineChart> {
  int? _hoverIndex;

  @override
  Widget build(BuildContext context) {
    final trend = widget.trend;
    final s = widget.s;
    if (trend.isEmpty) return const SizedBox.shrink();

    final maxHours = trend.map((d) => d.totalHours).fold(0.0, (a, b) => a > b ? a : b);
    final maxCost  = trend.map((d) => d.estimatedCost).fold(0.0, (a, b) => a > b ? a : b);
    if (maxHours == 0 && maxCost == 0) return const SizedBox.shrink();
    final display = trend;
    final scale = maxCost > 0 && maxHours > 0 ? maxCost / maxHours : 1.0;

    final hoursSpots = display.asMap().entries.map((e) => FlSpot(e.key.toDouble(), e.value.totalHours)).toList();
    final costSpots  = display.asMap().entries.map((e) => FlSpot(e.key.toDouble(), e.value.estimatedCost / scale)).toList();

    final tooltipIndex = _hoverIndex != null && _hoverIndex! >= 0 && _hoverIndex! < display.length ? _hoverIndex! : null;
    final selectedDay = tooltipIndex == null ? null : display[tooltipIndex];

    final hoursBar = LineChartBarData(
      spots: hoursSpots, isCurved: true, curveSmoothness: 0.3, color: AppTheme.primary, barWidth: 2.5,
      dotData: FlDotData(getDotPainter: (_, __, ___, ____) => FlDotCirclePainter(
          radius: 3, color: AppTheme.primary, strokeColor: Colors.white, strokeWidth: 1.5)),
      belowBarData: BarAreaData(show: true, color: AppTheme.primary.withValues(alpha: 0.06)),
    );
    final costBar = LineChartBarData(
      spots: costSpots, isCurved: true, curveSmoothness: 0.3,
      color: Colors.purple.shade400, barWidth: 2.5, dashArray: [5, 3],
      dotData: FlDotData(getDotPainter: (_, __, ___, ____) => FlDotCirclePainter(
          radius: 3, color: Colors.purple.shade400, strokeColor: Colors.white, strokeWidth: 1.5)),
    );

    final fmtCompact  = moneyCompactFormat();
    final fmtCurrency = moneyCurrencyFormat();

    return Card(margin: EdgeInsets.zero, 
      child: Padding(
        padding: const EdgeInsets.fromLTRB(20, 20, 20, 12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.dashboardAnalyticsDailyTimeline,
                style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600)),
            const SizedBox(height: 4),
            Text(s.dashboardAnalyticsDailyTimelineSubtitle,
                style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
            const SizedBox(height: 16),
            LayoutBuilder(builder: (context, constraints) {
              // Điện thoại: biểu đồ hẹp hơn 285 → thu hộp thông tin lại; clamp với cận trên < cận dưới sẽ ném lỗi (màn xám trên APK)
              final tooltipWidth = constraints.maxWidth < 285.0 + 24 ? (constraints.maxWidth - 8).clamp(120.0, 285.0).toDouble() : 285.0;
              final maxLeft = (constraints.maxWidth - tooltipWidth).clamp(0.0, double.infinity).toDouble();
              final left = selectedDay == null
                  ? 0.0
                  : ((tooltipIndex! / (display.length > 1 ? (display.length - 1) : 1)) * maxLeft)
                      .clamp(0.0, maxLeft)
                      .toDouble();
              final narrowChart = constraints.maxWidth < 480;
              final sideWidth = narrowChart ? 44.0 : 64.0;
              // Nhãn ngày thưa ra theo bề rộng (mỗi nhãn ~44dp), tránh chồng chữ trên điện thoại
              final plotWidth = (constraints.maxWidth - sideWidth * 2).clamp(60.0, double.infinity);
              final labelStep = display.isEmpty ? 1 : (display.length / (plotWidth / 44)).ceil().clamp(1, display.length);
              return SizedBox(
                height: 240,
                child: Stack(
                  clipBehavior: Clip.none,
                  children: [
                    LineChart(LineChartData(
                      minY: 0, maxY: maxHours * 1.25,
                      clipData: const FlClipData.all(),
                      gridData: FlGridData(
                        drawVerticalLine: false,
                        getDrawingHorizontalLine: (_) => FlLine(color: AppTheme.surfaceAlt, strokeWidth: 1),
                      ),
                      borderData: FlBorderData(show: false),
                      titlesData: FlTitlesData(
                        bottomTitles: AxisTitles(sideTitles: SideTitles(
                          showTitles: true, reservedSize: 32, interval: 1,
                          getTitlesWidget: (v, _) {
                            final i = v.toInt();
                            if (i < 0 || i >= display.length || i % labelStep != 0) return const SizedBox.shrink();
                            return Padding(
                              padding: const EdgeInsets.only(top: 4),
                              child: Text(DateFormat(narrowChart ? 'dd/MM' : 'dd/MM/yyyy').format(display[i].date),
                                  style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                            );
                          },
                        )),
                        leftTitles: AxisTitles(
                          axisNameWidget: Text(s.dashboardAnalyticsHours,
                              style: const TextStyle(fontSize: 11, color: AppTheme.primary)),
                          sideTitles: SideTitles(
                            showTitles: true, reservedSize: sideWidth,
                            getTitlesWidget: (v, meta) => SideTitleWidget(
                              axisSide: meta.axisSide, space: 2,
                              child: Text('${v.toInt()}h',
                                  style: const TextStyle(fontSize: 11, color: AppTheme.primary)),
                            ),
                          ),
                        ),
                        rightTitles: AxisTitles(
                          axisNameWidget: Text(s.totalSalary,
                              style: TextStyle(fontSize: 11, color: Colors.purple.shade400)),
                          sideTitles: SideTitles(
                            showTitles: true, reservedSize: sideWidth,
                            getTitlesWidget: (v, meta) => SideTitleWidget(
                              axisSide: meta.axisSide, space: 8,
                              child: Text(
                                v.abs() < 0.001 ? '0 ${currencySymbol()}' : fmtCompact.format(v * scale),
                                style: TextStyle(fontSize: 11, color: Colors.purple.shade400),
                              ),
                            ),
                          ),
                        ),
                        topTitles: const AxisTitles(sideTitles: SideTitles(showTitles: false)),
                      ),
                      lineTouchData: LineTouchData(
                        enabled: true,
                        handleBuiltInTouches: false,
                        mouseCursorResolver: (event, response) {
                          if (response == null || response.lineBarSpots == null || response.lineBarSpots!.isEmpty) {
                            return SystemMouseCursors.basic;
                          }
                          return SystemMouseCursors.click;
                        },
                        touchCallback: (event, response) {
                          if (event is FlPointerExitEvent) {
                            if (_hoverIndex != null) setState(() => _hoverIndex = null);
                            return;
                          }
                          final spots = response?.lineBarSpots;
                          if (spots == null || spots.isEmpty) return;
                          final index = spots.first.spotIndex;
                          if (index != _hoverIndex) setState(() => _hoverIndex = index);
                        },
                      ),
                      lineBarsData: [hoursBar, costBar],
                    )),
                    if (selectedDay != null)
                      Positioned(
                        top: -156, left: left,
                        child: IgnorePointer(
                          child: _DailyTimelineHoverTooltip(
                            day: selectedDay, width: tooltipWidth, fmtCurrency: fmtCurrency, s: s),
                        ),
                      ),
                  ],
                ),
              );
            }),
            const SizedBox(height: 8),
            Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                _legendLine(AppTheme.primary, s.dashboardAnalyticsHours, false),
                const SizedBox(width: 24),
                _legendLine(Colors.purple.shade400, s.totalSalary, true),
              ],
            ),
          ],
        ),
      ),
    );
  }

  Widget _legendLine(Color color, String label, bool dashed) => Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          SizedBox(
            width: 24, height: 2,
            child: CustomPaint(painter: _DashedLinePainter(color: color, dashed: dashed)),
          ),
          const SizedBox(width: 6),
          Text(label, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
        ],
      );
}

class _DailyTimelineHoverTooltip extends StatelessWidget {
  final DashboardDailyAttendanceStat day;
  final double width;
  final NumberFormat fmtCurrency;
  final AppLocalizations s;
  const _DailyTimelineHoverTooltip({required this.day, required this.width, required this.fmtCurrency, required this.s});

  @override
  Widget build(BuildContext context) {
    final titleStyle  = TextStyle(color: AppTheme.textPrimary, fontSize: 12, fontWeight: FontWeight.w700, height: 1.25);
    final bodyStyle   = TextStyle(color: AppTheme.textPrimary, fontSize: 11, fontWeight: FontWeight.w600, height: 1.3);
    final mutedStyle  = TextStyle(color: AppTheme.textSecondary, fontSize: 11, fontWeight: FontWeight.w500, height: 1.25);
    const accentStyle = TextStyle(color: Color(0xFF7C3AED), fontSize: 11, fontWeight: FontWeight.w700, height: 1.3); // ui: ok

    return DecoratedBox(
      decoration: BoxDecoration(
        color: AppTheme.background,
        borderRadius: BorderRadius.circular(10),
        border: Border.all(color: AppTheme.border),
        boxShadow: [BoxShadow(color: Colors.black.withValues(alpha: 0.12), blurRadius: 18, offset: const Offset(0, 10))],
      ),
      child: SizedBox(
        width: width,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(12, 10, 12, 10),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            mainAxisSize: MainAxisSize.min,
            children: [
              Text(fullDayLabel(context, day.date), style: titleStyle),
              const SizedBox(height: 4),
              Text('${day.totalHours.toStringAsFixed(1)}h', style: bodyStyle),
              const SizedBox(height: 2),
              Text(fmtCurrency.format(day.estimatedCost), style: accentStyle),
              if (day.gradeBreakdown.isNotEmpty) ...[
                const SizedBox(height: 8),
                Row(
                  children: [
                    Expanded(child: Text(s.dashboardTooltipGrade, style: mutedStyle)),
                    SizedBox(width: 84, child: Text(s.dashboardTooltipHours, style: mutedStyle, textAlign: TextAlign.right)),
                    const SizedBox(width: 8),
                    SizedBox(width: 92, child: Text(s.dashboardTooltipAmount, style: mutedStyle, textAlign: TextAlign.right)),
                  ],
                ),
                const SizedBox(height: 4),
                ConstrainedBox(
                  constraints: const BoxConstraints(maxHeight: 200),
                  child: SingleChildScrollView(
                    child: Column(
                      mainAxisSize: MainAxisSize.min,
                      children: day.gradeBreakdown.map((item) {
                        final title = [
                          if ((item.salaryGradeCode ?? '').isNotEmpty) item.salaryGradeCode,
                          if ((item.salaryGradeName ?? '').isNotEmpty) item.salaryGradeName,
                        ].join(' - ');
                        final unit = item.payType == 'HOURLY' ? s.unitHour : s.unitDay;
                        return Padding(
                          padding: const EdgeInsets.only(top: 2),
                          child: Row(
                            children: [
                              Expanded(
                                child: Text(title.isNotEmpty ? title : 'N/A',
                                    style: TextStyle(color: AppTheme.textPrimary, fontSize: 11, fontWeight: FontWeight.w500, height: 1.2),
                                    maxLines: 1, overflow: TextOverflow.ellipsis),
                              ),
                              SizedBox(
                                width: 84,
                                child: Text('${item.totalHours.toStringAsFixed(1)}h / $unit',
                                    style: TextStyle(color: AppTheme.textPrimary, fontSize: 11, fontWeight: FontWeight.w500, height: 1.2),
                                    textAlign: TextAlign.right),
                              ),
                              const SizedBox(width: 8),
                              SizedBox(
                                width: 92,
                                child: Text(fmtCurrency.format(item.estimatedCost),
                                    style: TextStyle(color: AppTheme.textPrimary, fontSize: 11, fontWeight: FontWeight.w600, height: 1.2),
                                    textAlign: TextAlign.right),
                              ),
                            ],
                          ),
                        );
                      }).toList(),
                    ),
                  ),
                ),
              ],
              const SizedBox(height: 4),
              Row(
                children: [
                  const Spacer(),
                  Text(s.dashboardTooltipTotal, style: accentStyle),
                  const SizedBox(width: 8),
                  Text(fmtCurrency.format(day.estimatedCost), style: accentStyle, textAlign: TextAlign.right),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _DashedLinePainter extends CustomPainter {
  final Color color;
  final bool dashed;
  const _DashedLinePainter({required this.color, required this.dashed});

  @override
  void paint(Canvas canvas, Size size) {
    final paint = Paint()..color = color..strokeWidth = 2..style = PaintingStyle.stroke;
    if (!dashed) {
      canvas.drawLine(Offset(0, size.height / 2), Offset(size.width, size.height / 2), paint);
      return;
    }
    double x = 0;
    while (x < size.width) {
      canvas.drawLine(Offset(x, size.height / 2), Offset((x + 5).clamp(0, size.width), size.height / 2), paint);
      x += 8;
    }
  }

  @override
  bool shouldRepaint(_DashedLinePainter old) => false;
}

class _TopLateCard extends StatelessWidget {
  final List<DashboardTopLateEmployee> rows;
  final AppLocalizations s;
  const _TopLateCard({required this.rows, required this.s});

  @override
  Widget build(BuildContext context) {
    if (rows.isEmpty) return const SizedBox.shrink();
    final maxDays = rows.first.lateDays;
    return Card(margin: EdgeInsets.zero, 
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.dashboardAnalyticsTopLate,
                style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600)),
            const SizedBox(height: 12),
            ...rows.map((r) {
              final pct = maxDays > 0 ? r.lateDays / maxDays : 0.0;
              final nameInitial = r.employeeName.isNotEmpty ? r.employeeName[0].toUpperCase() : '?';
              return Padding(
                padding: const EdgeInsets.symmetric(vertical: 7),
                child: Row(
                  children: [
                    CircleAvatar(
                      radius: 16,
                      backgroundColor: AppTheme.warning.withValues(alpha: 0.15),
                      child: Text(nameInitial,
                          style: const TextStyle(color: AppTheme.warning, fontWeight: FontWeight.w600, fontSize: 12)),
                    ),
                    const SizedBox(width: 10),
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              Expanded(
                                child: Text(r.employeeName,
                                    style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w500),
                                    maxLines: 1, overflow: TextOverflow.ellipsis),
                              ),
                              Text('${r.lateDays} ${s.dashboardAnalyticsLateDays}',
                                  style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.warning)),
                            ],
                          ),
                          const SizedBox(height: 4),
                          ClipRRect(
                            borderRadius: BorderRadius.circular(4),
                            child: LinearProgressIndicator(
                              value: pct, backgroundColor: AppTheme.surfaceAlt,
                              color: AppTheme.warning, minHeight: 5),
                          ),
                          if (r.departmentName != null)
                            Text(r.departmentName!,
                                style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                        ],
                      ),
                    ),
                  ],
                ),
              );
            }),
          ],
        ),
      ),
    );
  }
}
