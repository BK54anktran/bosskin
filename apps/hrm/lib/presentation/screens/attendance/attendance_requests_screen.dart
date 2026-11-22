import 'dart:async';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:bosskin_core/core/utils/locale_utils.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/time_input_utils.dart';
import '../../../core/utils/attendance_message_utils.dart';
import '../../../data/models/attendance.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import '../../../data/repositories/attendance_repository.dart';
import 'package:bosskin_core/data/repositories/company_setting_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import '../../widgets/department_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';

part 'attendance_requests_form.dart';
part 'attendance_requests_list.dart';

class AttendanceRequestsScreen extends StatefulWidget {
  const AttendanceRequestsScreen({super.key});

  @override
  State<AttendanceRequestsScreen> createState() =>
      _AttendanceRequestsScreenState();
}

class _AttendanceRequestsScreenState extends State<AttendanceRequestsScreen>
    with SingleTickerProviderStateMixin {
  final _repo = AttendanceRepository();
  final _settingRepo = CompanySettingRepository();
  late final TabController _tabs;

  final _formKey = GlobalKey<FormState>();
  final _searchCtrl = TextEditingController();
  final _noteCtrl = TextEditingController();
  final _checkInCtrl = TextEditingController();
  final _checkOutCtrl = TextEditingController();
  final _otCtrl = TextEditingController();
  String _filterType = 'ALL';
  DateTime? _filterFrom;
  DateTime? _filterTo;
  bool _loading = true;
  final bool _submitting = false;
  bool _acting = false;
  String? _error;
  List<DepartmentFlat> _depts = [];
  int? _filterDept;
  // F9 — phân trang phía server, mỗi tab một trang riêng
  List<AttendanceChangeRequest> _pending = [];
  List<AttendanceChangeRequest> _resolved = [];
  int _pendingTotal = 0;
  int _resolvedTotal = 0;
  int _pendingPage = 0;
  int _resolvedPage = 0;
  int _pageSize = 20;
  Timer? _searchDebounce;
  bool _otEnabled = true;

  bool get _canApprove {
    final user = AuthService.instance.currentUser;
    if (user == null) return false;
    return user.isSystemAdmin || user.can('ATTENDANCE_REQUEST_APPROVE');
  }

  @override
  void initState() {
    super.initState();
    _tabs = TabController(length: 2, vsync: this, animationDuration: Duration.zero);
    _loadDepartments();
    _load();
  }

  @override
  void dispose() {
    _tabs.dispose();
    _searchDebounce?.cancel();
    _searchCtrl.dispose();
    _noteCtrl.dispose();
    _checkInCtrl.dispose();
    _checkOutCtrl.dispose();
    _otCtrl.dispose();
    super.dispose();
  }

  Future<void> _loadDepartments() async {
    try {
      final depts =
          await DepartmentService.instance.getFlat(permission: 'ATTENDANCE_VIEW');
      if (!mounted) return;
      setState(() => _depts = depts);
    } catch (_) {}
    try {
      final settings = await _settingRepo.get();
      final att = settings['attendance'] as Map<String, dynamic>? ?? {};
      if (mounted) {
        setState(() {
          _otEnabled = att['otEnabled'] != false;
          if (!_otEnabled && _filterType == 'OT') _filterType = 'ALL';
        });
      }
    } catch (_) {}
  }

  Future<({List<AttendanceChangeRequest> items, int total})> _fetch(String status, int page) =>
      _repo.searchRequests(
        status: status,
        type: _filterType == 'ALL' ? null : _filterType,
        departmentId: _filterDept,
        from: _filterFrom,
        to: _filterTo,
        q: _searchCtrl.text.trim(),
        page: page,
        size: _pageSize,
      );

  /// Đổi trang một tab: chỉ tải lại tab đó.
  Future<void> _loadTab(bool pending) async {
    try {
      final r = await _fetch(pending ? 'PENDING' : 'RESOLVED', pending ? _pendingPage : _resolvedPage);
      if (!mounted) return;
      setState(() {
        if (pending) {
          _pending = r.items;
          _pendingTotal = r.total;
        } else {
          _resolved = r.items;
          _resolvedTotal = r.total;
        }
      });
    } catch (e) {
      if (mounted) _showSnack(serverMsg(e));
    }
  }

  /// Bộ lọc đổi → về trang đầu cả hai tab.
  void _reloadFromFirstPage() {
    _pendingPage = 0;
    _resolvedPage = 0;
    _load();
  }

  void _onSearchChanged() {
    _searchDebounce?.cancel();
    _searchDebounce = Timer(const Duration(milliseconds: 350), _reloadFromFirstPage);
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final res = await Future.wait([_fetch('PENDING', _pendingPage), _fetch('RESOLVED', _resolvedPage)]);
      if (!mounted) return;
      setState(() {
        _pending = res[0].items;
        _pendingTotal = res[0].total;
        _resolved = res[1].items;
        _resolvedTotal = res[1].total;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _openCreateRequestDialog() async {
    final s = AppLocalizations.of(context);
    final created = await showDialog<bool>(
      context: context,
      barrierDismissible: true,
      builder: (_) => _CreateRequestDialog(otEnabled: _otEnabled),
    );
    if (created == true && mounted) {
      _showSnack(s.requestSent, success: true);
      await _load();
    }
  }

  Future<void> _approve(AttendanceChangeRequest req) async {
    final s = AppLocalizations.of(context);
    await _runAction(() => _repo.approveRequest(req.id), s.approved);
  }

  Future<void> _cancel(AttendanceChangeRequest req) async {
    final s = AppLocalizations.of(context);
    await _runAction(() => _repo.cancelRequest(req.id), s.cancelled);
  }

  Future<void> _reject(AttendanceChangeRequest req) async {
    final s = AppLocalizations.of(context);
    final noteCtrl = TextEditingController();
    final note = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(s.rejectRequest),
        content: TextField(
          controller: noteCtrl,
          maxLines: 3,
          decoration: InputDecoration(
            labelText: s.reason,
            hintText: s.enterRejectionReason,
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: Text(s.cancel),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, noteCtrl.text.trim()),
            child: Text(s.reject),
          ),
        ],
      ),
    );
    if (note == null) return;
    await _runAction(
      () => _repo.rejectRequest(req.id, adminNote: note.isEmpty ? null : note),
      s.rejected,
    );
  }

  Future<void> _runAction(
    Future<AttendanceChangeRequest> Function() action,
    String success,
  ) async {
    setState(() => _acting = true);
    try {
      await action();
      if (!mounted) return;
      _showSnack(success, success: true);
      await _load();
    } catch (e) {
      if (!mounted) return;
      _showSnack(serverMsg(e), success: false);
    } finally {
      if (mounted) setState(() => _acting = false);
    }
  }

  void _showSnack(String msg, {bool success = false}) {
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(msg),
        backgroundColor: success ? AppTheme.secondary : AppTheme.error,
      ),
    );
  }

  Future<void> _pickFilterDate(bool isFrom) async {
    final current = isFrom ? _filterFrom : _filterTo;
    final picked = await showDatePicker(
      context: context,
      initialDate: current ?? companyNow(),
      firstDate: DateTime(2020),
      lastDate: DateTime(2100),
    );
    if (picked == null) return;
    setState(() {
      if (isFrom) {
        _filterFrom = picked;
      } else {
        _filterTo = picked;
      }
    });
    _reloadFromFirstPage();
  }

  void _clearFilters() {
    setState(() {
      _searchCtrl.clear();
      _filterType = 'ALL';
      _filterFrom = null;
      _filterTo = null;
      _filterDept = null;
    });
    _reloadFromFirstPage();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isImpersonating = AuthService.instance.isImpersonating;
    final currentEmployeeId = AuthService.instance.currentUser?.employeeId;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // ── Header ──
        if (!isImpersonating)
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 8, 12, 0),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.end,
              children: [
                const Spacer(),
                FilledButton.icon(
                  onPressed: _openCreateRequestDialog,
                  icon: const Icon(Icons.add, size: 18),
                  label: Text(s.createRequest),
                ),
              ],
            ),
          ),
        const SizedBox(height: 8),
        // ── Body ──
        if (_error != null)
          Padding(
            padding: const EdgeInsets.all(20),
            child: Container(
              padding: const EdgeInsets.all(12),
              decoration: BoxDecoration(
                color: AppTheme.error.withValues(alpha: 0.08),
                borderRadius: BorderRadius.circular(8),
                border: Border.all(color: AppTheme.error.withValues(alpha: 0.2)),
              ),
              child: Text(_error!, style: const TextStyle(color: AppTheme.error)),
            ),
          )
        else if (_loading)
          const Expanded(child: Center(child: CircularProgressIndicator()))
        else
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                    Padding(
                      padding: const EdgeInsets.symmetric(horizontal: 16),
                      child: _FilterPanel(
                        searchCtrl: _searchCtrl,
                        filterType: _filterType,
                        filterFrom: _filterFrom,
                        filterTo: _filterTo,
                        departments: _depts,
                        filterDepartmentId: _filterDept,
                        otEnabled: _otEnabled,
                        onSearchChanged: (_) => _onSearchChanged(),
                        onTypeChanged: (v) {
                          setState(() => _filterType = v);
                          _reloadFromFirstPage();
                        },
                        onPickFrom: () => _pickFilterDate(true),
                        onPickTo: () => _pickFilterDate(false),
                        onDepartmentChanged: (v) async {
                          setState(() => _filterDept = v);
                          _reloadFromFirstPage();
                        },
                        onClear: _clearFilters,
                      ),
                    ),
                    const SizedBox(height: 12),
                    Material(
                      color: AppTheme.background,
                      child: TabBar(
                        controller: _tabs,
                        tabs: [
                          Tab(
                            child: Row(
                              mainAxisSize: MainAxisSize.min,
                              children: [
                                Text(s.pendingTab),
                                if (_pendingTotal > 0) ...[
                                  const SizedBox(width: 6),
                                  _Badge(_pendingTotal),
                                ],
                              ],
                            ),
                          ),
                          Tab(text: s.processedTab),
                        ],
                      ),
                    ),
                    const SizedBox(height: 8),
                    Expanded(
                      child: TabBarView(
                        controller: _tabs,
                        children: [
                          _RequestList(
                            requests: _pending,
                            total: _pendingTotal,
                            page: _pendingPage,
                            pageSize: _pageSize,
                            onPage: (p) { _pendingPage = p; _loadTab(true); },
                            onPageSize: (v) { _pageSize = v; _reloadFromFirstPage(); },
                            canApprove: _canApprove,
                            acting: _acting,
                            currentEmployeeId: currentEmployeeId,
                            onApprove: _approve,
                            onReject: _reject,
                            onCancel: _cancel,
                            emptyMessage: s.noPendingRequests,
                          ),
                          _RequestList(
                            requests: _resolved,
                            total: _resolvedTotal,
                            page: _resolvedPage,
                            pageSize: _pageSize,
                            onPage: (p) { _resolvedPage = p; _loadTab(false); },
                            onPageSize: (v) { _pageSize = v; _reloadFromFirstPage(); },
                            canApprove: false,
                            acting: _acting,
                            currentEmployeeId: currentEmployeeId,
                            emptyMessage: s.noProcessedRequests,
                          ),
                        ],
                      ),
                    ),
                  ],
                ),
          ),
      ],
    );
  }
}

/// Giờ OT dạng HH:mm hợp lệ (bắt buộc); báo lỗi khi trống hoặc sai định dạng.
String? _validateOtTime(String? v, AppLocalizations s) {
  final text = v?.trim() ?? '';
  if (text.isEmpty) return s.pleaseEnterOvertimeDuration;
  final m = RegExp(r'^(\d{1,2}):(\d{2})$').firstMatch(text);
  if (m == null || int.parse(m.group(1)!) > 23 || int.parse(m.group(2)!) > 59) return s.validHhmmFormat;
  return null;
}

String _formatTimeOfDay(TimeOfDay time) =>
    '${time.hour.toString().padLeft(2, '0')}:${time.minute.toString().padLeft(2, '0')}';

int _parseDurationMinutes(String value, AppLocalizations s) {
  final parts = value.split(':');
  if (parts.length != 2) {
    throw FormatException(s.durationMustBeHHmm);
  }
  final hours = int.tryParse(parts[0]);
  final minutes = int.tryParse(parts[1]);
  if (hours == null || minutes == null || minutes < 0 || minutes >= 60) {
    throw FormatException(s.durationMustBeHHmm);
  }
  return hours * 60 + minutes;
}

String _scopeLabel(AppLocalizations s, String? scope) {
  return switch (scope) {
    'IN_SHIFT' => s.insideShift,
    'OUTSIDE_SHIFT' => s.outsideShift,
    _ => '',
  };
}

String _periodLabel(AppLocalizations s, String? period) {
  return switch (period) {
    'DAY' => s.day,
    'NIGHT' => s.night,
    _ => '',
  };
}

String _requestTypeLabel(AppLocalizations s, String type) {
  return switch (type) {
    'CHECK_IN' => s.checkIn,
    'CHECK_OUT' => s.checkOut,
    'OT' => s.overtime,
    'EXTRA' => s.extraHours,
    _ => type,
  };
}

String _formatDateTime(String? value) {
  if (value == null || value.isEmpty) return '';
  try {
    final dt = DateTime.parse(value).toLocal();
    return DateFormat('dd/MM/yyyy HH:mm').format(dt);
  } catch (_) {
    return value;
  }
}
