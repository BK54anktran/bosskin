import 'package:flutter/material.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import '../../data/repositories/universal_excel_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';

/// Dialog preview universal import (Matrixify-style).
/// Hiển thị diff per-type (employee, department, shift, ...) trước khi confirm.
///
/// Dùng:
/// ```dart
/// final ok = await showInstantDialog<bool>(
///   context,
///   (ctx) => UniversalImportPreviewDialog(
///     diffs: diffs,
///     onConfirm: () async { ... },
///   ),
/// );
/// ```
class UniversalImportPreviewDialog extends StatefulWidget {
  final Map<String, List<UniversalImportDiff>> diffs;
  final Future<void> Function() onConfirm;

  /// Khối đặt phía trên danh sách thay đổi (gói AI: ngày hiệu lực công thức + cảnh báo) và điều kiện cho nút xác nhận.
  final Widget? header;
  final bool confirmEnabled;

  const UniversalImportPreviewDialog({
    super.key,
    required this.diffs,
    required this.onConfirm,
    this.header,
    this.confirmEnabled = true,
  });

  @override
  State<UniversalImportPreviewDialog> createState() =>
      _UniversalImportPreviewDialogState();
}

class _UniversalImportPreviewDialogState
    extends State<UniversalImportPreviewDialog> {
  bool _saving = false;
  String? _errorMsg;

  bool get _hasChanges => widget.diffs.values.any(
      (rows) => rows.any((r) => r.action != 'SKIP' && (!r.isError || r.isWarn)));

  bool get _hasErrors =>
      widget.diffs.values.any((rows) => rows.any((r) => r.isError && !r.isWarn));

  int get _totalCreate =>
      _count((r) => r.action == 'CREATE');
  int get _totalUpdate =>
      _count((r) => r.action == 'UPDATE');
  int get _totalMerge =>
      _count((r) => r.action == 'MERGE');
  int get _totalDelete =>
      _count((r) => r.action == 'DELETE');
  int get _totalWarn =>
      _count((r) => r.action == 'WARN');
  int get _totalError =>
      _count((r) => r.isError && !r.isWarn);

  int _count(bool Function(UniversalImportDiff) test) =>
      widget.diffs.values.expand((l) => l).where(test).length;

  Future<void> _confirm() async {
    setState(() { _saving = true; _errorMsg = null; });
    try {
      await widget.onConfirm();
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) setState(() { _saving = false; _errorMsg = serverMsg(e); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Builder(builder: (context) {
        final wide = MediaQuery.of(context).size.width >= 760;
        final chips = <Widget>[
          if (_totalCreate > 0) _Chip('$_totalCreate ${s.importPreviewCreate}', Colors.green),
          if (_totalMerge > 0) _Chip('$_totalMerge ${s.importPreviewMerge}', Colors.blue),
          if (_totalUpdate > 0) _Chip('$_totalUpdate ${s.importPreviewUpdate}', Colors.orange),
          if (_totalDelete > 0) _Chip('$_totalDelete ${s.importPreviewDelete}', Colors.red),
          if (_totalWarn > 0) _Chip('$_totalWarn ${s.importPreviewWarn}', Colors.orange),
          if (_totalError > 0) _Chip(s.excelImportResultError(_totalError), Colors.red.shade900),
        ];
        final titleRow = Row(children: [
          const Icon(Icons.preview_outlined, size: 20),
          const SizedBox(width: 8),
          Expanded(child: Text(s.importPreviewTitle)),
        ]);
        if (wide) {
          return Row(children: [
            const Icon(Icons.preview_outlined, size: 20),
            const SizedBox(width: 8),
            Text(s.importPreviewTitle),
            const Spacer(),
            for (final chip in chips) ...[chip, const SizedBox(width: 4)],
          ]);
        }
        return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          titleRow,
          if (chips.isNotEmpty) ...[
            const SizedBox(height: 8),
            Wrap(spacing: 4, runSpacing: 4, children: chips),
          ],
        ]);
      }),
      content: SizedBox(
        width: 680,
        height: 520,
        child: widget.diffs.isEmpty || !_hasChanges && !_hasErrors
            ? Center(
                child: Column(mainAxisSize: MainAxisSize.min, children: [
                  Icon(Icons.check_circle_outline,
                      size: 48, color: AppTheme.textMuted),
                  const SizedBox(height: 12),
                  Text(s.importPreviewEmpty,
                      style: TextStyle(color: AppTheme.textSecondary)),
                ]),
              )
            : ListView(
                children: [
                  if (widget.header != null) widget.header!,
                  ...widget.diffs.entries.map((entry) =>
                      _SheetSection(type: entry.key, rows: entry.value, s: s)),
                ],
              ),
      ),
      actions: [
        Row(children: [
          if (_errorMsg != null) ...[
            const Icon(Icons.error_outline, size: 16, color: Colors.red),
            const SizedBox(width: 6),
            Expanded(
                child: Text(_errorMsg!,
                    style: const TextStyle(fontSize: 12, color: Colors.red))),
          ] else
            const Spacer(),
          TextButton(
            onPressed: _saving ? null : () => Navigator.pop(context, false),
            child: Text(s.cancel),
          ),
          const SizedBox(width: 8),
          FilledButton.icon(
            style: _hasErrors
                ? FilledButton.styleFrom(backgroundColor: Colors.orange)
                : null,
            onPressed: (_saving || !_hasChanges || !widget.confirmEnabled) ? null : _confirm,
            icon: _saving
                ? const SizedBox(
                    width: 16,
                    height: 16,
                    child: CircularProgressIndicator(
                        strokeWidth: 2, color: Colors.white))
                : Icon(_hasErrors ? Icons.warning_amber_rounded : Icons.check,
                    size: 16),
            label: Text(s.importConfirm),
          ),
        ]),
      ],
    );
  }
}

// ── Sheet section ─────────────────────────────────────────────────────────────

class _SheetSection extends StatelessWidget {
  final String type;
  final List<UniversalImportDiff> rows;
  final AppLocalizations s;
  const _SheetSection(
      {required this.type, required this.rows, required this.s});

  String _typeLabel(String type) => switch (type) {
    'employee'   => s.excelModuleEmployee,
    'department' => s.excelModuleDepartment,
    'position'   => s.excelModulePosition,
    'shift'      => s.excelModuleShift,
    'salary_grade'     => s.excelModuleSalaryGrade,
    'salary_formula'   => s.excelModuleSalaryFormula,
    'formula_variable' => s.excelModuleFormulaVariable,
    'leave_type'       => s.excelModuleLeaveType,
    'work_location'    => s.excelModuleWorkLocation,
    'shift_rotation'   => s.excelModuleShiftRotation,
    'dependent' => s.excelModuleDependent,
    'job_history' => s.excelModuleJobHistory,
    'labor_contract' => s.excelModuleContract,
    'contract_allowance' => s.excelModuleContractAllowance,
    'holiday' => s.excelModuleHoliday,
    'piece_product' => s.excelModulePieceProduct,
    'piece_price' => s.excelModulePiecePrice,
    'piece_entry' => s.excelModulePieceEntry,
    'kpi_set' => s.excelModuleKpiSet,
    'kpi_assignment' => s.excelModuleKpiAssignment,
    'kpi_target' => s.excelModuleKpiTarget,
    'workflow_template' => s.excelModuleWorkflowTemplate,
    'role' => s.excelModuleRole,
    'user_role' => s.excelModuleUserRole,
    'kpi_entry' => s.excelModuleKpiEntry,
    'shift_registration_round' => s.excelModuleShiftRound,
    'timeclock_code' => s.excelModuleTimeclockCode,
    'time_band'        => s.excelModuleTimeBand,
    'salary_grade_band_rate' => s.excelModuleBandRate,
    'work_calendar'    => s.excelModuleWorkCalendar,
    'timeclock_device' => s.excelModuleTimeclock,
    'company_setting'  => s.excelModuleCompanySetting,
    'leave_accrual_rule' => s.excelModuleLeaveAccrual,
    'document_type'    => s.excelModuleDocumentType,
    _            => type,
  };

  @override
  Widget build(BuildContext context) {
    final label = _typeLabel(type);
    final warns   = rows.where((r) => r.action == 'WARN').toList();
    final creates = rows.where((r) => r.action == 'CREATE' && !r.isError).toList();
    final merges  = rows.where((r) => r.action == 'MERGE'  && !r.isError).toList();
    final updates = rows.where((r) => r.action == 'UPDATE' && !r.isError).toList();
    final deletes = rows.where((r) => r.action == 'DELETE' && !r.isError).toList();
    final errors  = rows.where((r) => r.isError && !r.isWarn).toList();
    final skips   = rows.where((r) => r.action == 'SKIP' && !r.isError).length;

    final hasAnything = creates.isNotEmpty || merges.isNotEmpty ||
        updates.isNotEmpty || deletes.isNotEmpty || warns.isNotEmpty || errors.isNotEmpty;

    return Padding(
      padding: const EdgeInsets.only(bottom: 16),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        // Section header
        Row(children: [
          Icon(Icons.table_chart_outlined, size: 14, color: AppTheme.primary),
          const SizedBox(width: 6),
          Text(label,
              style: const TextStyle(
                  fontSize: 13,
                  fontWeight: FontWeight.bold,
                  color: AppTheme.primary)),
          const SizedBox(width: 8),
          if (skips > 0)
            Text(s.excelImportResultSkip(skips),
                style: TextStyle(fontSize: 11, color: AppTheme.textMuted)),
          const SizedBox(width: 8),
          Expanded(
              child: Divider(color: AppTheme.primary.withValues(alpha: 0.33))),
        ]),
        if (!hasAnything)
          Padding(
            padding: const EdgeInsets.only(top: 4, left: 20),
            child: Text(s.importPreviewNoChange,
                style: TextStyle(fontSize: 12, color: AppTheme.textMuted)),
          ),
        if (creates.isNotEmpty) ...[
          _RowGroupHeader(s.importPreviewCreate, Colors.green, Icons.add_circle_outline),
          ...creates.map((r) => _DiffTile(diff: r, color: Colors.green)),
        ],
        if (merges.isNotEmpty) ...[
          _RowGroupHeader(s.importPreviewMerge, Colors.blue, Icons.merge_outlined),
          ...merges.map((r) => _DiffTile(diff: r, color: Colors.blue)),
        ],
        if (updates.isNotEmpty) ...[
          _RowGroupHeader(s.importPreviewUpdate, Colors.orange, Icons.edit_outlined),
          ...updates.map((r) => _DiffTile(diff: r, color: Colors.orange)),
        ],
        if (deletes.isNotEmpty) ...[
          _RowGroupHeader(s.importPreviewDelete, Colors.red, Icons.delete_outline),
          ...deletes.map((r) => _DiffTile(diff: r, color: Colors.red)),
        ],
        if (warns.isNotEmpty) ...[
          _RowGroupHeader(s.importPreviewWarn, Colors.orange, Icons.warning_amber_outlined),
          ...warns.map((r) => _DiffTile(diff: r, color: Colors.orange, isWarning: true)),
        ],
        if (errors.isNotEmpty) ...[
          _RowGroupHeader(s.xlErrorsCount('${errors.length}'), Colors.red.shade900,
              Icons.error_outline),
          ...errors.map((r) => _DiffTile(diff: r, color: Colors.red.shade900, isError: true)),
        ],
      ]),
    );
  }
}

class _RowGroupHeader extends StatelessWidget {
  final String label;
  final Color color;
  final IconData icon;
  const _RowGroupHeader(this.label, this.color, this.icon);

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(0, 6, 0, 3),
      child: Row(children: [
        const SizedBox(width: 20),
        Icon(icon, size: 12, color: color),
        const SizedBox(width: 5),
        Text(label,
            style: TextStyle(
                fontSize: 11, color: color, fontWeight: FontWeight.bold)),
        const SizedBox(width: 6),
        Expanded(child: Divider(color: color.withValues(alpha: 0.25))),
      ]),
    );
  }
}

// ── Summary key parser ────────────────────────────────────────────────────────

Map<String, String> _buildColLabels(AppLocalizations s) => {
  'excel.col.employee.code':          s.excelColEmployeeCode,
  'excel.col.employee.fullName':      s.excelColEmployeeFullName,
  'excel.col.employee.email':         s.excelColEmployeeEmail,
  'excel.col.employee.phone':         s.excelColEmployeePhone,
  'excel.col.employee.gender':        s.excelColEmployeeGender,
  'excel.col.employee.dateOfBirth':   s.excelColEmployeeDateOfBirth,
  'excel.col.employee.joinDate':      s.excelColEmployeeJoinDate,
  'excel.col.employee.leaveDate':     s.excelColEmployeeLeaveDate,
  'excel.col.employee.status':        s.excelColEmployeeStatus,
  'excel.col.employee.departmentCode':s.excelColEmployeeDepartmentCode,
  'excel.col.employee.positionCode':  s.excelColEmployeePositionCode,
  'excel.col.employee.salaryGradeCode':s.excelColEmployeeSalaryGradeCode,
  'excel.col.employee.contractSalary':s.excelColEmployeeContractSalary,
  'excel.col.employee.identityCard':  s.excelColEmployeeIdentityCard,
  'excel.col.employee.address':       s.excelColEmployeeAddress,
  'excel.col.employee.personalEmail': s.excelColEmployeePersonalEmail,
  'excel.col.employee.bankAccount':   s.excelColEmployeeBankAccount,
  'excel.col.employee.bankName':      s.excelColEmployeeBankName,
  'excel.col.leaveGrant.grantDays':   s.excelColLeaveGrantDays,
  'excel.col.leaveGrant.grantHours':  s.excelColLeaveGrantHours,
  'excel.col.leaveGrant.validFrom':   s.leaveValidFrom,
  'excel.col.leaveGrant.validTo':     s.leaveValidTo,
  'excel.col.leaveGrant.note':        s.note,
};

String _translateKey(String key, AppLocalizations s) => switch (key) {
  'warning.employee.already_exists' => s.xlWarnEmployeeExistsSkipped,
  'error.employee.not_found'        => s.xlErrEmployeeNotFound,
  'error.employee.already_exists'   => s.xlErrEmployeeAlreadyExists,
  _                                 => serverKeyMsg(key),
};

class _SummaryItem {
  final String label;
  final String? oldVal;
  final String? newVal;
  const _SummaryItem({required this.label, this.oldVal, this.newVal});
  bool get hasArrow => oldVal != null || newVal != null;
}

List<_SummaryItem> _parseSummaryItems(String? raw, AppLocalizations s) {
  if (raw == null || raw.isEmpty) return [];
  final colLabels = _buildColLabels(s);
  if (raw.startsWith('preview.create:')) {
    final info = raw.substring('preview.create:'.length).split('|').where((p) => p.isNotEmpty).join(' · ');
    return [_SummaryItem(label: '${s.importPreviewCreate}: $info')];
  }
  if (raw.startsWith('preview.delete:')) {
    return [_SummaryItem(label: '${s.importPreviewDelete}: ${raw.substring('preview.delete:'.length)}')];
  }
  final items = <_SummaryItem>[];
  for (final part in raw.split(',')) {
    if (part.isEmpty) continue;
    final colonIdx = part.indexOf(':');
    if (colonIdx < 0) {
      items.add(_SummaryItem(label: colLabels[part] ?? part));
    } else {
      final key    = part.substring(0, colonIdx);
      final rest   = part.substring(colonIdx + 1);
      final arrowIdx = rest.indexOf('→'); // →
      final label  = colLabels[key] ?? key;
      if (arrowIdx < 0) {
        items.add(_SummaryItem(label: label, newVal: rest));
      } else {
        items.add(_SummaryItem(
          label:  label,
          oldVal: rest.substring(0, arrowIdx),
          newVal: rest.substring(arrowIdx + 1),
        ));
      }
    }
  }
  return items;
}

// ─────────────────────────────────────────────────────────────────────────────

class _DiffTile extends StatelessWidget {
  final UniversalImportDiff diff;
  final Color color;
  final bool isError;
  final bool isWarning;
  const _DiffTile({required this.diff, required this.color, this.isError = false, this.isWarning = false});

  List<Widget> _buildIdentifierWidgets(String identifier, Color color) {
    final parts = identifier.split('|');
    final code = parts.isNotEmpty ? parts[0] : identifier;
    final name = parts.length > 1 ? parts[1] : '';
    final dept = parts.length > 2 ? parts[2] : '';
    return [
      Text(code,
          style: TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: color)),
      if (name.isNotEmpty) ...[
        const SizedBox(width: 4),
        Text('·', style: TextStyle(fontSize: 12, color: color.withValues(alpha: 0.5))),
        const SizedBox(width: 4),
        Text(name, style: const TextStyle(fontSize: 12)),
      ],
      if (dept.isNotEmpty) ...[
        const SizedBox(width: 4),
        Text('·', style: TextStyle(fontSize: 12, color: color.withValues(alpha: 0.5))),
        const SizedBox(width: 4),
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
          decoration: BoxDecoration(
            color: color.withValues(alpha: 0.08),
            borderRadius: BorderRadius.circular(4),
          ),
          child: Text(dept,
              style: TextStyle(fontSize: 11, color: color.withValues(alpha: 0.8))),
        ),
      ],
    ];
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 0, 0, 3),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
        decoration: BoxDecoration(
          color: color.withValues(alpha: 0.05),
          borderRadius: BorderRadius.circular(6),
          border: Border.all(color: color.withValues(alpha: 0.2)),
        ),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          // Header row: số dòng + identifier (lỗi / cảnh báo dài thì xuống dòng, không cắt)
          Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text('${s.importPreviewRow} ${diff.rowNum}',
                style: TextStyle(
                    fontSize: 10,
                    color: color.withValues(alpha: 0.7),
                    fontWeight: FontWeight.w600)),
            const SizedBox(width: 8),
            if (diff.identifier.isNotEmpty)
              ..._buildIdentifierWidgets(diff.identifier, color),
            if ((isError || isWarning) && diff.error != null) ...[
              const SizedBox(width: 8),
              Expanded(
                  child: Text(_translateKey(diff.error!, s),
                      style: TextStyle(
                          fontSize: 12,
                          fontWeight: FontWeight.w500,
                          color: isWarning ? AppTheme.warning : AppTheme.error))),
            ],
          ]),
          // Change rows
          if (diff.summary != null && diff.summary!.isNotEmpty) ...[
            const SizedBox(height: 4),
            ..._parseSummaryItems(diff.summary, s).map((item) => Padding(
              padding: const EdgeInsets.only(top: 2),
              child: Row(children: [
                const SizedBox(width: 4),
                Icon(Icons.arrow_right_alt_rounded, size: 14, color: AppTheme.textMuted),
                const SizedBox(width: 4),
                Text(item.label,
                    style: TextStyle(
                        fontSize: 11,
                        fontWeight: FontWeight.w500,
                        color: color.withValues(alpha: 0.85))),
                if (item.hasArrow) ...[
                  const SizedBox(width: 6),
                  if (item.oldVal != null && item.oldVal!.isNotEmpty)
                    Text(item.oldVal!,
                        style: TextStyle(
                            fontSize: 11,
                            color: AppTheme.textMuted,
                            decoration: TextDecoration.lineThrough)),
                  Padding(
                    padding: const EdgeInsets.symmetric(horizontal: 4),
                    child: Icon(Icons.east_rounded, size: 12, color: AppTheme.textMuted),
                  ),
                  Text(item.newVal ?? '',
                      style: TextStyle(
                          fontSize: 11,
                          fontWeight: FontWeight.w600,
                          color: color)),
                ],
              ]),
            )),
          ],
        ]),
      ),
    );
  }
}

class _Chip extends StatelessWidget {
  final String label;
  final Color color;
  const _Chip(this.label, this.color);

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.12),
        borderRadius: BorderRadius.circular(12),
        border: Border.all(color: color.withValues(alpha: 0.4)),
      ),
      child: Text(label,
          style: TextStyle(
              fontSize: 11, color: color, fontWeight: FontWeight.w600)),
    );
  }
}
