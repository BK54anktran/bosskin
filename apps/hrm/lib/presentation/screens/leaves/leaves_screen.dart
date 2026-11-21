import 'dart:async';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import '../../../data/models/employee.dart';
import 'package:bosskin_core/data/repositories/company_setting_repository.dart';
import '../../../data/repositories/employee_repository.dart';
import '../../../data/repositories/leave_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import '../../widgets/department_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';

part 'leaves_screen_request_dialog.dart';
part 'leaves_screen_grant_dialogs.dart';
part 'leaves_screen_setup_dialogs.dart';

class LeavesScreen extends StatefulWidget {
  const LeavesScreen({super.key});

  @override
  State<LeavesScreen> createState() => _LeavesScreenState();
}

class _LeavesScreenState extends State<LeavesScreen>
    with SingleTickerProviderStateMixin {
  final _repo = LeaveRepository();
  final _companySettingRepo = CompanySettingRepository();
  final _empRepo = EmployeeRepository();
  late final TabController _tabs;

  bool _loading = true;
  bool _submitting = false;
  String? _error;
  int? _filterDeptId;
  String? _filterStatus;
  final _searchCtrl = TextEditingController();
  int _reqPage = 0;
  int _reqPageSize = 20;
  List<DepartmentFlat> _depts = [];

  List<Map<String, dynamic>> _requests = [];
  int _reqTotal = 0;
  bool _reqLoading = false;
  Timer? _searchDebounce;
  List<Map<String, dynamic>> _grants = [];
  List<Map<String, dynamic>> _types = [];
  List<Map<String, dynamic>> _rules = [];
  double _hoursPerDay = 8;

  bool get _canApprove =>
      AuthService.instance.currentUser?.can('LEAVE_REQUEST_APPROVE') == true ||
      AuthService.instance.currentUser?.isSystemAdmin == true;
  bool get _canCreate =>
      AuthService.instance.currentUser?.can('LEAVE_REQUEST_CREATE') == true ||
      AuthService.instance.currentUser?.isSystemAdmin == true;
  bool get _canCreateForOthers =>
      AuthService.instance.currentUser?.can('LEAVE_REQUEST_CREATE_FOR_OTHERS') ==
          true ||
      AuthService.instance.currentUser?.isSystemAdmin == true;
  bool get _canManualGrant =>
      AuthService.instance.currentUser?.can('LEAVE_GRANT_MANUAL') == true ||
      AuthService.instance.currentUser?.isSystemAdmin == true;
  bool get _canViewType =>
      AuthService.instance.currentUser?.can('LEAVE_TYPE_VIEW') == true ||
      AuthService.instance.currentUser?.can('LEAVE_TYPE_MANAGE') == true ||
      AuthService.instance.currentUser?.isSystemAdmin == true;
  bool get _canManageType =>
      AuthService.instance.currentUser?.can('LEAVE_TYPE_MANAGE') == true ||
      AuthService.instance.currentUser?.isSystemAdmin == true;
  bool get _canViewRule =>
      AuthService.instance.currentUser?.can('LEAVE_ACCRUAL_VIEW') == true ||
      AuthService.instance.currentUser?.can('LEAVE_ACCRUAL_MANAGE') == true ||
      AuthService.instance.currentUser?.isSystemAdmin == true;
  bool get _canManageRule =>
      AuthService.instance.currentUser?.can('LEAVE_ACCRUAL_MANAGE') == true ||
      AuthService.instance.currentUser?.isSystemAdmin == true;

  List<({Tab tab, Widget view})> _visibleTabs(AppLocalizations s) => [
        (tab: Tab(text: s.leaveRequestsTab), view: _buildRequestsTab()),
        (tab: Tab(text: s.leaveCurrentBalance), view: _buildBalanceTab()),
        if (_canViewType)
          (tab: Tab(text: s.leaveTypesTab), view: _buildTypesTab()),
        if (_canViewRule)
          (tab: Tab(text: s.leaveRulesTab), view: _buildRulesTab()),
      ];

  @override
  void initState() {
    super.initState();
    final tabCount = 2 + (_canViewType ? 1 : 0) + (_canViewRule ? 1 : 0);
    _tabs = TabController(length: tabCount, vsync: this, animationDuration: Duration.zero);
    _loadDepartments();
    _loadAll();
  }

  @override
  void dispose() {
    _tabs.dispose();
    _searchCtrl.dispose();
    _searchDebounce?.cancel();
    super.dispose();
  }

  Future<void> _loadDepartments() async {
    try {
      final depts =
          await DepartmentService.instance.getFlat(permission: 'LEAVE_VIEW');
      if (!mounted) return;
      setState(() => _depts = depts);
    } catch (_) {}
  }

  Future<void> _loadAll() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      // V26: quỹ phép / quy tắc cộng phép thuộc tính năng riêng — tắt thì không gọi (một lệnh 403 sẽ làm hỏng cả màn)
      final user = AuthService.instance.currentUser;
      final withBalance = user?.hasFeature('LEAVE_BALANCE') ?? true;
      final withAccrual = user?.hasFeature('LEAVE_ACCRUAL') ?? true;
      final futures = await Future.wait<dynamic>([
        _fetchRequests(),
        withBalance ? _repo.getGrants(departmentId: _filterDeptId) : Future<dynamic>.value(<dynamic>[]),
        _repo.getTypes(),
        withAccrual ? _repo.getAccrualRules() : Future<dynamic>.value(<dynamic>[]),
        _companySettingRepo.get(),
      ]);
      if (!mounted) return;
      setState(() {
        final req = futures[0] as ({List<Map<String, dynamic>> items, int total});
        _requests = req.items;
        _reqTotal = req.total;
        _grants = List<Map<String, dynamic>>.from(futures[1] as List);
        _types = List<Map<String, dynamic>>.from(futures[2] as List);
        _rules = List<Map<String, dynamic>>.from(futures[3] as List);
        final setting = Map<String, dynamic>.from(futures[4] as Map);
        final leaves = Map<String, dynamic>.from(setting['leaves'] as Map);
        _hoursPerDay = _toNum(leaves['hoursPerDay']);
        if (_hoursPerDay <= 0) _hoursPerDay = 8;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<({List<Map<String, dynamic>> items, int total})> _fetchRequests() =>
      _repo.searchRequests(
        status: _filterStatus,
        departmentId: _filterDeptId,
        q: _searchCtrl.text.trim(),
        page: _reqPage,
        size: _reqPageSize,
      );

  /// Chỉ tải lại tab đơn (đổi trang / lọc / tìm kiếm) — F9 phân trang phía server.
  Future<void> _loadRequests() async {
    setState(() => _reqLoading = true);
    try {
      final res = await _fetchRequests();
      if (!mounted) return;
      setState(() {
        _requests = res.items;
        _reqTotal = res.total;
      });
    } catch (e) {
      if (mounted) _snack(serverMsg(e), false);
    } finally {
      if (mounted) setState(() => _reqLoading = false);
    }
  }

  void _onSearchChanged() {
    _searchDebounce?.cancel();
    _searchDebounce = Timer(const Duration(milliseconds: 350), () {
      _reqPage = 0;
      _loadRequests();
    });
  }

  Future<void> _run(Future<void> Function() action, {String? okMsg}) async {
    setState(() => _submitting = true);
    try {
      await action();
      await _loadAll();
      if (!mounted) return;
      if (okMsg != null) _snack(okMsg, true);
    } catch (e) {
      if (!mounted) return;
      _snack(serverMsg(e), false);
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  void _snack(String msg, bool ok) {
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(
      content: Text(msg),
      backgroundColor: ok ? AppTheme.secondary : AppTheme.error,
    ));
  }

  Future<void> _openCreateRequest() async {
    final s = AppLocalizations.of(context);
    final canPickEmployee = _canCreateForOthers;
    final employees = canPickEmployee
        ? await _empRepo.getAllForPicker(departmentId: _filterDeptId)
        : <Employee>[];
    if (!mounted) return;
    final res = await showDialog<bool>(
      context: context,
      builder: (_) => _CreateLeaveRequestDialog(
        types: _types,
        employees: employees,
        canPickEmployee: canPickEmployee,
      ),
    );
    if (res == true) {
      await _run(() async {
        final payload = _CreateLeaveRequestDialog.result!;
        await _repo.createRequest(payload);
      }, okMsg: s.leaveRequestCreated);
    }
  }

  Future<void> _openManualGrant() async {
    final s = AppLocalizations.of(context);
    final employees =
        await _empRepo.getAllForPicker(departmentId: _filterDeptId);
    if (!mounted) return;
    final res = await showDialog<bool>(
      context: context,
      builder: (_) => _ManualGrantDialog(types: _types, employees: employees),
    );
    if (res == true) {
      await _run(() async {
        final payload = _ManualGrantDialog.result!;
        await _repo.manualGrant(payload);
      }, okMsg: s.leaveManualGrantCreated);
    }
  }

  Future<void> _approve(Map<String, dynamic> req) async {
    final s = AppLocalizations.of(context);
    await _run(() async {
      await _repo.approveRequest(req['id'] as int);
    }, okMsg: s.leaveRequestApproved);
  }

  Future<void> _cancel(Map<String, dynamic> req) async {
    final s = AppLocalizations.of(context);
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(s.leaveCancelRequest),
        content: Text(s.leaveCancelConfirm),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: Text(s.cancel)),
          FilledButton(
              onPressed: () => Navigator.pop(context, true),
              child: Text(s.leaveCancelRequest)),
        ],
      ),
    );
    if (confirmed != true) return;
    await _run(() async {
      await _repo.cancelRequest(req['id'] as int);
    }, okMsg: s.leaveCancelledSuccess);
  }

  Future<void> _reject(Map<String, dynamic> req) async {
    final s = AppLocalizations.of(context);
    final ctrl = TextEditingController();
    final note = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(s.leaveRejectRequest),
        content: TextField(
          controller: ctrl,
          decoration: InputDecoration(labelText: s.note),
          maxLines: 3,
        ),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(context),
              child: Text(s.cancel)),
          FilledButton(
              onPressed: () => Navigator.pop(context, ctrl.text.trim()),
              child: Text(s.reject)),
        ],
      ),
    );
    if (note == null) return;
    await _run(() async {
      await _repo.rejectRequest(req['id'] as int, adminNote: note);
    }, okMsg: s.leaveRequestRejected);
  }

  Future<void> _openTypeDialog([Map<String, dynamic>? item]) async {
    final s = AppLocalizations.of(context);
    final res = await showDialog<bool>(
      context: context,
      builder: (_) => _LeaveTypeDialog(initial: item),
    );
    if (res == true) {
      await _run(() async {
        final payload = _LeaveTypeDialog.result!;
        if (item == null) {
          await _repo.createType(payload);
        } else {
          await _repo.updateType(item['id'] as int, payload);
        }
      }, okMsg: item == null ? s.leaveTypeCreated : s.leaveTypeUpdated);
    }
  }

  Future<void> _openRuleDialog([Map<String, dynamic>? item]) async {
    final s = AppLocalizations.of(context);
    final res = await showDialog<bool>(
      context: context,
      builder: (_) => _AccrualRuleDialog(
        departments: _depts,
        initial: item,
      ),
    );
    if (res == true) {
      await _run(() async {
        final payload = _AccrualRuleDialog.result!;
        if (item == null) {
          await _repo.createAccrualRule(payload);
        } else {
          await _repo.updateAccrualRule(item['id'] as int, payload);
        }
      }, okMsg: item == null ? s.leaveRuleCreated : s.leaveRuleUpdated);
    }
  }

  Future<void> _deleteType(Map<String, dynamic> item) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(s.confirm),
        content: Text(s.leaveDeleteTypeConfirm),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: Text(s.cancel),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: Text(s.delete),
          ),
        ],
      ),
    );
    if (ok != true) return;
    await _run(() async {
      await _repo.deleteType(item['id'] as int);
    }, okMsg: s.leaveTypeDeleted);
  }

  Future<void> _deleteRule(Map<String, dynamic> item) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(s.confirm),
        content: Text(s.leaveDeleteRuleConfirm),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: Text(s.cancel),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: Text(s.delete),
          ),
        ],
      ),
    );
    if (ok != true) return;
    await _run(() async {
      await _repo.deleteAccrualRule(item['id'] as int);
    }, okMsg: s.leaveRuleDeleted);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // ── Header: dept filter + buttons ──
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 8, 12, 0),
          child: LayoutBuilder(builder: (context, c) {
            final deptPicker = DepartmentPickerField(
                compact: true,
                departments: _depts,
                value: _filterDeptId,
                allowAll: true,
                label: s.department,
                onChanged: (v) {
                  setState(() => _filterDeptId = v);
                  _loadAll();
                },
              );
            final hasButtons = _canCreate || _canManualGrant;
            final buttons = hasButtons
                ? Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  crossAxisAlignment: WrapCrossAlignment.end,
                  children: [
                    if (_canManualGrant)
                      OutlinedButton.icon(
                        onPressed: _submitting ? null : _openManualGrant,
                        icon: const Icon(Icons.card_giftcard_outlined, size: 18),
                        label: Text(s.leaveManualGrant),
                      ),
                    if (_canCreate)
                      FilledButton.icon(
                        onPressed: _submitting ? null : _openCreateRequest,
                        icon: const Icon(Icons.add, size: 18),
                        label: Text(s.leaveCreateRequest),
                      ),
                  ],
                )
                : null;
            // Điện thoại: bộ lọc một hàng, nút thao tác xuống hàng dưới (không tràn ngang)
            if (c.maxWidth < 600) {
              return Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [deptPicker, if (buttons != null) ...[const SizedBox(height: 8), buttons]],
              );
            }
            return Row(
              crossAxisAlignment: CrossAxisAlignment.end,
              children: [deptPicker, const Spacer(), if (buttons != null) buttons],
            );
          }),
        ),
        const SizedBox(height: 8),
        // ── Body ──
        if (_error != null)
          Padding(
            padding: const EdgeInsets.all(20),
            child: Text(_error!, style: const TextStyle(color: AppTheme.error)),
          )
        else if (_loading)
          const Expanded(child: Center(child: CircularProgressIndicator()))
        else
          Expanded(
            child: Builder(builder: (context) {
              final tabs = _visibleTabs(s);
              return Column(
                children: [
                  TabBar(
                    controller: _tabs,
                    isScrollable: true,
                    tabAlignment: TabAlignment.start,
                    tabs: tabs.map((t) => t.tab).toList(),
                  ),
                  Expanded(
                    child: TabBarView(
                      controller: _tabs,
                      children: tabs.map((t) => t.view).toList(),
                    ),
                  ),
                ],
              );
            }),
          ),
      ],
    );
  }

  Widget _buildRequestsTab() {
    final s = AppLocalizations.of(context);
    final myEmpId = AuthService.instance.currentUser?.employeeId;
    final statusLabels = {
      null: s.all,
      'PENDING': s.pending,
      'APPROVED': s.approved,
      'REJECTED': s.rejected,
      'CANCELLED': s.cancelled,
    };
    final totalPages = _reqTotal == 0 ? 1 : (_reqTotal / _reqPageSize).ceil();
    final paged = _requests;
    return Column(
      children: [
        Expanded(child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 16),
          children: [
        Row(
          children: [
            Expanded(
              child: SearchTextField(
                controller: _searchCtrl,
                onChanged: (_) => _onSearchChanged(),
                onClear: () { _reqPage = 0; _loadRequests(); },
              ),
            ),
            const SizedBox(width: 8),
            SizedBox(
              width: 180,
              child: AppDropdown<String?>(
                value: _filterStatus,
                label: s.status,
                items: statusLabels.entries.map((e) => DropdownMenuItem(
                  value: e.key,
                  child: Text(e.value, style: const TextStyle(fontSize: 13)),
                )).toList(),
                onChanged: (v) { _filterStatus = v; _reqPage = 0; _loadRequests(); },
              ),
            ),
          ],
        ),
        const SizedBox(height: 12),
        if (paged.isEmpty)
          EmptyState(message: s.leaveRequestHistory)
        else
          ...List.generate(paged.length, (i) {
            final r = paged[i];
            final status = (r['status'] ?? '').toString();
            final canAct = _canApprove && status == 'PENDING';
            final isOwner = myEmpId != null && r['employeeId'] == myEmpId;
            final canCancel = status == 'PENDING' && (isOwner || _canApprove);
            final employeeName =
                (r['employeeName'] ?? '').toString();
            final initials = employeeName.isNotEmpty
                ? employeeName[0].toUpperCase()
                : '?';
            return Padding(
              padding: EdgeInsets.only(bottom: i < paged.length - 1 ? 12 : 0),
              child: Container(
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
                          backgroundColor:
                              AppTheme.primary.withValues(alpha: 0.1),
                          child: Text(
                            initials,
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
                                employeeName,
                                style: const TextStyle(
                                    fontWeight: FontWeight.w700),
                              ),
                              Text(
                                '${r['departmentName'] ?? ''} • ${r['leaveTypeName'] ?? ''}',
                                style: TextStyle(
                                  fontSize: 12,
                                  color: AppTheme.textSecondary,
                                ),
                              ),
                              if (StatusBadge.managerStep(CoreLocalizations.of(context),
                                      awaitingManagerName: r['awaitingManagerName'] as String?,
                                      managerApprovedByName: r['managerApprovedByName'] as String?)
                                  case final badge?)
                                Padding(padding: const EdgeInsets.only(top: 4), child: badge),
                            ],
                          ),
                        ),
                        StatusBadge.requestStatus(status, CoreLocalizations.of(context)),
                      ],
                    ),
                    const SizedBox(height: 10),
                    Text(
                        '${s.date}: ${_rangeLabel(r)} • ${r['requestedAmount'] ?? 0} ${_unitLabel(s, r['leaveUnit'])}'),
                    const SizedBox(height: 4),
                    Text(
                      '${s.createdAt}: ${_fmtDateTime(r['createdAt']?.toString())}',
                      style:
                          TextStyle(color: AppTheme.textSecondary),
                    ),
                    if ((r['reason'] ?? '').toString().trim().isNotEmpty) ...[
                      const SizedBox(height: 4),
                      Text('${s.note}: ${r['reason']}'),
                    ],
                    if (status != 'PENDING' && r['processedAt'] != null) ...[
                      const SizedBox(height: 4),
                      Text(
                        '${status == 'APPROVED' ? s.approvedBy : (status == 'REJECTED' ? s.rejectedBy : s.cancel)}: ${r['processedByName'] ?? ''} • ${_fmtDateTime(r['processedAt']?.toString())}',
                        style: TextStyle(color: AppTheme.textSecondary),
                      ),
                    ],
                    if ((r['adminNote'] ?? '').toString().trim().isNotEmpty) ...[
                      const SizedBox(height: 4),
                      Text(
                        '${s.response}: ${r['adminNote']}',
                        style: TextStyle(color: AppTheme.textSecondary),
                      ),
                    ],
                    // Children (đơn con từng ngày)
                    if ((r['children'] as List?)?.isNotEmpty == true) ...[
                      const SizedBox(height: 10),
                      const Divider(height: 1),
                      const SizedBox(height: 8),
                      ...((r['children'] as List).map((child) {
                        final cMap = child as Map<String, dynamic>;
                        final cDate = cMap['fromDate']?.toString() ?? '';
                        final cFromTime = cMap['fromTime']?.toString();
                        final cToTime = cMap['toTime']?.toString();
                        final cAmount = cMap['requestedAmount'];
                        final cUnit = _unitLabel(s, cMap['leaveUnit']);
                        final cTimeInfo = (cFromTime != null && cToTime != null)
                            ? '$cFromTime-$cToTime${cAmount != null ? ' • $cAmount $cUnit' : ''}'
                            : (cAmount != null ? '$cAmount $cUnit' : null);
                        return Padding(
                          padding: const EdgeInsets.only(bottom: 4),
                          child: Row(
                            children: [
                              Icon(Icons.subdirectory_arrow_right, size: 14, color: AppTheme.textSecondary),
                              const SizedBox(width: 4),
                              Expanded(
                                child: Text(
                                  cTimeInfo != null ? '$cDate  $cTimeInfo' : cDate,
                                  style: const TextStyle(fontSize: 12),
                                ),
                              ),
                            ],
                          ),
                        );
                      })),
                    ],
                    if (canAct) ...[
                      const SizedBox(height: 12),
                      Row(
                        children: [
                          Expanded(
                            child: FilledButton.icon(
                              onPressed:
                                  _submitting ? null : () => _approve(r),
                              icon: const Icon(Icons.check),
                              label: Text(s.approve),
                            ),
                          ),
                          const SizedBox(width: 10),
                          Expanded(
                            child: OutlinedButton.icon(
                              onPressed:
                                  _submitting ? null : () => _reject(r),
                              icon: const Icon(Icons.close),
                              label: Text(s.reject),
                            ),
                          ),
                        ],
                      ),
                    ],
                    if (canCancel) ...[
                      const SizedBox(height: 10),
                      SizedBox(
                        width: double.infinity,
                        child: OutlinedButton.icon(
                          onPressed:
                              _submitting ? null : () => _cancel(r),
                          icon: const Icon(Icons.cancel_outlined),
                          label: Text(s.leaveCancelRequest),
                        ),
                      ),
                    ],
                  ],
                ),
              ),
            );
          }),
          ],
        )),
        if (_reqLoading) const LinearProgressIndicator(minHeight: 2),
        PaginationBar(
          total: _reqTotal,
          page: _reqPage,
          pageSize: _reqPageSize,
          onPageSizeChanged: (s) { _reqPageSize = s; _reqPage = 0; _loadRequests(); },
          onPrev: _reqPage > 0 && !_reqLoading ? () { _reqPage--; _loadRequests(); } : null,
          onNext: _reqPage < totalPages - 1 && !_reqLoading ? () { _reqPage++; _loadRequests(); } : null,
        ),
      ],
    );
  }

  Widget _buildBalanceTab() {
    final s = AppLocalizations.of(context);
    return ListView(
      padding: const EdgeInsets.only(top: 12),
      children: [
        _buildBalanceTable(s),
      ],
    );
  }

  String _fmtDateTime(String? raw) {
    if (raw == null) return '-';
    try {
      final dt = DateTime.parse(raw).toLocal();
      return '${dt.day.toString().padLeft(2, '0')}/${dt.month.toString().padLeft(2, '0')}/${dt.year} ${dt.hour.toString().padLeft(2, '0')}:${dt.minute.toString().padLeft(2, '0')}';
    } catch (_) {
      return raw;
    }
  }

  String _formatBalance(double days, double hours, AppLocalizations s) {
    // Quy đổi giờ thừa sang ngày nếu >= hoursPerDay
    if (_hoursPerDay > 0 && hours >= _hoursPerDay) {
      final extraDays = (hours / _hoursPerDay).floor();
      days += extraDays;
      hours -= extraDays * _hoursPerDay;
    }
    String fmt(double v) => v % 1 == 0 ? v.toInt().toString() : v.toStringAsFixed(1);
    final d = days > 0 ? '${fmt(days)} ${s.leaveUnitDay}' : null;
    final h = hours > 0 ? '${fmt(hours)} ${s.leaveUnitHour}' : null;
    if (d != null && h != null) return '$d $h';
    return d ?? h ?? '0 ${s.leaveUnitDay}';
  }

  Widget _buildBalanceTable(AppLocalizations s) {
    final Map<int, ({String name, double days, double hours})> byEmployee = {};
    final today = companyNow().copyWith(hour: 0, minute: 0, second: 0, millisecond: 0);
    for (final g in _grants) {
      final empId = g['employeeId'] as int?;
      if (empId == null) continue;
      final validTo = g['validTo'];
      if (validTo != null) {
        try {
          if (DateTime.parse(validTo.toString()).isBefore(today)) continue;
        } catch (_) {}
      }
      final name = '${g['employeeCode'] ?? ''} - ${g['employeeName'] ?? ''}';
      final remDays = _toNum(g['remainingDays']);
      final remHours = _toNum(g['remainingHours']);
      final prev = byEmployee[empId];
      byEmployee[empId] = (
        name: name,
        days: (prev?.days ?? 0.0) + remDays,
        hours: (prev?.hours ?? 0.0) + remHours,
      );
    }

    final entries = byEmployee.entries.toList()
      ..sort((a, b) => a.value.name.compareTo(b.value.name));

    final colorScheme = Theme.of(context).colorScheme;
    final zebraColor = colorScheme.surfaceContainerHighest.withValues(alpha: 0.35);

    return Card(
      clipBehavior: Clip.antiAlias,
      child: Column(
        children: [
          Container(
            color: colorScheme.surfaceContainerHighest,
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
            child: Row(
              children: [
                Expanded(
                  child: Text(
                    s.employee,
                    style: const TextStyle(fontWeight: FontWeight.w700),
                  ),
                ),
                SizedBox(
                  width: 160,
                  child: Text(
                    s.leaveRemainingBalance,
                    textAlign: TextAlign.left,
                    style: const TextStyle(fontWeight: FontWeight.w700),
                  ),
                ),
              ],
            ),
          ),
          const Divider(height: 1, thickness: 1),
          if (entries.isEmpty)
            Padding(
              padding: const EdgeInsets.all(16),
              child: Text(s.noResults,
                  style: TextStyle(color: colorScheme.onSurfaceVariant)),
            )
          else
            ...entries.asMap().entries.map((entry) {
              final idx = entry.key;
              final empId = entry.value.key;
              final emp = entry.value.value;
              return Column(
                children: [
                  InkWell(
                    onTap: () => showDialog(
                      context: context,
                      builder: (_) => _EmployeeGrantHistoryDialog(
                        employeeId: empId,
                        employeeName: emp.name,
                        repo: _repo,
                        hoursPerDay: _hoursPerDay,
                      ),
                    ),
                    child: Container(
                      color: idx.isOdd ? zebraColor : null,
                      padding: const EdgeInsets.symmetric(
                          horizontal: 16, vertical: 10),
                      child: Row(
                        children: [
                          Expanded(
                            child: Text(
                              emp.name,
                              style: const TextStyle(color: AppTheme.primary),
                            ),
                          ),
                          Text(
                            _formatBalance(emp.days, emp.hours, s),
                            textAlign: TextAlign.left,
                            style: const TextStyle(fontWeight: FontWeight.w500),
                          ),
                        ],
                      ),
                    ),
                  ),
                  if (idx < entries.length - 1)
                    const Divider(height: 1, thickness: 1),
                ],
              );
            }),
        ],
      ),
    );
  }

  Widget _buildTypesTab() {
    final s = AppLocalizations.of(context);
    return ListView(
      padding: const EdgeInsets.only(top: 12),
      children: [
        if (_canManageType) ...[
          Align(
            alignment: Alignment.centerLeft,
            child: FilledButton.icon(
              onPressed: _submitting ? null : () => _openTypeDialog(),
              icon: const Icon(Icons.add),
              label: Text(s.leaveAddType),
            ),
          ),
          const SizedBox(height: 12),
        ],
        if (_types.isEmpty)
          EmptyState(message: s.leaveTypesTab)
        else
          ...List.generate(_types.length, (i) {
            final t = _types[i];
            final active = t['active'] == true;
            return Padding(
              padding:
                  EdgeInsets.only(bottom: i < _types.length - 1 ? 12 : 0),
              child: Container(
                padding: const EdgeInsets.all(16),
                decoration: BoxDecoration(
                  color: AppTheme.background,
                  borderRadius: BorderRadius.circular(8),
                  border: Border.all(color: AppTheme.border),
                ),
                child: Row(
                  children: [
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              Expanded(
                                child: Text(
                                  '${t['name']} (${t['code']})',
                                  style: const TextStyle(
                                      fontWeight: FontWeight.w700),
                                ),
                              ),
                              Container(
                                padding: const EdgeInsets.symmetric(
                                    horizontal: 8, vertical: 3),
                                decoration: BoxDecoration(
                                  color: (active
                                          ? AppTheme.secondary
                                          : AppTheme.textSecondary)
                                      .withValues(alpha: 0.12),
                                  borderRadius: BorderRadius.circular(8),
                                ),
                                child: Text(
                                  active ? s.activate : s.stopped,
                                  style: TextStyle(
                                    fontSize: 11,
                                    fontWeight: FontWeight.w600,
                                    color: active
                                        ? AppTheme.secondary
                                        : AppTheme.textSecondary,
                                  ),
                                ),
                              ),
                            ],
                          ),
                          const SizedBox(height: 6),
                          Text(
                            '${s.leaveUnit}: ${t['unit']} • ${s.leaveDeductPerDay}: ${t['deductPerDay'] ?? 1} • ${t['paid'] == true ? s.leavePaid : s.leaveUnpaid}${t['requiresBalance'] == false ? ' • ${s.leaveNoBalance}' : ''}',
                            style: TextStyle(
                                fontSize: 13,
                                color: AppTheme.textSecondary),
                          ),
                          if ((t['description'] ?? '').toString().trim().isNotEmpty) ...[
                            const SizedBox(height: 4),
                            Text(
                              t['description'].toString(),
                              style: TextStyle(
                                  fontSize: 12,
                                  color: AppTheme.textSecondary),
                            ),
                          ],
                        ],
                      ),
                    ),
                    if (_canManageType) ...[
                      const SizedBox(width: 8),
                      IconButton(
                        onPressed:
                            _submitting ? null : () => _openTypeDialog(t),
                        icon: const Icon(Icons.edit_outlined, size: 20),
                        tooltip: s.edit,
                      ),
                      IconButton(
                        onPressed: _submitting ? null : () => _deleteType(t),
                        icon: const Icon(Icons.delete_outline,
                            size: 20, color: AppTheme.error),
                        tooltip: s.delete,
                      ),
                    ],
                  ],
                ),
              ),
            );
          }),
      ],
    );
  }

  Widget _buildRulesTab() {
    final s = AppLocalizations.of(context);
    return ListView(
      padding: const EdgeInsets.only(top: 12),
      children: [
        if (_canManageRule) ...[
          Row(
            children: [
              FilledButton.icon(
                onPressed: _submitting ? null : () => _openRuleDialog(),
                icon: const Icon(Icons.add),
                label: Text(s.leaveAddRule),
              ),
              const SizedBox(width: 12),
              OutlinedButton.icon(
                onPressed: _submitting
                    ? null
                    : () => _run(() async {
                          await _repo.runAccrual();
                        }, okMsg: s.leaveAccrualRunDone),
                icon: const Icon(Icons.play_arrow_outlined),
                label: Text(s.leaveRunNow),
              ),
            ],
          ),
          const SizedBox(height: 12),
        ],
        if (_rules.isEmpty)
          EmptyState(message: s.leaveRulesTab)
        else
          ...List.generate(_rules.length, (i) {
            final r = _rules[i];
            final parts = <String>[];
            if (r['grantDays'] != null) {
              parts.add('${r['grantDays']} ${s.leaveUnitDay}');
            }
            if (r['grantHours'] != null) {
              final h = _toNum(r['grantHours']);
              final extra = _hoursPerDay > 0
                  ? ' (≈${(h / _hoursPerDay).toStringAsFixed(1).replaceAll(RegExp(r'\.0$'), '')} ${s.leaveUnitDay})'
                  : '';
              parts.add('$h ${s.leaveUnitHour}$extra');
            }
            final amountStr = parts.isNotEmpty ? parts.join(' + ') : '-';
            return Padding(
              padding:
                  EdgeInsets.only(bottom: i < _rules.length - 1 ? 12 : 0),
              child: Container(
                padding: const EdgeInsets.all(16),
                decoration: BoxDecoration(
                  color: AppTheme.background,
                  borderRadius: BorderRadius.circular(8),
                  border: Border.all(color: AppTheme.border),
                ),
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            r['name'] ?? '',
                            style: const TextStyle(
                                fontWeight: FontWeight.w700),
                          ),
                          const SizedBox(height: 4),
                          if (r['leaveTypeName'] != null)
                          Text(
                            r['leaveTypeName'],
                            style: TextStyle(
                                fontSize: 12,
                                color: AppTheme.textSecondary),
                          ),
                          const SizedBox(height: 8),
                          _ruleChips(s, r, amountStr),
                          const SizedBox(height: 6),
                          Text(
                            '${s.department}: ${r['departmentName'] ?? s.leaveAllCompany}',
                            style: TextStyle(
                                fontSize: 12,
                                color: AppTheme.textSecondary),
                          ),
                          if (r['validFrom'] != null ||
                              r['validTo'] != null) ...[
                            const SizedBox(height: 4),
                            Text(
                              '${s.leaveValidity}: ${_d(r['validFrom'])} → ${_d(r['validTo'])}',
                              style: TextStyle(
                                  fontSize: 12,
                                  color: AppTheme.textSecondary),
                            ),
                          ],
                        ],
                      ),
                    ),
                    if (_canManageRule) ...[
                      IconButton(
                        onPressed:
                            _submitting ? null : () => _openRuleDialog(r),
                        icon: const Icon(Icons.edit_outlined, size: 20),
                        tooltip: s.edit,
                      ),
                      IconButton(
                        onPressed: _submitting ? null : () => _deleteRule(r),
                        icon: const Icon(Icons.delete_outline,
                            size: 20, color: AppTheme.error),
                        tooltip: s.delete,
                      ),
                    ],
                  ],
                ),
              ),
            );
          }),
      ],
    );
  }

  Widget _ruleChips(
      AppLocalizations s, Map<String, dynamic> r, String amountStr) {
    return Wrap(
      spacing: 8,
      runSpacing: 4,
      children: [
        _chip('${s.leaveGrantAmount}: $amountStr'),
        _chip('${s.leaveFrequency}: ${r['frequency'] ?? '-'}'),
        if (r['dayOfMonth'] != null)
          _chip('${s.leaveDayOfMonth}: ${r['dayOfMonth']}'),
        if (r['monthOfYear'] != null)
          _chip('${s.leaveMonthOfYear}: ${r['monthOfYear']}'),
        if ((r['minTenureYears'] ?? 0) != 0)
          _chip('${s.leaveMinTenure}: ${r['minTenureYears']}'),
        if (r['expireAfterDays'] != null)
          _chip('${s.leaveExpireAfterDays}: ${r['expireAfterDays']}'),
      ],
    );
  }

  Widget _chip(String label) => Container(
        padding:
            const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
        decoration: BoxDecoration(
          color: AppTheme.primary.withValues(alpha: 0.08),
          borderRadius: BorderRadius.circular(6),
        ),
        child: Text(
          label,
          style: const TextStyle(
              fontSize: 11,
              color: AppTheme.primary,
              fontWeight: FontWeight.w500),
        ),
      );

  String _rangeLabel(Map<String, dynamic> r) {
    final mode = (r['mode'] ?? '').toString();
    if (mode == 'HOUR_RANGE') {
      return '${_d(r['fromDate'])} ${r['fromTime'] ?? ''}-${r['toTime'] ?? ''}';
    }
    return '${_d(r['fromDate'])} -> ${_d(r['toDate'])}';
  }

  String _d(dynamic v) {
    final l10n = AppLocalizations.of(context);
    if (v == null) return l10n.leaveUnlimited;
    final text = v.toString();
    if (text.isEmpty) return l10n.leaveUnlimited;
    try {
      final dt = DateTime.parse(text);
      return DateFormat('dd/MM/yyyy').format(dt);
    } catch (_) {
      return text;
    }
  }

  double _toNum(dynamic v) {
    if (v == null) return 0;
    if (v is num) return v.toDouble();
    return double.tryParse(v.toString()) ?? 0;
  }
}

/// Đơn vị phép theo ngôn ngữ (BE trả DAY/HOUR) — trước đây hiện thô "day".
String _unitLabel(AppLocalizations s, dynamic unit) =>
    unit?.toString() == 'HOUR' ? s.leaveUnitHour : s.leaveUnitDay;
