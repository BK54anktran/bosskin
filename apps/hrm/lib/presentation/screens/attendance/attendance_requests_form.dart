part of 'attendance_requests_screen.dart';

class _CreateRequestDialog extends StatefulWidget {
  final bool otEnabled;
  const _CreateRequestDialog({this.otEnabled = true});

  @override
  State<_CreateRequestDialog> createState() => _CreateRequestDialogState();
}

class _CreateRequestDialogState extends State<_CreateRequestDialog> {
  final _repo = AttendanceRepository();
  final _formKey = GlobalKey<FormState>();
  final _noteCtrl = TextEditingController();
  final _checkInCtrl = TextEditingController();
  final _checkOutCtrl = TextEditingController();
  final _otCtrl = TextEditingController();
  final _otFromCtrl = TextEditingController();
  final _otToCtrl = TextEditingController();

  DateTime _requestDate = companyNow();
  String _type = 'CHECK_IN_OUT';
  String _extraPeriod = 'DAY';
  int? _shiftAssignmentId;
  SelfTodayAttendance? _requestDayInfo;
  bool _loadingRequestDayInfo = false;
  bool _submitting = false;

  @override
  void initState() {
    super.initState();
    _loadRequestDayInfo();
  }

  @override
  void dispose() {
    _noteCtrl.dispose();
    _checkInCtrl.dispose();
    _checkOutCtrl.dispose();
    _otCtrl.dispose();
    _otFromCtrl.dispose();
    _otToCtrl.dispose();
    super.dispose();
  }

  Future<void> _pickDate() async {
    final picked = await showDatePicker(
      context: context,
      initialDate: _requestDate,
      firstDate: DateTime(2020),
      lastDate: DateTime(2100),
    );
    if (picked == null) return;
    setState(() {
      _requestDate = picked;
      _requestDayInfo = null;
      _loadingRequestDayInfo = true;
      _shiftAssignmentId = null;
    });
    await _loadRequestDayInfo();
  }

  Future<void> _loadRequestDayInfo() async {
    try {
      final info = await _repo.getSelfToday(date: _requestDate);
      if (!mounted) return;
      setState(() {
        _requestDayInfo = info;
        final shifts = info.shifts;
        if (shifts.isNotEmpty) {
          final ids = shifts.map((s) => s.id).whereType<int>().toList();
          if (ids.isNotEmpty) {
            _shiftAssignmentId ??= ids.first;
            if (!ids.contains(_shiftAssignmentId)) {
              _shiftAssignmentId = ids.first;
            }
          }
        } else {
          _shiftAssignmentId = null;
        }
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _requestDayInfo = null;
        _shiftAssignmentId = null;
      });
    } finally {
      if (mounted) setState(() => _loadingRequestDayInfo = false);
    }
  }

  Future<void> _pickTime(TextEditingController ctrl) async {
    final now = companyNow();
    final picked = await showTimePicker(
      context: context,
      initialTime: TimeOfDay.fromDateTime(now),
    );
    if (picked == null) return;
    ctrl.text = _formatTimeOfDay(picked);
    setState(() {});
  }

  Future<void> _showDayInfo() async {
    final s = AppLocalizations.of(context);
    final info = _requestDayInfo;
    final dateLabel = DateFormat(
            'EEEE, dd/MM/yyyy', Localizations.localeOf(context).toLanguageTag())
        .format(_requestDate);
    await showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(s.dayShifts),
        content: SizedBox(
          width: 360,
          child: _loadingRequestDayInfo
              ? const Padding(
                  padding: EdgeInsets.symmetric(vertical: 12),
                  child: LinearProgressIndicator(minHeight: 2),
                )
              : Column(
                  mainAxisSize: MainAxisSize.min,
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      dateLabel,
                      style: const TextStyle(
                        fontWeight: FontWeight.w700,
                        color: AppTheme.primary,
                      ),
                    ),
                    const SizedBox(height: FormSpacing.field),
                    if (info?.shift != null) ...[
                      Text(
                        info!.shift!.name,
                        style: const TextStyle(
                          fontWeight: FontWeight.w700,
                          fontSize: 16,
                        ),
                      ),
                      const SizedBox(height: FormSpacing.field),
                      Text('${info.shift!.startTime} - ${info.shift!.endTime}'),
                      const SizedBox(height: FormSpacing.field),
                      Text(
                          '${s.checkInTime}: ${info.shift!.checkInFrom} - ${info.shift!.checkInTo}'),
                      Text(
                          '${s.checkOutTime}: ${info.shift!.checkOutFrom} - ${info.shift!.checkOutTo}'),
                    ] else ...[
                      Text(
                        attendanceMessage(s, info?.message),
                        style: TextStyle(color: AppTheme.textSecondary),
                      ),
                    ],
                  ],
                ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: Text(s.close),
          ),
        ],
      ),
    );
  }

  Future<bool> _submit() async {
    final s = AppLocalizations.of(context);
    for (final c in [_checkInCtrl, _checkOutCtrl, _otFromCtrl, _otToCtrl]) {
      c.text = normalizeTimeInput(c.text);
    }
    if (!(_formKey.currentState?.validate() ?? false)) return false;
    final shifts = _requestDayInfo?.shifts ?? const [];
    final effectiveShiftId = shifts.length > 1
        ? (_shiftAssignmentId ?? shifts.first.id)
        : _shiftAssignmentId;
    if (shifts.length > 1 && effectiveShiftId == null) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(s.pleaseChooseShift),
          backgroundColor: AppTheme.error,
        ),
      );
      return false;
    }
    setState(() => _submitting = true);
    try {
      await _repo.createRequest(
        date: _requestDate,
        type: _type,
        shiftAssignmentId: effectiveShiftId,
        requestedCheckIn: _type == 'CHECK_IN_OUT' && _checkInCtrl.text.trim().isNotEmpty ? _checkInCtrl.text.trim() : null,
        requestedCheckOut: _type == 'CHECK_IN_OUT' && _checkOutCtrl.text.trim().isNotEmpty ? _checkOutCtrl.text.trim() : null,
        requestedOvertimeMinutes: _type == 'EXTRA' ? _parseDurationMinutes(_otCtrl.text.trim(), s) : null,
        requestedOvertimePeriod: _type == 'EXTRA' ? _extraPeriod : null,
        requestedOvertimeFrom: _type == 'OT' ? _otFromCtrl.text.trim() : null,
        requestedOvertimeTo: _type == 'OT' ? _otToCtrl.text.trim() : null,
        note: _noteCtrl.text.trim().isEmpty ? null : _noteCtrl.text.trim(),
      );
      if (!mounted) return false;
      Navigator.of(context).pop(true);
      return true;
    } catch (e) {
      if (!mounted) return false;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(serverMsg(e)),
          backgroundColor: AppTheme.error,
        ),
      );
      return false;
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  void _onTypeChanged(String v) {
    setState(() {
      _type = v;
      if (v != 'CHECK_IN_OUT') {
        _checkInCtrl.clear();
        _checkOutCtrl.clear();
      }
      if (v != 'EXTRA') {
        _otCtrl.clear();
        _extraPeriod = 'DAY';
      }
      if (v != 'OT') {
        _otFromCtrl.clear();
        _otToCtrl.clear();
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Dialog(
      insetPadding: const EdgeInsets.all(20),
      child: ConstrainedBox(
        constraints: BoxConstraints(
          maxWidth: 780,
          maxHeight: MediaQuery.of(context).size.height * 0.9,
        ),
        child: SingleChildScrollView(
          child: _RequestForm(
            formKey: _formKey,
            requestDate: _requestDate,
            dayInfo: _requestDayInfo,
            loadingDayInfo: _loadingRequestDayInfo,
            type: _type,
            otEnabled: widget.otEnabled,
            extraPeriod: _extraPeriod,
            shiftAssignmentId: _shiftAssignmentId,
            checkInCtrl: _checkInCtrl,
            checkOutCtrl: _checkOutCtrl,
            otCtrl: _otCtrl,
            otFromCtrl: _otFromCtrl,
            otToCtrl: _otToCtrl,
            noteCtrl: _noteCtrl,
            submitting: _submitting,
            onPickDate: _pickDate,
            onPickTime: _pickTime,
            onTypeChanged: _onTypeChanged,
            onShiftChanged: (v) => setState(() => _shiftAssignmentId = v),
            onExtraPeriodChanged: (v) {
              if (v == null) return;
              setState(() => _extraPeriod = v);
            },
            onSubmit: _submit,
          ),
        ),
      ),
    );
  }
}

class _RequestForm extends StatelessWidget {
  final GlobalKey<FormState> formKey;
  final DateTime requestDate;
  final SelfTodayAttendance? dayInfo;
  final bool loadingDayInfo;
  final String type;
  final bool otEnabled;
  final String extraPeriod;
  final int? shiftAssignmentId;
  final TextEditingController checkInCtrl;
  final TextEditingController checkOutCtrl;
  final TextEditingController otCtrl;
  final TextEditingController otFromCtrl;
  final TextEditingController otToCtrl;
  final TextEditingController noteCtrl;
  final bool submitting;
  final VoidCallback onPickDate;
  final Future<void> Function(TextEditingController) onPickTime;
  final ValueChanged<String> onTypeChanged;
  final ValueChanged<int?> onShiftChanged;
  final ValueChanged<String?> onExtraPeriodChanged;
  final VoidCallback onSubmit;

  const _RequestForm({
    required this.formKey,
    required this.requestDate,
    required this.dayInfo,
    required this.loadingDayInfo,
    required this.type,
    this.otEnabled = true,
    required this.extraPeriod,
    required this.shiftAssignmentId,
    required this.checkInCtrl,
    required this.checkOutCtrl,
    required this.otCtrl,
    required this.otFromCtrl,
    required this.otToCtrl,
    required this.noteCtrl,
    required this.submitting,
    required this.onPickDate,
    required this.onPickTime,
    required this.onTypeChanged,
    required this.onShiftChanged,
    required this.onExtraPeriodChanged,
    required this.onSubmit,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final dateLabel = fullDayLabel(context, requestDate);
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: AppTheme.background,
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: AppTheme.border),
      ),
      child: Form(
        key: formKey,
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(
              s.createAttendanceRequestTitle,
              style: Theme.of(context).textTheme.titleMedium,
            ),
            const SizedBox(height: FormSpacing.field),
            InkWell(
              onTap: onPickDate,
              borderRadius: BorderRadius.circular(8),
              child: Container(
                padding:
                    const EdgeInsets.symmetric(horizontal: 12, vertical: 12),
                decoration: BoxDecoration(
                  color: AppTheme.primary.withValues(alpha: 0.06),
                  borderRadius: BorderRadius.circular(8),
                  border: Border.all(
                    color: AppTheme.primary.withValues(alpha: 0.15),
                  ),
                ),
                child: Row(
                  children: [
                    const Icon(Icons.calendar_month_outlined,
                        color: AppTheme.primary, size: 18),
                    const SizedBox(width: 10),
                    Text(
                      dateLabel,
                      style: const TextStyle(
                        color: AppTheme.primary,
                        fontWeight: FontWeight.w600,
                      ),
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(height: FormSpacing.field),
            _DayShiftsSection(
              dayInfo: dayInfo,
              loading: loadingDayInfo,
            ),
            const SizedBox(height: FormSpacing.field),
            if ((dayInfo?.shifts.length ?? 0) > 1) ...[
              Builder(
                builder: (_) {
                  final shifts = dayInfo?.shifts ?? const [];
                  final selectedShiftId = shiftAssignmentId ??
                      (shifts.isNotEmpty ? shifts.first.id : null);
                  return DropdownButtonFormField<int>(
                    initialValue: selectedShiftId,
                    decoration: InputDecoration(
                      labelText: s.chooseShiftApply,
                      border: const OutlineInputBorder(),
                    ),
                    items: [
                      ...?dayInfo?.shifts.map(
                        (shift) => DropdownMenuItem<int>(
                          value: shift.id,
                          child: Text(
                            '${shift.name} • ${shift.startTime} - ${shift.endTime}',
                            overflow: TextOverflow.ellipsis,
                          ),
                        ),
                      ),
                    ],
                    onChanged: onShiftChanged,
                  );
                },
              ),
              const SizedBox(height: FormSpacing.field),
            ],
            DropdownButtonFormField<String>(
              initialValue: type,
              decoration: InputDecoration(
                labelText: s.requestType,
                border: const OutlineInputBorder(),
              ),
              items: [
                DropdownMenuItem(
                  value: 'CHECK_IN_OUT',
                  child: Text(s.checkInOut),
                ),
                if (otEnabled)
                  DropdownMenuItem(
                    value: 'OT',
                    child: Text(s.overtime),
                  ),
                DropdownMenuItem(
                  value: 'EXTRA',
                  child: Text(s.extraHours),
                ),
              ],
              onChanged: (v) {
                if (v != null) onTypeChanged(v);
              },
            ),
            const SizedBox(height: FormSpacing.field),
            if (type == 'CHECK_IN_OUT') ...[
              _TimeInput(
                controller: checkInCtrl,
                label: s.checkInRequestTime,
                onPick: () => onPickTime(checkInCtrl),
                validator: (v) {
                  if (type != 'CHECK_IN_OUT') return null;
                  if ((v == null || v.trim().isEmpty) && checkOutCtrl.text.trim().isEmpty) {
                    return s.pleaseEnterCheckInTime;
                  }
                  return null;
                },
              ),
              const SizedBox(height: FormSpacing.field),
              _TimeInput(
                controller: checkOutCtrl,
                label: s.checkOutRequestTime,
                onPick: () => onPickTime(checkOutCtrl),
              ),
            ],
            if (type == 'OT')
              Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Expanded(
                        child: _TimeInput(
                          controller: otFromCtrl,
                          label: s.overtimeFromTime,
                          onPick: () => onPickTime(otFromCtrl),
                          validator: (v) => _validateOtTime(v, s),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: _TimeInput(
                          controller: otToCtrl,
                          label: s.overtimeToTime,
                          onPick: () => onPickTime(otToCtrl),
                          validator: (v) {
                            final err = _validateOtTime(v, s);
                            if (err != null) return err;
                            return v!.trim() == otFromCtrl.text.trim() ? s.validHhmmFormat : null;
                          },
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: FormSpacing.field),
                ],
              ),
            if (type == 'EXTRA')
              Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(
                    s.extraHoursDayNight,
                    style: TextStyle(
                      fontSize: 12,
                      color: AppTheme.textSecondary,
                      fontWeight: FontWeight.w600,
                    ),
                  ),
                  const SizedBox(height: FormSpacing.field),
                  Wrap(
                    spacing: 12,
                    runSpacing: 12,
                    children: [
                      ChoiceChip(
                        label: Text(s.day),
                        selected: extraPeriod == 'DAY',
                        onSelected: (_) => onExtraPeriodChanged('DAY'),
                        showCheckmark: true,
                      ),
                      ChoiceChip(
                        label: Text(s.night),
                        selected: extraPeriod == 'NIGHT',
                        onSelected: (_) => onExtraPeriodChanged('NIGHT'),
                        showCheckmark: true,
                      ),
                    ],
                  ),
                  const SizedBox(height: FormSpacing.field),
                  TextFormField(
                    controller: otCtrl,
                    decoration: InputDecoration(
                      labelText: s.extraHoursDuration,
                      hintText: s.timeFormatHint,
                      border: const OutlineInputBorder(),
                    ),
                    validator: (v) {
                      if (type != 'EXTRA') return null;
                      final text = v?.trim() ?? '';
                      if (text.isEmpty) return s.pleaseEnterOvertimeDuration;
                      try {
                        _parseDurationMinutes(text, s);
                        return null;
                      } catch (_) {
                        return s.validHhmmFormat;
                      }
                    },
                  ),
                  const SizedBox(height: FormSpacing.field),
                ],
              ),
            if (type != 'OT' && type != 'EXTRA') const SizedBox(height: FormSpacing.field),
            TextFormField(
              controller: noteCtrl,
              maxLines: 3,
              decoration: InputDecoration(
                labelText: s.note,
                border: const OutlineInputBorder(),
              ),
            ),
            const SizedBox(height: FormSpacing.field),
            Row(
              children: [
                Expanded(
                  child: OutlinedButton.icon(
                    onPressed: submitting
                        ? null
                        : () => Navigator.of(context).pop(false),
                    icon: const Icon(Icons.close_outlined),
                    label: Text(s.cancel),
                  ),
                ),
                const SizedBox(width: 12),
                Expanded(
                  child: FilledButton.icon(
                    onPressed: submitting ? null : onSubmit,
                    icon: submitting
                        ? const SizedBox(
                            width: 16,
                            height: 16,
                            child: CircularProgressIndicator(strokeWidth: 2),
                          )
                        : const Icon(Icons.send_outlined),
                    label: Text(s.send),
                  ),
                ),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

class _DayShiftsSection extends StatelessWidget {
  final SelfTodayAttendance? dayInfo;
  final bool loading;

  const _DayShiftsSection({
    required this.dayInfo,
    required this.loading,
  });

  Color _shiftColor(SelfShiftInfo shift) {
    final hex = shift.color;
    if (hex == null || hex.isEmpty) return AppTheme.primary;
    final normalized = hex.replaceFirst('#', '');
    if (normalized.length == 6) {
      final value = int.tryParse('FF$normalized', radix: 16);
      if (value != null) return Color(value);
    }
    return AppTheme.primary;
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (loading) {
      return const Padding(
        padding: EdgeInsets.symmetric(vertical: 8),
        child: LinearProgressIndicator(minHeight: 2),
      );
    }

    final shifts = dayInfo?.shifts ?? const [];
    if (shifts.isEmpty) {
      return Container(
        width: double.infinity,
        padding: const EdgeInsets.all(12),
        decoration: BoxDecoration(
          color: AppTheme.background,
          borderRadius: BorderRadius.circular(8),
          border: Border.all(color: AppTheme.border),
        ),
        child: Text(
          attendanceMessage(s, dayInfo?.message),
          style: TextStyle(color: AppTheme.textSecondary),
        ),
      );
    }

    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: AppTheme.primary.withValues(alpha: 0.04),
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: AppTheme.primary.withValues(alpha: 0.16)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              const Icon(
                Icons.calendar_month_outlined,
                size: 18,
                color: AppTheme.primary,
              ),
              const SizedBox(width: 8),
              Text(
                shifts.length == 1
                    ? s.dayShifts
                    : '${s.dayShifts} (${shifts.length})',
                style: const TextStyle(
                  fontWeight: FontWeight.w700,
                  color: AppTheme.primary,
                ),
              ),
            ],
          ),
          const SizedBox(height: FormSpacing.field),
          ...shifts.asMap().entries.map((entry) {
            final index = entry.key;
            final shift = entry.value;
            final isLast = index == shifts.length - 1;
            return Padding(
              padding: EdgeInsets.only(bottom: isLast ? 0 : 10),
              child: _ShiftInfoCard(
                shift: shift,
                color: _shiftColor(shift),
              ),
            );
          }),
        ],
      ),
    );
  }
}

class _ShiftInfoCard extends StatelessWidget {
  final SelfShiftInfo shift;
  final Color color;

  const _ShiftInfoCard({
    required this.shift,
    required this.color,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final title = shift.name.trim().isEmpty ? s.shift : shift.name.trim();
    final mainTime = '${shift.startTime} - ${shift.endTime}';
    final checkIn =
        '${s.checkInTime}: ${shift.checkInFrom} - ${shift.checkInTo}';
    final checkOut =
        '${s.checkOutTime}: ${shift.checkOutFrom} - ${shift.checkOutTo}';
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: AppTheme.background,
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: color.withValues(alpha: 0.18)),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Container(
                width: 10,
                height: 10,
                margin: const EdgeInsets.only(top: 4),
                decoration: BoxDecoration(
                  shape: BoxShape.circle,
                  color: color,
                ),
              ),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  title,
                  style: const TextStyle(
                    fontWeight: FontWeight.w700,
                    fontSize: 15,
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: 6),
          Text(
            mainTime,
            style: TextStyle(
              fontWeight: FontWeight.w600,
              color: AppTheme.textPrimary,
            ),
          ),
          const SizedBox(height: 4),
          Text(
            '$checkIn | $checkOut',
            style: TextStyle(color: AppTheme.textSecondary),
          ),
        ],
      ),
    );
  }
}

class _TimeInput extends StatelessWidget {
  final TextEditingController controller;
  final String label;
  final VoidCallback onPick;
  final String? Function(String?)? validator;

  const _TimeInput({
    required this.controller,
    required this.label,
    required this.onPick,
    this.validator,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Row(
      children: [
        Expanded(
          child: Focus(
            onFocusChange: (focused) {
              if (!focused) controller.text = normalizeTimeInput(controller.text);
            },
            child: TextFormField(
              controller: controller,
              decoration: InputDecoration(
                labelText: label,
                hintText: s.timeFormatHint,
                border: const OutlineInputBorder(),
              ),
              validator: validator,
            ),
          ),
        ),
        const SizedBox(width: 8),
        IconButton(
          onPressed: onPick,
          icon: const Icon(Icons.schedule_outlined),
          tooltip: s.chooseTime,
        ),
      ],
    );
  }
}
