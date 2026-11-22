part of 'leaves_screen.dart';

class _CreateLeaveRequestDialog extends StatefulWidget {
  const _CreateLeaveRequestDialog({
    required this.types,
    required this.employees,
    required this.canPickEmployee,
  });
  final List<Map<String, dynamic>> types;
  final List<Employee> employees;
  final bool canPickEmployee;
  static Map<String, dynamic>? result;

  @override
  State<_CreateLeaveRequestDialog> createState() =>
      _CreateLeaveRequestDialogState();
}

class _CreateLeaveRequestDialogState extends State<_CreateLeaveRequestDialog> {
  final _key = GlobalKey<FormState>();
  int? _employeeId;
  int? _typeId;
  String _mode = 'DAY_RANGE';
  DateTime _fromDate = companyNow();
  DateTime _toDate = companyNow();
  TimeOfDay _fromTime = const TimeOfDay(hour: 8, minute: 0);
  TimeOfDay _toTime = const TimeOfDay(hour: 17, minute: 0);
  final _reasonCtrl = TextEditingController();

  String _resolveModeByType(int? typeId) {
    if (typeId == null) return 'DAY_RANGE';
    final type = widget.types.cast<Map<String, dynamic>?>().firstWhere(
          (e) => e?['id'] == typeId,
          orElse: () => null,
        );
    final unit = (type?['unit'] ?? 'DAY').toString();
    return unit == 'HOUR' ? 'HOUR_RANGE' : 'DAY_RANGE';
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.leaveCreateRequest),
      content: SizedBox(
        width: 520,
        child: Form(
          key: _key,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                if (widget.canPickEmployee) ...[
                  DropdownButtonFormField<int>(
                    initialValue: _employeeId,
                    isExpanded: true,
                    items: widget.employees
                        .map((e) => DropdownMenuItem<int>(
                              value: e.id,
                              child: Text('${e.employeeCode} - ${e.fullName}',
                                  overflow: TextOverflow.ellipsis),
                            ))
                        .toList(),
                    onChanged: (v) => setState(() => _employeeId = v),
                    decoration: InputDecoration(labelText: s.employee),
                    validator: (v) => v == null ? s.requiredField : null,
                  ),
                  const SizedBox(height: FormSpacing.field),
                ],
                DropdownButtonFormField<int>(
                  initialValue: _typeId,
                  isExpanded: true,
                  items: widget.types
                      .map((t) => DropdownMenuItem<int>(
                            value: t['id'] as int,
                            child: Text('${t['name']} (${t['code']})',
                                overflow: TextOverflow.ellipsis),
                          ))
                      .toList(),
                  onChanged: (v) => setState(() {
                    _typeId = v;
                    _mode = _resolveModeByType(v);
                  }),
                  decoration: InputDecoration(labelText: s.leaveTypeLabel),
                  validator: (v) => v == null ? s.requiredField : null,
                ),
                const SizedBox(height: FormSpacing.field),
                InputDecorator(
                  decoration: InputDecoration(labelText: s.leaveRequestMode),
                  child: Text(
                      _mode == 'HOUR_RANGE' ? s.leaveByHour : s.leaveByDay,
                      style: Theme.of(context).textTheme.bodyLarge),
                ),
                const SizedBox(height: FormSpacing.field),
                Row(children: [
                  Expanded(
                    child: OutlinedButton(
                      onPressed: () async {
                        final p = await showDatePicker(
                          context: context,
                          initialDate: _fromDate,
                          firstDate: DateTime(2020),
                          lastDate: DateTime(2100),
                        );
                        if (p != null) setState(() => _fromDate = p);
                      },
                      child: Text(
                          '${s.fromDate}: ${DateFormat('dd/MM/yyyy').format(_fromDate)}'),
                    ),
                  ),
                  const SizedBox(width: 8),
                  Expanded(
                    child: OutlinedButton(
                      onPressed: () async {
                        final p = await showDatePicker(
                          context: context,
                          initialDate: _toDate,
                          firstDate: DateTime(2020),
                          lastDate: DateTime(2100),
                        );
                        if (p != null) setState(() => _toDate = p);
                      },
                      child: Text(
                          '${s.toDate}: ${DateFormat('dd/MM/yyyy').format(_toDate)}'),
                    ),
                  ),
                ]),
                if (_mode == 'HOUR_RANGE') ...[
                  const SizedBox(height: FormSpacing.field),
                  Row(children: [
                    Expanded(
                      child: OutlinedButton(
                        onPressed: () async {
                          final p = await showTimePicker(
                              context: context, initialTime: _fromTime);
                          if (p != null) setState(() => _fromTime = p);
                        },
                        child: Text('${s.leaveFromTime}: ${_fromTime.format(context)}'),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: OutlinedButton(
                        onPressed: () async {
                          final p = await showTimePicker(
                              context: context, initialTime: _toTime);
                          if (p != null) setState(() => _toTime = p);
                        },
                        child: Text('${s.leaveToTime}: ${_toTime.format(context)}'),
                      ),
                    ),
                  ]),
                ],
                const SizedBox(height: FormSpacing.field),
                TextFormField(
                  controller: _reasonCtrl,
                  decoration: InputDecoration(labelText: s.reason),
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
            _CreateLeaveRequestDialog.result = {
              if (widget.canPickEmployee && _employeeId != null)
                'employeeId': _employeeId,
              'leaveTypeId': _typeId,
              'mode': _mode,
              'fromDate': DateFormat('yyyy-MM-dd').format(_fromDate),
              'toDate': DateFormat('yyyy-MM-dd').format(_toDate),
              if (_mode == 'HOUR_RANGE')
                'fromTime':
                    '${_fromTime.hour.toString().padLeft(2, '0')}:${_fromTime.minute.toString().padLeft(2, '0')}:00',
              if (_mode == 'HOUR_RANGE')
                'toTime':
                    '${_toTime.hour.toString().padLeft(2, '0')}:${_toTime.minute.toString().padLeft(2, '0')}:00',
              'reason': _reasonCtrl.text.trim(),
            };
            Navigator.pop(context, true);
          },
          child: Text(s.create),
        ),
      ],
    );
  }
}
