import '../../widgets/view_range_dropdown.dart';
import 'package:bosskin_core/core/utils/locale_utils.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:dio/dio.dart';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import '../../../data/models/work_shift.dart';
import '../../../data/models/work_location.dart';
import '../../../data/repositories/work_location_repository.dart';
import '../../widgets/work_location_dropdown.dart';
import 'work_location_bulk_dialog.dart';
import 'work_location_form_dialog.dart';
import '../../../data/models/employee.dart';
import 'package:bosskin_core/data/repositories/company_setting_repository.dart';
import '../../../data/models/work_calendar.dart';
import '../../../data/repositories/work_calendar_repository.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import '../../widgets/holiday_widgets.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';

part 'shift_assign_tab_widgets.dart';
part 'shift_assign_tab_dialogs.dart';

// ── Layout constants ─────────────────────────────────────────────────────────
const double _nameW = 200.0;
const double _dayW = 200.0;
const double _rowH = 56.0;
const double _headH = 44.0;
Color get _border => AppTheme.border;
Color get _headBg => AppTheme.surfaceAlt;

enum _ViewRangeMode { payroll, week, custom }

class ShiftAssignTab extends StatefulWidget {
  final List<WorkShift> shifts;
  final bool canManage;

  /// V35: địa điểm đang dùng; [showLocations] bật hiển thị trên lưới, [canAssignLocation] bật chọn / gán địa điểm.
  final List<WorkLocation> locations;
  final bool showLocations;
  final bool canAssignLocation;

  /// Gọi sau khi tạo địa điểm mới ngay từ ô chọn địa điểm → nơi giữ danh sách tải lại.
  final VoidCallback? onLocationsChanged;
  final String searchQuery;
  final int? departmentFilterId;
  final Set<int> departmentFilterScopeIds;

  const ShiftAssignTab({
    required this.shifts,
    required this.canManage,
    this.locations = const [],
    this.showLocations = false,
    this.canAssignLocation = false,
    this.onLocationsChanged,
    required this.searchQuery,
    required this.departmentFilterId,
    required this.departmentFilterScopeIds,
    super.key,
  });

  @override
  State<ShiftAssignTab> createState() => _ShiftAssignTabState();
}

class ShiftAssignTabKey extends GlobalKey<_ShiftAssignTabState> {
  const ShiftAssignTabKey() : super.constructor();
  void reload() => currentState?._loadAssignments();
  DateTimeRange? get currentRange => currentState?._currentRange;
}

class _ShiftAssignTabState extends State<ShiftAssignTab> {
  DateTime _month = DateTime(companyNow().year, companyNow().month);
  DateTime _weekFocus = companyNow();
  DateTimeRange? _customRange;
  _ViewRangeMode _rangeMode = _ViewRangeMode.payroll;
  List<Employee> _employees = [];
  List<ShiftAssignment> _assignments = [];
  bool _loadingEmps = true;
  bool _loadingAssigns = false;
  int _cutoffDay = 1; // loaded from company settings
  WorkCalendarView _calendar = WorkCalendarView.empty; // ngày lễ + lịch tuần (bước J)
  final _calendarRepo = WorkCalendarRepository();

  // ── Quick-fill panel ────────────────────────────────────────────────────
  bool _panelOpen = false;
  int? _quickFill; // null = off, -1 = custom hours, >0 = shiftId
  int? _quickLocation; // V35: địa điểm áp dụng khi xếp nhanh (null = không gắn)

  final _settingRepo = CompanySettingRepository();

  /// Trả về danh sách ngày trong kỳ lương của _month dựa theo _cutoffDay.
  List<DateTime> get _periodDays {
    final range = _currentRange;
    final from = range.start;
    final to = range.end;
    final days = <DateTime>[];
    for (var d = from; !d.isAfter(to); d = DateTime(d.year, d.month, d.day + 1)) {
      days.add(d);
    }
    return days;
  }

  DateTimeRange get _currentRange {
    switch (_rangeMode) {
      case _ViewRangeMode.payroll:
        final DateTime from;
        final DateTime to;
        if (_cutoffDay <= 1) {
          from = DateTime(_month.year, _month.month, 1);
          to = DateTime(_month.year, _month.month + 1, 0);
        } else {
          final prev = DateTime(_month.year, _month.month - 1);
          final maxPrev = DateTime(prev.year, prev.month + 1, 0).day;
          from = DateTime(prev.year, prev.month, _cutoffDay.clamp(1, maxPrev));
          final maxCur = DateTime(_month.year, _month.month + 1, 0).day;
          to = DateTime(_month.year, _month.month, (_cutoffDay - 1).clamp(1, maxCur));
        }
        return DateTimeRange(start: from, end: to);
      case _ViewRangeMode.week:
        final base = DateTime(_weekFocus.year, _weekFocus.month, _weekFocus.day);
        final start = base.subtract(Duration(days: base.weekday - 1));
        final end = start.add(const Duration(days: 6));
        return DateTimeRange(start: start, end: end);
      case _ViewRangeMode.custom:
        return _customRange ??
            DateTimeRange(
              start: DateTime(companyNow().year, companyNow().month, companyNow().day),
              end: DateTime(companyNow().year, companyNow().month, companyNow().day),
            );
    }
  }

  String get _rangeLabel {
    final range = _currentRange;
    switch (_rangeMode) {
      case _ViewRangeMode.payroll:
        return DateFormat('MM/yyyy').format(_month);
      case _ViewRangeMode.week:
        return '${DateFormat('dd/MM').format(range.start)} - ${DateFormat('dd/MM/yyyy').format(range.end)}';
      case _ViewRangeMode.custom:
        return '${DateFormat('dd/MM/yyyy').format(range.start)} - ${DateFormat('dd/MM/yyyy').format(range.end)}';
    }
  }

  // ── Pagination ───────────────────────────────────────────────────────────
  int _pageSize = 20;
  int _page = 0;

  List<Employee> get _filteredEmployees {
    final q = foldSearchText(widget.searchQuery);
    return _employees.where((e) {
      final byDept = widget.departmentFilterId == null ||
          widget.departmentFilterScopeIds.contains(e.departmentId);
      if (!byDept) return false;
      if (q.isEmpty) return true;
      return foldSearchText(e.fullName).contains(q) ||
          foldSearchText(e.employeeCode).contains(q) ||
          foldSearchText(e.departmentName).contains(q);
    }).toList();
  }

  List<Employee> get _pageEmployees {
    final filtered = _filteredEmployees;
    final start = _page * _pageSize;
    if (start >= filtered.length) return [];
    return filtered.sublist(
        start, (start + _pageSize).clamp(0, filtered.length));
  }

  int get _totalPages =>
      (_filteredEmployees.length / _pageSize).ceil().clamp(1, 999);

  @override
  void didUpdateWidget(covariant ShiftAssignTab oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.searchQuery != widget.searchQuery ||
        oldWidget.departmentFilterId != widget.departmentFilterId) {
      setState(() => _page = 0);
    }
  }

  // ── Scroll controllers ───────────────────────────────────────────────────
  final _hHead = ScrollController();
  final _hBody = ScrollController();
  final _vNames = ScrollController();
  final _vBody = ScrollController();
  bool _vSyncing = false;

  @override
  void initState() {
    super.initState();

    _hBody.addListener(() {
      if (!_hHead.hasClients) return;
      final clamped = _hBody.offset.clamp(
        _hHead.position.minScrollExtent,
        _hHead.position.maxScrollExtent,
      );
      if (_hHead.offset != clamped) _hHead.jumpTo(clamped);
    });

    _vBody.addListener(() {
      if (_vSyncing || !_vNames.hasClients) return;
      _vSyncing = true;
      final c = _vBody.offset.clamp(
          _vNames.position.minScrollExtent, _vNames.position.maxScrollExtent);
      if (_vNames.offset != c) _vNames.jumpTo(c);
      _vSyncing = false;
    });
    _vNames.addListener(() {
      if (_vSyncing || !_vBody.hasClients) return;
      _vSyncing = true;
      final c = _vNames.offset.clamp(
          _vBody.position.minScrollExtent, _vBody.position.maxScrollExtent);
      if (_vBody.offset != c) _vBody.jumpTo(c);
      _vSyncing = false;
    });

    _loadCutoffDay();
    _loadEmployees();
  }

  @override
  void dispose() {
    _hHead.dispose();
    _hBody.dispose();
    _vNames.dispose();
    _vBody.dispose();
    super.dispose();
  }

  // ── Data ─────────────────────────────────────────────────────────────────

  Future<void> _loadCutoffDay() async {
    try {
      final settings = await _settingRepo.get();
      final payroll = settings['payroll'] as Map<String, dynamic>?;
      final cutoff = (payroll?['payrollCutoffDay'] as num?)?.toInt() ?? 1;
      if (mounted) setState(() => _cutoffDay = cutoff);
    } catch (_) {}
  }

  Future<void> _loadEmployees() async {
    try {
      final list = await ApiService.instance.get<List<Employee>>(
        '/shifts/employees',
        (d) => (d as List)
            .map((e) => Employee.fromJson(e as Map<String, dynamic>))
            .toList(),
      );
      if (mounted) {
        setState(() {
          _employees = list;
          _loadingEmps = false;
        });
        _loadAssignments();
      }
    } catch (_) {
      if (mounted) setState(() => _loadingEmps = false);
    }
  }

  Future<void> _loadAssignments() async {
    setState(() => _loadingAssigns = true);
    final days = _periodDays;
    final from = _fmt(days.first);
    final to = _fmt(days.last);
    try {
      final calendarFuture = _calendarRepo.view(days.first, days.last);
      final list = await ApiService.instance.get<List<ShiftAssignment>>(
        '/shifts/assignments',
        (d) => (d as List)
            .map((e) => ShiftAssignment.fromJson(e as Map<String, dynamic>))
            .toList(),
        queryParams: {'from': from, 'to': to, '_t': DateTime.now().millisecondsSinceEpoch},
      );
      final calendar = await calendarFuture;
      if (mounted) {
        setState(() {
          _assignments = list;
          _calendar = calendar;
          _loadingAssigns = false;
        });
      }
    } catch (_) {
      if (mounted) setState(() => _loadingAssigns = false);
    }
  }

  void _shiftRange(int direction) {
    setState(() {
      switch (_rangeMode) {
        case _ViewRangeMode.payroll:
          _month = DateTime(_month.year, _month.month + direction);
          break;
        case _ViewRangeMode.week:
          _weekFocus = DateTime(
            _weekFocus.year,
            _weekFocus.month,
            _weekFocus.day + (7 * direction),
          );
          break;
        case _ViewRangeMode.custom:
          final current = _currentRange;
          final span = current.end.difference(current.start).inDays + 1;
          _customRange = DateTimeRange(
            start: current.start.add(Duration(days: span * direction)),
            end: current.end.add(Duration(days: span * direction)),
          );
          break;
      }
      _page = 0;
    });
    _loadAssignments();
  }

  String _fmt(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

  List<ShiftAssignment> _assignsFor(int empId, DateTime date) {
    final key = _fmt(date);
    return _assignments
        .where((a) => a.employeeId == empId && a.workDate == key)
        .toList();
  }

  // ── Cell tap → quick-fill or picker ──────────────────────────────────────

  Future<void> _onCellTap(Employee emp, DateTime date) async {
    // Quick-fill mode: assign preset shift immediately
    if (_quickFill != null && _quickFill != -1) {
      final existingList = _assignsFor(emp.id, date);
      final sameShift = existingList.where((a) => !a.isCustom && a.shiftId == _quickFill).toList();
      final location = widget.canAssignLocation ? _quickLocation : null;
      if (sameShift.isNotEmpty && location != null && sameShift.any((a) => a.workLocationId != location)) {
        // V35: đã có ca này nhưng khác địa điểm → chỉ đổi địa điểm, không xoá ca
        for (final a in sameShift.where((a) => a.workLocationId != location)) {
          await _setLocation(a.id, location);
        }
        return;
      }
      if (sameShift.isNotEmpty) {
        // Tap same shift again → remove it (with attendance check)
        for (final a in sameShift) {
          await _deleteById(a.id, hasAttendance: a.hasAttendance, approved: a.approved);
        }
        return;
      }
      // Otherwise assign (tối đa 4 ca/ngày như backend; đủ 4 thì bỏ ca cũ nhất)
      if (existingList.length >= 4) {
        await _deleteById(existingList.first.id,
            hasAttendance: existingList.first.hasAttendance,
            approved: existingList.first.approved);
        if (!mounted) return;
      }
      await _save(emp.id, _quickFill, date, locationId: location);
      return;
    }

    // Normal dialog mode
    final existingList = _assignsFor(emp.id, date);

    final result = await showInstantDialog<_AssignResult?>(
      context,
      (_) => _AssignPickerDialog(
        shifts: widget.shifts,
        employeeName: emp.fullName,
        date: date,
        currentAssigns: existingList,
        locations: widget.locations,
        canAssignLocation: widget.canAssignLocation,
        onLocationsChanged: widget.onLocationsChanged,
      ),
    );
    if (result == null || !mounted) return;

    if (result.locationOnlyId != null) {
      await _setLocation(result.locationOnlyId!, result.locationId);
    } else if (result.remove) {
      await _deleteById(result.removeId!, hasAttendance: result.removeHasAttendance, approved: result.removeApproved);
    } else {
      // Replace mode: delete old assignment first (replace never needs confirm)
      if (result.replaceId != null) await _deleteById(result.replaceId!);
      if (result.isCustom) {
        await _save(emp.id, null, date,
            customStart: result.customStart,
            customEnd: result.customEnd,
            customBreakStart: result.customBreakStart,
            customBreakEnd: result.customBreakEnd,
            locationId: result.locationId);
      } else {
        await _save(emp.id, result.shiftId, date, locationId: result.locationId);
      }
    }
  }

  /// V35: đổi địa điểm của một phân ca đã có (không xoá / tạo lại ca, giữ liên kết dòng công).
  Future<void> _setLocation(int assignmentId, int? locationId) async {
    try {
      await WorkLocationRepository().setAssignmentLocation(assignmentId, locationId);
      _loadAssignments();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(
            content: Text(_serverMsg(e, AppLocalizations.of(context))), backgroundColor: AppTheme.error));
      }
    }
  }

  Future<void> _openBulkLocation() async {
    final s = AppLocalizations.of(context);
    final count = await showInstantDialog<int>(
      context,
      (_) => WorkLocationBulkDialog(
        employees: _filteredEmployees,
        locations: widget.locations,
        initialRange: _currentRange,
        onLocationsChanged: widget.onLocationsChanged,
      ),
    );
    if (count == null || !mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s.workLocationBulkDone(count))));
    _loadAssignments();
  }

  Future<void> _save(int empId, int? shiftId, DateTime date,
      {String? customStart,
      String? customEnd,
      String? customBreakStart,
      String? customBreakEnd,
      int? locationId}) async {
    try {
      await ApiService.instance.post('/shifts/assignments', (_) => null, {
        'employeeId': empId,
        'workDate': _fmt(date),
        if (shiftId != null) 'shiftId': shiftId,
        if (locationId != null) 'workLocationId': locationId,
        if (customStart != null) 'customStartTime': customStart,
        if (customEnd != null) 'customEndTime': customEnd,
        if (customBreakStart != null) 'customBreakStart': customBreakStart,
        if (customBreakEnd != null) 'customBreakEnd': customBreakEnd,
      });
      _loadAssignments();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(
            content: Text(_serverMsg(e, AppLocalizations.of(context))),
            backgroundColor: AppTheme.error));
      }
    }
  }

  static String _serverMsg(dynamic e, AppLocalizations s) {
    if (e is DioException) {
      final status = e.response?.statusCode;
      final data = e.response?.data;

      // Try to get the server's own message first
      String? msg;
      if (data is Map) {
        msg = (data['message'] as String?)?.trim();
        if (msg == null || msg.isEmpty) {
          msg = (data['error'] as String?)?.trim();
        }
      } else if (data is String && data.trim().isNotEmpty) {
        msg = data.trim();
      }

      if (msg != null && msg.isNotEmpty) return msg;

      // Fallback by HTTP status
      return switch (status) {
        400 => s.invalidData,
        401 => s.sessionExpired,
        403 => s.noPermissionForAction,
        404 => s.dataNotFound,
        409 => s.dataConflict,
        500 => s.serverErrorTryLater,
        _ => s.cannotConnectServerCode('$status'),
      };
    }
    return s.cannotConnectServer;
  }

  Future<void> _deleteById(int id, {bool hasAttendance = false, bool approved = false}) async {
    final s = AppLocalizations.of(context);
    if (approved) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
        content: Text(s.shiftAssignmentApprovedCannotDelete),
        backgroundColor: AppTheme.error,
      ));
      return;
    }
    if (hasAttendance) {
      final confirm = await showDialog<bool>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text(s.delete),
          content: Text(s.deleteShiftAssignmentWarning),
          actions: [
            TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
            FilledButton(
              style: FilledButton.styleFrom(backgroundColor: Colors.red),
              onPressed: () => Navigator.pop(ctx, true),
              child: Text(s.delete),
            ),
          ],
        ),
      );
      if (confirm != true || !mounted) return;
    }
    try {
      await ApiService.instance.delete('/shifts/assignments/$id');
      _loadAssignments();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(_serverMsg(e, AppLocalizations.of(context))),
            backgroundColor: Colors.red,
          ),
        );
      }
    }
  }

  // ── Timeline helpers ─────────────────────────────────────────────────────

  static int _parseMin(String? t) {
    if (t == null) return -1;
    final p = t.split(':');
    if (p.length < 2) return -1;
    return (int.tryParse(p[0]) ?? 0) * 60 + (int.tryParse(p[1]) ?? 0);
  }

  int _startMin(ShiftAssignment a) {
    if (a.isCustom) return _parseMin(a.customStartTime);
    try {
      return _parseMin(
          widget.shifts.firstWhere((s) => s.id == a.shiftId).startTime);
    } catch (_) {
      return -1;
    }
  }

  int _endMin(ShiftAssignment a) {
    if (a.isCustom) return _parseMin(a.customEndTime);
    try {
      return _parseMin(
          widget.shifts.firstWhere((s) => s.id == a.shiftId).endTime);
    } catch (_) {
      return -1;
    }
  }

  bool _isOvernight(ShiftAssignment a) {
    final s = _startMin(a), e = _endMin(a);
    return s >= 0 && e >= 0 && e < s;
  }

  Widget _timelineBar(ShiftAssignment a, double cellW, double cellH,
      {required int fromMin,
      required int toMin,
      bool squareLeft = false,
      bool squareRight = false,
      bool hideLabel = false,
      double topOffset = 0,
      double barHeight = 28}) {
    if (toMin <= fromMin) return const SizedBox.shrink();
    final left = (fromMin / 1440.0) * cellW;
    final barW = ((toMin - fromMin) / 1440.0) * cellW;
    final clamped = barW.clamp(0.0, cellW - left);
    if (clamped < 1) return const SizedBox.shrink();

    final color = _ShiftBadge._hexColor(a.shiftColor);

    final locationCode = widget.showLocations ? a.workLocationCode : null;
    final baseLabel = a.isCustom
        ? '${a.customStartTime ?? '?'}–${a.customEndTime ?? '?'}'
        : (a.shiftCode ?? '');
    // V35: thêm mã địa điểm vào nhãn khi thanh đủ rộng (tối thiểu ~90 px), luôn có trong tooltip
    final displayLabel = (locationCode != null && clamped > 90) ? '$baseLabel · $locationCode' : baseLabel;

    String tooltipText;
    if (a.isCustom) {
      final start = a.customStartTime ?? '?';
      final end = a.customEndTime ?? '?';
      final brk = (a.customBreakStart != null && a.customBreakEnd != null)
          ? '\n${AppLocalizations.of(context).breakTime}: ${a.customBreakStart} – ${a.customBreakEnd}'
          : '';
      tooltipText = '$start – $end$brk';
    } else {
      try {
        final s = widget.shifts.firstWhere((s) => s.id == a.shiftId);
        final wh = s.workHoursLabel(AppLocalizations.of(context));
        final hours =
            wh.isNotEmpty ? '  ($wh)' : '';
        tooltipText = '${s.name}\n${s.timeLabel}$hours';
      } catch (_) {
        tooltipText = a.shiftName ?? a.shiftCode ?? '';
      }
    }

    if (widget.showLocations && a.workLocationName != null) {
      tooltipText += '\n${AppLocalizations.of(context).workLocationLabel}: ${a.workLocationName}${a.workLocationCode == null ? '' : ' (${a.workLocationCode})'}';
    }

    const r = Radius.circular(3);
    final radius = BorderRadius.only(
      topLeft: squareLeft ? Radius.zero : r,
      bottomLeft: squareLeft ? Radius.zero : r,
      topRight: squareRight ? Radius.zero : r,
      bottomRight: squareRight ? Radius.zero : r,
    );

    return Positioned(
      left: left,
      top: topOffset > 0 ? topOffset : (cellH - barHeight) / 2,
      width: clamped,
      height: barHeight,
      child: Tooltip(
        message: tooltipText,
        waitDuration: const Duration(milliseconds: 250),
        preferBelow: false,
        child: Container(
          decoration: BoxDecoration(
            color: color.withValues(alpha: 0.82),
            borderRadius: radius,
          ),
          padding: const EdgeInsets.symmetric(horizontal: 3),
          alignment: Alignment.center,
          child: (!hideLabel && clamped > 18)
              ? Text(displayLabel,
                  textAlign: TextAlign.center,
                  style: const TextStyle(
                      color: Colors.white,
                      fontSize: 11,
                      fontWeight: FontWeight.w700),
                  overflow: TextOverflow.ellipsis)
              : null,
        ),
      ),
    );
  }

  Widget _fallbackBadgeBar(ShiftAssignment a, double cellW, double cellH) {
    final w = cellW > 84 ? 84.0 : cellW - 8;
    final left = (cellW - w) / 2;
    return Positioned(
      left: left < 2 ? 2 : left,
      top: (cellH - 22) / 2,
      width: w,
      height: 22,
      child: _ShiftBadge(a),
    );
  }

  // ── Build ─────────────────────────────────────────────────────────────────

  @override
  Widget build(BuildContext context) {
    if (_loadingEmps) return const Center(child: CircularProgressIndicator());
    final isSysAdmin = AuthService.instance.currentUser?.isSystemAdmin ?? false;
    final canManage = widget.canManage &&
        (isSysAdmin || (AuthService.instance.currentUser?.can('SHIFT_MANAGE') ?? false));

    final periodDays = _periodDays;
    final emps = _pageEmployees;

    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      _MonthNav(
        label: _rangeLabel,
        mode: _rangeMode,
        loading: _loadingAssigns,
        panelOpen: _panelOpen,
        onPrev: () => _shiftRange(-1),
        onNext: () => _shiftRange(1),
        onPick: _pickMonth,
        onModeChanged: _changeRangeMode,
        onTogglePanel: () => setState(() {
          _panelOpen = !_panelOpen;
          if (!_panelOpen) _quickFill = null;
        }),
        onBulkLocation: canManage && widget.canAssignLocation ? _openBulkLocation : null,
      ),
      Expanded(
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Expanded(child: _buildGrid(periodDays, emps, canManage)),
            if (canManage && _panelOpen)
              _QuickFillPanel(
                shifts: widget.shifts,
                selected: _quickFill,
                onSelect: (id) => setState(() => _quickFill = _quickFill == id ? null : id),
                locations: widget.locations,
                locationEnabled: widget.canAssignLocation,
                locationId: _quickLocation,
                onLocationChanged: (v) => setState(() => _quickLocation = v),
                onLocationsChanged: widget.onLocationsChanged,
              ),
          ],
        ),
      ),
      PaginationBar(
        total: _filteredEmployees.length,
        page: _page,
        pageSize: _pageSize,
        onPageSizeChanged: (s) => setState(() {
          _pageSize = s;
          _page = 0;
        }),
        onPrev: _page > 0 ? () => setState(() => _page--) : null,
        onNext: _page < _totalPages - 1 ? () => setState(() => _page++) : null,
      ),
    ]);
  }

  Future<void> _pickMonth() async {
    switch (_rangeMode) {
      case _ViewRangeMode.payroll:
        final picked = await showDialog<DateTime>(
          context: context,
          barrierDismissible: true,
          builder: (_) => _MonthPickerDialog(initialMonth: _month),
        );
        if (picked == null) return;
        setState(() {
          _month = DateTime(picked.year, picked.month);
          _page = 0;
        });
        _loadAssignments();
        break;
      case _ViewRangeMode.week:
        final picked = await showDatePicker(
          context: context,
          initialDate: _weekFocus,
          firstDate: DateTime(2020),
          lastDate: DateTime(2100),
        );
        if (picked == null) return;
        setState(() {
          _weekFocus = picked;
          _page = 0;
        });
        _loadAssignments();
        break;
      case _ViewRangeMode.custom:
        final picked = await showDialog<DateTimeRange>(
          context: context,
          barrierDismissible: true,
          builder: (_) => _SmallDateRangeDialog(
            initialRange: _customRange ?? _currentRange,
          ),
        );
        if (picked == null) return;
        setState(() {
          _customRange = DateTimeRange(
            start: DateTime(picked.start.year, picked.start.month, picked.start.day),
            end: DateTime(picked.end.year, picked.end.month, picked.end.day),
          );
          _page = 0;
        });
        _loadAssignments();
        break;
    }
  }

  void _changeRangeMode(_ViewRangeMode mode) {
    if (_rangeMode == mode) return;
    setState(() {
      _rangeMode = mode;
      final today = companyNow();
      if (mode == _ViewRangeMode.week) {
        _weekFocus = today;
      } else if (mode == _ViewRangeMode.custom) {
        _customRange ??= DateTimeRange(
          start: DateTime(today.year, today.month, today.day),
          end: DateTime(today.year, today.month, today.day + 6),
        );
      }
      _page = 0;
    });
    _loadAssignments();
  }

  Widget _buildGrid(List<DateTime> periodDays, List<Employee> emps, bool canManage) {
    final s = AppLocalizations.of(context);
    final assignMap = <String, List<ShiftAssignment>>{};
    for (final a in _assignments) {
      assignMap.putIfAbsent('${a.employeeId}_${a.workDate}', () => []).add(a);
    }

    return LayoutBuilder(builder: (context, constraints) {
      final nameW = constraints.maxWidth < 600 ? 130.0 : _nameW;
      final dayW = constraints.maxWidth < 600 ? 60.0 : _dayW;
      return _buildGridInner(periodDays, emps, canManage, s, assignMap, nameW, dayW);
    });
  }

  Widget _buildGridInner(
    List<DateTime> periodDays,
    List<Employee> emps,
    bool canManage,
    AppLocalizations s,
    Map<String, List<ShiftAssignment>> assignMap,
    double nameW,
    double dayW,
  ) {
    return Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
      // ── Frozen name column ─────────────────────────────────────────
      Container(
        width: nameW,
        decoration: BoxDecoration(
          border: Border(right: BorderSide(color: _border, width: 2)),
        ),
        child: Column(children: [
          _cell(nameW, _headH, _headBg,
              border:
                  Border(bottom: BorderSide(color: _border, width: 2)),
              alignment: Alignment.centerLeft,
              padding: const EdgeInsets.only(left: 8),
              child: Text(s.employeeShort,
                  style: TextStyle(
                      fontSize: 11,
                      fontWeight: FontWeight.w700,
                      color: AppTheme.textSecondary))),
          Expanded(
            child: ListView.builder(
              controller: _vNames,
              physics: const ClampingScrollPhysics(),
              padding: EdgeInsets.zero,
              itemCount: emps.length,
              itemExtent: _rowH,
              itemBuilder: (_, i) => _cell(
                nameW,
                _rowH,
                i.isOdd ? AppTheme.surfaceAlt : AppTheme.background,
                border: Border(bottom: BorderSide(color: _border)),
                alignment: Alignment.centerLeft,
                padding: const EdgeInsets.only(left: 8, right: 4),
                child: Column(
                  mainAxisAlignment: MainAxisAlignment.center,
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(emps[i].fullName,
                        style: const TextStyle(
                            fontSize: 11, fontWeight: FontWeight.w500),
                        overflow: TextOverflow.ellipsis),
                    Text(
                      '${emps[i].employeeCode} • ${emps[i].departmentName}',
                      style: TextStyle(
                          fontSize: 11, color: AppTheme.textSecondary),
                      overflow: TextOverflow.ellipsis,
                    ),
                  ],
                ),
              ),
            ),
          ),
        ]),
      ),

      // ── Scrollable days grid ───────────────────────────────────────
      Expanded(
        child:
            Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          SizedBox(
            height: _headH,
            child: SingleChildScrollView(
              controller: _hHead,
              scrollDirection: Axis.horizontal,
              physics: const NeverScrollableScrollPhysics(),
              padding: EdgeInsets.zero,
              child: Row(
                children: periodDays.map((date) {
                  final dow = date.weekday;
                  final holiday = _calendar.holiday(date);
                  final wknd = _calendar.isOff(null, date);
                  final head = _cell(
                    dayW,
                    _headH,
                    holiday != null && holiday.isDayOff ? holidayCellColor : _headBg,
                    border: Border(
                        right: BorderSide(color: _border),
                        bottom: BorderSide(color: _border, width: 2)),
                    child: Column(
                        mainAxisAlignment: MainAxisAlignment.center,
                        children: [
                          Text('${date.day}',
                              style: TextStyle(
                                  fontSize: 12,
                                  fontWeight: FontWeight.w700,
                                  color: wknd
                                      ? AppTheme.error
                                      : AppTheme.textPrimary)),
                          Text(_dowLabel(dow),
                              style: TextStyle(
                                  fontSize: 11,
                                  color: wknd
                                      ? AppTheme.error.withValues(alpha: .7)
                                      : AppTheme.textSecondary)),
                        ]),
                  );
                  return holiday == null ? head : Tooltip(message: holiday.name, child: head);
                }).toList(),
              ),
            ),
          ),
          Expanded(
            child: Scrollbar(
              controller: _hBody,
              thumbVisibility: true,
              trackVisibility: true,
              scrollbarOrientation: ScrollbarOrientation.bottom,
              child: SingleChildScrollView(
                controller: _hBody,
                scrollDirection: Axis.horizontal,
                physics: const ClampingScrollPhysics(),
                padding: EdgeInsets.zero,
                child: SizedBox(
                  width: dayW * periodDays.length,
                  child: ListView.builder(
                    controller: _vBody,
                    physics: const ClampingScrollPhysics(),
                    padding: EdgeInsets.zero,
                    itemCount: emps.length,
                    itemExtent: _rowH,
                    itemBuilder: (_, i) {
                      final emp = emps[i];
                      final rowBg =
                          i.isOdd ? AppTheme.surfaceAlt : AppTheme.background;
                      return Row(
                        children: periodDays.map((date) {
                          final holiday = _calendar.holiday(date);
                          final bg = holiday != null && holiday.isDayOff
                              ? holidayCellColor
                              : _calendar.isOff(emp.departmentId, date)
                                  ? AppTheme.tint(AppTheme.error)
                                  : rowBg;

                          final dateStr = _fmt(date);
                          final prevDate = DateTime(date.year, date.month, date.day - 1);
                          final prevStr = _fmt(prevDate);
                          final assigns = assignMap['${emp.id}_$dateStr'] ?? [];
                          final prevAssigns =
                              assignMap['${emp.id}_$prevStr'] ?? [];
                          final overflows =
                              prevAssigns.where(_isOvernight).toList();

                          final List<Widget> bars = [];

                          for (final ov in overflows) {
                            final e = _endMin(ov);
                            if (e > 0) {
                              bars.add(_timelineBar(ov, dayW, _rowH,
                                  fromMin: 0,
                                  toMin: e,
                                  squareLeft: true));
                            }
                          }

                          for (final assign in assigns) {
                            final s = _startMin(assign);
                            final e = _endMin(assign);
                            final overnight = _isOvernight(assign);
                            if (s < 0) {
                              bars.add(_fallbackBadgeBar(assign, dayW, _rowH));
                            } else if (e < 0 || e > s) {
                              bars.add(_timelineBar(assign, dayW, _rowH,
                                  fromMin: s, toMin: e < 0 ? s + 480 : e));
                            } else {
                              bars.add(_timelineBar(assign, dayW, _rowH,
                                  fromMin: s,
                                  toMin: 1440,
                                  squareRight: overnight));
                            }
                          }

                          return GestureDetector(
                            onTap:
                                canManage ? () => _onCellTap(emp, date) : null,
                            child: Container(
                              width: dayW,
                              height: _rowH,
                              decoration: BoxDecoration(
                                color: bg,
                                border: Border(
                                  right: BorderSide(color: _border),
                                  bottom: BorderSide(color: _border),
                                ),
                              ),
                              child: Stack(
                                  clipBehavior: Clip.hardEdge, children: bars),
                            ),
                          );
                        }).toList(),
                      );
                    },
                  ),
                ),
              ),
            ),
          ),
        ]),
      ),
    ]);
  }

  // ── Helpers ───────────────────────────────────────────────────────────────

  Widget _cell(
    double w,
    double h,
    Color bg, {
    Border? border,
    Widget? child,
    AlignmentGeometry alignment = Alignment.center,
    EdgeInsetsGeometry padding = const EdgeInsets.symmetric(horizontal: 2),
  }) =>
      Container(
        width: w,
        height: h,
        decoration: BoxDecoration(color: bg, border: border),
        alignment: alignment,
        padding: padding,
        child: child,
      );

  String _dowLabel(int dow) => weekdayShort(context, dow);
}

// ── Shift badge ───────────────────────────────────────────────────────────────
