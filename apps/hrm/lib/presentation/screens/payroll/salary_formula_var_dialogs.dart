part of 'salary_formula_tab.dart';

class _CustomVarResult {
  final bool deleted;
  const _CustomVarResult({this.deleted = false});
}

class _CustomVarDialog extends StatefulWidget {
  final FormulaVariableRepository repo;
  final FormulaVariable? existing;

  const _CustomVarDialog({required this.repo, this.existing});

  @override
  State<_CustomVarDialog> createState() => _CustomVarDialogState();
}

class _CustomVarDialogState extends State<_CustomVarDialog> {
  final _nameCtrl = TextEditingController();
  final _labelCtrl = TextEditingController();
  final _exprCtrl = TextEditingController();
  final _exprFocus = FocusNode();
  TextSelection _exprLastSel = const TextSelection.collapsed(offset: 0);
  bool _saving = false;
  bool _validating = false;
  bool _validated = false;
  String? _error;
  List<String> _errors = [];
  List<FormulaVariable> _globalVars = [];
  List<AllVariable> _systemVars = [];

  @override
  void initState() {
    super.initState();
    final e = widget.existing;
    if (e != null) {
      _nameCtrl.text = e.name;
      _labelCtrl.text = e.label;
      _exprCtrl.text = e.expression;
    }
    _exprFocus.addListener(() {
      if (!_exprFocus.hasFocus) _exprLastSel = _exprCtrl.selection;
    });
    _loadGlobals();
  }

  Future<void> _loadGlobals() async {
    try {
      final results = await Future.wait([
        widget.repo.getAll(),
        widget.repo.getAllVariables(),
      ]);
      if (mounted) {
        setState(() {
        _globalVars = (results[0] as List<FormulaVariable>)
            .where((v) => v.name != widget.existing?.name)
            .toList();
        _systemVars = (results[1] as List<AllVariable>)
            .where((v) => v.scope == VariableScope.system)
            .toList();
      });
      }
    } catch (_) {}
  }

  @override
  void dispose() {
    _nameCtrl.dispose();
    _labelCtrl.dispose();
    _exprCtrl.dispose();
    _exprFocus.dispose();
    super.dispose();
  }

  void _insertVar(String varName) {
    final text = _exprCtrl.text;
    final sel = _exprCtrl.selection.isValid ? _exprCtrl.selection : _exprLastSel;
    final start = sel.start.clamp(0, text.length);
    final end = sel.end.clamp(start, text.length);
    final insert = ' $varName ';
    _exprCtrl.value = TextEditingValue(
      text: text.substring(0, start) + insert + text.substring(end),
      selection: TextSelection.collapsed(offset: start + insert.length),
    );
    setState(() => _validated = false);
  }

  Future<void> _validate() async {
    final name = _nameCtrl.text.trim().toUpperCase();
    final expr = _exprCtrl.text.trim();
    if (name.isEmpty || expr.isEmpty) {
      setState(() => _error = AppLocalizations.of(context).payFillAllFields);
      return;
    }
    setState(() { _validating = true; _errors = []; _validated = false; _error = null; });
    try {
      final result = await widget.repo.validate(name, expr);
      if (mounted) setState(() { _errors = result.errors; _validated = result.valid; });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _validating = false);
    }
  }

  Future<void> _save() async {
    if (!_validated) { await _validate(); if (!_validated) return; }
    final name = _nameCtrl.text.trim().toUpperCase();
    final label = _labelCtrl.text.trim().isEmpty ? name : _labelCtrl.text.trim();
    final expr = _exprCtrl.text.trim();
    setState(() { _saving = true; _error = null; });
    try {
      if (widget.existing == null) {
        await widget.repo.create(name: name, label: label, expression: expr);
      } else {
        await widget.repo.update(widget.existing!.id, name: name, label: label, expression: expr);
      }
      if (mounted) Navigator.pop(context, const _CustomVarResult());
    } catch (e) {
      if (mounted) setState(() { _saving = false; _error = serverMsg(e); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isEdit = widget.existing != null;
    return AlertDialog(
      title: Text(isEdit ? s.payCustomVarEditTitle : s.payCustomVarAddTitle),
      content: SizedBox(
        width: 400,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (_error != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 13)),
              ),
            TextFormField(
              controller: _nameCtrl,
              decoration: InputDecoration(
                labelText: s.varNameLabel,
                hintText: s.varNameHint,
              ),
              textCapitalization: TextCapitalization.characters,
              onChanged: (_) => setState(() => _validated = false),
            ),
            const SizedBox(height: FormSpacing.field),
            TextFormField(
              controller: _labelCtrl,
              decoration: InputDecoration(labelText: s.varDescLabel),
            ),
            const SizedBox(height: 10),
            // Chip palette biến hệ thống
            Container(
              padding: const EdgeInsets.all(8),
              decoration: BoxDecoration(
                color: AppTheme.border.withValues(alpha: 0.3),
                borderRadius: BorderRadius.circular(8),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(s.varChipInsertHint,
                      style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                  const SizedBox(height: 6),
                  ...buildSystemVarChips(s, _systemVars, _insertVar, compact: true),
                  ...buildGroupedGlobalChips(s, _globalVars, _insertVar),
                ],
              ),
            ),
            const SizedBox(height: FormSpacing.field),
            TextFormField(
              controller: _exprCtrl,
              focusNode: _exprFocus,
              decoration: InputDecoration(
                labelText: s.varExprLabel,
                hintText: s.varExprHint,
                hintStyle: const TextStyle(fontSize: 12),
                border: OutlineInputBorder(
                  borderSide: BorderSide(
                      color: _errors.isNotEmpty ? AppTheme.error : AppTheme.border),
                ),
              ),
              style: const TextStyle(fontFamily: 'monospace', fontSize: 13),
              maxLines: 2,
              onChanged: (_) => setState(() => _validated = false),
            ),
            if (_errors.isNotEmpty)
              Padding(
                padding: const EdgeInsets.only(top: 4),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: _errors
                      .map((e) => Text('⚠ $e',
                          style: const TextStyle(color: AppTheme.error, fontSize: 12)))
                      .toList(),
                ),
              ),
            if (_validated && _errors.isEmpty)
              Padding(
                padding: const EdgeInsets.only(top: 6),
                child: Row(children: [
                  const Icon(Icons.check_circle, color: AppTheme.secondary, size: 16),
                  const SizedBox(width: 6),
                  Text(s.varExprValid,
                      style: const TextStyle(color: AppTheme.secondary, fontSize: 13)),
                ]),
              ),
          ],
        ),
      ),
      actionsAlignment: MainAxisAlignment.spaceBetween,
      actions: [
        if (isEdit)
          Padding(
            padding: const EdgeInsets.only(left: 8),
            child: TextButton.icon(
              onPressed: () async {
                final ok = await showDialog<bool>(
                  context: context,
                  builder: (ctx) => AlertDialog(
                    content: Text(s.payVarDeleteConfirm(widget.existing!.name)),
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
                if (ok == true && context.mounted) {
                  Navigator.pop(context, const _CustomVarResult(deleted: true));
                }
              },
              icon: const Icon(Icons.delete_outline, size: 16, color: AppTheme.error),
              label: Text(s.delete, style: const TextStyle(color: AppTheme.error)),
            ),
          )
        else
          const SizedBox.shrink(),
        Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
            OutlinedButton.icon(
              onPressed: _validating ? null : _validate,
              icon: _validating
                  ? const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2))
                  : const Icon(Icons.check, size: 16),
              label: Text(s.formulaValidate),
            ),
            FilledButton(
              onPressed: _saving ? null : _save,
              child: _saving
                  ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
                  : Text(s.save),
            ),
          ],
        ),
      ],
    );
  }
}

// ─── Deduction Var Dialog ─────────────────────────────────────────────────────

class _DeductionVarDialog extends StatefulWidget {
  final String title;
  final TextEditingController keyCtrl;
  final TextEditingController labelCtrl;
  final TextEditingController exprCtrl;
  final bool isEdit;
  final Set<String> existingKeys;
  final List<FormulaVariable> globalVars;
  final List<AllVariable> systemVars;

  const _DeductionVarDialog({
    required this.title,
    required this.keyCtrl,
    required this.labelCtrl,
    required this.exprCtrl,
    required this.isEdit,
    required this.existingKeys,
    this.globalVars = const [],
    this.systemVars = const [],
  });

  @override
  State<_DeductionVarDialog> createState() => _DeductionVarDialogState();
}

class _DeductionVarDialogState extends State<_DeductionVarDialog> {
  final _exprFocus = FocusNode();
  TextSelection _exprLastSel = const TextSelection.collapsed(offset: 0);
  String? _error;

  @override
  void initState() {
    super.initState();
    _exprFocus.addListener(() {
      if (!_exprFocus.hasFocus) _exprLastSel = widget.exprCtrl.selection;
    });
  }

  @override
  void dispose() {
    _exprFocus.dispose();
    super.dispose();
  }

  void _insertVar(String varName) {
    final ctrl = widget.exprCtrl;
    final text = ctrl.text;
    final sel = ctrl.selection.isValid ? ctrl.selection : _exprLastSel;
    final start = sel.start.clamp(0, text.length);
    final end = sel.end.clamp(start, text.length);
    final insert = ' $varName ';
    ctrl.value = TextEditingValue(
      text: text.substring(0, start) + insert + text.substring(end),
      selection: TextSelection.collapsed(offset: start + insert.length),
    );
    setState(() => _error = null);
  }

  void _submit() {
    final key = widget.keyCtrl.text.trim().toUpperCase();
    final label = widget.labelCtrl.text.trim();
    final expr = widget.exprCtrl.text.trim();
    final s = AppLocalizations.of(context);
    if (key.isEmpty) { setState(() => _error = s.payVarNameRequired); return; }
    if (!RegExp(r'^[A-Z][A-Z0-9_]{0,49}$').hasMatch(key)) {
      setState(() => _error = s.payVarNameFormatError);
      return;
    }
    if (widget.existingKeys.contains(key)) {
      setState(() => _error = s.payVarNameExists(key));
      return;
    }
    if (expr.isEmpty) { setState(() => _error = s.payExprRequired); return; }
    Navigator.pop(context, MapEntry(key, DeductionVarEntry(
      label: label.isEmpty ? key : label,
      expression: expr,
    )));
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(widget.isEdit ? s.payEditItemTitle(widget.title.toLowerCase()) : s.payAddItemTitle(widget.title.toLowerCase())),
      content: SizedBox(
        width: 380,
        child: SingleChildScrollView(
          child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (_error != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 13)),
              ),
            TextFormField(
              controller: widget.keyCtrl,
              decoration: InputDecoration(
                labelText: s.varNameLabel,
                hintText: s.payDeductionKeyHint,
              ),
              textCapitalization: TextCapitalization.characters,
              onChanged: (_) => setState(() => _error = null),
            ),
            const SizedBox(height: FormSpacing.field),
            TextFormField(
              controller: widget.labelCtrl,
              decoration: InputDecoration(
                labelText: s.payPayslipLabel,
                hintText: s.payPayslipLabelHint,
              ),
            ),
            const SizedBox(height: 10),
            Container(
              padding: const EdgeInsets.all(8),
              decoration: BoxDecoration(
                color: AppTheme.border.withValues(alpha: 0.3),
                borderRadius: BorderRadius.circular(8),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(s.varChipInsertHint,
                      style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                  const SizedBox(height: 6),
                  ...buildSystemVarChips(s, widget.systemVars, _insertVar, compact: true),
                  ...buildGroupedGlobalChips(s, widget.globalVars, _insertVar),
                ],
              ),
            ),
            const SizedBox(height: FormSpacing.field),
            TextFormField(
              controller: widget.exprCtrl,
              focusNode: _exprFocus,
              decoration: InputDecoration(
                labelText: s.payAmountExprLabel,
                hintText: s.payAmountExprHint,
                hintStyle: const TextStyle(fontSize: 12),
              ),
              style: const TextStyle(fontFamily: 'monospace', fontSize: 13),
              maxLines: 2,
              onChanged: (_) => setState(() => _error = null),
            ),
          ],
        ),
        ),
      ),
      actionsAlignment: MainAxisAlignment.spaceBetween,
      actions: [
        if (widget.isEdit)
          Padding(
            padding: const EdgeInsets.only(left: 8),
            child: TextButton.icon(
              onPressed: () async {
                final ok = await showDialog<bool>(
                  context: context,
                  builder: (ctx) => AlertDialog(
                    content: Text(s.payDeductionDeleteConfirm(widget.keyCtrl.text)),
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
                if (ok == true && context.mounted) Navigator.pop(context, const MapEntry('__delete__', DeductionVarEntry(label: '', expression: '')));
              },
              icon: const Icon(Icons.delete_outline, size: 16, color: AppTheme.error),
              label: Text(s.delete, style: const TextStyle(color: AppTheme.error)),
            ),
          )
        else
          const SizedBox.shrink(),
        Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
            FilledButton(
              style: FilledButton.styleFrom(backgroundColor: AppTheme.error),
              onPressed: _submit,
              child: Text(widget.isEdit ? s.payUpdateAction : s.add),
            ),
          ],
        ),
      ],
    );
  }
}

// ─── Shared helper: system var chips từ BE (thay thế hardcode buildVarGroups) ──

class _PrivateVarDialog extends StatefulWidget {
  final TextEditingController nameCtrl;
  final TextEditingController exprCtrl;
  final bool isEdit;
  final Set<String> existingNames;
  final List<FormulaVariable> globalVars;
  final List<AllVariable> systemVars;

  const _PrivateVarDialog({
    required this.nameCtrl,
    required this.exprCtrl,
    required this.isEdit,
    required this.existingNames,
    this.globalVars = const [],
    this.systemVars = const [],
  });

  @override
  State<_PrivateVarDialog> createState() => _PrivateVarDialogState();
}

class _PrivateVarDialogState extends State<_PrivateVarDialog> {
  final _exprFocus = FocusNode();
  TextSelection _exprLastSel = const TextSelection.collapsed(offset: 0);
  String? _error;

  @override
  void initState() {
    super.initState();
    _exprFocus.addListener(() {
      if (!_exprFocus.hasFocus) _exprLastSel = widget.exprCtrl.selection;
    });
  }

  @override
  void dispose() {
    _exprFocus.dispose();
    super.dispose();
  }

  void _insertVar(String varName) {
    final ctrl = widget.exprCtrl;
    final text = ctrl.text;
    final sel = ctrl.selection.isValid ? ctrl.selection : _exprLastSel;
    final start = sel.start.clamp(0, text.length);
    final end = sel.end.clamp(start, text.length);
    final insert = ' $varName ';
    ctrl.value = TextEditingValue(
      text: text.substring(0, start) + insert + text.substring(end),
      selection: TextSelection.collapsed(offset: start + insert.length),
    );
  }

  void _submit() {
    final name = widget.nameCtrl.text.trim().toUpperCase();
    final expr = widget.exprCtrl.text.trim();
    final s = AppLocalizations.of(context);
    if (name.isEmpty) {
      setState(() => _error = s.payVarNameRequired);
      return;
    }
    if (!RegExp(r'^[A-Z][A-Z0-9_]*$').hasMatch(name)) {
      setState(() => _error = s.payNameFormatError);
      return;
    }
    if (widget.existingNames.contains(name)) {
      setState(() => _error = s.payVarNameExistsPlain);
      return;
    }
    if (expr.isEmpty) {
      setState(() => _error = s.payExprRequired);
      return;
    }
    Navigator.pop(context, MapEntry(name, expr));
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(widget.isEdit ? s.varEditPrivate : s.varAddPrivate),
      content: SizedBox(
        width: 420,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (_error != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 13)),
              ),
            TextFormField(
              controller: widget.nameCtrl,
              enabled: !widget.isEdit,
              decoration: InputDecoration(
                labelText: s.varNameLabel,
                hintText: s.payPrivateVarNameHint,
              ),
              textCapitalization: TextCapitalization.characters,
              onChanged: (_) => setState(() => _error = null),
            ),
            const SizedBox(height: 10),
            // Chip palette
            Container(
              padding: const EdgeInsets.all(8),
              decoration: BoxDecoration(
                color: AppTheme.border.withValues(alpha: 0.3),
                borderRadius: BorderRadius.circular(8),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(s.varChipInsertHint,
                      style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                  const SizedBox(height: 6),
                  ...buildSystemVarChips(s, widget.systemVars, _insertVar, compact: true),
                  ...buildGroupedGlobalChips(s, widget.globalVars, _insertVar),
                ],
              ),
            ),
            const SizedBox(height: FormSpacing.field),
            TextFormField(
              controller: widget.exprCtrl,
              focusNode: _exprFocus,
              decoration: InputDecoration(
                labelText: s.varExprLabel,
                hintText: s.payPrivateVarExprHint,
              ),
              style: const TextStyle(fontFamily: 'monospace', fontSize: 13),
              maxLines: 2,
              onChanged: (_) => setState(() => _error = null),
            ),
          ],
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(onPressed: _submit, child: Text(s.add)),
      ],
    );
  }
}
