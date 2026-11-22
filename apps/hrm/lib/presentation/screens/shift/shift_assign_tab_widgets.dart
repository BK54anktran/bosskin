part of 'shift_assign_tab.dart';

class _ShiftBadge extends StatelessWidget {
  final ShiftAssignment a;
  const _ShiftBadge(this.a);

  @override
  Widget build(BuildContext context) {
    final color = _hexColor(a.shiftColor);
    final label =
        a.isCustom ? (a.customStartTime ?? '?') : (a.shiftCode ?? '?');
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 3, vertical: 2),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.18),
        borderRadius: BorderRadius.circular(3),
      ),
      child: Text(label,
          style: TextStyle(
              color: color, fontSize: 11, fontWeight: FontWeight.w800),
          overflow: TextOverflow.ellipsis,
          textAlign: TextAlign.center),
    );
  }

  static Color _hexColor(String hex) {
    try {
      return Color(int.parse(hex.replaceFirst('#', 'FF'), radix: 16));
    } catch (_) {
      return AppTheme.primary;
    }
  }
}

// ── Month navigator ───────────────────────────────────────────────────────────

class _MonthNav extends StatelessWidget {
  final String label;
  final _ViewRangeMode mode;
  final bool loading;
  final bool panelOpen;
  final VoidCallback onPrev, onNext, onPick, onTogglePanel;
  final VoidCallback? onBulkLocation; // V35: null = ẩn nút gán địa điểm hàng loạt
  final ValueChanged<_ViewRangeMode> onModeChanged;
  const _MonthNav({
    this.onBulkLocation,
    required this.label,
    required this.mode,
    required this.loading,
    required this.panelOpen,
    required this.onPrev,
    required this.onNext,
    required this.onPick,
    required this.onModeChanged,
    required this.onTogglePanel,
  });

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 12),
        child: Row(children: [
          ViewRangeDropdown<_ViewRangeMode>(
            value: mode,
            options: [
              (_ViewRangeMode.payroll, AppLocalizations.of(context).viewRangePayroll),
              (_ViewRangeMode.week, AppLocalizations.of(context).viewRangeWeek),
              (_ViewRangeMode.custom, AppLocalizations.of(context).viewRangeCustom),
            ],
            onChanged: onModeChanged,
          ),
          const SizedBox(width: 8),
          IconButton(
            icon: const Icon(Icons.chevron_left, size: 20),
            onPressed: onPrev,
            padding: EdgeInsets.zero,
            constraints: const BoxConstraints(minWidth: 28, minHeight: 28),
          ),
          ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 200),
            child: InkWell(
              onTap: onPick,
              borderRadius: BorderRadius.circular(6),
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                child: Text(label,
                    overflow: TextOverflow.ellipsis,
                    style: const TextStyle(
                        fontWeight: FontWeight.w700, fontSize: 15)),
              ),
            ),
          ),
          IconButton(
            icon: const Icon(Icons.chevron_right, size: 20),
            onPressed: onNext,
            padding: EdgeInsets.zero,
            constraints: const BoxConstraints(minWidth: 28, minHeight: 28),
          ),
          const Spacer(),
          if (loading)
            const Padding(
              padding: EdgeInsets.only(right: 8),
              child: SizedBox(
                  width: 16,
                  height: 16,
                  child: CircularProgressIndicator(strokeWidth: 2)),
            ),
          if (onBulkLocation != null)
            Tooltip(
              message: AppLocalizations.of(context).workLocationBulkTitle,
              child: IconButton(
                icon: const Icon(Icons.place_outlined, size: 20),
                onPressed: onBulkLocation,
                padding: EdgeInsets.zero,
                constraints: const BoxConstraints(minWidth: 32, minHeight: 32),
              ),
            ),
          Tooltip(
            message: AppLocalizations.of(context).quickFillPanel,
            child: IconButton(
              icon: Icon(
                Icons.dashboard_customize_outlined,
                size: 20,
                color: panelOpen ? AppTheme.primary : null,
              ),
              style: panelOpen
                  ? IconButton.styleFrom(
                      backgroundColor: AppTheme.primary.withValues(alpha: 0.1))
                  : null,
              onPressed: onTogglePanel,
              padding: EdgeInsets.zero,
              constraints: const BoxConstraints(minWidth: 32, minHeight: 32),
            ),
          ),
        ]),
      );
}

// ── Quick-fill panel ──────────────────────────────────────────────────────────

class _QuickFillPanel extends StatelessWidget {
  final List<WorkShift> shifts;
  final int? selected; // null = none, >0 = shiftId
  final void Function(int id) onSelect;

  /// V35: ô chọn địa điểm chỉ hiện khi [locationEnabled] và (có địa điểm hoặc được phép tạo mới).
  final List<WorkLocation> locations;
  final bool locationEnabled;
  final int? locationId;
  final ValueChanged<int?>? onLocationChanged;
  final VoidCallback? onLocationsChanged;

  const _QuickFillPanel({
    required this.shifts,
    required this.selected,
    required this.onSelect,
    this.locations = const [],
    this.locationEnabled = false,
    this.locationId,
    this.onLocationChanged,
    this.onLocationsChanged,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Container(
      width: 200,
      decoration: BoxDecoration(
        border: Border(left: BorderSide(color: _border, width: 1.5)),
        color: AppTheme.surfaceAlt,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          // Header
          Container(
            padding: const EdgeInsets.fromLTRB(12, 10, 12, 8),
            decoration: BoxDecoration(
              color: _headBg,
              border: Border(bottom: BorderSide(color: _border)),
            ),
            child: Row(children: [
              Icon(Icons.dashboard_customize_outlined,
                  size: 14, color: AppTheme.textSecondary),
              const SizedBox(width: 6),
              Expanded(
                child: Text(s.quickFillPanel,
                    style: TextStyle(
                        fontSize: 12,
                        fontWeight: FontWeight.w700,
                        color: AppTheme.textPrimary)),
              ),
            ]),
          ),
          // Hint
          Padding(
            padding: const EdgeInsets.fromLTRB(12, 8, 12, 4),
            child: Text(
              s.quickFillHint,
              style: TextStyle(
                  fontSize: 11,
                  color: AppTheme.textSecondary,
                  height: 1.4),
            ),
          ),
          if (locationEnabled && onLocationChanged != null && (locations.isNotEmpty || workLocationCreator(context) != null))
            Padding(
              padding: const EdgeInsets.fromLTRB(10, 4, 10, 8),
              child: WorkLocationDropdown(
                locations: locations,
                value: locationId,
                label: s.workLocationQuickFill,
                onChanged: onLocationChanged!,
                onCreate: workLocationCreator(context),
                onCreated: (_) => onLocationsChanged?.call(),
              ),
            ),
          Divider(height: 1, thickness: 1, color: _border),
          // Shift list
          Expanded(
            child: shifts.isEmpty
                ? Padding(
                    padding: const EdgeInsets.all(12),
                    child: Text(s.quickFillNoShifts,
                        style: TextStyle(
                            fontSize: 11, color: AppTheme.textSecondary)),
                  )
                : Builder(builder: (_) {
                    // Build grouped items list
                    final grouped = <String, List<WorkShift>>{};
                    for (final sh in shifts) {
                      final key = sh.groupName?.trim().isNotEmpty == true
                          ? sh.groupName!.trim()
                          : '';
                      grouped.putIfAbsent(key, () => []).add(sh);
                    }
                    final namedKeys = grouped.keys
                        .where((k) => k.isNotEmpty)
                        .toList()
                      ..sort();
                    final allKeys = [
                      ...namedKeys,
                      if (grouped.containsKey('')) ''
                    ];
                    final items = <Object>[];
                    for (final key in allKeys) {
                      if (allKeys.length > 1 || key.isNotEmpty) {
                        items.add(_PanelGroupHeader(
                            key.isEmpty ? s.shiftGroupUngrouped : key));
                      }
                      items.addAll(grouped[key]!);
                    }
                    return ListView.builder(
                      padding: const EdgeInsets.symmetric(vertical: 6),
                      itemCount: items.length,
                      itemBuilder: (_, i) {
                        final item = items[i];
                        if (item is _PanelGroupHeader) {
                          return Padding(
                            padding: const EdgeInsets.fromLTRB(12, 8, 12, 4),
                            child: Text(item.label,
                                style: TextStyle(
                                    fontSize: 11,
                                    fontWeight: FontWeight.w700,
                                    color: AppTheme.textSecondary,
                                    letterSpacing: 0.4)),
                          );
                        }
                        final shift = item as WorkShift;
                        final color = _ShiftBadge._hexColor(shift.color);
                        final isSelected = selected == shift.id;
                        return InkWell(
                          onTap: () => onSelect(shift.id),
                          child: AnimatedContainer(
                            duration: const Duration(milliseconds: 150),
                            margin: const EdgeInsets.symmetric(
                                horizontal: 8, vertical: 3),
                            padding: const EdgeInsets.symmetric(
                                horizontal: 8, vertical: 7),
                            decoration: BoxDecoration(
                              color: isSelected
                                  ? color.withValues(alpha: 0.15)
                                  : Colors.transparent,
                              borderRadius: BorderRadius.circular(8),
                              border: Border.all(
                                color: isSelected
                                    ? color
                                    : color.withValues(alpha: 0.25),
                                width: isSelected ? 1.5 : 1,
                              ),
                            ),
                            child: Row(children: [
                              Container(
                                width: 30,
                                height: 26,
                                alignment: Alignment.center,
                                decoration: BoxDecoration(
                                  color: color.withValues(
                                      alpha: isSelected ? 0.25 : 0.12),
                                  borderRadius: BorderRadius.circular(4),
                                ),
                                child: Text(shift.code,
                                    style: TextStyle(
                                        color: color,
                                        fontSize: 11,
                                        fontWeight: FontWeight.w800),
                                    overflow: TextOverflow.ellipsis),
                              ),
                              const SizedBox(width: 8),
                              Expanded(
                                child: Column(
                                  crossAxisAlignment: CrossAxisAlignment.start,
                                  children: [
                                    Text(shift.name,
                                        style: TextStyle(
                                            fontSize: 11,
                                            fontWeight: isSelected
                                                ? FontWeight.w700
                                                : FontWeight.w500,
                                            color: isSelected
                                                ? color
                                                : AppTheme.textPrimary),
                                        overflow: TextOverflow.ellipsis),
                                    Text(shift.timeLabel,
                                        style: TextStyle(
                                            fontSize: 11,
                                            color: AppTheme.textSecondary),
                                        overflow: TextOverflow.ellipsis),
                                  ],
                                ),
                              ),
                              if (isSelected)
                                Icon(Icons.check_circle,
                                    size: 14, color: color),
                            ]),
                          ),
                        );
                      },
                    );
                  }),
          ),
          // Clear button (shown when a shift is selected)
          if (selected != null)
            Padding(
              padding: const EdgeInsets.fromLTRB(8, 0, 8, 8),
              child: OutlinedButton.icon(
                onPressed: () => onSelect(selected!),
                icon: const Icon(Icons.close, size: 12),
                label: Text(s.quickFillClearSelection),
                style: OutlinedButton.styleFrom(
                  padding:
                      const EdgeInsets.symmetric(horizontal: 8, vertical: 6),
                  minimumSize: Size.zero, // ui: ok (nút nhỏ trong lưới xếp ca)
                  tapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  foregroundColor: AppTheme.textSecondary,
                  side: BorderSide(color: _border),
                ),
              ),
            ),
        ],
      ),
    );
  }
}

class _DateRow extends StatelessWidget {
  final String label;
  final String value;
  final VoidCallback onTap;
  const _DateRow({required this.label, required this.value, required this.onTap});

  @override
  Widget build(BuildContext context) => InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(8),
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
          decoration: BoxDecoration(
            border: Border.all(color: _border),
            borderRadius: BorderRadius.circular(8),
          ),
          child: Row(children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(label,
                      style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                  const SizedBox(height: 2),
                  Text(value,
                      style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w600)),
                ],
              ),
            ),
            Icon(Icons.calendar_today_outlined, size: 16, color: AppTheme.textSecondary),
          ]),
        ),
      );
}

class _TimeTile extends StatelessWidget {
  final String label;
  final String value;
  final VoidCallback onTap;
  const _TimeTile(
      {required this.label, required this.value, required this.onTap});

  @override
  Widget build(BuildContext context) => InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(8),
        child: InputDecorator(
          decoration: InputDecoration(
            labelText: label,
            isDense: true,
            suffixIcon: const Icon(Icons.access_time, size: 16),
          ),
          child: Text(value,
              style: TextStyle(
                  color: value == '--:--'
                      ? AppTheme.textSecondary
                      : AppTheme.textPrimary,
                  fontSize: 14)),
        ),
      );
}

class _PanelGroupHeader {
  final String label;
  const _PanelGroupHeader(this.label);
}
