import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import '../../../core/utils/status_label_utils.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import '../../../data/models/employee.dart';
import '../../../data/repositories/employee_repository.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import '../../widgets/department_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/permission_guard.dart';
import '../../widgets/reset_password_flow.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import '../../../data/models/payroll.dart';
import '../../../data/repositories/salary_history_repository.dart';
import '../../../data/repositories/payroll_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import '../../../data/repositories/salary_grade_repository.dart';
import '../../../data/models/salary_grade.dart';
import 'employee_form_screen.dart';
import 'dependents_dialog.dart';
import 'employee_documents_dialog.dart';
import 'job_history_dialog.dart';

part 'employee_screen_cards.dart';
part 'employee_screen_salary_dialogs.dart';

class EmployeeScreen extends StatefulWidget {
  const EmployeeScreen({super.key});

  @override
  State<EmployeeScreen> createState() => _EmployeeScreenState();
}

class _EmployeeScreenState extends State<EmployeeScreen> {
  final _repo = EmployeeRepository();
  final _gradeRepo = SalaryGradeRepository();
  final _searchCtrl = TextEditingController();

  List<SalaryGrade> _cachedGrades = [];

  List<Employee> _employees = [];
  List<DepartmentFlat> _departments = [];
  bool _loading = true;
  String? _error;

  int _page = 0;
  int _pageSize = 20;
  int _total = 0;

  int? _filterDept;
  EmployeeStatus? _filterStatus;

  @override
  void initState() {
    super.initState();
    _loadDepts();
    _load(reset: true);
    _loadGrades();
  }

  Future<void> _loadGrades() async {
    // Bậc lương thuộc gói Tính lương (PAYROLL_VIEW) — không có quyền / gói tắt thì không gọi API.
    if (AuthService.instance.currentUser?.can('PAYROLL_VIEW') != true) return;
    try {
      final grades = await _gradeRepo.getAll();
      if (mounted) setState(() => _cachedGrades = grades);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: Colors.red),
        );
      }
    }
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _loadDepts() async {
    try {
      final depts =
          await DepartmentService.instance.getFlat(permission: 'EMPLOYEE_VIEW');
      if (mounted) setState(() => _departments = depts);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: Colors.red),
        );
      }
    }
  }

  Future<void> _load({bool reset = false}) async {
    if (reset) _page = 0;
    setState(() { _loading = true; _error = null; });
    try {
      final res = await _repo.getAll(
        page: _page,
        size: _pageSize,
        search: _searchCtrl.text.trim().isEmpty ? null : _searchCtrl.text.trim(),
        departmentId: _filterDept?.toInt(),
        status: _filterStatus,
      );
      setState(() {
        _employees = res.items;
        _total = res.total;
        _loading = false;
      });
    } catch (e) {
      setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  void _openForm({Employee? emp}) async {
    final saved = await Navigator.push<bool>(
      context,
      MaterialPageRoute(
        builder: (_) => EmployeeFormScreen(
          employee: emp,
          departments: _departments,
          initialGrades: _cachedGrades,
        ),
      ),
    );
    if (saved == true) _load(reset: true);
  }

  /// Nghỉ việc: chọn ngày làm việc cuối; hồ sơ không bị xoá (xem lại ở lọc "Nghỉ việc", cho đi làm lại được).
  Future<void> _resign(Employee emp) async {
    final s = AppLocalizations.of(context);
    final today = companyNow();
    DateTime lastDay = DateTime(today.year, today.month, today.day);
    final ok = await showInstantDialog<bool>(
      context,
      (ctx) => StatefulBuilder(
        builder: (ctx, setDialogState) => AlertDialog(
          title: Text(s.employeeDeleteTitle),
          content: SizedBox(
            width: 380,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(s.employeeDeletePrompt(emp.fullName)),
                const SizedBox(height: 16),
                DateField(
                  label: s.employeeResignLastDay,
                  value: lastDay,
                  firstDate: emp.joinDate.isAfter(today) ? today : emp.joinDate,
                  lastDate: today,
                  onChanged: (d) {
                    if (d != null) setDialogState(() => lastDay = d);
                  },
                ),
              ],
            ),
          ),
          actions: [
            TextButton(
                onPressed: () => Navigator.pop(ctx, false),
                child: Text(s.cancel)),
            FilledButton(
              style: FilledButton.styleFrom(backgroundColor: Colors.red),
              onPressed: () => Navigator.pop(ctx, true),
              child: Text(s.confirm),
            ),
          ],
        ),
      ),
    );
    if (ok != true) return;
    try {
      await _repo.resign(emp.id, lastDay);
      _load(reset: true);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: Colors.red),
        );
      }
    }
  }

  Future<void> _reinstate(Employee emp) async {
    final s = AppLocalizations.of(context);
    final ok = await showInstantDialog<bool>(
      context,
      (ctx) => AlertDialog(
        title: Text(s.employeeReinstateTitle),
        content: Text(s.employeeReinstatePrompt(emp.fullName)),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(s.cancel)),
          FilledButton(
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(s.confirm),
          ),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await _repo.reinstate(emp.id);
      _load(reset: true);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: Colors.red),
        );
      }
    }
  }

  Future<void> _openJobHistory(Employee emp) async {
    final changed = await showDialog<bool>(
      context: context,
      builder: (_) => JobHistoryDialog(employee: emp, departments: _departments, grades: _cachedGrades),
    );
    if (changed == true) _load();
  }

  void _openDependents(Employee emp) {
    showDialog(
      context: context,
      builder: (_) => DependentsDialog(employee: emp),
    );
  }

  void _openDocuments(Employee emp) {
    showDialog(
      context: context,
      builder: (_) => EmployeeDocumentsDialog(employee: emp),
    );
  }

  void _openSalaryHistory(Employee emp) {
    showDialog(
      context: context,
      builder: (_) => _SalaryHistoryDialog(employee: emp),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
          child: Row(
            children: [
              const Spacer(),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                alignment: WrapAlignment.end,
                children: [
                  PermissionGuard(
                    permission: 'EMPLOYEE_CREATE',
                    child: FilledButton.icon(
                      onPressed: _openForm,
                      icon: const Icon(Icons.person_add, size: 18),
                      label: Text(s.addEmployee),
                    ),
                  ),
                ],
              ),
            ],
          ),
        ),
        _buildFilters(),
        Expanded(child: _buildBody()),
      ],
    );
  }

  Widget _buildFilters() {
    final s = AppLocalizations.of(context);
    final isWide = MediaQuery.of(context).size.width > 600;
    final search = SearchTextField(
      controller: _searchCtrl,
      hint: s.employeeSearchHint,
      onChanged: (_) => _load(reset: true),
      onClear: () => _load(reset: true),
    );
    final deptFilter = DepartmentPickerField(
      departments: _departments,
      value: _filterDept,
      label: s.department,
      allowAll: true,
      compact: true,
      onChanged: (v) {
        setState(() => _filterDept = v);
        _load(reset: true);
      },
    );
    final statusFilter = DropdownButtonFormField<EmployeeStatus?>(
      initialValue: _filterStatus,
      borderRadius: BorderRadius.circular(12),
      decoration: InputDecoration(labelText: s.status, isDense: true),
      items: [
        DropdownMenuItem(value: null, child: Text(s.all)),
        DropdownMenuItem(
            value: EmployeeStatus.active, child: Text(s.employeeStatusActive)),
        DropdownMenuItem(
            value: EmployeeStatus.inactive,
            child: Text(s.employeeStatusInactive)),
        DropdownMenuItem(
            value: EmployeeStatus.onLeave,
            child: Text(s.employeeStatusOnLeave)),
      ],
      onChanged: (v) {
        setState(() => _filterStatus = v);
        _load(reset: true);
      },
    );
    final refresh = IconButton(
      tooltip: s.refresh,
      icon: const Icon(Icons.refresh),
      onPressed: () => _load(reset: true),
    );

    return Container(
      padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
      color: Theme.of(context).colorScheme.surface,
      child: isWide
          ? Row(children: [
              Expanded(flex: 3, child: search),
              const SizedBox(width: 12),
              Expanded(flex: 2, child: deptFilter),
              const SizedBox(width: 12),
              Expanded(flex: 2, child: statusFilter),
              const SizedBox(width: 4),
              refresh,
            ])
          : Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              search,
              const SizedBox(height: 8),
              Row(children: [
                Expanded(child: deptFilter),
                const SizedBox(width: 8),
                Expanded(child: statusFilter),
                refresh,
              ]),
            ]),
    );
  }

  Widget _buildBody() {
    final s = AppLocalizations.of(context);
    if (_loading && _employees.isEmpty) {
      return const Center(child: CircularProgressIndicator());
    }
    if (_error != null && _employees.isEmpty) {
      return Center(
          child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Text(_error!, style: const TextStyle(color: Colors.red)),
          const SizedBox(height: 12),
          OutlinedButton(
              onPressed: () => _load(reset: true), child: Text(s.retry)),
        ],
      ));
    }
    if (_employees.isEmpty) {
      return Center(
        child: Column(mainAxisSize: MainAxisSize.min, children: [
          Icon(Icons.people_outline, size: 64, color: AppTheme.textMuted),
          const SizedBox(height: 12),
          Text(s.noEmployeesFound, style: TextStyle(color: AppTheme.textSecondary)),
        ]),
      );
    }

    return Column(
      children: [
        Expanded(
          child: RefreshIndicator(
            onRefresh: () => _load(reset: true),
            child: ListView.separated(
              padding: const EdgeInsets.all(16),
              itemCount: _employees.length,
              separatorBuilder: (_, __) => const SizedBox(height: 8),
              itemBuilder: (_, i) => _EmployeeCard(
                employee: _employees[i],
                onEdit: () => _openForm(emp: _employees[i]),
                onDelete: () => _employees[i].status == EmployeeStatus.inactive
                    ? _reinstate(_employees[i])
                    : _resign(_employees[i]),
                onSalaryHistory: () => _openSalaryHistory(_employees[i]),
                onJobHistory: () => _openJobHistory(_employees[i]),
                onDependents: () => _openDependents(_employees[i]),
                onDocuments: () => _openDocuments(_employees[i]),
              ),
            ),
          ),
        ),
        PaginationBar(
          total: _total,
          page: _page,
          pageSize: _pageSize,
          onPageSizeChanged: (v) { _pageSize = v; _load(reset: true); },
          onPrev: _page > 0 ? () { setState(() => _page--); _load(); } : null,
          onNext: (_page + 1) * _pageSize < _total ? () { setState(() => _page++); _load(); } : null,
        ),
      ],
    );
  }
}

// ── Employee Card ───────────────────────────────────────────────────────────
