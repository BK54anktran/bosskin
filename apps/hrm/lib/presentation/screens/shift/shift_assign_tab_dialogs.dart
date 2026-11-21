part of 'shift_assign_tab.dart';

class _MonthPickerDialog extends StatefulWidget {
  final DateTime initialMonth;

  const _MonthPickerDialog({required this.initialMonth});

  @override
  State<_MonthPickerDialog> createState() => _MonthPickerDialogState();
}

class _MonthPickerDialogState extends State<_MonthPickerDialog> {
  late int _year;
  late int _month;

  @override
  void initState() {
    super.initState();
    _year = widget.initialMonth.year;
    _month = widget.initialMonth.month;
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final monthLabels = [for (var m = 1; m <= 12; m++) monthShort(context, m)];

    return Dialog(
      insetPadding: const EdgeInsets.all(20),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(22)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 360),
        child: Padding(
          padding: const EdgeInsets.fromLTRB(24, 22, 24, 18),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(
                s.chooseMonth,
                style:
                    const TextStyle(fontSize: 22, fontWeight: FontWeight.w400),
              ),
              const SizedBox(height: 12),
              DropdownButtonFormField<int>(
                initialValue: _year,
                decoration: InputDecoration(
                  labelText: s.year,
                  border: const OutlineInputBorder(),
                  isDense: true,
                ),
                items: List.generate(11, (index) {
                  final year = companyNow().year - 5 + index;
                  return DropdownMenuItem(
                    value: year,
                    child: Text('$year'),
                  );
                }),
                onChanged: (v) {
                  if (v == null) return;
                  setState(() => _year = v);
                },
              ),
              const SizedBox(height: 18),
              Wrap(
                spacing: 14,
                runSpacing: 14,
                children: List.generate(12, (index) {
                  final month = index + 1;
                  final selected = _month == month;
                  return SizedBox(
                    width: 56,
                    height: AppTheme.controlHeightOf(context),
                    child: OutlinedButton(
                      onPressed: () => setState(() => _month = month),
                      style: OutlinedButton.styleFrom(backgroundColor: selected
                            ? AppTheme.primary.withValues(alpha: 0.18)
                            : AppTheme.background, side: BorderSide(
                          color: selected ? AppTheme.primary : AppTheme.border,
                        ), foregroundColor:
                            selected ? AppTheme.primary : AppTheme.textPrimary),
                      child: Text(monthLabels[index]),
                    ),
                  );
                }),
              ),
              const SizedBox(height: 22),
              Row(
                mainAxisAlignment: MainAxisAlignment.end,
                children: [
                  TextButton(
                    onPressed: () => Navigator.pop(context),
                    child: Text(s.cancel),
                  ),
                  const SizedBox(width: 12),
                  FilledButton(
                    onPressed: () =>
                        Navigator.pop(context, DateTime(_year, _month)),
                    child: Text(s.apply),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

// ── Assign result ─────────────────────────────────────────────────────────────

class _SmallDateRangeDialog extends StatefulWidget {
  final DateTimeRange initialRange;

  const _SmallDateRangeDialog({required this.initialRange});

  @override
  State<_SmallDateRangeDialog> createState() => _SmallDateRangeDialogState();
}

class _SmallDateRangeDialogState extends State<_SmallDateRangeDialog> {
  late DateTime _start;
  late DateTime _end;

  @override
  void initState() {
    super.initState();
    _start = DateTime(
      widget.initialRange.start.year,
      widget.initialRange.start.month,
      widget.initialRange.start.day,
    );
    _end = DateTime(
      widget.initialRange.end.year,
      widget.initialRange.end.month,
      widget.initialRange.end.day,
    );
  }

  Future<void> _pickDate(bool isStart) async {
    final initial = isStart ? _start : (_end.isBefore(_start) ? _start : _end);
    final picked = await showDatePicker(
      context: context,
      initialDate: initial,
      firstDate: isStart ? DateTime(2020) : _start,
      lastDate: DateTime(2100),
      initialEntryMode: DatePickerEntryMode.input,
    );
    if (picked == null) return;
    setState(() {
      if (isStart) {
        _start = DateTime(picked.year, picked.month, picked.day);
        if (_end.isBefore(_start)) _end = _start;
      } else {
        _end = DateTime(picked.year, picked.month, picked.day);
      }
    });
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final fmt = DateFormat('dd/MM/yyyy');
    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 300),
        child: Padding(
          padding: const EdgeInsets.fromLTRB(18, 16, 18, 14),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(
                s.chooseTimeRange,
                style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600),
              ),
              const SizedBox(height: 14),
              _DateRow(
                label: s.fromDate,
                value: fmt.format(_start),
                onTap: () => _pickDate(true),
              ),
              const SizedBox(height: 8),
              _DateRow(
                label: s.toDate,
                value: fmt.format(_end),
                onTap: () => _pickDate(false),
              ),
              const SizedBox(height: 16),
              Row(
                mainAxisAlignment: MainAxisAlignment.end,
                children: [
                  TextButton(
                    onPressed: () => Navigator.pop(context),
                    child: Text(s.cancel),
                  ),
                  const SizedBox(width: 8),
                  FilledButton(
                    onPressed: () => Navigator.pop(
                      context,
                      DateTimeRange(start: _start, end: _end),
                    ),
                    child: Text(s.apply),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _AssignResult {
  final bool remove;
  final int? removeId;
  final bool removeHasAttendance;
  final bool removeApproved;
  final int? replaceId; // delete this ID before saving (replace-mode)
  final bool isCustom;
  final int? shiftId;
  final String? customStart;
  final String? customEnd;
  final String? customBreakStart;
  final String? customBreakEnd;

  /// V35: địa điểm kèm ca (null = không gắn / bỏ); [locationOnlyId] = chỉ đổi địa điểm của phân ca này.
  final int? locationId;
  final int? locationOnlyId;

  const _AssignResult._({
    required this.remove,
    this.removeId,
    this.removeHasAttendance = false,
    this.removeApproved = false,
    this.replaceId,
    required this.isCustom,
    this.shiftId,
    this.customStart,
    this.customEnd,
    this.customBreakStart,
    this.customBreakEnd,
    this.locationId,
    this.locationOnlyId,
  });

  factory _AssignResult.shift(int? shiftId, {int? replaceId, int? locationId}) =>
      _AssignResult._(
          remove: false,
          isCustom: false,
          shiftId: shiftId,
          replaceId: replaceId,
          locationId: locationId);

  factory _AssignResult.custom(String? start, String? end,
          {String? breakStart, String? breakEnd, int? replaceId, int? locationId}) =>
      _AssignResult._(
          remove: false,
          isCustom: true,
          customStart: start,
          customEnd: end,
          customBreakStart: breakStart,
          customBreakEnd: breakEnd,
          replaceId: replaceId,
          locationId: locationId);

  /// V35: giữ nguyên ca, chỉ đổi địa điểm.
  factory _AssignResult.locationOnly(int assignmentId, int? locationId) =>
      _AssignResult._(
          remove: false,
          isCustom: false,
          locationOnlyId: assignmentId,
          locationId: locationId);

  factory _AssignResult.deleteById(int id, {bool hasAttendance = false, bool approved = false}) =>
      _AssignResult._(
          remove: true,
          removeId: id,
          removeHasAttendance: hasAttendance,
          removeApproved: approved,
          isCustom: false);
}

// ── Assign picker dialog ──────────────────────────────────────────────────────

class _AssignPickerDialog extends StatefulWidget {
  final List<WorkShift> shifts;
  final String employeeName;
  final DateTime date;
  final List<ShiftAssignment> currentAssigns;
  final List<WorkLocation> locations;
  final bool canAssignLocation;
  final VoidCallback? onLocationsChanged;

  const _AssignPickerDialog({
    required this.shifts,
    required this.employeeName,
    required this.date,
    required this.currentAssigns,
    this.locations = const [],
    this.canAssignLocation = false,
    this.onLocationsChanged,
  });

  @override
  State<_AssignPickerDialog> createState() => _AssignPickerDialogState();
}

class _AssignPickerDialogState extends State<_AssignPickerDialog> {
  // null = chips list; -1 = add new; positive = editing that assignment id
  int? _pickerMode;
  bool _customOpen = false;
  TimeOfDay? _customStart;
  TimeOfDay? _customEnd;
  TimeOfDay? _customBreakStart;
  TimeOfDay? _customBreakEnd;
  int? _locationId; // V35: địa điểm của ca sắp lưu

  @override
  void initState() {
    super.initState();
    // Auto-enter edit mode when there is exactly 1 assignment
    if (widget.currentAssigns.length == 1) {
      final a = widget.currentAssigns.first;
      _locationId = a.workLocationId;
      _customOpen = a.isCustom;
      _customStart = a.isCustom ? _toTOD(a.customStartTime) : null;
      _customEnd = a.isCustom ? _toTOD(a.customEndTime) : null;
      _customBreakStart = a.isCustom ? _toTOD(a.customBreakStart) : null;
      _customBreakEnd = a.isCustom ? _toTOD(a.customBreakEnd) : null;
      _pickerMode = a.id;
    }
  }

  void _enterEdit(ShiftAssignment a) {
    _locationId = a.workLocationId;
    _customOpen = a.isCustom;
    _customStart = a.isCustom ? _toTOD(a.customStartTime) : null;
    _customEnd = a.isCustom ? _toTOD(a.customEndTime) : null;
    _customBreakStart = a.isCustom ? _toTOD(a.customBreakStart) : null;
    _customBreakEnd = a.isCustom ? _toTOD(a.customBreakEnd) : null;
    setState(() => _pickerMode = a.id);
  }

  static TimeOfDay? _toTOD(String? t) {
    if (t == null) return null;
    final p = t.split(':');
    if (p.length < 2) return null;
    return TimeOfDay(
        hour: int.tryParse(p[0]) ?? 0, minute: int.tryParse(p[1]) ?? 0);
  }

  String _fmtT(TimeOfDay? t) => t == null
      ? '--:--'
      : '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}';

  Future<void> _pick(
      String lbl, TimeOfDay? cur, void Function(TimeOfDay) cb) async {
    final t = await showTimePicker(
      context: context,
      initialTime: cur ?? const TimeOfDay(hour: 8, minute: 0),
      helpText: lbl,
      builder: (ctx, child) => MediaQuery(
        data: MediaQuery.of(ctx).copyWith(alwaysUse24HourFormat: true),
        child: child!,
      ),
    );
    if (t != null) setState(() => cb(t));
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final dateStr = DateFormat('dd/MM/yyyy').format(widget.date);
    final dowStr = [
      s.monday,
      s.tuesday,
      s.wednesday,
      s.thursday,
      s.friday,
      s.saturday,
      s.sunday,
    ][widget.date.weekday - 1];
    final inPicker = _pickerMode != null;
    final isAdd = _pickerMode == -1;
    // when editing an existing assignment, pass its id as replaceId
    final int? replaceId = (inPicker && !isAdd) ? _pickerMode : null;

    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 360, maxHeight: 640),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            // Title bar
            Container(
              padding: const EdgeInsets.fromLTRB(16, 14, 16, 10),
              decoration: BoxDecoration(
                color: _headBg,
                borderRadius: BorderRadius.vertical(top: Radius.circular(14)),
                border: Border(bottom: BorderSide(color: _border)),
              ),
              child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(widget.employeeName,
                        style: const TextStyle(
                            fontWeight: FontWeight.w700, fontSize: 14)),
                    Text('$dowStr, $dateStr',
                        style: TextStyle(
                            fontSize: 11, color: AppTheme.textSecondary)),
                  ]),
            ),

            // Scrollable body
            Flexible(
              child: SingleChildScrollView(
                padding: const EdgeInsets.all(14),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    // ── Vertical list: existing assignments (shown when 2 assigns, not in picker) ──
                    if (widget.currentAssigns.length == 2 && !inPicker) ...[
                      Text(s.assignedShifts,
                          style: TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w700,
                              color: AppTheme.textSecondary)),
                      const SizedBox(height: 8),
                      ...widget.currentAssigns.map((a) {
                        final color = _ShiftBadge._hexColor(a.shiftColor);
                        final label = a.isCustom
                            ? '${a.customStartTime ?? '?'} – ${a.customEndTime ?? '?'}'
                            : (a.shiftName ?? a.shiftCode ?? '?');
                        return Container(
                          margin: const EdgeInsets.only(bottom: 6),
                          decoration: BoxDecoration(
                            color: color.withValues(alpha: 0.07),
                            borderRadius: BorderRadius.circular(8),
                            border:
                                Border.all(color: color.withValues(alpha: 0.3)),
                          ),
                          child: Row(children: [
                            Expanded(
                              child: InkWell(
                                onTap: () => _enterEdit(a),
                                borderRadius: const BorderRadius.horizontal(
                                    left: Radius.circular(8)),
                                child: Padding(
                                  padding: const EdgeInsets.symmetric(
                                      horizontal: 10, vertical: 9),
                                  child: Row(children: [
                                    Container(
                                        width: 8,
                                        height: 8,
                                        decoration: BoxDecoration(
                                            color: color,
                                            shape: BoxShape.circle)),
                                    const SizedBox(width: 8),
                                    Text(label,
                                        style: TextStyle(
                                            fontSize: 13,
                                            fontWeight: FontWeight.w600,
                                            color: color)),
                                    const SizedBox(width: 6),
                                    Icon(Icons.edit,
                                        size: 12,
                                        color: color.withValues(alpha: 0.6)),
                                  ]),
                                ),
                              ),
                            ),
                            Container(
                                width: 1,
                                height: 36,
                                color: color.withValues(alpha: 0.25)),
                            InkWell(
                              onTap: () => Navigator.pop(
                                  context, _AssignResult.deleteById(a.id, hasAttendance: a.hasAttendance, approved: a.approved)),
                              borderRadius: const BorderRadius.horizontal(
                                  right: Radius.circular(8)),
                              child: Padding(
                                padding: const EdgeInsets.symmetric(
                                    horizontal: 10, vertical: 9),
                                child: Icon(Icons.delete_outline,
                                    size: 16,
                                    color:
                                        AppTheme.error.withValues(alpha: 0.7)),
                              ),
                            ),
                          ]),
                        );
                      }),
                      Padding(
                        padding: const EdgeInsets.only(top: 2, bottom: 2),
                        child: Text(s.maxShiftsPerDay,
                            style: TextStyle(
                                fontSize: 11, color: AppTheme.textSecondary)),
                      ),
                    ],

                    // ── Auto-entered single assignment: compact header + optional add button ──
                    if (widget.currentAssigns.length == 1 && inPicker) ...[
                      Builder(builder: (_) {
                        final a = widget.currentAssigns.first;
                        final color = _ShiftBadge._hexColor(a.shiftColor);
                        final label = a.isCustom
                            ? '${a.customStartTime ?? '?'} – ${a.customEndTime ?? '?'}'
                            : (a.shiftName ?? a.shiftCode ?? '?');
                        return Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Container(
                              margin: const EdgeInsets.only(bottom: 8),
                              padding: const EdgeInsets.symmetric(
                                  horizontal: 10, vertical: 7),
                              decoration: BoxDecoration(
                                color: color.withValues(alpha: 0.07),
                                borderRadius: BorderRadius.circular(8),
                                border: Border.all(
                                    color: color.withValues(alpha: 0.3)),
                              ),
                              child: Row(children: [
                                Container(
                                    width: 8,
                                    height: 8,
                                    decoration: BoxDecoration(
                                        color: color, shape: BoxShape.circle)),
                                const SizedBox(width: 8),
                                Expanded(
                                    child: Text(label,
                                        style: TextStyle(
                                            fontSize: 12,
                                            fontWeight: FontWeight.w600,
                                            color: color))),
                                InkWell(
                                  onTap: () => Navigator.pop(
                                      context, _AssignResult.deleteById(a.id, hasAttendance: a.hasAttendance, approved: a.approved)),
                                  borderRadius: BorderRadius.circular(4),
                                  child: Padding(
                                    padding: const EdgeInsets.all(2),
                                    child: Row(
                                        mainAxisSize: MainAxisSize.min,
                                        children: [
                                          Icon(Icons.delete_outline,
                                              size: 14,
                                              color: AppTheme.error
                                                  .withValues(alpha: 0.7)),
                                          const SizedBox(width: 3),
                                          Text(s.delete,
                                              style: TextStyle(
                                                  fontSize: 11,
                                                  color: AppTheme.error
                                                      .withValues(alpha: 0.8))),
                                        ]),
                                  ),
                                ),
                              ]),
                            ),
                            if (_pickerMode != -1) ...[
                              Align(
                                alignment: Alignment.centerLeft,
                                child: FilledButton.tonalIcon(
                                  onPressed: () {
                                    _customOpen = false;
                                    _customStart = _customEnd =
                                        _customBreakStart =
                                            _customBreakEnd = null;
                                    setState(() => _pickerMode = -1);
                                  },
                                  icon: const Icon(Icons.add, size: 18),
                                  label: Text(s.addSecondShift,
                                      style: const TextStyle(
                                          fontSize: 13,
                                          fontWeight: FontWeight.w600)),
                                  style: FilledButton.styleFrom(
                                    padding: const EdgeInsets.symmetric(
                                        horizontal: 14, vertical: 10),
                                    minimumSize: Size.zero, // ui: ok (nút nhỏ trong lưới xếp ca)
                                    tapTargetSize:
                                        MaterialTapTargetSize.shrinkWrap,
                                    shape: RoundedRectangleBorder(
                                        borderRadius: BorderRadius.circular(8)),
                                  ),
                                ),
                              ),
                              const SizedBox(height: 10),
                            ],
                          ],
                        );
                      }),
                    ],

                    // ── No assignments yet → show picker directly ────
                    if (widget.currentAssigns.isEmpty && !inPicker) ...[
                      Text(s.chooseShift,
                          style: TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w700,
                              color: AppTheme.textSecondary)),
                      const SizedBox(height: 8),
                    ],

                    // ── Picker (add new or edit existing) ────────────
                    if (inPicker || widget.currentAssigns.isEmpty) ...[
                      if (inPicker) ...[
                        Text(isAdd ? s.addSecondShift : s.editShiftAssignment,
                            style: TextStyle(
                                fontSize: 11,
                                fontWeight: FontWeight.w700,
                                color: AppTheme.textSecondary)),
                        const SizedBox(height: 8),
                      ],

                      // V35: địa điểm làm việc của ca sắp lưu; sửa ca có sẵn thì có nút "Chỉ đổi địa điểm"
                      if (widget.canAssignLocation && (widget.locations.isNotEmpty || workLocationCreator(context) != null)) ...[
                        WorkLocationDropdown(
                          locations: widget.locations,
                          extra: [
                            for (final a in widget.currentAssigns)
                              if (a.workLocationDirect && a.workLocationId != null) a.directLocation!,
                          ],
                          value: _locationId,
                          onChanged: (v) => setState(() => _locationId = v),
                          onCreate: workLocationCreator(context),
                          onCreated: (_) => widget.onLocationsChanged?.call(),
                        ),
                        if (replaceId != null &&
                            widget.currentAssigns.any((a) => a.id == replaceId && a.workLocationId != _locationId))
                          Padding(
                            padding: const EdgeInsets.only(top: 6),
                            child: Align(
                              alignment: Alignment.centerLeft,
                              child: FilledButton.tonalIcon(
                                onPressed: () =>
                                    Navigator.pop(context, _AssignResult.locationOnly(replaceId, _locationId)),
                                icon: const Icon(Icons.place_outlined, size: 14),
                                label: Text(s.workLocationOnlyChange),
                              ),
                            ),
                          ),
                        const SizedBox(height: 10),
                      ],

                      // Custom hours section
                      InkWell(
                        onTap: () => setState(() => _customOpen = !_customOpen),
                        borderRadius: BorderRadius.circular(8),
                        child: Container(
                          padding: const EdgeInsets.symmetric(
                              horizontal: 10, vertical: 8),
                          decoration: BoxDecoration(
                            color: AppTheme.tint(AppTheme.primary),
                            borderRadius: BorderRadius.circular(8),
                            border: Border.all(color: AppTheme.primary.withValues(alpha: 0.3)),
                          ),
                          child: Row(children: [
                            const Icon(Icons.access_time,
                                size: 16, color: AppTheme.primary),
                            const SizedBox(width: 8),
                            Text(s.customHoursLabel,
                                style: const TextStyle(
                                    fontSize: 13,
                                    fontWeight: FontWeight.w600,
                                    color: AppTheme.primary)),
                            const Spacer(),
                            Icon(
                                _customOpen
                                    ? Icons.expand_less
                                    : Icons.expand_more,
                                size: 18,
                                color: AppTheme.primary),
                          ]),
                        ),
                      ),

                      if (_customOpen) ...[
                        const SizedBox(height: 10),
                        Row(children: [
                          Expanded(
                              child: _TimeTile(
                            label: s.startLabel,
                            value: _fmtT(_customStart),
                            onTap: () => _pick(s.startLabel, _customStart, (t) {
                              _customStart = t;
                            }),
                          )),
                          const SizedBox(width: 10),
                          Expanded(
                              child: _TimeTile(
                            label: s.endLabel,
                            value: _fmtT(_customEnd),
                            onTap: () => _pick(s.endLabel, _customEnd, (t) {
                              _customEnd = t;
                            }),
                          )),
                        ]),
                        const SizedBox(height: 8),
                        Row(children: [
                          Expanded(
                              child: _TimeTile(
                            label: s.shiftBreakStartLabel,
                            value: _fmtT(_customBreakStart),
                            onTap: () => _pick(
                                s.shiftBreakStartLabel, _customBreakStart, (t) {
                              _customBreakStart = t;
                            }),
                          )),
                          const SizedBox(width: 10),
                          Expanded(
                              child: _TimeTile(
                            label: s.shiftBreakEndLabel,
                            value: _fmtT(_customBreakEnd),
                            onTap: () => _pick(
                                s.shiftBreakEndLabel, _customBreakEnd, (t) {
                              _customBreakEnd = t;
                            }),
                          )),
                        ]),
                        const SizedBox(height: 8),
                        SizedBox(
                          width: double.infinity,
                          child: FilledButton(
                            onPressed: (_customStart != null &&
                                    _customEnd != null)
                                ? () => Navigator.pop(
                                    context,
                                    _AssignResult.custom(
                                        _fmtT(_customStart), _fmtT(_customEnd),
                                        breakStart: _customBreakStart != null
                                            ? _fmtT(_customBreakStart)
                                            : null,
                                        breakEnd: _customBreakEnd != null
                                            ? _fmtT(_customBreakEnd)
                                            : null,
                                        replaceId: replaceId,
                                        locationId: _locationId))
                                : null,
                            child: Text(s.applyTimeRange(
                                _fmtT(_customStart), _fmtT(_customEnd))),
                          ),
                        ),
                      ],

                      const SizedBox(height: 12),

                      // Predefined shifts
                      Text(s.shiftTemplatesLabel,
                          style: TextStyle(
                              fontSize: 11,
                              fontWeight: FontWeight.w700,
                              color: AppTheme.textSecondary)),
                      const SizedBox(height: 6),

                      if (widget.shifts.isEmpty)
                        Padding(
                          padding: const EdgeInsets.symmetric(vertical: 8),
                          child: Text(s.noShiftsAvailable,
                              style: TextStyle(
                                  fontSize: 12, color: AppTheme.textSecondary)),
                        )
                      else
                        ...widget.shifts.map((s) {
                          final color = _ShiftBadge._hexColor(s.color);
                          return InkWell(
                            onTap: () => Navigator.pop(
                                context,
                                _AssignResult.shift(s.id,
                                    replaceId: replaceId, locationId: _locationId)),
                            borderRadius: BorderRadius.circular(8),
                            child: Container(
                              padding: const EdgeInsets.symmetric(
                                  horizontal: 8, vertical: 7),
                              margin: const EdgeInsets.only(bottom: 4),
                              child: Row(children: [
                                // Mã ca một dòng, nở theo độ dài (44–88 dp) — cố định 36 dp làm mã dài bị bẻ dòng, móp
                                Container(
                                  constraints: const BoxConstraints(minWidth: 44, maxWidth: 88),
                                  height: 30,
                                  padding: const EdgeInsets.symmetric(horizontal: 6),
                                  alignment: Alignment.center,
                                  decoration: BoxDecoration(
                                    color: color.withValues(alpha: 0.15),
                                    borderRadius: BorderRadius.circular(5),
                                  ),
                                  child: Text(s.code,
                                      maxLines: 1,
                                      softWrap: false,
                                      overflow: TextOverflow.ellipsis,
                                      style: TextStyle(
                                          color: color,
                                          fontSize: 11,
                                          fontWeight: FontWeight.w800)),
                                ),
                                const SizedBox(width: 10),
                                Expanded(
                                    child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(s.name,
                                        style: const TextStyle(
                                            fontSize: 13,
                                            fontWeight: FontWeight.w500)),
                                    Text(s.timeLabel,
                                        style: TextStyle(
                                            fontSize: 11,
                                            color: AppTheme.textSecondary)),
                                  ],
                                )),
                              ]),
                            ),
                          );
                        }),
                    ],
                  ],
                ),
              ),
            ),

            // Footer
            Container(
              padding: const EdgeInsets.fromLTRB(14, 8, 14, 12),
              decoration: BoxDecoration(
                border: Border(top: BorderSide(color: _border)),
              ),
              child: Row(children: [
                if (inPicker &&
                    (widget.currentAssigns.length != 1 || _pickerMode == -1))
                  TextButton.icon(
                    onPressed: () {
                      if (widget.currentAssigns.length == 1 &&
                          _pickerMode == -1) {
                        _enterEdit(widget.currentAssigns.first);
                      } else {
                        setState(() => _pickerMode = null);
                      }
                    },
                    icon: const Icon(Icons.arrow_back, size: 14),
                    label: Text(s.goBack),
                    style: TextButton.styleFrom(
                      padding: const EdgeInsets.symmetric(horizontal: 8),
                      minimumSize: Size.zero, // ui: ok (nút nhỏ trong lưới xếp ca)
                      tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                    ),
                  ),
                const Spacer(),
                TextButton(
                  onPressed: () => Navigator.pop(context),
                  child: Text(s.close),
                ),
              ]),
            ),
          ],
        ),
      ),
    );
  }
}

// ── Time tile ─────────────────────────────────────────────────────────────────
