part of 'leaves_screen.dart';

class _ManualGrantDialog extends StatefulWidget {
  const _ManualGrantDialog({required this.types, required this.employees});
  final List<Map<String, dynamic>> types;
  final List<Employee> employees;
  static Map<String, dynamic>? result;

  @override
  State<_ManualGrantDialog> createState() => _ManualGrantDialogState();
}

class _ManualGrantDialogState extends State<_ManualGrantDialog> {
  final _key = GlobalKey<FormState>();
  int? _employeeId;
  int? _leaveTypeId;
  final _grantDaysCtrl = TextEditingController();
  final _grantHoursCtrl = TextEditingController();
  final _noteCtrl = TextEditingController();
  DateTime? _validFrom;
  DateTime? _validTo;
  final _expireCtrl = TextEditingController();

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.leaveManualGrant),
      content: SizedBox(
        width: 560,
        child: Form(
          key: _key,
          child: SingleChildScrollView(
            child: Column(
              children: [
                DropdownButtonFormField<int>(
                  initialValue: _employeeId,
                  isExpanded: true,
                  items: widget.employees
                      .map((e) => DropdownMenuItem<int>(
                            value: e.id,
                            child: Text(
                              '${e.employeeCode} - ${e.fullName}',
                              overflow: TextOverflow.ellipsis,
                            ),
                          ))
                      .toList(),
                  onChanged: (v) => setState(() => _employeeId = v),
                  decoration: InputDecoration(labelText: s.employee),
                  validator: (v) => v == null ? s.requiredField : null,
                ),
                const SizedBox(height: FormSpacing.field),
                // Quỹ phép tách theo loại: chọn loại, hoặc để trống = quỹ chung
                DropdownButtonFormField<int?>(
                  initialValue: _leaveTypeId,
                  isExpanded: true,
                  items: [
                    DropdownMenuItem<int?>(
                        value: null, child: Text(s.leaveCommonPoolHint)),
                    ...widget.types
                        .where((t) => t['requiresBalance'] != false)
                        .map((t) => DropdownMenuItem<int?>(
                              value: (t['id'] as num).toInt(),
                              child: Text('${t['name'] ?? ''}',
                                  overflow: TextOverflow.ellipsis),
                            )),
                  ],
                  onChanged: (v) => setState(() => _leaveTypeId = v),
                  decoration: InputDecoration(labelText: s.leaveGrantTypeLabel),
                ),
                const SizedBox(height: FormSpacing.field),
                Row(children: [
                  Expanded(
                    child: TextFormField(
                      controller: _grantDaysCtrl,
                      keyboardType:
                          const TextInputType.numberWithOptions(decimal: true),
                      decoration: InputDecoration(
                          labelText: s.leaveAmount,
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
                          labelText: s.leaveAmount,
                          suffixText: s.leaveUnitHour),
                    ),
                  ),
                ]),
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
                const SizedBox(height: FormSpacing.field),
                TextFormField(
                  controller: _expireCtrl,
                  keyboardType: TextInputType.number,
                  decoration: InputDecoration(labelText: s.leaveExpireAfterDays),
                ),
                const SizedBox(height: FormSpacing.field),
                TextFormField(
                  controller: _noteCtrl,
                  decoration: InputDecoration(labelText: s.note),
                  validator: (v) =>
                      (v ?? '').trim().isNotEmpty ? null : s.requiredField,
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
            _ManualGrantDialog.result = {
              'employeeId': _employeeId,
              if (_leaveTypeId != null) 'leaveTypeId': _leaveTypeId,
              if (_grantDaysCtrl.text.trim().isNotEmpty)
                'grantDays': double.tryParse(_grantDaysCtrl.text.trim()),
              if (_grantHoursCtrl.text.trim().isNotEmpty)
                'grantHours': double.tryParse(_grantHoursCtrl.text.trim()),
              if (_validFrom != null)
                'validFrom': DateFormat('yyyy-MM-dd').format(_validFrom!),
              if (_validTo != null)
                'validTo': DateFormat('yyyy-MM-dd').format(_validTo!),
              if ((_expireCtrl.text.trim()).isNotEmpty)
                'expireAfterDays': int.tryParse(_expireCtrl.text.trim()),
              'note': _noteCtrl.text.trim(),
            };
            Navigator.pop(context, true);
          },
          child: Text(s.leaveManualGrant),
        ),
      ],
    );
  }
}

class _EmployeeGrantHistoryDialog extends StatefulWidget {
  final int employeeId;
  final String employeeName;
  final LeaveRepository repo;
  final double hoursPerDay;

  const _EmployeeGrantHistoryDialog({
    required this.employeeId,
    required this.employeeName,
    required this.repo,
    required this.hoursPerDay,
  });

  @override
  State<_EmployeeGrantHistoryDialog> createState() =>
      _EmployeeGrantHistoryDialogState();
}

class _EmployeeGrantHistoryDialogState
    extends State<_EmployeeGrantHistoryDialog> {
  List<Map<String, dynamic>> _grants = [];
  List<Map<String, dynamic>> _ledger = [];
  bool _loading = true;
  bool _showLedger = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final data = await widget.repo.getGrants(employeeId: widget.employeeId);
    List<Map<String, dynamic>> ledger = [];
    try {
      ledger = await widget.repo.getLedger(widget.employeeId);
    } catch (_) {}
    if (mounted) {
      setState(() {
        _grants = _sortGrants(data);
        _ledger = ledger;
        _loading = false;
      });
    }
  }

  String _poolName(Map<String, dynamic> g, AppLocalizations s) =>
      (g['leaveTypeName'] as String?) ?? s.leaveCommonPool;

  Widget _buildLedger(ColorScheme colorScheme) {
    final s = AppLocalizations.of(context);
    if (_ledger.isEmpty) {
      return Padding(
        padding: const EdgeInsets.all(24),
        child: Text(s.noResults,
            style: TextStyle(color: colorScheme.onSurfaceVariant)),
      );
    }
    return ListView.separated(
      padding: const EdgeInsets.symmetric(vertical: 8),
      itemCount: _ledger.length,
      separatorBuilder: (_, __) => const Divider(height: 1),
      itemBuilder: (_, i) {
        final e = _ledger[i];
        final deduct = e['kind'] == 'DEDUCT';
        final color = deduct ? AppTheme.error : AppTheme.secondary;
        final from = _fmtDate(e['requestFromDate']);
        final to = _fmtDate(e['requestToDate']);
        final range = from == to ? from : '$from → $to';
        final pool = (e['grantLeaveTypeName'] as String?) ?? s.leaveCommonPool;
        return ListTile(
          dense: true,
          leading: Icon(deduct ? Icons.remove_circle_outline : Icons.add_circle_outline,
              color: color),
          title: Text(
              '${deduct ? s.leaveLedgerDeduct : s.leaveLedgerRefund} ${_fmtAmt(e['days'], e['hours'], s)}',
              style: TextStyle(fontWeight: FontWeight.w600, color: color)),
          subtitle: Text(
              '${s.leaveLedgerRequest('${e['requestLeaveTypeName'] ?? ''}', range)}\n'
              '${s.leaveLedgerPool(pool, _fmtDate(e['grantedAt']))}',
              style: const TextStyle(fontSize: 12)),
          trailing: Text(_fmtDate(e['createdAt']),
              style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
        );
      },
    );
  }

  List<Map<String, dynamic>> _sortGrants(List<Map<String, dynamic>> grants) {
    final today = companyNow().copyWith(hour: 0, minute: 0, second: 0, millisecond: 0);

    DateTime? parseDate(dynamic v) {
      if (v == null) return null;
      try { return DateTime.parse(v.toString()); } catch (_) { return null; }
    }

    double remaining(Map<String, dynamic> g) =>
        ((g['remainingDays'] as num?)?.toDouble() ?? 0) +
        ((g['remainingHours'] as num?)?.toDouble() ?? 0);

    double used(Map<String, dynamic> g) =>
        ((g['usedDays'] as num?)?.toDouble() ?? 0) +
        ((g['usedHours'] as num?)?.toDouble() ?? 0);

    int boolRank(bool v) => v ? 1 : 0;

    return grants..sort((a, b) {
      final aTo = parseDate(a['validTo']);
      final bTo = parseDate(b['validTo']);
      final aExpired = aTo != null && aTo.isBefore(today);
      final bExpired = bTo != null && bTo.isBefore(today);
      int c = boolRank(aExpired).compareTo(boolRank(bExpired));
      if (c != 0) return c;

      final aEmpty = remaining(a) <= 0;
      final bEmpty = remaining(b) <= 0;
      c = boolRank(aEmpty).compareTo(boolRank(bEmpty));
      if (c != 0) return c;

      final aToNull = aTo == null ? 1 : 0;
      final bToNull = bTo == null ? 1 : 0;
      c = aToNull.compareTo(bToNull);
      if (c != 0) return c;

      if (aTo != null && bTo != null) {
        c = aTo.compareTo(bTo);
        if (c != 0) return c;
      }

      final aFrom = parseDate(a['validFrom']);
      final bFrom = parseDate(b['validFrom']);
      if (aFrom != null && bFrom != null) {
        c = aFrom.compareTo(bFrom);
        if (c != 0) return c;
      }

      c = remaining(a).compareTo(remaining(b));
      if (c != 0) return c;

      return used(a).compareTo(used(b));
    });
  }

  String _fmtDate(dynamic v) {
    if (v == null) return '-';
    try {
      final d = DateTime.parse(v.toString());
      return '${d.day.toString().padLeft(2, '0')}/${d.month.toString().padLeft(2, '0')}/${d.year}';
    } catch (_) {
      return v.toString();
    }
  }

  bool _isExpired(Map<String, dynamic> g) {
    final v = g['validTo'];
    if (v == null) return false;
    try {
      return DateTime.parse(v.toString()).isBefore(
          companyNow().copyWith(hour: 0, minute: 0, second: 0, millisecond: 0));
    } catch (_) {
      return false;
    }
  }

  bool _isDepleted(Map<String, dynamic> g) {
    final d = (g['remainingDays'] as num?)?.toDouble() ?? 0;
    final h = (g['remainingHours'] as num?)?.toDouble() ?? 0;
    return d <= 0 && h <= 0;
  }

  String _fmtAmt(dynamic days, dynamic hours, AppLocalizations s) {
    double d = (days as num?)?.toDouble() ?? 0;
    double h = (hours as num?)?.toDouble() ?? 0;
    final hpd = widget.hoursPerDay;
    if (hpd > 0 && (d < 0 || h < 0)) {
      // Dòng sổ có thể mang giờ âm khi giờ lẻ gộp thành ngày → quy về tổng giờ
      final total = (d * hpd + h).abs();
      d = (total / hpd).floorToDouble();
      h = total - d * hpd;
    }
    if (hpd > 0 && h >= hpd) {
      final extra = (h / hpd).floor();
      d += extra;
      h -= extra * hpd;
    }
    String fmt(double v) => v % 1 == 0 ? v.toInt().toString() : v.toStringAsFixed(1);
    final parts = <String>[];
    if (d > 0) parts.add('${fmt(d)} ${s.leaveUnitDay}');
    if (h > 0) parts.add('${fmt(h)} ${s.leaveUnitHour}');
    return parts.isEmpty ? '0 ${s.leaveUnitDay}' : parts.join(' ');
  }

  @override
  Widget build(BuildContext context) {
    final colorScheme = Theme.of(context).colorScheme;
    final s = AppLocalizations.of(context);
    final screenW = MediaQuery.of(context).size.width;
    final isMobile = screenW < 600;

    return Dialog(
      insetPadding: isMobile
          ? const EdgeInsets.symmetric(horizontal: 12, vertical: 24)
          : const EdgeInsets.symmetric(horizontal: 40, vertical: 40),
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
      child: ConstrainedBox(
        constraints: BoxConstraints(
          maxWidth: isMobile ? double.infinity : 860,
          maxHeight: isMobile ? screenW * 1.5 : 520,
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 20, 8, 8),
              child: Row(
                children: [
                  Expanded(
                    child: Text(
                      s.uiLeaveHistoryTitle(widget.employeeName),
                      style: Theme.of(context).textTheme.titleLarge,
                    ),
                  ),
                  SegmentedButton<bool>(
                    showSelectedIcon: false,
                    segments: [
                      ButtonSegment(value: false, label: Text(s.leaveGrantsTab)),
                      ButtonSegment(value: true, label: Text(s.leaveLedgerTab)),
                    ],
                    selected: {_showLedger},
                    onSelectionChanged: (v) => setState(() => _showLedger = v.first),
                  ),
                  IconButton(
                    icon: const Icon(Icons.close),
                    onPressed: () => Navigator.pop(context),
                  ),
                ],
              ),
            ),
            const Divider(height: 1),
            Flexible(
              child: _loading
                  ? const Padding(
                      padding: EdgeInsets.all(40),
                      child: Center(child: CircularProgressIndicator()),
                    )
                  : _showLedger
                      ? _buildLedger(colorScheme)
                  : _grants.isEmpty
                      ? Padding(
                          padding: const EdgeInsets.all(24),
                          child: Text(s.noResults,
                              style: TextStyle(
                                  color: colorScheme.onSurfaceVariant)),
                        )
                      : isMobile
                          ? _buildMobileList(colorScheme)
                          : _buildDesktopTable(colorScheme),
            ),
            const Divider(height: 1),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
              child: Align(
                alignment: Alignment.centerRight,
                child: TextButton(
                  onPressed: () => Navigator.pop(context),
                  child: Text(s.close),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildDesktopTable(ColorScheme colorScheme) {
    final s = AppLocalizations.of(context);
    final zebraColor = colorScheme.surfaceContainerHighest.withValues(alpha: 0.35);
    const colWidths = [90.0, 190.0, 110.0, 110.0, 110.0, 170.0];
    final headers = [s.uiGrantDate, s.uiSource, s.uiGranted, s.uiUsed, s.uiRemaining, s.leaveValidity];

    return Column(
      children: [
        Container(
          color: colorScheme.surfaceContainerHighest,
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
          child: Row(
            children: [
              for (int i = 0; i < headers.length; i++)
                SizedBox(
                  width: colWidths[i],
                  child: Text(
                    headers[i],
                    style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 12),
                    textAlign: TextAlign.left,
                  ),
                ),
            ],
          ),
        ),
        const Divider(height: 1, thickness: 1),
        Expanded(
          child: ListView.separated(
            itemCount: _grants.length,
            separatorBuilder: (_, __) => const Divider(height: 1, thickness: 1),
            itemBuilder: (_, idx) {
              final g = _grants[idx];
              final expired = _isExpired(g);
              final depleted = _isDepleted(g);
              final dimmed = expired || depleted;
              final sourceLabel =
                  '${(g['source'] ?? '') == 'MANUAL' ? s.uiManual : s.uiAutomatic} · ${_poolName(g, s)}';
              return Opacity(
                opacity: dimmed ? 0.45 : 1.0,
                child: Container(
                color: idx.isOdd ? zebraColor : null,
                padding:
                    const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
                child: Row(
                  children: [
                    SizedBox(
                      width: colWidths[0],
                      child: Text(_fmtDate(g['grantedAt']),
                          textAlign: TextAlign.left,
                          style: TextStyle(
                              fontSize: 12, color: AppTheme.textSecondary)),
                    ),
                    SizedBox(
                      width: colWidths[1],
                      child: Row(
                        children: [
                          Flexible(child: Text(sourceLabel, overflow: TextOverflow.ellipsis,
                              style: const TextStyle(fontSize: 13))),
                          if (expired) ...[
                            const SizedBox(width: 6),
                            Container(
                              padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1),
                              decoration: BoxDecoration(
                                color: AppTheme.error.withValues(alpha: 0.12),
                                borderRadius: BorderRadius.circular(4),
                              ),
                              child: Text(s.leaveExpired,
                                  style: const TextStyle(fontSize: 11, color: AppTheme.error)),
                            ),
                          ] else if (depleted) ...[
                            const SizedBox(width: 6),
                            Container(
                              padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1),
                              decoration: BoxDecoration(
                                color: AppTheme.textSecondary.withValues(alpha: 0.12),
                                borderRadius: BorderRadius.circular(4),
                              ),
                              child: Text(s.leaveDepleted,
                                  style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                            ),
                          ],
                        ],
                      ),
                    ),
                    SizedBox(
                      width: colWidths[2],
                      child: Text(_fmtAmt(g['grantDays'], g['grantHours'], s),
                          textAlign: TextAlign.left,
                          style: const TextStyle(fontSize: 13)),
                    ),
                    SizedBox(
                      width: colWidths[3],
                      child: Text(_fmtAmt(g['usedDays'], g['usedHours'], s),
                          textAlign: TextAlign.left,
                          style: const TextStyle(fontSize: 13)),
                    ),
                    SizedBox(
                      width: colWidths[4],
                      child: Text(
                          depleted ? s.leaveDepleted : _fmtAmt(g['remainingDays'], g['remainingHours'], s),
                          textAlign: TextAlign.left,
                          style: TextStyle(
                              fontSize: 13,
                              fontWeight: FontWeight.w600,
                              color: depleted ? AppTheme.textSecondary : null)),
                    ),
                    SizedBox(
                      width: colWidths[5],
                      child: Text(
                          '${_fmtDate(g['validFrom'])} → ${_fmtDate(g['validTo'])}',
                          textAlign: TextAlign.left,
                          style: const TextStyle(fontSize: 12)),
                    ),
                  ],
                ),
              ),
              );
            },
          ),
        ),
      ],
    );
  }

  Widget _buildMobileList(ColorScheme colorScheme) {
    final s = AppLocalizations.of(context);
    return ListView.separated(
      padding: const EdgeInsets.symmetric(vertical: 8),
      itemCount: _grants.length,
      separatorBuilder: (_, __) => const Divider(height: 1, thickness: 1),
      itemBuilder: (_, idx) {
        final g = _grants[idx];
        final expired = _isExpired(g);
        final depleted = _isDepleted(g);
        final dimmed = expired || depleted;
        final sourceLabel =
            '${(g['source'] ?? '') == 'MANUAL' ? s.uiManual : s.uiAutomatic} · ${_poolName(g, s)}';
        return Opacity(
          opacity: dimmed ? 0.45 : 1.0,
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    Flexible(
                      child: Row(
                      mainAxisSize: MainAxisSize.min,
                      children: [
                        Flexible(child: Text(sourceLabel, overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                                fontWeight: FontWeight.w600, fontSize: 13))),
                        if (expired) ...[
                          const SizedBox(width: 6),
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1),
                            decoration: BoxDecoration(
                              color: AppTheme.error.withValues(alpha: 0.12),
                              borderRadius: BorderRadius.circular(4),
                            ),
                            child: Text(s.leaveExpired,
                                style: const TextStyle(fontSize: 11, color: AppTheme.error)),
                          ),
                        ] else if (depleted) ...[
                          const SizedBox(width: 6),
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 1),
                            decoration: BoxDecoration(
                              color: AppTheme.textSecondary.withValues(alpha: 0.12),
                              borderRadius: BorderRadius.circular(4),
                            ),
                            child: Text(s.leaveDepleted,
                                style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                          ),
                        ],
                      ],
                    ),
                    ),
                    const SizedBox(width: 8),
                    Text(_fmtDate(g['grantedAt']),
                        style: TextStyle(
                            fontSize: 12, color: AppTheme.textSecondary)),
                  ],
                ),
                const SizedBox(height: 6),
                Row(
                  children: [
                    _mobileCell(s.uiGranted, _fmtAmt(g['grantDays'], g['grantHours'], s)),
                    _mobileCell(s.uiUsed, _fmtAmt(g['usedDays'], g['usedHours'], s)),
                    _mobileCell(
                      s.uiRemaining,
                      depleted ? s.leaveDepleted : _fmtAmt(g['remainingDays'], g['remainingHours'], s),
                      bold: true,
                      color: depleted ? AppTheme.textSecondary : AppTheme.primary,
                    ),
                  ],
                ),
                const SizedBox(height: 4),
                Text(
                  '${s.leaveValidity}: ${_fmtDate(g['validFrom'])} → ${_fmtDate(g['validTo'])}',
                  style: TextStyle(
                      fontSize: 12, color: AppTheme.textSecondary),
                ),
              ],
            ),
          ),
        );
      },
    );
  }

  Widget _mobileCell(String label, String value,
      {bool bold = false, Color? color}) {
    return Expanded(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label,
              style: TextStyle(
                  fontSize: 11, color: AppTheme.textSecondary)),
          Text(value,
              style: TextStyle(
                  fontSize: 13,
                  fontWeight: bold ? FontWeight.w600 : FontWeight.normal,
                  color: color)),
        ],
      ),
    );
  }
}
