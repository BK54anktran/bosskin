part of 'payroll_screen.dart';

class _FormulaPickResult {
  final SalaryFormula? formula;
  final bool isCustom;
  const _FormulaPickResult({this.formula, this.isCustom = false});
}

class _PickFormulaDialog extends StatefulWidget {
  final List<SalaryFormula> formulas;
  final SalaryFormula? initial;
  final CustomFormulaSnapshot? customFormula;
  final int year, month;
  const _PickFormulaDialog({
    required this.formulas,
    required this.initial,
    this.customFormula,
    required this.year,
    required this.month,
  });

  @override
  State<_PickFormulaDialog> createState() => _PickFormulaDialogState();
}

class _PickFormulaDialogState extends State<_PickFormulaDialog> {
  // null = custom formula selected
  SalaryFormula? _selected;
  bool _customSelected = false;

  @override
  void initState() {
    super.initState();
    _selected = widget.initial;
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.payrollPickFormulaTitle),
      content: SizedBox(
        width: 400,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            // Option công thức đã chỉnh sửa (inline)
            if (widget.customFormula != null)
              RadioListTile<bool>(
                value: true,
                groupValue: _customSelected,
                onChanged: (v) => setState(() {
                  _customSelected = true;
                  _selected = null;
                }),
                title: Text(
                  widget.customFormula!.name,
                  style: const TextStyle(
                      fontSize: 14, fontWeight: FontWeight.w600),
                ),
                subtitle: Text(s.payrollPickFormulaCustomSubtitle,
                    style: TextStyle(fontSize: 12, color: Colors.orange[700])),
                dense: true,
              ),
            // Các công thức gốc
            ...widget.formulas.map((f) {
              final isDefault = f == widget.initial;
              final effectiveDate = f.effectiveDate.toString().substring(0, 10);
              return RadioListTile<SalaryFormula?>(
                value: f,
                groupValue: _customSelected ? null : _selected,
                onChanged: (v) => setState(() {
                  _customSelected = false;
                  _selected = f;
                }),
                title: Text(
                  f.name,
                  style: TextStyle(
                    fontSize: 14,
                    fontWeight: FontWeight.w600,
                    color: _selected == f && !_customSelected
                        ? null
                        : AppTheme.textPrimary,
                  ),
                ),
                subtitle: Text(
                  isDefault
                      ? '${s.payrollPickFormulaDateSubtitle(effectiveDate)} · ${s.payrollPickFormulaRecentNote}'
                      : s.payrollPickFormulaDateSubtitle(effectiveDate),
                  style: TextStyle(
                    fontSize: 12,
                    color: isDefault ? Colors.blue[700] : null,
                  ),
                ),
                secondary: _selected == f && !_customSelected
                    ? const Icon(Icons.check_circle,
                        color: AppTheme.primary, size: 18)
                    : null,
                dense: true,
              );
            }),
          ],
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: Text(s.cancel),
        ),
        FilledButton(
          onPressed: () => Navigator.pop(
            context,
            _customSelected
                ? const _FormulaPickResult(isCustom: true)
                : _FormulaPickResult(formula: _selected),
          ),
          child: Text(s.payrollRecalculateAction),
        ),
      ],
    );
  }
}

// ─── Generate dialog ───────────────────────────────────────────────────────────

class _GenerateDialog extends StatefulWidget {
  final EmployeeRepository empRepo;
  final PayrollRepository repo;
  const _GenerateDialog({required this.empRepo, required this.repo});

  @override
  State<_GenerateDialog> createState() => _GenerateDialogState();
}

// Entry cho mỗi nhân viên đã chọn
class _EmpEntry {
  final Employee employee;
  List<SalaryFormula> formulas;
  SalaryFormula? selectedFormula;
  _EmpEntry(
      {required this.employee, this.formulas = const [], this.selectedFormula});
}

class _GenerateDialogState extends State<_GenerateDialog> {
  final _searchCtrl = TextEditingController();
  final _formulaRepo = SalaryFormulaRepository();
  Timer? _debounce;
  List<Employee> _employees = [];
  List<DepartmentFlat> _depts = [];
  int? _deptId;
  bool _loadingList = true;
  // Nhân viên đã tích chọn (giữ nguyên khi đổi bộ lọc)
  final Map<int, _EmpEntry> _selected = {};
  int _year = companyNow().year;
  int _month = companyNow().month;
  /// V39: tạo theo khoảng ngày tuỳ chọn thay vì theo tháng.
  bool _customRange = false;
  DateTime? _from = DateTime(companyNow().year, companyNow().month, 1);
  DateTime? _to = DateTime(companyNow().year, companyNow().month, companyNow().day);
  bool _saving = false;
  String? _error;

  // Cache formulas theo gradeId để tránh load lại
  final Map<int, List<SalaryFormula>> _formulaCache = {};

  @override
  void initState() {
    super.initState();
    _loadDepts();
    _loadList();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _loadDepts() async {
    try {
      final d =
          await DepartmentService.instance.getFlat(permission: 'PAYROLL_VIEW');
      if (mounted) setState(() => _depts = d);
    } catch (_) {}
  }

  Future<void> _loadList() async {
    setState(() => _loadingList = true);
    try {
      final q = _searchCtrl.text.trim();
      const pageSize = 200;
      final out = <Employee>[];
      for (var page = 0; page < 50; page++) {
        final r = await widget.empRepo.getAll(
          page: page,
          size: pageSize,
          search: q.isEmpty ? null : q,
          departmentId: _deptId,
          status: EmployeeStatus.active,
        );
        out.addAll(r.items);
        if (r.items.length < pageSize || out.length >= r.total) break;
      }
      if (mounted) setState(() => _employees = out);
    } catch (_) {
      if (mounted) setState(() => _employees = []);
    } finally {
      if (mounted) setState(() => _loadingList = false);
    }
  }

  void _onSearchChanged(String _) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 300), _loadList);
  }

  Future<List<SalaryFormula>> _formulasOf(Employee emp) async {
    final gid = emp.salaryGradeId;
    if (gid == null) return [];
    if (_formulaCache.containsKey(gid)) return _formulaCache[gid]!;
    try {
      final f = await _formulaRepo.getAll(gradeId: gid);
      _formulaCache[gid] = f;
      return f;
    } catch (_) {
      return [];
    }
  }

  SalaryFormula? _defaultFormula(List<SalaryFormula> formulas) {
    // Ưu tiên công thức gần nhất (effectiveDate <= tháng được chọn)
    final cutoff = _customRange && _to != null ? _to! : DateTime(_year, _month, 1);
    final eligible = formulas
        .where((f) => !f.effectiveDate.isAfter(cutoff))
        .toList()
      ..sort((a, b) => b.effectiveDate.compareTo(a.effectiveDate));
    return eligible.isNotEmpty
        ? eligible.first
        : (formulas.isNotEmpty ? formulas.first : null);
  }

  Future<void> _select(Employee emp) async {
    if (_selected.containsKey(emp.id)) return;
    final formulas = await _formulasOf(emp);
    if (!mounted || _selected.containsKey(emp.id)) return;
    setState(() => _selected[emp.id] = _EmpEntry(
        employee: emp,
        formulas: formulas,
        selectedFormula: _defaultFormula(formulas)));
  }

  bool get _allShownSelected =>
      _employees.isNotEmpty && _employees.every((e) => _selected.containsKey(e.id));

  Future<void> _toggleAll() async {
    if (_allShownSelected) {
      setState(() {
        for (final e in _employees) {
          _selected.remove(e.id);
        }
      });
      return;
    }
    for (final e in _employees) {
      await _select(e);
    }
  }

  Future<void> _submit() async {
    if (_selected.isEmpty) return;
    final s = AppLocalizations.of(context);
    if (_customRange && (_from == null || _to == null || _to!.isBefore(_from!))) {
      setState(() => _error = s.payrollRangeInvalid);
      return;
    }
    setState(() {
      _saving = true;
      _error = null;
    });
    final errors = <String>[];
    final created = <Payroll>[];
    for (final entry in _selected.values) {
      try {
        final p = await widget.repo.generate(
          entry.employee.id,
          _customRange ? _to!.year : _year,
          _customRange ? _to!.month : _month,
          formulaId: entry.selectedFormula?.id,
          from: _customRange ? _from : null,
          to: _customRange ? _to : null,
        );
        created.add(p);
      } catch (e) {
        errors.add('${entry.employee.fullName}: ${serverMsg(e)}');
      }
    }
    if (!mounted) return;
    if (errors.isNotEmpty) {
      setState(() {
        _saving = false;
        _error = errors.join('\n');
      });
    } else {
      Navigator.pop(context, created.isNotEmpty ? created.last : null);
    }
  }

  Widget _employeeRow(Employee emp, AppLocalizations s) {
    final entry = _selected[emp.id];
    final checked = entry != null;
    return InkWell(
      onTap: () => checked ? setState(() => _selected.remove(emp.id)) : _select(emp),
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: 2, horizontal: 2),
        child: Row(
          children: [
            IgnorePointer(
              child: Checkbox(
                  value: checked,
                  visualDensity: VisualDensity.compact,
                  onChanged: (_) {}),
            ),
            Expanded(
              flex: 3,
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(emp.fullName,
                      style: const TextStyle(
                          fontSize: 13, fontWeight: FontWeight.w500)),
                  Text(
                    '${emp.employeeCode} · ${emp.departmentName}',
                    style: TextStyle(
                        fontSize: 11, color: AppTheme.textSecondary),
                  ),
                ],
              ),
            ),
            if (checked && entry.formulas.length > 1) ...[
              const SizedBox(width: 8),
              Expanded(
                flex: 2,
                child: DropdownButtonFormField<SalaryFormula>(
                  initialValue: entry.selectedFormula,
                  isDense: true,
                  isExpanded: true,
                  decoration: InputDecoration(
                    labelText: s.salaryFormula,
                    isDense: true,
                  ),
                  items: entry.formulas
                      .map((f) => DropdownMenuItem(
                            value: f,
                            child: Text(
                              '${f.name} · ${f.effectiveDate.toString().substring(0, 10)}',
                              style: const TextStyle(fontSize: 12),
                              overflow: TextOverflow.ellipsis,
                            ),
                          ))
                      .toList(),
                  onChanged: (v) => setState(() => entry.selectedFormula = v),
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.payrollGenerate),
      content: SizedBox(
        width: 520,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (_error != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Text(_error!,
                    style:
                        const TextStyle(color: AppTheme.error, fontSize: 13)),
              ),
            SegmentedButton<bool>(
              showSelectedIcon: false,
              segments: [
                ButtonSegment(value: false, label: Text(s.payrollModeMonth)),
                ButtonSegment(value: true, label: Text(s.payrollModeRange)),
              ],
              selected: {_customRange},
              onSelectionChanged: (v) => setState(() => _customRange = v.first),
            ),
            const SizedBox(height: FormSpacing.field),
            if (_customRange) ...[
              Row(
                children: [
                  Expanded(
                    child: DateField(label: s.payrollRangeFrom, value: _from, onChanged: (d) => setState(() => _from = d)),
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: DateField(label: s.payrollRangeTo, value: _to, onChanged: (d) => setState(() => _to = d)),
                  ),
                ],
              ),
              const SizedBox(height: 4),
              Text(s.payrollRangeHelper, style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
            ] else
            Row(
              children: [
                Expanded(
                  child: DropdownButtonFormField<int>(
                    initialValue: _month,
                    decoration:
                        InputDecoration(labelText: s.month, isDense: true),
                    items: List.generate(
                        12,
                        (i) => DropdownMenuItem(
                            value: i + 1, child: Text(s.monthLabel(i + 1)))),
                    onChanged: (v) => setState(() => _month = v ?? _month),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: TextFormField(
                    initialValue: _year.toString(),
                    decoration:
                        InputDecoration(labelText: s.year, isDense: true),
                    keyboardType: TextInputType.number,
                    onChanged: (v) {
                      final y = int.tryParse(v);
                      if (y != null && y > 2000) setState(() => _year = y);
                    },
                  ),
                ),
              ],
            ),
            const SizedBox(height: FormSpacing.field),
            if (_depts.isNotEmpty) ...[
              DepartmentPickerField(
                departments: _depts,
                value: _deptId,
                label: s.department,
                allowAll: true,
                onChanged: (v) {
                  setState(() => _deptId = v);
                  _loadList();
                },
              ),
              const SizedBox(height: FormSpacing.field),
            ],
            TextFormField(
              controller: _searchCtrl,
              decoration: InputDecoration(
                labelText: s.search,
                prefixIcon: const Icon(Icons.search, size: 18),
              ),
              onChanged: _onSearchChanged,
            ),
            const SizedBox(height: 8),
            Row(
              children: [
                TextButton.icon(
                  onPressed: _employees.isEmpty ? null : _toggleAll,
                  icon: Icon(
                      _allShownSelected
                          ? Icons.check_box_outlined
                          : Icons.check_box_outline_blank,
                      size: 18),
                  label: Text(_allShownSelected ? s.deselectAll : s.selectAll),
                ),
                const Spacer(),
                Text('${_selected.length} / ${_employees.length}',
                    style: TextStyle(
                        fontSize: 12, color: AppTheme.textSecondary)),
              ],
            ),
            Flexible(
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxHeight: 320),
                child: _loadingList
                    ? const Padding(
                        padding: EdgeInsets.all(24),
                        child: Center(child: CircularProgressIndicator()))
                    : ListView.separated(
                        shrinkWrap: true,
                        itemCount: _employees.length,
                        separatorBuilder: (_, __) => const Divider(height: 1),
                        itemBuilder: (_, i) => _employeeRow(_employees[i], s),
                      ),
              ),
            ),
          ],
        ),
      ),
      actions: [
        TextButton(
            onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: (_selected.isEmpty || _saving) ? null : _submit,
          child: _saving
              ? const SizedBox(
                  width: 16,
                  height: 16,
                  child: CircularProgressIndicator(
                      strokeWidth: 2, color: Colors.white))
              : Text(_selected.isEmpty
                  ? s.create
                  : '${s.create} (${_selected.length})'),
        ),
      ],
    );
  }
}

// ─── Edit draft dialog ─────────────────────────────────────────────────────────

class _EditDraftDialog extends StatefulWidget {
  final Payroll payroll;
  final PayrollRepository repo;
  const _EditDraftDialog({required this.payroll, required this.repo});

  @override
  State<_EditDraftDialog> createState() => _EditDraftDialogState();
}

class _EditDraftDialogState extends State<_EditDraftDialog> {
  late final TextEditingController _allowanceCtrl;
  late final TextEditingController _bonusCtrl;
  late final TextEditingController _deductCtrl;
  late final TextEditingController _noteCtrl;
  bool _saving = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _allowanceCtrl =
        TextEditingController(text: widget.payroll.allowance.toString());
    _bonusCtrl = TextEditingController(text: widget.payroll.bonus.toString());
    _deductCtrl =
        TextEditingController(text: widget.payroll.otherDeductions.toString());
    _noteCtrl = TextEditingController(text: widget.payroll.note ?? '');
  }

  @override
  void dispose() {
    _allowanceCtrl.dispose();
    _bonusCtrl.dispose();
    _deductCtrl.dispose();
    _noteCtrl.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      final updated = await widget.repo.updateDraft(
        widget.payroll.id,
        allowance: double.tryParse(_allowanceCtrl.text) ?? 0,
        bonus: double.tryParse(_bonusCtrl.text) ?? 0,
        otherDeductions: double.tryParse(_deductCtrl.text) ?? 0,
        note: _noteCtrl.text.trim().isEmpty ? null : _noteCtrl.text.trim(),
      );
      if (mounted) Navigator.pop(context, updated);
    } catch (e) {
      if (mounted) {
        setState(() {
          _saving = false;
          _error = serverMsg(e);
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.payrollEdit),
      content: SizedBox(
        width: 340,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (_error != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Text(_error!,
                    style:
                        const TextStyle(color: AppTheme.error, fontSize: 13)),
              ),
            TextFormField(
              controller: _allowanceCtrl,
              decoration:
                  InputDecoration(labelText: s.allowance, suffixText: currencySuffix()),
              keyboardType: TextInputType.number,
            ),
            const SizedBox(height: FormSpacing.field),
            TextFormField(
              controller: _bonusCtrl,
              decoration: InputDecoration(labelText: s.bonus, suffixText: currencySuffix()),
              keyboardType: TextInputType.number,
            ),
            const SizedBox(height: FormSpacing.field),
            TextFormField(
              controller: _deductCtrl,
              decoration: InputDecoration(
                  labelText: s.otherDeductions, suffixText: currencySuffix()),
              keyboardType: TextInputType.number,
            ),
            const SizedBox(height: FormSpacing.field),
            TextFormField(
              controller: _noteCtrl,
              decoration: InputDecoration(labelText: s.note),
              maxLines: 2,
            ),
          ],
        ),
      ),
      actions: [
        TextButton(
            onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: _saving
              ? const SizedBox(
                  width: 16,
                  height: 16,
                  child: CircularProgressIndicator(
                      strokeWidth: 2, color: Colors.white))
              : Text(s.save),
        ),
      ],
    );
  }
}

// ─── Payslip dialog ────────────────────────────────────────────────────────────

class _InlineFormulaEditDialog extends StatelessWidget {
  final Payroll payroll;
  final PayrollRepository repo;
  final SalaryFormula? baseFormula;
  const _InlineFormulaEditDialog({
    required this.payroll,
    required this.repo,
    this.baseFormula,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final cf = payroll.customFormula;
    final bf = baseFormula;

    // Tạo SalaryFormula giả để truyền vào FormulaEditorDialog như "existing"
    // nhưng override onSave để lưu inline thay vì update repo
    final fakeExisting = bf != null
        ? SalaryFormula(
            id: bf.id,
            salaryGradeId: bf.salaryGradeId,
            salaryGradeCode: bf.salaryGradeCode,
            salaryGradeName: bf.salaryGradeName,
            name: cf?.name ?? s.payFormulaEditedName(bf.name),
            effectiveDate: bf.effectiveDate,
            expressionGross: cf?.expressionGross ?? bf.expressionGross,
            expressionNet: cf?.expressionNet ?? bf.expressionNet,
            customVars: cf?.customVars ?? bf.customVars,
            deductionVars: cf?.deductionVars ?? bf.deductionVars,
            incomeVars: cf?.incomeVars ?? bf.incomeVars,
            allowanceVars: cf?.allowanceVars ?? bf.allowanceVars,
            displayVars: cf?.displayVars ?? bf.displayVars,
          )
        : null;

    return FormulaEditorDialog(
      grades: const [],
      repo: SalaryFormulaRepository(),
      existing: fakeExisting,
      onSave: ({
        required name,
        required expressionGross,
        required expressionNet,
        required customVars,
        required deductionVars,
        required incomeVars,
        required allowanceVars,
        required displayVars,
      }) async {
        final snapshot = CustomFormulaSnapshot(
          name: name,
          expressionGross: expressionGross,
          expressionNet: expressionNet,
          customVars: customVars,
          deductionVars: deductionVars,
          incomeVars: incomeVars,
          allowanceVars: allowanceVars,
          displayVars: displayVars,
        );
        return await repo.updateDraft(payroll.id, customFormula: snapshot);
      },
    );
  }
}


/// V102: thêm nhanh một khoản (thu nhập / trợ cấp / khoản khấu trừ) vào đúng phiếu lương nháp này; liệt kê và bỏ các khoản đã thêm.
class _QuickAddItemDialog extends StatefulWidget {
  final PayrollRepository repo;
  final Payroll payroll;
  const _QuickAddItemDialog({required this.repo, required this.payroll});

  @override
  State<_QuickAddItemDialog> createState() => _QuickAddItemDialogState();
}

class _QuickAddItemDialogState extends State<_QuickAddItemDialog> {
  final _keyCtrl = TextEditingController();
  final _labelCtrl = TextEditingController();
  final _amountCtrl = TextEditingController();
  late Payroll _latest = widget.payroll;
  String _group = 'ALLOWANCE';
  bool _saving = false;
  String? _error;

  @override
  void dispose() {
    _keyCtrl.dispose();
    _labelCtrl.dispose();
    _amountCtrl.dispose();
    super.dispose();
  }

  String _groupLabel(AppLocalizations s, String g) => switch (g) {
        'INCOME' => s.incomeSection,
        'DEDUCTION' => s.deductionSection,
        _ => s.allowanceSection,
      };

  Future<void> _add() async {
    final s = AppLocalizations.of(context);
    final key = _keyCtrl.text.trim().toUpperCase();
    final amount = double.tryParse(_amountCtrl.text.trim());
    if (key.isEmpty) { setState(() => _error = s.payVarNameRequired); return; }
    if (!RegExp(r'^[A-Z][A-Z0-9_]{0,49}$').hasMatch(key)) { setState(() => _error = s.payVarNameFormatError); return; }
    if (amount == null || amount < 0) { setState(() => _error = s.payExprRequired); return; }
    setState(() { _saving = true; _error = null; });
    try {
      final updated = await widget.repo.addManualItem(_latest.id,
          group: _group, name: key, label: _labelCtrl.text.trim(), amount: amount);
      if (mounted) Navigator.pop(context, updated);
    } catch (e) {
      if (mounted) setState(() { _saving = false; _error = serverMsg(e); });
    }
  }

  Future<void> _remove(String key) async {
    setState(() { _saving = true; _error = null; });
    try {
      final updated = await widget.repo.removeManualItem(_latest.id, key);
      if (mounted) setState(() { _latest = updated; _saving = false; });
    } catch (e) {
      if (mounted) setState(() { _saving = false; _error = serverMsg(e); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.payQuickAddItem),
      content: SizedBox(
        width: 380,
        child: SingleChildScrollView(
          child: FormColumn(children: [
            if (_error != null) Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 13)),
            SegmentedButton<String>(
              showSelectedIcon: false,
              segments: [
                for (final g in const ['INCOME', 'ALLOWANCE', 'DEDUCTION'])
                  ButtonSegment(value: g, label: Text(_groupLabel(s, g))),
              ],
              selected: {_group},
              onSelectionChanged: (v) => setState(() => _group = v.first),
            ),
            TextFormField(
              controller: _keyCtrl,
              decoration: InputDecoration(labelText: s.varNameLabel),
              textCapitalization: TextCapitalization.characters,
            ),
            TextFormField(
              controller: _labelCtrl,
              decoration: InputDecoration(labelText: s.payPayslipLabel),
            ),
            TextFormField(
              controller: _amountCtrl,
              decoration: InputDecoration(labelText: s.payManualItemAmount, suffixText: currencySuffix()),
              keyboardType: TextInputType.number,
            ),
            for (final e in _latest.manualItems.entries)
              Row(children: [
                Expanded(
                  child: Text('${e.value.label} · ${_groupLabel(s, e.value.group)} · ${_fmt(e.value.amount)}',
                      style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
                ),
                IconButton(
                  tooltip: s.delete,
                  icon: const Icon(Icons.delete_outline, size: 18),
                  color: AppTheme.error,
                  onPressed: _saving ? null : () => _remove(e.key),
                ),
              ]),
          ]),
        ),
      ),
      actions: [
        TextButton(
            onPressed: () => Navigator.pop(context, identical(_latest, widget.payroll) ? null : _latest),
            child: Text(s.cancel)),
        FilledButton(onPressed: _saving ? null : _add, child: Text(s.add)),
      ],
    );
  }
}
