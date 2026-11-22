part of 'leaves_screen.dart';

class _LeaveTypeDialog extends StatefulWidget {
  const _LeaveTypeDialog({this.initial});
  final Map<String, dynamic>? initial;
  static Map<String, dynamic>? result;

  @override
  State<_LeaveTypeDialog> createState() => _LeaveTypeDialogState();
}

class _LeaveTypeDialogState extends State<_LeaveTypeDialog> {
  final _key = GlobalKey<FormState>();
  final _codeCtrl = TextEditingController();
  final _nameCtrl = TextEditingController();
  final _deductPerDayCtrl = TextEditingController(text: '1');
  final _descCtrl = TextEditingController();
  String _unit = 'DAY';
  bool _paid = true;
  bool _requiresBalance = true;
  bool _active = true;

  @override
  void initState() {
    super.initState();
    final i = widget.initial;
    if (i != null) {
      _codeCtrl.text = (i['code'] ?? '').toString();
      _nameCtrl.text = (i['name'] ?? '').toString();
      _deductPerDayCtrl.text = (i['deductPerDay'] ?? '1').toString();
      _descCtrl.text = (i['description'] ?? '').toString();
      _unit = (i['unit'] ?? 'DAY').toString();
      _paid = i['paid'] == true;
      _requiresBalance = (i['requiresBalance'] ?? _paid) == true;
      _active = i['active'] == true;
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(widget.initial == null ? s.leaveAddType : s.leaveEditType),
      content: SizedBox(
        width: 480,
        child: Form(
          key: _key,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextFormField(
                  controller: _codeCtrl,
                  decoration: InputDecoration(labelText: s.leaveTypeCode),
                  validator: (v) =>
                      (v ?? '').trim().isEmpty ? s.requiredField : null),
              const SizedBox(height: FormSpacing.field),
              TextFormField(
                  controller: _nameCtrl,
                  decoration: InputDecoration(labelText: s.leaveTypeName),
                  validator: (v) =>
                      (v ?? '').trim().isEmpty ? s.requiredField : null),
              const SizedBox(height: FormSpacing.field),
              DropdownButtonFormField<String>(
                initialValue: _unit,
                items: [
                  DropdownMenuItem(value: 'DAY', child: Text(s.unitDay)),
                  DropdownMenuItem(value: 'HOUR', child: Text(s.unitHour)),
                ],
                onChanged: (v) => setState(() => _unit = v ?? 'DAY'),
                decoration: InputDecoration(labelText: s.leaveUnit),
              ),
              if (_unit == 'DAY') ...[
                const SizedBox(height: FormSpacing.field),
                TextFormField(
                  controller: _deductPerDayCtrl,
                  keyboardType:
                      const TextInputType.numberWithOptions(decimal: true),
                  decoration: InputDecoration(labelText: s.leaveDeductPerDay),
                  validator: (v) => (double.tryParse(v ?? '') ?? 0) > 0
                      ? null
                      : s.leaveAmountGtZero,
                ),
              ],
              SwitchListTile(
                contentPadding: EdgeInsets.zero,
                title: Text(s.leavePaid),
                value: _paid,
                onChanged: (v) => setState(() => _paid = v),
              ),
              SwitchListTile(
                contentPadding: EdgeInsets.zero,
                title: Text(s.leaveRequiresBalance),
                subtitle: Text(s.leaveRequiresBalanceHint),
                value: _requiresBalance,
                onChanged: (v) => setState(() => _requiresBalance = v),
              ),
              SwitchListTile(
                contentPadding: EdgeInsets.zero,
                title: Text(s.activate),
                value: _active,
                onChanged: (v) => setState(() => _active = v),
              ),
              TextFormField(
                  controller: _descCtrl,
                  decoration: InputDecoration(labelText: s.descriptionLabel)),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
            onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: () {
            if (!_key.currentState!.validate()) return;
            _LeaveTypeDialog.result = {
              'code': _codeCtrl.text.trim(),
              'name': _nameCtrl.text.trim(),
              'unit': _unit,
              'deductPerDay': _unit == 'DAY'
                  ? double.parse(_deductPerDayCtrl.text.trim())
                  : 1,
              'paid': _paid,
              'requiresBalance': _requiresBalance,
              'active': _active,
              'description': _descCtrl.text.trim(),
            };
            Navigator.pop(context, true);
          },
          child: Text(s.save),
        ),
      ],
    );
  }
}

class _AccrualRuleDialog extends StatefulWidget {
  const _AccrualRuleDialog({
    required this.departments,
    this.initial,
  });
  final List<DepartmentFlat> departments;
  final Map<String, dynamic>? initial;
  static Map<String, dynamic>? result;

  @override
  State<_AccrualRuleDialog> createState() => _AccrualRuleDialogState();
}

class _AccrualRuleDialogState extends State<_AccrualRuleDialog> {
  final _key = GlobalKey<FormState>();
  final _nameCtrl = TextEditingController();
  final _grantDaysCtrl = TextEditingController();
  final _grantHoursCtrl = TextEditingController();
  final _dayCtrl = TextEditingController();
  final _monthCtrl = TextEditingController();
  final _tenureCtrl = TextEditingController();
  final _expireCtrl = TextEditingController();
  int? _departmentId;
  String _freq = 'MONTHLY';
  bool _active = true;
  DateTime? _validFrom;
  DateTime? _validTo;

  @override
  void initState() {
    super.initState();
    final i = widget.initial;
    if (i != null) {
      _nameCtrl.text = (i['name'] ?? '').toString();
      if (i['grantDays'] != null) _grantDaysCtrl.text = i['grantDays'].toString();
      if (i['grantHours'] != null) _grantHoursCtrl.text = i['grantHours'].toString();
      _dayCtrl.text = (i['dayOfMonth'] ?? '').toString();
      _monthCtrl.text = (i['monthOfYear'] ?? '').toString();
      _tenureCtrl.text = (i['minTenureYears'] ?? '').toString();
      _expireCtrl.text = (i['expireAfterDays'] ?? '').toString();
      _departmentId = i['departmentId'] as int?;
      _freq = (i['frequency'] ?? 'MONTHLY').toString();
      _active = i['active'] == true;
      _validFrom = _parseDate(i['validFrom']);
      _validTo = _parseDate(i['validTo']);
    }
  }

  DateTime? _parseDate(dynamic v) {
    if (v == null) return null;
    try {
      return DateTime.parse(v.toString());
    } catch (_) {
      return null;
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(widget.initial == null ? s.leaveAddRule : s.leaveEditRule),
      content: SizedBox(
        width: 560,
        child: Form(
          key: _key,
          child: SingleChildScrollView(
            child: Column(
              children: [
                TextFormField(
                    controller: _nameCtrl,
                    decoration: InputDecoration(labelText: s.leaveRuleName),
                    validator: (v) =>
                        (v ?? '').trim().isEmpty ? s.requiredField : null),
                const SizedBox(height: FormSpacing.field),
                DepartmentPickerField(
                  departments: widget.departments,
                  value: _departmentId,
                  onChanged: (v) => setState(() => _departmentId = v),
                  label: s.leaveApplyDepartment,
                  allowAll: true,
                  allLabel: s.leaveAllCompany,
                ),
                const SizedBox(height: FormSpacing.field),
                Row(children: [
                  Expanded(
                    child: TextFormField(
                      controller: _grantDaysCtrl,
                      keyboardType:
                          const TextInputType.numberWithOptions(decimal: true),
                      decoration: InputDecoration(
                          labelText: s.leaveGrantAmount,
                          suffixText: s.leaveUnitDay),
                      validator: (v) {
                        final days = double.tryParse(v ?? '');
                        final hours = double.tryParse(_grantHoursCtrl.text);
                        if ((days == null || days <= 0) &&
                            (hours == null || hours <= 0)) {
                          return s.leaveAmountGtZero;
                        }
                        return null;
                      },
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: TextFormField(
                      controller: _grantHoursCtrl,
                      keyboardType:
                          const TextInputType.numberWithOptions(decimal: true),
                      decoration: InputDecoration(
                          labelText: s.leaveGrantAmount,
                          suffixText: s.leaveUnitHour),
                    ),
                  ),
                ]),
                const SizedBox(height: FormSpacing.field),
                DropdownButtonFormField<String>(
                  initialValue: _freq,
                  items: [
                    DropdownMenuItem(value: 'MONTHLY', child: Text(s.freqMonthly)),
                    DropdownMenuItem(value: 'YEARLY', child: Text(s.freqYearly)),
                  ],
                  onChanged: (v) => setState(() => _freq = v ?? 'MONTHLY'),
                  decoration: InputDecoration(labelText: s.leaveFrequency),
                ),
                const SizedBox(height: FormSpacing.field),
                Row(children: [
                  Expanded(
                      child: TextFormField(
                          controller: _dayCtrl,
                          keyboardType: TextInputType.number,
                          decoration:
                              InputDecoration(labelText: s.leaveDayOfMonth))),
                  const SizedBox(width: 8),
                  if (_freq == 'YEARLY')
                    Expanded(
                        child: TextFormField(
                            controller: _monthCtrl,
                            keyboardType: TextInputType.number,
                            decoration: InputDecoration(
                                labelText: s.leaveMonthOfYear))),
                ]),
                const SizedBox(height: FormSpacing.field),
                TextFormField(
                    controller: _tenureCtrl,
                    keyboardType: TextInputType.number,
                    decoration: InputDecoration(labelText: s.leaveMinTenure)),
                const SizedBox(height: FormSpacing.field),
                TextFormField(
                    controller: _expireCtrl,
                    keyboardType: TextInputType.number,
                    decoration: InputDecoration(labelText: s.leaveExpireAfterDays)),
                const SizedBox(height: FormSpacing.field),
                Row(children: [
                  Expanded(
                    child: OutlinedButton(
                      onPressed: () async {
                        final p = await showDatePicker(
                          context: context,
                          initialDate: _validFrom ?? companyNow(),
                          firstDate: DateTime(2020),
                          lastDate: DateTime(2100),
                        );
                        if (p != null) setState(() => _validFrom = p);
                      },
                      child: Text(_validFrom == null
                          ? '${s.leaveValidFrom}: ${s.leaveUnlimited}'
                          : '${s.leaveValidFrom}: ${DateFormat('dd/MM/yyyy').format(_validFrom!)}'),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: OutlinedButton(
                      onPressed: () async {
                        final p = await showDatePicker(
                          context: context,
                          initialDate: _validTo ?? companyNow(),
                          firstDate: DateTime(2020),
                          lastDate: DateTime(2100),
                        );
                        if (p != null) setState(() => _validTo = p);
                      },
                      child: Text(_validTo == null
                          ? '${s.leaveValidTo}: ${s.leaveUnlimited}'
                          : '${s.leaveValidTo}: ${DateFormat('dd/MM/yyyy').format(_validTo!)}'),
                    ),
                  ),
                ]),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: Text(s.activate),
                  value: _active,
                  onChanged: (v) => setState(() => _active = v),
                ),
              ],
            ),
          ),
        ),
      ),
      actions: [
        TextButton(
            onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: () {
            if (!_key.currentState!.validate()) return;
            _AccrualRuleDialog.result = {
              'name': _nameCtrl.text.trim(),
              'departmentId': _departmentId,
              if (_grantDaysCtrl.text.trim().isNotEmpty)
                'grantDays': double.tryParse(_grantDaysCtrl.text.trim()),
              if (_grantHoursCtrl.text.trim().isNotEmpty)
                'grantHours': double.tryParse(_grantHoursCtrl.text.trim()),
              'frequency': _freq,
              if (_dayCtrl.text.trim().isNotEmpty)
                'dayOfMonth': int.tryParse(_dayCtrl.text.trim()),
              if (_freq == 'YEARLY' && _monthCtrl.text.trim().isNotEmpty)
                'monthOfYear': int.tryParse(_monthCtrl.text.trim()),
              if (_tenureCtrl.text.trim().isNotEmpty)
                'minTenureYears': int.tryParse(_tenureCtrl.text.trim()),
              if (_expireCtrl.text.trim().isNotEmpty)
                'expireAfterDays': int.tryParse(_expireCtrl.text.trim()),
              if (_validFrom != null)
                'validFrom': DateFormat('yyyy-MM-dd').format(_validFrom!),
              if (_validTo != null)
                'validTo': DateFormat('yyyy-MM-dd').format(_validTo!),
              'active': _active,
            };
            Navigator.pop(context, true);
          },
          child: Text(s.save),
        ),
      ],
    );
  }
}
