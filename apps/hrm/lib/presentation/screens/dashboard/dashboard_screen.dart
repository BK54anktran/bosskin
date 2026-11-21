import 'package:flutter/material.dart';
import 'package:fl_chart/fl_chart.dart';
import 'package:intl/intl.dart';
import 'package:bosskin_core/core/utils/locale_utils.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import '../../../data/models/dashboard.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import 'package:bosskin_core/data/repositories/company_setting_repository.dart';
import '../../../data/repositories/dashboard_repository.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import '../../widgets/department_picker_field.dart';
import '../../widgets/setup_progress_card.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';

part 'dashboard_overview.dart';
part 'dashboard_attendance.dart';
part 'dashboard_analytics.dart';

class DashboardScreen extends StatefulWidget {
  const DashboardScreen({super.key});
  @override
  State<DashboardScreen> createState() => _DashboardScreenState();
}

enum _DashTab { overview, attendance, analytics }
enum _AttendancePeriod { week, month, custom }

class _DashboardScreenState extends State<DashboardScreen>
    with SingleTickerProviderStateMixin {
  final _repo = DashboardRepository();
  final _settingRepo = CompanySettingRepository();
  late TabController _tabCtrl;
  int _cutoffDay = 1;

  // Overview
  DashboardData? _dayData;
  bool _dayLoading = true;
  String? _dayError;
  DateTime _date = companyNow();

  DashboardKpiData? _kpiData;
  bool _kpiLoading = true;

  DashboardRiskData? _riskData;
  bool _riskLoading = true;

  // Attendance
  _AttendancePeriod _attendancePeriod = _AttendancePeriod.week;
  DashboardRangeData? _attendanceData;
  bool _attendanceLoading = false;
  String? _attendanceError;
  DateTime _rangeFrom = companyNow().subtract(const Duration(days: 6));
  DateTime _rangeTo = companyNow();
  DateTime _month = DateTime(companyNow().year, companyNow().month);

  // Analytics
  DashboardAnalyticsData? _analyticsData;
  bool _analyticsLoading = false;
  String? _analyticsError;

  // Shared
  List<DepartmentFlat> _departments = [];
  int? _deptId;

  @override
  void initState() {
    super.initState();
    _tabCtrl = TabController(length: 3, vsync: this);
    _tabCtrl.addListener(_onTabChanged);
    _loadDepts();
    _loadCutoffDay();
    _loadDay();
    _loadKpi();
    _loadRisks();
  }

  @override
  void dispose() {
    _tabCtrl.removeListener(_onTabChanged);
    _tabCtrl.dispose();
    super.dispose();
  }

  void _onTabChanged() {
    final tab = _DashTab.values[_tabCtrl.index];
    if (tab == _DashTab.attendance && _attendanceData == null && !_attendanceLoading) {
      _loadAttendance();
    } else if (tab == _DashTab.analytics && _analyticsData == null && !_analyticsLoading) {
      _loadAnalytics();
    }
  }

  Future<void> _loadCutoffDay() async {
    try {
      final settings = await _settingRepo.get();
      final payroll = settings['payroll'] as Map<String, dynamic>?;
      final cutoff = (payroll?['payrollCutoffDay'] as num?)?.toInt() ?? 1;
      if (mounted) setState(() => _cutoffDay = cutoff);
    } catch (_) {}
  }

  Future<void> _loadDepts() async {
    try {
      final depts = await DepartmentService.instance.getFlat();
      if (mounted) setState(() => _departments = depts);
    } catch (_) {}
  }

  Future<void> _loadDay() async {
    setState(() { _dayLoading = true; _dayError = null; });
    try {
      final data = await _repo.get(departmentId: _deptId, date: _date);
      if (mounted) setState(() => _dayData = data);
    } catch (e) {
      if (mounted) setState(() => _dayError = e.toString());
    } finally {
      if (mounted) setState(() => _dayLoading = false);
    }
  }

  Future<void> _loadKpi() async {
    setState(() => _kpiLoading = true);
    try {
      final data = await _repo.getKpi(departmentId: _deptId, date: _date);
      if (mounted) setState(() => _kpiData = data);
    } catch (_) {
    } finally {
      if (mounted) setState(() => _kpiLoading = false);
    }
  }

  Future<void> _loadRisks() async {
    setState(() => _riskLoading = true);
    try {
      final data = await _repo.getRisks(departmentId: _deptId);
      if (mounted) setState(() => _riskData = data);
    } catch (_) {
    } finally {
      if (mounted) setState(() => _riskLoading = false);
    }
  }

  (DateTime, DateTime) _monthPeriod() {
    if (_cutoffDay <= 1) {
      return (
        DateTime(_month.year, _month.month, 1),
        DateTime(_month.year, _month.month + 1, 0),
      );
    }
    final prev = DateTime(_month.year, _month.month - 1);
    final maxPrev = DateTime(prev.year, prev.month + 1, 0).day;
    final from = DateTime(prev.year, prev.month, _cutoffDay.clamp(1, maxPrev));
    final maxCur = DateTime(_month.year, _month.month + 1, 0).day;
    final to = DateTime(_month.year, _month.month, (_cutoffDay - 1).clamp(1, maxCur));
    return (from, to);
  }

  (DateTime, DateTime) _currentAttendanceRange() => switch (_attendancePeriod) {
    _AttendancePeriod.week => (companyNow().subtract(const Duration(days: 6)), companyNow()),
    _AttendancePeriod.month => _monthPeriod(),
    _AttendancePeriod.custom => (_rangeFrom, _rangeTo),
  };

  /// Mốc thời gian (7 ngày / tháng / khoảng tuỳ chọn) dùng chung cho tab Chấm công và Phân tích:
  /// đổi mốc thì bỏ dữ liệu cũ của cả hai tab, tải lại tab đang mở, tab kia tải khi mở tới.
  void _reloadPeriodTabs() {
    setState(() { _attendanceData = null; _analyticsData = null; });
    final tab = _DashTab.values[_tabCtrl.index];
    if (tab == _DashTab.analytics) {
      _loadAnalytics();
    } else {
      _loadAttendance();
    }
  }

  Future<void> _loadAttendance() async {
    setState(() { _attendanceLoading = true; _attendanceError = null; });
    try {
      final (from, to) = _currentAttendanceRange();
      final data = await _repo.getRange(from: from, to: to, departmentId: _deptId);
      if (mounted) setState(() => _attendanceData = data);
    } catch (e) {
      if (mounted) setState(() => _attendanceError = e.toString());
    } finally {
      if (mounted) setState(() => _attendanceLoading = false);
    }
  }

  Future<void> _loadAnalytics() async {
    setState(() { _analyticsLoading = true; _analyticsError = null; });
    try {
      final (from, to) = _currentAttendanceRange();
      final data = await _repo.getAnalytics(from: from, to: to, departmentId: _deptId);
      if (mounted) setState(() => _analyticsData = data);
    } catch (e) {
      if (mounted) setState(() => _analyticsError = e.toString());
    } finally {
      if (mounted) setState(() => _analyticsLoading = false);
    }
  }

  void _onDeptChanged(int? id) {
    final tab = _DashTab.values[_tabCtrl.index];
    setState(() {
      _deptId = id;
      _dayData = null; _dayLoading = true;
      _kpiData = null; _kpiLoading = true;
      _riskData = null; _riskLoading = true;
      _attendanceData = null; _attendanceLoading = false;
      _analyticsData = null; _analyticsLoading = false;
    });
    _loadDay();
    _loadKpi();
    _loadRisks();
    if (tab == _DashTab.attendance) _loadAttendance();
    if (tab == _DashTab.analytics) _loadAnalytics();
  }

  Future<void> _pickDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _date,
      firstDate: DateTime(2020),
      lastDate: companyNow(),
    );
    if (picked != null && picked != _date) {
      setState(() { _date = picked; _dayData = null; _kpiData = null; });
      _loadDay();
      _loadKpi();
    }
  }

  Future<void> _pickMonth() async {
    final s = AppLocalizations.of(context);
    final result = await showDialog<DateTime>(
      context: context,
      builder: (ctx) => _MonthPickerDialog(initialYear: _month.year, initialMonth: _month.month, s: s),
    );
    if (result != null) {
      setState(() { _month = result; });
      _reloadPeriodTabs();
    }
  }

  Future<void> _pickRangeFrom() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _rangeFrom,
      firstDate: DateTime(2020),
      lastDate: _rangeTo,
    );
    if (picked != null && picked != _rangeFrom) {
      setState(() { _rangeFrom = picked; });
      _reloadPeriodTabs();
    }
  }

  Future<void> _pickRangeTo() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _rangeTo,
      firstDate: _rangeFrom,
      lastDate: companyNow(),
    );
    if (picked != null && picked != _rangeTo) {
      setState(() { _rangeTo = picked; });
      _reloadPeriodTabs();
    }
  }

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
                if (label.isNotEmpty) ...[
                  const SizedBox(width: 5),
                  Text(label, style: const TextStyle(fontSize: 13)),
                ],
              ],
            ),
          ),
        ),
      );

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(
      children: [
        // Điện thoại (< 560): bỏ tiêu đề "Thống kê" (tên màn đã ở thanh trên) và đặt ô ngày + bộ lọc phòng ban chung một hàng,
        // bộ lọc co giãn theo chỗ còn lại — trước đây ô cố định 220 đẩy tràn mép phải và hàng đầu chiếm nhiều chỗ.
        LayoutBuilder(builder: (context, c) {
          final narrow = c.maxWidth < 560;
          Widget? pillOf() {
            final tab = _DashTab.values[_tabCtrl.index];
            if (tab == _DashTab.overview) {
              final isToday = DateUtils.isSameDay(_date, companyNow());
              return _datePill(isToday ? s.today : DateFormat('dd/MM/yyyy').format(_date), _pickDate);
            }
            return null;
          }
          final datePill = AnimatedBuilder(
            animation: _tabCtrl,
            builder: (_, __) => pillOf() ?? const SizedBox.shrink(),
          );
          final datePillGap = AnimatedBuilder(
            animation: _tabCtrl,
            builder: (_, __) {
              final p = pillOf();
              return p == null ? const SizedBox.shrink() : Padding(padding: const EdgeInsets.only(right: 8), child: p);
            },
          );
          final deptFilter = DepartmentPickerField(
            departments: _departments,
            value: _deptId,
            onChanged: _onDeptChanged,
            label: s.dashboardFilterDepartment,
            allowAll: true,
          );
          if (narrow) {
            return Padding(
              padding: const EdgeInsets.fromLTRB(16, 10, 16, 0),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.center,
                children: [datePillGap, Expanded(child: deptFilter)],
              ),
            );
          }
          return Padding(
            padding: const EdgeInsets.fromLTRB(20, 20, 20, 0),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.center,
              children: [
                Text(s.statistics,
                    style: TextStyle(fontSize: 16, fontWeight: FontWeight.w600, color: AppTheme.textPrimary)),
                const SizedBox(width: 12),
                datePill,
                const Spacer(),
                SizedBox(width: 220, child: deptFilter),
              ],
            ),
          );
        }),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 8),
          child: Align(
            alignment: Alignment.centerLeft,
            child: TabBar(
              controller: _tabCtrl,
              isScrollable: true,
              tabAlignment: TabAlignment.start,
              tabs: [
                Tab(text: s.dashboardTabOverview),
                Tab(text: s.dashboardTabAttendance),
                Tab(text: s.dashboardTabAnalytics),
              ],
            ),
          ),
        ),
        Expanded(
          child: TabBarView(
            controller: _tabCtrl,
            children: [
              // OVERVIEW
              RefreshIndicator(
                onRefresh: () async { await Future.wait([_loadDay(), _loadKpi(), _loadRisks()]); },
                child: SingleChildScrollView(
                  physics: const AlwaysScrollableScrollPhysics(),
                  padding: const EdgeInsets.fromLTRB(20, 4, 20, 20),
                  child: _OverviewBody(
                    dayData: _dayData,
                    dayLoading: _dayLoading,
                    dayError: _dayError,
                    kpiData: _kpiData,
                    kpiLoading: _kpiLoading,
                    riskData: _riskData,
                    riskLoading: _riskLoading,
                    s: s,
                    onRetry: () { _loadDay(); _loadKpi(); _loadRisks(); },
                  ),
                ),
              ),
              // ATTENDANCE
              RefreshIndicator(
                onRefresh: _loadAttendance,
                child: SingleChildScrollView(
                  physics: const AlwaysScrollableScrollPhysics(),
                  padding: const EdgeInsets.fromLTRB(20, 4, 20, 20),
                  child: _AttendanceBody(
                    data: _attendanceData,
                    loading: _attendanceLoading,
                    error: _attendanceError,
                    period: _attendancePeriod,
                    rangeFrom: _rangeFrom,
                    rangeTo: _rangeTo,
                    month: _month,
                    cutoffDay: _cutoffDay,
                    s: s,
                    onPeriodChanged: (p) {
                      setState(() { _attendancePeriod = p; });
                      _reloadPeriodTabs();
                    },
                    onPickMonth: _pickMonth,
                    onPickRangeFrom: _pickRangeFrom,
                    onPickRangeTo: _pickRangeTo,
                    onRetry: _loadAttendance,
                    onAutoLoad: _loadAttendance,
                  ),
                ),
              ),
              // ANALYTICS
              RefreshIndicator(
                onRefresh: _loadAnalytics,
                child: SingleChildScrollView(
                  physics: const AlwaysScrollableScrollPhysics(),
                  padding: const EdgeInsets.fromLTRB(20, 4, 20, 20),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      _PeriodBar(
                        period: _attendancePeriod,
                        rangeFrom: _rangeFrom,
                        rangeTo: _rangeTo,
                        month: _month,
                        cutoffDay: _cutoffDay,
                        s: s,
                        onPeriodChanged: (p) {
                          setState(() { _attendancePeriod = p; });
                          _reloadPeriodTabs();
                        },
                        onPickMonth: _pickMonth,
                        onPickRangeFrom: _pickRangeFrom,
                        onPickRangeTo: _pickRangeTo,
                      ),
                      const SizedBox(height: 16),
                      if (_analyticsLoading)
                        const _LoadingBody()
                      else if (_analyticsError != null)
                        _ErrorBody(message: _analyticsError!, onRetry: _loadAnalytics)
                      else if (_analyticsData == null)
                        _AutoLoad(onLoad: _loadAnalytics)
                      else
                        _AnalyticsBody(data: _analyticsData!, s: s),
                    ],
                  ),
                ),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

// ── Overview tab ──────────────────────────────────────────────────────────────
