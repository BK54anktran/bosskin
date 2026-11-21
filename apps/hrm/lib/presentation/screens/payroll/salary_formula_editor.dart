part of 'salary_formula_tab.dart';

class FormulaEditorDialog extends StatefulWidget {
  final List<SalaryGrade> grades;
  final SalaryFormula? existing;
  final SalaryFormula? duplicateFrom;
  final SalaryFormulaRepository repo;
  /// Nếu có onSave, override hành vi lưu mặc định (create/update repo).
  /// Nhận các giá trị hiện tại của form và trả về Future<void>.
  final Future<dynamic> Function({
    required String name,
    required String expressionGross,
    required String expressionNet,
    required Map<String, String> customVars,
    required Map<String, DeductionVarEntry> deductionVars,
    required Map<String, DeductionVarEntry> incomeVars,
    required Map<String, DeductionVarEntry> allowanceVars,
    required Map<String, DeductionVarEntry> displayVars,
  })? onSave;

  const FormulaEditorDialog({
    super.key,
    required this.grades,
    required this.repo,
    this.existing,
    this.duplicateFrom,
    this.onSave,
  });

  @override
  State<FormulaEditorDialog> createState() => _FormulaEditorDialogState();
}

class _FormulaEditorDialogState extends State<FormulaEditorDialog> {
  final _nameCtrl = TextEditingController();
  final _grossCtrl = TextEditingController();
  final _netCtrl = TextEditingController();
  final _grossFocus = FocusNode();
  final _netFocus = FocusNode();
  final _varRepo = FormulaVariableRepository();

  TextSelection _grossLastSel = const TextSelection.collapsed(offset: 0);
  TextSelection _netLastSel = const TextSelection.collapsed(offset: 0);
  bool _netActive = false;

  SalaryGrade? _selectedGrade;
  DateTime _effectiveDate = companyNow();
  bool _saving = false;
  bool _validating = false;
  String? _error;
  List<String> _errPrivate = [];
  List<String> _errDeduction = [];
  List<String> _errGross = [];
  List<String> _errNet = [];
  bool _validated = false;

  // System vars từ BE (thay thế hardcode buildVarGroups)
  List<AllVariable> _systemVars = [];
  // Global vars (company-wide, read-only display)
  List<FormulaVariable> _globalVars = [];
  // Private vars (formula-specific): name -> expression
  final Map<String, String> _privateVars = {};
  // Deduction vars: name -> {label, expression}
  final Map<String, DeductionVarEntry> _deductionVars = {};
  // Income vars: thu nhập thêm
  final Map<String, DeductionVarEntry> _incomeVars = {};
  // Allowance vars: trợ cấp
  final Map<String, DeductionVarEntry> _allowanceVars = {};
  // Display vars: khối thông tin đầu phiếu lương
  final Map<String, DeductionVarEntry> _displayVars = {};

  @override
  void initState() {
    super.initState();
    _loadCustomVars();
    final e = widget.existing;
    final dup = widget.duplicateFrom;
    if (e != null) {
      _nameCtrl.text = e.name;
      _grossCtrl.text = e.expressionGross;
      _netCtrl.text = e.expressionNet;
      _effectiveDate = e.effectiveDate;
      _privateVars.addAll(e.customVars);
      _deductionVars.addAll(e.deductionVars);
      _incomeVars.addAll(e.incomeVars);
      _allowanceVars.addAll(e.allowanceVars);
      _displayVars.addAll(e.displayVars);
      try {
        _selectedGrade = widget.grades.firstWhere((g) => g.id == e.salaryGradeId);
      } catch (_) {}
    } else if (dup != null) {
      _grossCtrl.text = dup.expressionGross;
      _netCtrl.text = dup.expressionNet;
      _privateVars.addAll(dup.customVars);
      _deductionVars.addAll(dup.deductionVars);
      _incomeVars.addAll(dup.incomeVars);
      _allowanceVars.addAll(dup.allowanceVars);
      _displayVars.addAll(dup.displayVars);
    }

    _grossFocus.addListener(() {
      if (!_grossFocus.hasFocus) {
        _grossLastSel = _grossCtrl.selection;
      } else {
        setState(() => _netActive = false);
      }
    });
    _netFocus.addListener(() {
      if (!_netFocus.hasFocus) {
        _netLastSel = _netCtrl.selection;
      } else {
        setState(() => _netActive = true);
      }
    });
  }

  @override
  void dispose() {
    _nameCtrl.dispose();
    _grossCtrl.dispose(); _netCtrl.dispose();
    _grossFocus.dispose(); _netFocus.dispose();
    super.dispose();
  }

  Future<void> _loadCustomVars() async {
    try {
      final results = await Future.wait([
        _varRepo.getAll(),
        _varRepo.getAllVariables(),
      ]);
      if (mounted) {
        setState(() {
        _globalVars = results[0] as List<FormulaVariable>;
        _systemVars = (results[1] as List<AllVariable>)
            .where((v) => v.scope == VariableScope.system)
            .toList();
      });
      }
    } catch (_) {}
  }

  List<Widget> _systemVarChipWidgets(void Function(String) onInsert) {
    if (_systemVars.isEmpty) return [];
    final grouped = <String, List<AllVariable>>{};
    final other = AppLocalizations.of(context).payVarCategoryOther;
    for (final v in _systemVars) {
      grouped.putIfAbsent(v.category ?? other, () => []).add(v);
    }
    return grouped.entries.map((entry) => Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(entry.key,
            style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700, color: AppTheme.textSecondary)),
        const SizedBox(height: 4),
        Wrap(
          spacing: 6, runSpacing: 4,
          children: entry.value.map((v) => ActionChip(
            label: Text(v.name, style: const TextStyle(fontSize: 11, fontFamily: 'monospace')),
            tooltip: v.label,
            visualDensity: VisualDensity.compact,
            onPressed: () => onInsert(v.name),
          )).toList(),
        ),
        const SizedBox(height: 6),
      ],
    )).toList();
  }

  void _openCustomVarDialog([FormulaVariable? existing]) async {
    final result = await showDialog<_CustomVarResult>(
      context: context,
      builder: (_) => _CustomVarDialog(repo: _varRepo, existing: existing),
    );
    if (result == null) return;
    if (result.deleted) {
      try {
        await _varRepo.delete(existing!.id);
        _loadCustomVars();
      } catch (e) {
        if (mounted) {
          ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
        );
        }
      }
    } else {
      _loadCustomVars();
    }
  }

  static const _builtinFunctions = {'PIT_VN'};

  void _insertVar(String varName) {
    final isNet = _netActive;
    final ctrl = isNet ? _netCtrl : _grossCtrl;
    final lastSel = isNet ? _netLastSel : _grossLastSel;
    final text = ctrl.text;
    final sel = ctrl.selection.isValid ? ctrl.selection : lastSel;
    final start = sel.start.clamp(0, text.length);
    final end = sel.end.clamp(start, text.length);
    final String insert;
    final int cursorOffset;
    if (_builtinFunctions.contains(varName)) {
      // Insert function call với cursor đặt bên trong ngoặc
      insert = ' $varName()';
      cursorOffset = start + insert.length - 1; // trước ')'
    } else {
      insert = ' $varName ';
      cursorOffset = start + insert.length;
    }
    ctrl.value = TextEditingValue(
      text: text.substring(0, start) + insert + text.substring(end),
      selection: TextSelection.collapsed(offset: cursorOffset),
    );
    setState(() => _validated = false);
  }

  Future<void> _validate() async {
    setState(() { _validating = true; _errPrivate = []; _errDeduction = []; _errGross = []; _errNet = []; _validated = false; });
    try {
      final result = await widget.repo.validate(
        _grossCtrl.text, _netCtrl.text, _privateVars,
        deductionVars: _deductionVars,
        incomeVars: _incomeVars,
        allowanceVars: _allowanceVars,
        displayVars: _displayVars,
      );
      if (mounted) {
        setState(() {
        _errPrivate = result.errorsPrivate;
        _errDeduction = result.errorsDeduction;
        _errGross = result.errorsGross;
        _errNet = result.errorsNet;
        _validated = result.valid;
      });
      }
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _validating = false);
    }
  }

  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    if (_nameCtrl.text.trim().isEmpty) {
      setState(() => _error = s.payFormulaNameRequired);
      return;
    }
    if (_selectedGrade == null && widget.existing == null) {
      setState(() => _error = s.payGradeRequired);
      return;
    }
    if (_grossCtrl.text.trim().isEmpty || _netCtrl.text.trim().isEmpty) {
      setState(() => _error = s.payFormulaIncomplete);
      return;
    }
    if (!_validated) { await _validate(); if (!_validated) return; }
    setState(() { _saving = true; _error = null; });
    try {
      if (widget.onSave != null) {
        final result = await widget.onSave!(
          name: _nameCtrl.text.trim(),
          expressionGross: _grossCtrl.text.trim(),
          expressionNet: _netCtrl.text.trim(),
          customVars: Map.of(_privateVars),
          deductionVars: Map.of(_deductionVars),
          incomeVars: Map.of(_incomeVars),
          allowanceVars: Map.of(_allowanceVars),
          displayVars: Map.of(_displayVars),
        );
        if (mounted) Navigator.pop(context, result);
      } else {
        SalaryFormula result;
        if (widget.existing == null) {
          result = await widget.repo.create(
            salaryGradeId: _selectedGrade!.id,
            name: _nameCtrl.text.trim(),
            effectiveDate: _effectiveDate,
            expressionGross: _grossCtrl.text.trim(),
            expressionNet: _netCtrl.text.trim(),
            customVars: _privateVars,
            deductionVars: _deductionVars,
            incomeVars: _incomeVars,
            allowanceVars: _allowanceVars,
            displayVars: _displayVars,
          );
        } else {
          result = await widget.repo.update(
            widget.existing!.id,
            name: _nameCtrl.text.trim(),
            effectiveDate: _effectiveDate,
            expressionGross: _grossCtrl.text.trim(),
            expressionNet: _netCtrl.text.trim(),
            customVars: _privateVars,
            deductionVars: _deductionVars,
            incomeVars: _incomeVars,
            allowanceVars: _allowanceVars,
            displayVars: _displayVars,
          );
        }
        if (mounted) Navigator.pop(context, result);
      }
    } catch (e) {
      if (mounted) setState(() { _saving = false; _error = serverMsg(e); });
    }
  }

  Future<void> _pickDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _effectiveDate,
      firstDate: DateTime(2020),
      lastDate: DateTime(2100),
    );
    if (picked != null) setState(() { _effectiveDate = picked; _validated = false; });
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isEdit = widget.existing != null;
    final screenH = MediaQuery.of(context).size.height;
    return Dialog(
      clipBehavior: Clip.none,
      insetPadding: const EdgeInsets.symmetric(horizontal: 40, vertical: 40),
      child: ConstrainedBox(
        constraints: BoxConstraints(maxWidth: 680, maxHeight: screenH * 0.88),
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(
                widget.onSave != null
                    ? s.payFormulaCustomizeTitle
                    : isEdit
                        ? s.payFormulaEditTitle
                        : widget.duplicateFrom != null
                            ? s.payFormulaDuplicateTitle
                            : s.payFormulaAddTitle,
                style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w700),
              ),
              if (widget.onSave != null) ...[
                const SizedBox(height: 4),
                Text(
                  s.payFormulaInlineNote,
                  style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                ),
              ],
              const SizedBox(height: 16),
              Expanded(
                child: SingleChildScrollView(
                  padding: const EdgeInsets.only(top: 8),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      if (_error != null)
                        Padding(
                          padding: const EdgeInsets.only(bottom: 8),
                          child: Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 13)),
                        ),

                      // Formula name
                      TextField(
                        controller: _nameCtrl,
                        decoration: InputDecoration(
                          labelText: s.payFormulaNameLabel,
                          hintText: s.payFormulaNameHint,
                          hintStyle: const TextStyle(fontSize: 12),
                        ),
                        onChanged: (_) => setState(() {}),
                      ),
                      const SizedBox(height: 12),

                      // Grade picker — ẩn khi inline mode
                      if (widget.onSave == null && !isEdit) ...[
                        DropdownButtonFormField<SalaryGrade>(
                          initialValue: _selectedGrade,
                          isExpanded: true,
                          decoration: InputDecoration(labelText: s.salaryGrade),
                          items: widget.grades.map((g) => DropdownMenuItem(
                            value: g,
                            child: Text(
                              '${g.code} — ${g.name}  ·  ${g.departmentName ?? s.scopeCompanyLabel}',
                              overflow: TextOverflow.ellipsis,
                            ),
                          )).toList(),
                          onChanged: (v) => setState(() { _selectedGrade = v; _validated = false; }),
                        ),
                        const SizedBox(height: 12),
                      ] else if (_selectedGrade != null || widget.existing != null) ...[
                        Container(
                          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                          decoration: BoxDecoration(
                            color: AppTheme.border.withValues(alpha: 0.3),
                            borderRadius: BorderRadius.circular(8),
                          ),
                          child: Text(
                            widget.existing != null
                                ? '${widget.existing!.salaryGradeCode} — ${widget.existing!.salaryGradeName}  ·  ${widget.existing!.departmentName ?? s.scopeCompanyLabel}'
                                : '',
                            style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600),
                          ),
                        ),
                        const SizedBox(height: 12),
                      ],

                      // Effective date — ẩn khi inline mode
                      if (widget.onSave == null) ...[
                        InkWell(
                          onTap: _pickDate,
                          child: InputDecorator(
                            decoration: InputDecoration(
                              labelText: s.effectiveDate,
                              suffixIcon: const Icon(Icons.calendar_today, size: 18),
                            ),
                            child: Text(_dateFmt.format(_effectiveDate), style: const TextStyle(fontSize: 14)),
                          ),
                        ),
                        const SizedBox(height: 16),
                      ],

                      // Variable chips
                      Container(
                        padding: const EdgeInsets.all(12),
                        decoration: BoxDecoration(
                          color: AppTheme.border.withValues(alpha: 0.3),
                          borderRadius: BorderRadius.circular(8),
                        ),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              s.payFormulaVarsChipHint(s.formulaVariables),
                              style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                            ),
                            const SizedBox(height: 8),
                            ...buildSystemVarChips(s, _systemVars, _insertVar),
                            // ── Biến Global (company-wide) ──────────────────
                            Row(
                              children: [
                                Text(s.varGlobalSection,
                                    style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700, color: AppTheme.textSecondary)),
                                const Spacer(),
                                InkWell(
                                  onTap: () => _openCustomVarDialog(),
                                  child: const Icon(Icons.add_circle_outline, size: 16, color: AppTheme.primary),
                                ),
                              ],
                            ),
                            const SizedBox(height: 4),
                            Builder(builder: (_) {
                              final visibleGlobals = _globalVars.where((v) => v.showInFormula).toList();
                              if (visibleGlobals.isEmpty) {
                                return Text(s.varNoGlobal,
                                    style: TextStyle(fontSize: 11, color: AppTheme.textSecondary,
                                        fontStyle: FontStyle.italic));
                              }
                              // Nhóm theo category
                              final other = s.payVarCategoryOther;
                              final Map<String, List<FormulaVariable>> grouped = {};
                              for (final v in visibleGlobals) {
                                final key = (v.category?.isNotEmpty ?? false) ? v.category! : other;
                                grouped.putIfAbsent(key, () => []).add(v);
                              }
                              final sortedKeys = grouped.keys.toList()
                                ..sort((a, b) => a == other ? 1 : b == other ? -1 : a.compareTo(b));
                              return Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: [
                                  for (final cat in sortedKeys) ...[
                                    Text(cat, style: const TextStyle(
                                        fontSize: 11, fontWeight: FontWeight.w600,
                                        color: AppTheme.primary)),
                                    const SizedBox(height: 3),
                                    Wrap(
                                      spacing: 6, runSpacing: 4,
                                      children: grouped[cat]!.map((v) => _GlobalVarChip(
                                        name: v.name,
                                        tooltip: '${v.label}\n= ${v.expression}',
                                        onInsert: () => _insertVar(v.name),
                                        onEdit: () => _showCustomVarMenu(v),
                                      )).toList(),
                                    ),
                                    const SizedBox(height: 6),
                                  ],
                                ],
                              );
                            }),
                            const SizedBox(height: 6),
                            // ── Biến Private (chỉ trong công thức này) ──────
                            Row(
                              children: [
                                Text(s.varPrivateSection,
                                    style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700, color: AppTheme.textSecondary)),
                                const Spacer(),
                                InkWell(
                                  onTap: () => _openPrivateVarDialog(),
                                  child: const Icon(Icons.add_circle_outline, size: 16, color: AppTheme.secondary),
                                ),
                              ],
                            ),
                            if (_errPrivate.isNotEmpty)
                              Padding(
                                padding: const EdgeInsets.only(top: 2),
                                child: Column(crossAxisAlignment: CrossAxisAlignment.start,
                                    children: _errPrivate.map((e) => Text('⚠ $e',
                                        style: const TextStyle(color: AppTheme.error, fontSize: 11))).toList()),
                              ),
                            const SizedBox(height: 4),
                            if (_privateVars.isEmpty)
                              Text(s.varNoPrivate,
                                  style: TextStyle(fontSize: 11, color: AppTheme.textSecondary,
                                      fontStyle: FontStyle.italic))
                            else
                              Wrap(
                                spacing: 6, runSpacing: 4,
                                children: _privateVars.entries.map((entry) => _VarChip(
                                  name: entry.key,
                                  tooltip: '= ${entry.value}',
                                  color: AppTheme.secondary,
                                  onInsert: () => _insertVar(entry.key),
                                  onEdit: () => _editPrivateVar(entry.key, entry.value),
                                )).toList(),
                              ),
                            const SizedBox(height: 8),
                            const Divider(height: 1),
                            const SizedBox(height: 8),

                            // ── Thu nhập ──────────────────────────────────
                            _varGroupSection(
                              icon: Icons.add_circle_outline,
                              color: AppTheme.secondary,
                              title: s.incomeSection,
                              subtitle: s.payGrossVarsHint,
                              vars: _incomeVars,
                              onAdd: () => _openVarGroupDialog(_incomeVars, s.incomeSection),
                              onEdit: (k, v) => _openVarGroupDialog(_incomeVars, s.incomeSection, k, v),
                              onInsert: _insertVar,
                            ),
                            const SizedBox(height: 8),
                            const Divider(height: 1),
                            const SizedBox(height: 8),

                            // ── Trợ cấp ───────────────────────────────────
                            _varGroupSection(
                              icon: Icons.card_giftcard_outlined,
                              color: const Color(0xFF9C27B0), // ui: ok
                              title: s.allowanceSection,
                              subtitle: s.payGrossVarsHint,
                              vars: _allowanceVars,
                              onAdd: () => _openVarGroupDialog(_allowanceVars, s.allowanceSection),
                              onEdit: (k, v) => _openVarGroupDialog(_allowanceVars, s.allowanceSection, k, v),
                              onInsert: _insertVar,
                            ),
                            const SizedBox(height: 8),
                            const Divider(height: 1),
                            const SizedBox(height: 8),
                            // ── Khoản khấu trừ ──────────────────────────────
                            _varGroupSection(
                              icon: Icons.remove_circle_outline,
                              color: AppTheme.error,
                              title: s.payDeductionItemsTitle,
                              subtitle: s.payNetVarsHint,
                              vars: _deductionVars,
                              onAdd: () => _openDeductionDialog(),
                              onEdit: (k, v) => _openDeductionDialog(k, v),
                              onInsert: _insertVar,
                            ),
                            if (_errDeduction.isNotEmpty)
                              Padding(
                                padding: const EdgeInsets.only(top: 2),
                                child: Column(crossAxisAlignment: CrossAxisAlignment.start,
                                    children: _errDeduction.map((e) => Text('⚠ $e',
                                        style: const TextStyle(color: AppTheme.error, fontSize: 11))).toList()),
                              ),
                            ...[
                              const SizedBox(height: 8),
                              const Divider(height: 1),
                              const SizedBox(height: 8),
                              // ── Thông tin hiển thị đầu phiếu ──────────────
                              _varGroupSection(
                                icon: Icons.visibility_outlined,
                                color: AppTheme.primary,
                                title: s.payDisplaySection,
                                subtitle: s.payDisplaySectionHint,
                                vars: _displayVars,
                                onAdd: () => _openVarGroupDialog(_displayVars, s.payDisplaySection),
                                onEdit: (k, v) => _openVarGroupDialog(_displayVars, s.payDisplaySection, k, v),
                              ),
                            ],
                          ],
                        ),
                      ),
                      const SizedBox(height: 12),

                      // Gross
                      TextField(
                        controller: _grossCtrl, focusNode: _grossFocus, maxLines: 3,
                        decoration: InputDecoration(
                          labelText: '${s.formulaGross} (Gross)',
                          hintText: s.payGrossFormulaHint,
                          hintStyle: const TextStyle(fontSize: 12),
                          alignLabelWithHint: true,
                          border: OutlineInputBorder(borderSide: BorderSide(color: _errGross.isNotEmpty ? AppTheme.error : AppTheme.border)),
                        ),
                        style: const TextStyle(fontFamily: 'monospace', fontSize: 13),
                        onChanged: (_) => setState(() => _validated = false),
                      ),
                      if (_errGross.isNotEmpty)
                        Padding(padding: const EdgeInsets.only(top: 4),
                          child: Column(crossAxisAlignment: CrossAxisAlignment.start,
                            children: _errGross.map((e) => Text('⚠ $e', style: const TextStyle(color: AppTheme.error, fontSize: 12))).toList())),
                      const SizedBox(height: 12),

                      // Net
                      TextField(
                        controller: _netCtrl, focusNode: _netFocus, maxLines: 3,
                        decoration: InputDecoration(
                          labelText: '${s.formulaNet} (Net)',
                          hintText: s.payNetFormulaHint,
                          hintStyle: const TextStyle(fontSize: 12),
                          alignLabelWithHint: true,
                          border: OutlineInputBorder(borderSide: BorderSide(color: _errNet.isNotEmpty ? AppTheme.error : AppTheme.border)),
                        ),
                        style: const TextStyle(fontFamily: 'monospace', fontSize: 13),
                        onChanged: (_) => setState(() => _validated = false),
                      ),
                      if (_errNet.isNotEmpty)
                        Padding(padding: const EdgeInsets.only(top: 4),
                          child: Column(crossAxisAlignment: CrossAxisAlignment.start,
                            children: _errNet.map((e) => Text('⚠ $e', style: const TextStyle(color: AppTheme.error, fontSize: 12))).toList())),
                      if (_validated && _errGross.isEmpty && _errNet.isEmpty)
                        Padding(
                          padding: const EdgeInsets.only(top: 8),
                          child: Row(children: [
                            const Icon(Icons.check_circle, color: AppTheme.secondary, size: 16),
                            const SizedBox(width: 6),
                            Text(s.formulaValid, style: const TextStyle(color: AppTheme.secondary, fontSize: 13)),
                          ]),
                        ),
                    ],
                  ),
                ),
              ),
              const SizedBox(height: 16),
              Row(
                mainAxisAlignment: MainAxisAlignment.end,
                children: [
                  TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
                  const SizedBox(width: 8),
                  OutlinedButton.icon(
                    onPressed: _validating ? null : _validate,
                    icon: _validating
                        ? const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2))
                        : const Icon(Icons.check, size: 16),
                    label: Text(s.formulaValidate),
                  ),
                  const SizedBox(width: 8),
                  FilledButton(
                    onPressed: _saving ? null : _save,
                    child: _saving
                        ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
                        : Text(s.save),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }

  void _openPrivateVarDialog([String? existingName, String? existingExpr]) async {
    final nameCtrl = TextEditingController(text: existingName ?? '');
    final exprCtrl = TextEditingController(text: existingExpr ?? '');
    final result = await showDialog<MapEntry<String, String>>(
      context: context,
      builder: (_) => _PrivateVarDialog(
        nameCtrl: nameCtrl,
        exprCtrl: exprCtrl,
        isEdit: existingName != null,
        existingNames: _privateVars.keys.where((k) => k != existingName).toSet(),
        globalVars: _globalVars,
        systemVars: _systemVars,
      ),
    );
    if (result != null) {
      setState(() {
        if (existingName != null && existingName != result.key) {
          _privateVars.remove(existingName);
        }
        _privateVars[result.key] = result.value;
        _validated = false;
      });
    }
  }

  void _editPrivateVar(String name, String expr) {
    final s = AppLocalizations.of(context);
    showModalBottomSheet(
      context: context,
      builder: (sheetCtx) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(
              leading: const Icon(Icons.edit_outlined),
              title: Text(s.payEditNamed(name)),
              onTap: () { Navigator.pop(sheetCtx); _openPrivateVarDialog(name, expr); },
            ),
            ListTile(
              leading: const Icon(Icons.delete_outline, color: AppTheme.error),
              title: Text(s.payDeleteNamed(name), style: const TextStyle(color: AppTheme.error)),
              onTap: () async {
                Navigator.pop(sheetCtx);
                final ok = await showDialog<bool>(
                  context: context,
                  builder: (ctx) => AlertDialog(
                    content: Text(s.payVarDeleteConfirm(name)),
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
                if (ok == true) setState(() { _privateVars.remove(name); _validated = false; });
              },
            ),
          ],
        ),
      ),
    );
  }

  void _showCustomVarMenu(FormulaVariable v) {
    _openCustomVarDialog(v);
  }

  Widget _varGroupSection({
    required IconData icon,
    required Color color,
    required String title,
    required String subtitle,
    required Map<String, DeductionVarEntry> vars,
    required VoidCallback onAdd,
    required void Function(String, DeductionVarEntry) onEdit,
    void Function(String)? onInsert,
  }) {
    final s = AppLocalizations.of(context);
    final entries = vars.entries.toList();
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(children: [
          Icon(icon, size: 14, color: color),
          const SizedBox(width: 4),
          Text(title, style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700, color: color)),
          const Spacer(),
          InkWell(onTap: onAdd, child: Icon(Icons.add_circle_outline, size: 16, color: color)),
        ]),
        const SizedBox(height: 2),
        Text(subtitle, style: TextStyle(fontSize: 11, color: AppTheme.textSecondary, fontStyle: FontStyle.italic)),
        const SizedBox(height: 4),
        if (vars.isEmpty)
          Text(s.payNoItems, style: TextStyle(fontSize: 11, color: AppTheme.textSecondary, fontStyle: FontStyle.italic))
        else
          ReorderableListView(
            shrinkWrap: true,
            physics: const NeverScrollableScrollPhysics(),
            buildDefaultDragHandles: false,
            onReorder: (oldIdx, newIdx) {
              setState(() {
                if (newIdx > oldIdx) newIdx--;
                final item = entries.removeAt(oldIdx);
                entries.insert(newIdx, item);
                vars
                  ..clear()
                  ..addEntries(entries);
                _validated = false;
              });
            },
            children: [
              for (int i = 0; i < entries.length; i++)
                ListTile(
                  key: ValueKey(entries[i].key),
                  dense: true,
                  contentPadding: const EdgeInsets.symmetric(horizontal: 4),
                  minTileHeight: 36,
                  leading: ReorderableDragStartListener(
                    index: i,
                    child: Icon(Icons.drag_handle, size: 16, color: AppTheme.textMuted),
                  ),
                  title: Text(
                    entries[i].value.label.isNotEmpty ? entries[i].value.label : entries[i].key,
                    style: TextStyle(fontSize: 12, color: color, fontWeight: FontWeight.w500),
                  ),
                  subtitle: Text(
                    entries[i].key,
                    style: TextStyle(fontSize: 11, color: AppTheme.textSecondary, fontFamily: 'monospace'),
                  ),
                  trailing: Row(
                    mainAxisSize: MainAxisSize.min,
                    children: [
                      if (onInsert != null) ...[
                        InkWell(
                          onTap: () => onInsert(entries[i].key),
                          child: Icon(Icons.add_circle_outline, size: 16, color: color),
                        ),
                        const SizedBox(width: 8),
                      ],
                      InkWell(
                        onTap: () => onEdit(entries[i].key, entries[i].value),
                        child: Icon(Icons.edit_outlined, size: 16, color: AppTheme.textSecondary),
                      ),
                    ],
                  ),
                ),
            ],
          ),
      ],
    );
  }

  void _openVarGroupDialog(Map<String, DeductionVarEntry> target, String title,
      [String? existingKey, DeductionVarEntry? existing]) async {
    final keyCtrl = TextEditingController(text: existingKey ?? '');
    final labelCtrl = TextEditingController(text: existing?.label ?? '');
    final exprCtrl = TextEditingController(text: existing?.expression ?? '');
    final result = await showDialog<MapEntry<String, DeductionVarEntry>>(
      context: context,
      builder: (_) => _DeductionVarDialog(
        title: title,
        keyCtrl: keyCtrl,
        labelCtrl: labelCtrl,
        exprCtrl: exprCtrl,
        isEdit: existingKey != null,
        existingKeys: target.keys.where((k) => k != existingKey).toSet(),
        globalVars: _globalVars,
        systemVars: _systemVars,
      ),
    );
    if (result != null) {
      setState(() {
        if (result.key == '__delete__') {
          target.remove(existingKey);
        } else {
          if (existingKey != null && existingKey != result.key) target.remove(existingKey);
          target[result.key] = result.value;
        }
        _validated = false;
      });
    }
  }

  void _openDeductionDialog([String? existingKey, DeductionVarEntry? existing]) async {
    final keyCtrl = TextEditingController(text: existingKey ?? '');
    final labelCtrl = TextEditingController(text: existing?.label ?? '');
    final exprCtrl = TextEditingController(text: existing?.expression ?? '');
    final result = await showDialog<MapEntry<String, DeductionVarEntry>>(
      context: context,
      builder: (_) => _DeductionVarDialog(
        title: AppLocalizations.of(context).deductionSection,
        keyCtrl: keyCtrl,
        labelCtrl: labelCtrl,
        exprCtrl: exprCtrl,
        isEdit: existingKey != null,
        existingKeys: _deductionVars.keys.where((k) => k != existingKey).toSet(),
        globalVars: _globalVars,
        systemVars: _systemVars,
      ),
    );
    if (result != null) {
      setState(() {
        if (result.key == '__delete__') {
          _deductionVars.remove(existingKey);
        } else {
          if (existingKey != null && existingKey != result.key) {
            _deductionVars.remove(existingKey);
          }
          _deductionVars[result.key] = result.value;
        }
        _validated = false;
      });
    }
  }
}

// ─── Custom Variable Dialog ────────────────────────────────────────────────────
