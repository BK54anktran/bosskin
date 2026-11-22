import 'dart:async';
import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import '../../../data/models/employee.dart';
import '../../../data/models/payroll.dart';
import '../../../data/models/salary_formula.dart';
import '../../../data/repositories/employee_repository.dart';
import '../../../data/repositories/payroll_repository.dart';
import '../../widgets/document_widgets.dart' show downloadDocument;
import '../../../data/repositories/salary_formula_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import '../../widgets/actions_menu_button.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import '../../widgets/payslip_tax_info.dart';
import '../../widgets/department_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/permission_guard.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin/core/utils/payroll_text_utils.dart';
import 'salary_formula_tab.dart' show FormulaEditorDialog;
import 'package:bosskin_core/presentation/widgets/form_column.dart';

part 'payroll_screen_widgets.dart';
part 'payroll_screen_dialogs.dart';
part 'payroll_screen_payslip.dart';

NumberFormat get _currFmt => moneyNumberFormat();
String _fmt(double v) => '${_currFmt.format(v)}${currencySuffix()}';

class PayrollScreen extends StatefulWidget {
  const PayrollScreen({super.key});

  @override
  State<PayrollScreen> createState() => _PayrollScreenState();
}

class _PayrollScreenState extends State<PayrollScreen> {
  final _repo = PayrollRepository();
  final _empRepo = EmployeeRepository();
  final _formulaRepo = SalaryFormulaRepository();

  bool _loading = true;
  bool _exportingPayslips = false;
  String? _error;
  List<Payroll> _items = [];
  int _total = 0;
  int _page = 0;
  String _search = '';
  int _pageSize = 20;
  int _localPage = 0;
  final Set<int> _selectedIds = {};

  int _year = companyNow().year;
  int _month = companyNow().month;
  int? _deptId;
  String? _status;
  List<DepartmentFlat> _depts = [];

  bool _canCreate = false;
  bool _canApprove = false;
  bool _canPay = false;

  @override
  void initState() {
    super.initState();
    _initPerms();
    _loadDepts();
    _load();
  }

  void _initPerms() {
    final user = AuthService.instance.currentUser;
    final isSysAdmin = user?.isSystemAdmin ?? false;
    _canCreate  = isSysAdmin || (user?.can('PAYROLL_CREATE')  ?? false);
    _canApprove = isSysAdmin || (user?.can('PAYROLL_APPROVE') ?? false);
    _canPay     = isSysAdmin || (user?.can('PAYROLL_PAY')     ?? false);
  }

  Future<void> _loadDepts() async {
    try {
      final depts =
          await DepartmentService.instance.getFlat(permission: 'PAYROLL_VIEW');
      if (mounted) setState(() => _depts = depts);
    } catch (_) {}
  }

  Future<void> _load({bool reset = false}) async {
    if (reset) _page = 0;
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final result = await _repo.getByMonth(
        _year,
        _month,
        departmentId: _deptId,
        status: _status,
        page: _page,
      );
      if (!mounted) return;
      setState(() {
        _items = result.content;
        _total = result.totalElements;
      });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _exportPayslips({List<int>? ids}) async {
    final s = AppLocalizations.of(context);
    setState(() => _exportingPayslips = true);
    try {
      final result = await _repo.exportPayslips(
        year: _year,
        month: _month,
        ids: ids,
      );
      await saveFileToDevice(result.bytes, result.filename);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(s.exportPayslipsSuccess)),
        );
        if (ids != null) setState(() => _selectedIds.clear());
      }
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    } finally {
      if (mounted) setState(() => _exportingPayslips = false);
    }
  }

  Future<void> _approve(Payroll p) async {
    final s = AppLocalizations.of(context);
    final ok = await _confirm(s.payrollConfirmApprove);
    if (!ok) return;
    try {
      final updated = await _repo.approve(p.id);
      setState(() =>
          _items = _items.map((e) => e.id == p.id ? updated : e).toList());
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    }
  }

  Future<void> _pay(Payroll p) async {
    final s = AppLocalizations.of(context);
    final ok = await _confirm(s.payrollConfirmPay);
    if (!ok) return;
    try {
      final updated = await _repo.pay(p.id);
      setState(() =>
          _items = _items.map((e) => e.id == p.id ? updated : e).toList());
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    }
  }

  Future<void> _delete(Payroll p) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        content: Text(s.payrollDeleteConfirm(p.month, p.year, p.employeeName)),
        actions: [
          TextButton(
              onPressed: () => Navigator.pop(ctx, false),
              child: Text(s.cancel)),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: AppTheme.error),
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(s.payrollDeleteAction),
          ),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await _repo.delete(p.id);
      setState(() => _items = _items.where((e) => e.id != p.id).toList());
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    }
  }

  Future<void> _quickAddItem(Payroll p) async {
    final updated = await showDialog<Payroll>(
      context: context,
      builder: (_) => _QuickAddItemDialog(repo: _repo, payroll: p),
    );
    if (updated == null || !mounted) return;
    setState(() => _items = _items.map((e) => e.id == p.id ? updated : e).toList());
  }

  Future<void> _recalculate(Payroll p) async {
    final s = AppLocalizations.of(context);
    int? formulaId;
    CustomFormulaSnapshot? customFormula;

    if (p.salaryGradeId != null) {
      List<SalaryFormula> formulas = [];
      try {
        formulas = await _formulaRepo.getAll(gradeId: p.salaryGradeId);
      } catch (_) {}

      if (!mounted) return;

      final hasCustom = p.customFormula != null;
      if (formulas.length > 1 || hasCustom) {
        final cutoff = DateTime(p.year, p.month, 1);
        final eligible = formulas
            .where((f) => !f.effectiveDate.isAfter(cutoff))
            .toList()
          ..sort((a, b) => b.effectiveDate.compareTo(a.effectiveDate));
        final defaultFormula = eligible.isNotEmpty
            ? eligible.first
            : (formulas.isNotEmpty ? formulas.first : null);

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

    try {
      Payroll updated;
      if (customFormula != null) {
        updated = await _repo.updateDraft(p.id, customFormula: customFormula);
      } else {
        updated = await _repo.recalculate(p.id, formulaId: formulaId);
      }
      setState(() =>
          _items = _items.map((e) => e.id == p.id ? updated : e).toList());
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(s.payrollRecalculateDone)),
        );
      }
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    }
  }

  Future<bool> _confirm(String msg) async {
    final s = AppLocalizations.of(context);
    return await showDialog<bool>(
          context: context,
          builder: (ctx) => AlertDialog(
            content: Text(msg),
            actions: [
              TextButton(
                  onPressed: () => Navigator.pop(ctx, false),
                  child: Text(s.cancel)),
              FilledButton(
                  onPressed: () => Navigator.pop(ctx, true),
                  child: Text(s.confirm)),
            ],
          ),
        ) ==
        true;
  }

  void _showError(String msg) {
    ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(msg), backgroundColor: AppTheme.error));
  }

  void _openGenerate() async {
    final created = await showDialog<Payroll>(
      context: context,
      builder: (_) => _GenerateDialog(empRepo: _empRepo, repo: _repo),
    );
    if (created != null) _load(reset: true);
  }

  void _openEdit(Payroll p) async {
    // Load công thức hiện tại (customFormula nếu có, không thì load từ grade)
    SalaryFormula? baseFormula;
    if (p.salaryGradeId != null) {
      try {
        final formulas = await _formulaRepo.getAll(gradeId: p.salaryGradeId);
        if (formulas.isNotEmpty) {
          final cutoff = DateTime(p.year, p.month, 1);
          final eligible = formulas
              .where((f) => !f.effectiveDate.isAfter(cutoff))
              .toList()
            ..sort((a, b) => b.effectiveDate.compareTo(a.effectiveDate));
          baseFormula = eligible.isNotEmpty ? eligible.first : formulas.first;
        }
      } catch (_) {}
    }
    if (!mounted) return;
    final updated = await showDialog<Payroll>(
      context: context,
      builder: (_) => _InlineFormulaEditDialog(
        payroll: p,
        repo: _repo,
        baseFormula: baseFormula,
      ),
    );
    if (updated != null) {
      setState(() =>
          _items = _items.map((e) => e.id == p.id ? updated : e).toList());
    }
  }

  void _openPayslip(Payroll p) async {
    final reloaded = await showDialog<bool>(
      context: context,
      builder: (_) => _PayslipDialog(payroll: p),
    );
    if (reloaded == true && mounted) _load();
  }

  List<Payroll> get _filtered {
    if (_search.isEmpty) return _items;
    final q = _search.toLowerCase();
    return _items
        .where((p) =>
            p.employeeName.toLowerCase().contains(q) ||
            (p.departmentName?.toLowerCase().contains(q) ?? false) ||
            (p.salaryGradeCode?.toLowerCase().contains(q) ?? false))
        .toList();
  }

  List<Payroll> get _paged {
    final list = _filtered;
    final start = _localPage * _pageSize;
    if (start >= list.length) return list;
    final end = (start + _pageSize).clamp(0, list.length);
    return list.sublist(start, end);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final filtered = _filtered;
    final paged = _paged;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        _FilterBar(
          year: _year,
          month: _month,
          depts: _depts,
          deptId: _deptId,
          status: _status,
          canCreate: _canCreate,
          exportingPayslips: _exportingPayslips,
          selectedCount: _selectedIds.length,
          onChanged: (y, m, d, st) {
            setState(() {
              _year = y;
              _month = m;
              _deptId = d;
              _status = st;
              _selectedIds.clear();
            });
            _load(reset: true);
          },
          onGenerate: _openGenerate,
          onExportPayslips: () => _exportPayslips(ids: _selectedIds.toList()),
          onClearSelection: () => setState(() => _selectedIds.clear()),
        ),
        // Search bar
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
          child: TextField(
            decoration: InputDecoration(
              hintText: s.employeeSearchHint,
              prefixIcon: const Icon(Icons.search, size: 18),
              isDense: true,
              border: const OutlineInputBorder(),
            ),
            onChanged: (v) => setState(() {
              _search = v;
              _localPage = 0;
            }),
          ),
        ),
        if (_error != null)
          Padding(
            padding: const EdgeInsets.all(16),
            child: Text(_error!, style: const TextStyle(color: AppTheme.error)),
          ),
        Expanded(
          child: _loading
              ? const Center(child: CircularProgressIndicator())
              : filtered.isEmpty
                  ? Center(child: Text(s.noResults))
                  : Column(
                      children: [
                        Expanded(
                          child: RefreshIndicator(
                            onRefresh: () => _load(),
                            child: ListView.separated(
                              padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
                              itemCount: paged.length,
                              separatorBuilder: (_, __) =>
                                  const SizedBox(height: 8),
                              itemBuilder: (_, i) => _PayrollCard(
                                payroll: paged[i],
                                canApprove: _canApprove,
                                canPay: _canPay,
                                canEdit: _canCreate,
                                selected: _selectedIds.contains(paged[i].id),
                                onView: () => _openPayslip(paged[i]),
                                onEdit: () => _openEdit(paged[i]),
                                onApprove: () => _approve(paged[i]),
                                onPay: () => _pay(paged[i]),
                                onDelete: () => _delete(paged[i]),
                                onRecalculate: () => _recalculate(paged[i]),
                                onQuickAdd: () => _quickAddItem(paged[i]),
                                onToggleSelect: () => setState(() {
                                  if (_selectedIds.contains(paged[i].id)) {
                                    _selectedIds.remove(paged[i].id);
                                  } else {
                                    _selectedIds.add(paged[i].id);
                                  }
                                }),
                              ),
                            ),
                          ),
                        ),
                        PaginationBar(
                          total: filtered.length,
                          page: _localPage,
                          pageSize: _pageSize,
                          onPageSizeChanged: (v) => setState(() {
                            _pageSize = v;
                            _localPage = 0;
                          }),
                          onPrev: _localPage > 0
                              ? () => setState(() => _localPage--)
                              : null,
                          onNext: (_localPage + 1) * _pageSize < filtered.length
                              ? () => setState(() => _localPage++)
                              : null,
                        ),
                      ],
                    ),
        ),
      ],
    );
  }
}

// ─── Filter bar ────────────────────────────────────────────────────────────────
