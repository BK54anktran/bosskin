import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import '../../../data/models/all_variable.dart';
import '../../../data/models/formula_variable.dart';
import '../../../data/models/salary_formula.dart';
import '../../../data/models/salary_grade.dart';
import '../../../data/repositories/formula_variable_repository.dart';
import '../../../data/repositories/salary_formula_repository.dart';
import '../../../data/repositories/salary_grade_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import '../../widgets/department_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';

part 'salary_formula_editor.dart';
part 'salary_formula_var_dialogs.dart';
part 'salary_formula_var_chips.dart';

final _dateFmt = DateFormat('dd/MM/yyyy');

class SalaryFormulaTab extends StatefulWidget {
  const SalaryFormulaTab({super.key});

  @override
  State<SalaryFormulaTab> createState() => _SalaryFormulaTabState();
}

class _SalaryFormulaTabState extends State<SalaryFormulaTab> {
  final _repo = SalaryFormulaRepository();
  final _gradeRepo = SalaryGradeRepository();

  bool _loading = true;
  String? _error;
  List<SalaryFormula> _formulas = [];
  List<SalaryGrade> _grades = [];
  List<DepartmentFlat> _depts = [];
  int? _filterDeptId;
  bool _canEdit = false;

  @override
  void initState() {
    super.initState();
    final user = AuthService.instance.currentUser;
    _canEdit = (user?.isSystemAdmin ?? false) || (user?.can('PAYROLL_CREATE') ?? false);
    _loadDepts();
    _loadGrades();
    _load();
  }

  Future<void> _loadDepts() async {
    try {
      final depts = await DepartmentService.instance.getFlat();
      if (mounted) setState(() => _depts = depts);
    } catch (_) {}
  }

  Future<void> _loadGrades() async {
    try {
      final grades = await _gradeRepo.getAll();
      if (mounted) setState(() => _grades = grades);
    } catch (_) {}
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final formulas = await _repo.getAll();
      if (mounted) setState(() => _formulas = formulas);
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  int _page = 0;
  int _pageSize = 20;

  List<SalaryFormula> get _filtered => _filterDeptId == null
      ? _formulas
      : _formulas.where((f) => f.departmentId == _filterDeptId).toList();

  List<SalaryFormula> get _paged {
    final list = _filtered;
    final start = _page * _pageSize;
    final end = (start + _pageSize).clamp(0, list.length);
    return start >= list.length ? [] : list.sublist(start, end);
  }

  void _openForm([SalaryFormula? existing, SalaryFormula? duplicateFrom]) async {
    final result = await showDialog<SalaryFormula>(
      context: context,
      builder: (_) => FormulaEditorDialog(
        grades: _grades,
        existing: existing,
        duplicateFrom: duplicateFrom,
        repo: _repo,
      ),
    );
    if (result != null) _load();
  }

  Future<void> _delete(SalaryFormula f) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        content: Text(s.payFormulaDeleteConfirm('${f.salaryGradeCode} — ${f.salaryGradeName}')),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: AppTheme.error),
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(s.delete),
          ),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await _repo.delete(f.id);
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final filtered = _filtered;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Container(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
          color: AppTheme.background,
          child: Row(
            children: [
              Expanded(
                child: DepartmentPickerField(
                  departments: _depts,
                  value: _filterDeptId,
                  label: s.department,
                  allowAll: true,
                  compact: true,
                  onChanged: (v) => setState(() => _filterDeptId = v),
                ),
              ),
              const SizedBox(width: 12),
              if (_canEdit)
                FilledButton.icon(
                  onPressed: () => _openForm(),
                  icon: const Icon(Icons.add, size: 16),
                  label: Text(s.salaryFormula),
                ),
            ],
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
                  : RefreshIndicator(
                      onRefresh: _load,
                      child: ListView.separated(
                        padding: const EdgeInsets.all(16),
                        itemCount: _paged.length,
                        separatorBuilder: (_, __) => const SizedBox(height: 8),
                        itemBuilder: (_, i) => _FormulaCard(
                          formula: _paged[i],
                          canEdit: _canEdit,
                          onEdit: () => _openForm(_paged[i]),
                          onDelete: () => _delete(_paged[i]),
                          onDuplicate: () => _openForm(null, _paged[i]),
                        ),
                      ),
                    ),
        ),
        if (!_loading && _filtered.isNotEmpty)
          PaginationBar(
            total: _filtered.length,
            page: _page,
            pageSize: _pageSize,
            onPageSizeChanged: (v) => setState(() { _pageSize = v; _page = 0; }),
            onPrev: _page > 0 ? () => setState(() => _page--) : null,
            onNext: (_page + 1) * _pageSize < _filtered.length
                ? () => setState(() => _page++)
                : null,
          ),
      ],
    );
  }
}

class _FormulaCard extends StatelessWidget {
  final SalaryFormula formula;
  final bool canEdit;
  final VoidCallback onEdit, onDelete, onDuplicate;

  const _FormulaCard({
    required this.formula,
    required this.canEdit,
    required this.onEdit,
    required this.onDelete,
    required this.onDuplicate,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final f = formula;
    return Card(
      margin: EdgeInsets.zero,
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        f.name.isNotEmpty ? f.name : '${f.salaryGradeCode} — ${f.salaryGradeName}',
                        style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                      ),
                      Text(
                        '${f.salaryGradeCode} — ${f.salaryGradeName}  ·  ${f.departmentName ?? s.scopeCompanyLabel}',
                        style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                      ),
                    ],
                  ),
                ),
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 3),
                  decoration: BoxDecoration(
                    color: AppTheme.primary.withValues(alpha: 0.1),
                    borderRadius: BorderRadius.circular(12),
                  ),
                  child: Text(
                    s.payFromDate(_dateFmt.format(f.effectiveDate)),
                    style: const TextStyle(fontSize: 12, color: AppTheme.primary, fontWeight: FontWeight.w600),
                  ),
                ),
                if (canEdit) ...[
                  IconButton(
                    onPressed: onDuplicate,
                    icon: const Icon(Icons.copy_outlined, size: 20),
                    color: AppTheme.textSecondary,
                    tooltip: s.payDuplicate,
                  ),
                  IconButton(onPressed: onEdit, icon: const Icon(Icons.edit_outlined, size: 20), color: AppTheme.textSecondary),
                  IconButton(onPressed: onDelete, icon: const Icon(Icons.delete_outline, size: 20), color: AppTheme.error),
                ],
              ],
            ),
            const SizedBox(height: 8),
            _FormulaPreview(label: 'Gross', expr: f.expressionGross),
            const SizedBox(height: 4),
            _FormulaPreview(label: 'Net', expr: f.expressionNet),
          ],
        ),
      ),
    );
  }
}

class _FormulaPreview extends StatelessWidget {
  final String label, expr;
  const _FormulaPreview({required this.label, required this.expr});

  @override
  Widget build(BuildContext context) => Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
            decoration: BoxDecoration(color: AppTheme.border, borderRadius: BorderRadius.circular(4)),
            child: Text(label, style: const TextStyle(fontSize: 11, fontWeight: FontWeight.w700)),
          ),
          const SizedBox(width: 8),
          Expanded(
            child: Text(expr,
                style: TextStyle(fontSize: 12, fontFamily: 'monospace', color: AppTheme.textSecondary),
                maxLines: 2, overflow: TextOverflow.ellipsis),
          ),
        ],
      );
}

// ─── Formula Editor Dialog ─────────────────────────────────────────────────────
