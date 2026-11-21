part of 'employee_screen.dart';

class _SalaryHistoryDialog extends StatefulWidget {
  final Employee employee;
  const _SalaryHistoryDialog({required this.employee});

  @override
  State<_SalaryHistoryDialog> createState() => _SalaryHistoryDialogState();
}

class _SalaryHistoryDialogState extends State<_SalaryHistoryDialog>
    with SingleTickerProviderStateMixin {
  final _shRepo = SalaryHistoryRepository();
  final _payrollRepo = PayrollRepository();
  late final TabController _tab;

  bool _loadingSh = true;
  List<SalaryHistory> _shItems = [];
  String? _shError;

  bool _loadingPayroll = true;
  List<Payroll> _payrollItems = [];
  String? _payrollError;

  @override
  void initState() {
    super.initState();
    _tab = TabController(length: 2, vsync: this);
    _loadSh();
    _loadPayroll();
  }

  @override
  void dispose() {
    _tab.dispose();
    super.dispose();
  }

  Future<void> _loadSh() async {
    setState(() { _loadingSh = true; _shError = null; });
    try {
      final items = await _shRepo.getByEmployee(widget.employee.id);
      if (mounted) setState(() => _shItems = items);
    } catch (e) {
      if (mounted) setState(() => _shError = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loadingSh = false);
    }
  }

  Future<void> _loadPayroll() async {
    setState(() { _loadingPayroll = true; _payrollError = null; });
    try {
      final items = await _payrollRepo.getByEmployee(widget.employee.id);
      if (mounted) setState(() => _payrollItems = items);
    } catch (e) {
      if (mounted) setState(() => _payrollError = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loadingPayroll = false);
    }
  }

  void _openAdd() async {
    final created = await showDialog<SalaryHistory>(
      context: context,
      builder: (_) => _SalaryHistoryFormDialog(employeeId: widget.employee.id, repo: _shRepo),
    );
    if (created != null) _loadSh();
  }

  void _openEdit(SalaryHistory sh) async {
    final updated = await showDialog<SalaryHistory>(
      context: context,
      builder: (_) => _SalaryHistoryFormDialog(employeeId: widget.employee.id, repo: _shRepo, existing: sh),
    );
    if (updated != null) _loadSh();
  }

  Future<void> _delete(SalaryHistory sh) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        content: Text(s.empDeleteSalaryConfirm),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(onPressed: () => Navigator.pop(ctx, true), child: Text(s.delete)),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await _shRepo.delete(sh.id);
      _loadSh();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final currFmt = moneyNumberFormat();
    return Dialog(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 520, maxHeight: 600),
        child: Padding(
          padding: const EdgeInsets.all(20),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(
                '${s.salaryHistory} — ${widget.employee.fullName}',
                style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
              ),
              const SizedBox(height: 8),
              TabBar(
                controller: _tab,
                tabs: [
                  Tab(text: s.payrollMonthlyHistory),
                  Tab(text: s.salaryGradeHistory),
                ],
              ),
              const SizedBox(height: 8),
              Expanded(
                child: TabBarView(
                  controller: _tab,
                  children: [
                    _buildPayrollTab(s, currFmt),
                    _buildSalaryHistoryTab(s, currFmt),
                  ],
                ),
              ),
              const SizedBox(height: 8),
              TextButton(onPressed: () => Navigator.pop(context), child: Text(s.close)),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildPayrollTab(AppLocalizations s, NumberFormat currFmt) {
    if (_loadingPayroll) return const Center(child: CircularProgressIndicator());
    if (_payrollError != null) return Center(child: Text(_payrollError!, style: const TextStyle(color: AppTheme.error)));
    if (_payrollItems.isEmpty) return Center(child: Text(s.noResults));
    return ListView.separated(
      itemCount: _payrollItems.length,
      separatorBuilder: (_, __) => const Divider(height: 1),
      itemBuilder: (_, i) {
        final p = _payrollItems[i];
        final statusColor = p.status == PayrollStatus.paid
            ? Colors.green
            : p.status == PayrollStatus.approved
                ? Colors.blue
                : AppTheme.textMuted;
        return ListTile(
          dense: true,
          title: Text(
            s.adminStatsMonth(p.month, p.year),
            style: const TextStyle(fontWeight: FontWeight.w600),
          ),
          subtitle: Text(
            '${s.baseSalary}: ${currFmt.format(p.baseSalary)}${currencySuffix()}'
            '  •  ${s.netSalary}: ${currFmt.format(p.netSalary)}${currencySuffix()}',
          ),
          trailing: Container(
            padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
            decoration: BoxDecoration(
              color: statusColor.withValues(alpha: 0.12),
              borderRadius: BorderRadius.circular(12),
            ),
            child: Text(
              payrollStatusLabel(s, p.status),
              style: TextStyle(fontSize: 11, color: statusColor, fontWeight: FontWeight.w600),
            ),
          ),
        );
      },
    );
  }

  Widget _buildSalaryHistoryTab(AppLocalizations s, NumberFormat currFmt) {
    final dateFmt = DateFormat('dd/MM/yyyy');
    return Column(
      children: [
        Align(
          alignment: Alignment.centerRight,
          child: TextButton.icon(
            icon: const Icon(Icons.add, size: 16),
            label: Text(s.salaryHistoryAdd),
            onPressed: _openAdd,
          ),
        ),
        if (_shError != null)
          Text(_shError!, style: const TextStyle(color: AppTheme.error)),
        Expanded(
          child: _loadingSh
              ? const Center(child: CircularProgressIndicator())
              : _shItems.isEmpty
                  ? Center(child: Text(s.noResults))
                  : ListView.separated(
                      itemCount: _shItems.length,
                      separatorBuilder: (_, __) => const Divider(height: 1),
                      itemBuilder: (_, i) {
                        final sh = _shItems[i];
                        return ListTile(
                          dense: true,
                          title: Text(
                            '${currFmt.format(sh.baseSalary)}${currencySuffix()}',
                            style: const TextStyle(fontWeight: FontWeight.w700),
                          ),
                          subtitle: Text(
                            '${s.effectiveDate}: ${dateFmt.format(sh.effectiveDate)}'
                            '${sh.note != null ? '\n${sh.note}' : ''}',
                          ),
                          trailing: Row(
                            mainAxisSize: MainAxisSize.min,
                            children: [
                              IconButton(
                                icon: const Icon(Icons.edit_outlined, size: 16),
                                onPressed: () => _openEdit(sh),
                              ),
                              IconButton(
                                icon: const Icon(Icons.delete_outline, size: 16, color: AppTheme.error),
                                onPressed: () => _delete(sh),
                              ),
                            ],
                          ),
                        );
                      },
                    ),
        ),
      ],
    );
  }
}

class _SalaryHistoryFormDialog extends StatefulWidget {
  final int employeeId;
  final SalaryHistoryRepository repo;
  final SalaryHistory? existing;
  const _SalaryHistoryFormDialog({required this.employeeId, required this.repo, this.existing});

  @override
  State<_SalaryHistoryFormDialog> createState() => _SalaryHistoryFormDialogState();
}

class _SalaryHistoryFormDialogState extends State<_SalaryHistoryFormDialog> {
  late final TextEditingController _salaryCtrl;
  late final TextEditingController _noteCtrl;
  DateTime _effectiveDate = companyNow();
  bool _saving = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _salaryCtrl = TextEditingController(
        text: widget.existing != null ? widget.existing!.baseSalary.toStringAsFixed(0) : '');
    _noteCtrl = TextEditingController(text: widget.existing?.note ?? '');
    if (widget.existing != null) _effectiveDate = widget.existing!.effectiveDate;
  }

  @override
  void dispose() {
    _salaryCtrl.dispose();
    _noteCtrl.dispose();
    super.dispose();
  }

  Future<void> _pickDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _effectiveDate,
      firstDate: DateTime(2000),
      lastDate: DateTime(2100),
    );
    if (picked != null) setState(() => _effectiveDate = picked);
  }

  Future<void> _save() async {
    final salary = double.tryParse(_salaryCtrl.text.replaceAll(',', ''));
    if (salary == null || salary <= 0) {
      setState(() => _error = AppLocalizations.of(context).empSalaryMustBePositive);
      return;
    }
    setState(() { _saving = true; _error = null; });
    try {
      final SalaryHistory result;
      if (widget.existing != null) {
        result = await widget.repo.update(
          widget.existing!.id,
          baseSalary: salary,
          effectiveDate: _effectiveDate,
          note: _noteCtrl.text.trim().isEmpty ? null : _noteCtrl.text.trim(),
        );
      } else {
        result = await widget.repo.create(
          employeeId: widget.employeeId,
          baseSalary: salary,
          effectiveDate: _effectiveDate,
          note: _noteCtrl.text.trim().isEmpty ? null : _noteCtrl.text.trim(),
        );
      }
      if (mounted) Navigator.pop(context, result);
    } catch (e) {
      if (mounted) setState(() { _saving = false; _error = serverMsg(e); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final dateFmt = DateFormat('dd/MM/yyyy');
    return AlertDialog(
      title: Text(widget.existing != null ? s.edit : s.salaryHistoryAdd),
      content: SizedBox(
        width: 320,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (_error != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 13)),
              ),
            TextFormField(
              controller: _salaryCtrl,
              decoration: InputDecoration(labelText: s.baseSalary, suffixText: currencySuffix()),
              keyboardType: TextInputType.number,
            ),
            const SizedBox(height: 12),
            InkWell(
              onTap: _pickDate,
              child: InputDecorator(
                decoration: InputDecoration(labelText: s.effectiveDate),
                child: Text(dateFmt.format(_effectiveDate)),
              ),
            ),
            const SizedBox(height: 12),
            TextFormField(
              controller: _noteCtrl,
              decoration: InputDecoration(labelText: s.note),
              maxLines: 2,
            ),
          ],
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: _saving
              ? const SizedBox(width: 16, height: 16,
                  child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : Text(s.save),
        ),
      ],
    );
  }
}
