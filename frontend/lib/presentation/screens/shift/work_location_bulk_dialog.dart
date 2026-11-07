import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/locale_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import '../../../data/models/employee.dart';
import '../../../data/models/work_location.dart';
import '../../../data/repositories/work_location_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import '../../widgets/work_location_dropdown.dart';
import 'work_location_form_dialog.dart';

/// Gán địa điểm làm việc cho các ca đã xếp của nhiều nhân viên trong một khoảng ngày (V35).
/// Trả số ca đã cập nhật (null khi đóng hộp thoại).
class WorkLocationBulkDialog extends StatefulWidget {
  final List<Employee> employees;
  final List<WorkLocation> locations;
  final DateTimeRange initialRange;
  final VoidCallback? onLocationsChanged;

  const WorkLocationBulkDialog({
    required this.employees,
    required this.locations,
    required this.initialRange,
    this.onLocationsChanged,
    super.key,
  });

  @override
  State<WorkLocationBulkDialog> createState() => _WorkLocationBulkDialogState();
}

class _WorkLocationBulkDialogState extends State<WorkLocationBulkDialog> {
  final _repo = WorkLocationRepository();
  final _searchCtrl = TextEditingController();
  final Set<int> _selected = {};
  final Set<int> _excludedWeekdays = {};
  late DateTime _from;
  late DateTime _to;
  int? _locationId;
  bool _saving = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _from = widget.initialRange.start;
    _to = widget.initialRange.end;
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  List<Employee> get _visible {
    final q = foldSearchText(_searchCtrl.text);
    if (q.isEmpty) return widget.employees;
    return widget.employees
        .where((e) =>
            foldSearchText(e.fullName).contains(q) ||
            foldSearchText(e.employeeCode).contains(q) ||
            foldSearchText(e.departmentName).contains(q))
        .toList();
  }

  Future<void> _submit() async {
    setState(() {
      _saving = true;
      _error = null;
    });
    final fmt = DateFormat('yyyy-MM-dd');
    try {
      final count = await _repo.bulkSetLocation(
        employeeIds: _selected.toList(),
        startDate: fmt.format(_from),
        endDate: fmt.format(_to),
        excludeWeekdays: _excludedWeekdays.toList()..sort(),
        locationId: _locationId,
      );
      if (mounted) Navigator.pop(context, count);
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
    final visible = _visible;
    final allVisibleSelected = visible.isNotEmpty && visible.every((e) => _selected.contains(e.id));
    final canSubmit = !_saving && _selected.isNotEmpty && !_to.isBefore(_from);
    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 560, maxHeight: 720),
        child: Padding(
          padding: const EdgeInsets.all(20),
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(s.workLocationBulkTitle, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
            const SizedBox(height: 4),
            Text(s.workLocationBulkHint, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            const SizedBox(height: 14),
            WorkLocationDropdown(
              locations: widget.locations,
              value: _locationId,
              onChanged: (v) => setState(() => _locationId = v),
              onCreate: canCreateWorkLocation ? () => createWorkLocation(context) : null,
              onCreated: (_) => widget.onLocationsChanged?.call(),
            ),
            const SizedBox(height: 12),
            Wrap(spacing: 12, runSpacing: 12, children: [
              SizedBox(
                  width: 170,
                  child: DateField(label: s.fromDate, value: _from, onChanged: (d) => setState(() => _from = d ?? _from))),
              SizedBox(
                  width: 170,
                  child: DateField(label: s.toDate, value: _to, onChanged: (d) => setState(() => _to = d ?? _to))),
            ]),
            const SizedBox(height: 10),
            Text(s.workLocationBulkSkipDays, style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600)),
            const SizedBox(height: 4),
            Wrap(spacing: 6, children: [
              for (var d = 1; d <= 7; d++)
                FilterChip(
                  label: Text(weekdayShort(context, d)),
                  selected: _excludedWeekdays.contains(d),
                  visualDensity: VisualDensity.compact,
                  onSelected: (v) => setState(() => v ? _excludedWeekdays.add(d) : _excludedWeekdays.remove(d)),
                ),
            ]),
            const SizedBox(height: 12),
            Row(children: [
              Expanded(
                child: SearchTextField(
                  controller: _searchCtrl,
                  onChanged: (_) => setState(() {}),
                  onClear: () => setState(() {}),
                ),
              ),
              const SizedBox(width: 8),
              TextButton(
                onPressed: visible.isEmpty
                    ? null
                    : () => setState(() {
                          if (allVisibleSelected) {
                            _selected.removeAll(visible.map((e) => e.id));
                          } else {
                            _selected.addAll(visible.map((e) => e.id));
                          }
                        }),
                child: Text(allVisibleSelected ? s.workLocationBulkUnselectAll : s.workLocationBulkSelectAll),
              ),
            ]),
            const SizedBox(height: 6),
            Flexible(
              child: Container(
                decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(8)),
                child: ListView.builder(
                  shrinkWrap: true,
                  itemCount: visible.length,
                  itemBuilder: (_, i) {
                    final e = visible[i];
                    return CheckboxListTile(
                      dense: true,
                      value: _selected.contains(e.id),
                      onChanged: (v) => setState(() => v == true ? _selected.add(e.id) : _selected.remove(e.id)),
                      title: Text(e.fullName, style: const TextStyle(fontSize: 13)),
                      subtitle: Text('${e.employeeCode} • ${e.departmentName}', style: const TextStyle(fontSize: 11)),
                    );
                  },
                ),
              ),
            ),
            if (_error != null) ...[
              const SizedBox(height: 8),
              Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 12)),
            ],
            const SizedBox(height: 12),
            Row(children: [
              Text(s.workLocationBulkSelected(_selected.length), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              const Spacer(),
              TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
              const SizedBox(width: 8),
              FilledButton(
                onPressed: canSubmit ? _submit : null,
                child: _saving
                    ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                    : Text(s.workLocationBulkApply),
              ),
            ]),
          ]),
        ),
      ),
    );
  }
}
