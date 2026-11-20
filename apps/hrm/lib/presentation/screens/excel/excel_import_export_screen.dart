import 'dart:typed_data';
import 'package:bosskin/data/repositories/document_repository.dart';

import 'package:flutter/material.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/file_picker_excel_utils.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import '../../../data/repositories/universal_excel_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import '../../widgets/ai_json_import_dialog.dart';
import '../../widgets/ai_pack_dialog.dart';
import '../../widgets/export_options_dialog.dart';
import '../../widgets/excel_template_button.dart';
import 'package:bosskin_core/presentation/widgets/permission_guard.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import '../../widgets/universal_import_preview_dialog.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';

/// Màn hình Export / Import tổng hợp kiểu Matrixify.
/// Route: /excel
class ExcelImportExportScreen extends StatefulWidget {
  const ExcelImportExportScreen({super.key});

  @override
  State<ExcelImportExportScreen> createState() =>
      _ExcelImportExportScreenState();
}

class _ExcelImportExportScreenState extends State<ExcelImportExportScreen> {
  final _repo = UniversalExcelRepository();

  final _selectedTypes = <String>{};

  bool _exporting = false;
  bool _previewing = false;
  bool _importing = false;
  bool _metaLoading = false;

  Map<String, ExportMeta> _meta = {};
  final _historyKey = GlobalKey<_HistoryCardState>();

  ({Uint8List bytes, String filename})? _pickedFile;
  UniversalImportResult? _lastResult;

  @override
  void initState() {
    super.initState();
    _loadMeta();
  }

  List<_TypeEntry> _buildTypes(AppLocalizations s) => [
    _TypeEntry('employee',          s.excelModuleEmployee,          Icons.people_outline),
    _TypeEntry('company_setting',   s.excelModuleCompanySetting,    Icons.settings_outlined),
    _TypeEntry('department',        s.excelModuleDepartment,        Icons.account_tree_outlined),
    _TypeEntry('position',          s.excelModulePosition,          Icons.work_outline),
    _TypeEntry('shift',             s.excelModuleShift,             Icons.schedule_outlined),
    _TypeEntry('shift_rotation',    s.excelModuleShiftRotation,     Icons.autorenew_outlined),
    _TypeEntry('dependent', s.excelModuleDependent, Icons.family_restroom_outlined),
    _TypeEntry('job_history', s.excelModuleJobHistory, Icons.timeline_outlined),
    _TypeEntry('labor_contract', s.excelModuleContract, Icons.description_outlined),
    _TypeEntry('contract_allowance', s.excelModuleContractAllowance, Icons.card_giftcard_outlined),
    _TypeEntry('holiday', s.excelModuleHoliday, Icons.celebration_outlined),
    _TypeEntry('piece_product', s.excelModulePieceProduct, Icons.inventory_2_outlined),
    _TypeEntry('piece_price', s.excelModulePiecePrice, Icons.price_change_outlined),
    _TypeEntry('piece_entry', s.excelModulePieceEntry, Icons.precision_manufacturing_outlined),
    _TypeEntry('kpi_set', s.excelModuleKpiSet, Icons.speed_outlined),
    _TypeEntry('kpi_assignment', s.excelModuleKpiAssignment, Icons.assignment_ind_outlined),
    _TypeEntry('kpi_target', s.excelModuleKpiTarget, Icons.flag_outlined),
    _TypeEntry('workflow_template', s.excelModuleWorkflowTemplate, Icons.account_tree_outlined),
    _TypeEntry('role', s.excelModuleRole, Icons.admin_panel_settings_outlined),
    _TypeEntry('user_role', s.excelModuleUserRole, Icons.manage_accounts_outlined),
    _TypeEntry('kpi_entry', s.excelModuleKpiEntry, Icons.edit_note_outlined),
    _TypeEntry('shift_registration_round', s.excelModuleShiftRound, Icons.event_available_outlined),
    _TypeEntry('timeclock_code', s.excelModuleTimeclockCode, Icons.pin_outlined),
    _TypeEntry('time_band',         s.excelModuleTimeBand,          Icons.timelapse_outlined),
    _TypeEntry('salary_grade_band_rate', s.excelModuleBandRate,    Icons.payments_outlined),
    _TypeEntry('document_type',     s.excelModuleDocumentType,      Icons.folder_outlined),
    _TypeEntry('work_calendar',     s.excelModuleWorkCalendar,      Icons.event_note_outlined),
    _TypeEntry('shift_assignment',  s.excelModuleShiftAssignment,   Icons.calendar_month_outlined),
    _TypeEntry('work_location',     s.excelModuleWorkLocation,      Icons.place_outlined),
    _TypeEntry('timeclock_device',  s.excelModuleTimeclock,         Icons.router_outlined),
    _TypeEntry('attendance',        s.excelModuleAttendance,        Icons.fingerprint_outlined),
    _TypeEntry('salary_grade',      s.excelModuleSalaryGrade,       Icons.bar_chart_outlined),
    _TypeEntry('salary_formula',    s.excelModuleSalaryFormula,     Icons.functions_outlined),
    _TypeEntry('formula_variable',  s.excelModuleFormulaVariable,   Icons.data_object_outlined),
    _TypeEntry('payroll',           s.excelModulePayroll,           Icons.payments_outlined),
    _TypeEntry('leave_request', s.excelModuleLeaveRequest, Icons.event_busy_outlined),
    _TypeEntry('attendance_request', s.excelModuleAttendanceRequest, Icons.edit_calendar_outlined),
    _TypeEntry('timeclock_punch', s.excelModuleTimeclockPunch, Icons.touch_app_outlined),
    _TypeEntry('leave_accrual_rule', s.excelModuleLeaveAccrual,    Icons.update_outlined),
    _TypeEntry('leave_type',        s.excelModuleLeaveType,         Icons.event_available_outlined),
    _TypeEntry('leave_grant',       s.excelModuleLeaveGrant,        Icons.beach_access_outlined),
  ];

  Future<void> _loadMeta() async {
    setState(() => _metaLoading = true);
    try {
      final meta = await _repo.getMeta();
      if (mounted) setState(() { _meta = meta; _metaLoading = false; });
    } catch (_) {
      if (mounted) setState(() => _metaLoading = false);
    }
  }

  void _reloadHistory() => _historyKey.currentState?.reload();

  Future<void> _export(AppLocalizations s) async {
    if (_metaLoading) return;

    final opts = await showInstantDialog<ExportOptions>(
      context,
      (ctx) => ExportOptionsDialog(
        meta: _meta,
        selectedTypes: _selectedTypes.toList(),
      ),
    );
    if (opts == null || !mounted) return;

    setState(() => _exporting = true);
    try {
      final result = await _repo.exportAll(
        types: opts.types.isEmpty ? null : opts.types,
        selectedColumns: opts.selectedColumns,
        filters: opts.filters,
      );
      await saveFileToDevice(result.bytes, result.filename);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text('${s.exportSuccess}: ${result.filename}'),
            backgroundColor: AppTheme.success,
            behavior: SnackBarBehavior.floating,
          ),
        );
        _reloadHistory();
      }
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    } finally {
      if (mounted) setState(() => _exporting = false);
    }
  }

  Future<void> _pickFile() async {
    final file = await pickExcelFile();
    if (file == null || !mounted) return;
    setState(() => _pickedFile = file);
  }

  Future<void> _preview() async {
    final file = _pickedFile;
    if (file == null) return;
    setState(() => _previewing = true);
    try {
      if (looksLikeAiJson(file.bytes)) {
        final done = await showAiJsonFilePreview(context, file.bytes);
        if (done && mounted) {
          setState(() => _pickedFile = null);
          _historyKey.currentState?.reload();
        }
        return;
      }
      final diffs = await _repo.previewImport(file.bytes, file.filename);
      if (!mounted) return;
      await showInstantDialog<bool>(
        context,
        (ctx) => UniversalImportPreviewDialog(
          diffs: diffs,
          onConfirm: () => _doImport(file),
        ),
      );
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    } finally {
      if (mounted) setState(() => _previewing = false);
    }
  }

  Future<void> _doImport(({Uint8List bytes, String filename}) file) async {
    setState(() => _importing = true);
    try {
      final result = await _repo.importAll(file.bytes, file.filename);
      if (mounted) {
        setState(() {
          _pickedFile = null;
          _importing = false;
          _lastResult = result;
        });
        _reloadHistory();
      }
    } catch (e) {
      if (mounted) setState(() => _importing = false);
      rethrow;
    }
  }

  Future<void> _downloadResult() async {
    final r = _lastResult;
    if (r == null) return;
    await saveFileToDevice(r.resultBytes, r.filename);
  }

  Future<void> _downloadHistoryFile(int id, String filename) async {
    try {
      Uint8List bytes;
      try {
        bytes = await DocumentRepository().fetchLink(await _repo.historyLink(id));
      } catch (_) {
        bytes = await _repo.downloadHistoryFile(id); // kho không phải S3 / link lỗi: tải qua backend
      }
      await saveFileToDevice(bytes, filename);
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    }
  }

  void _showError(String msg) {
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(msg),
        backgroundColor: AppTheme.error,
        behavior: SnackBarBehavior.floating,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    // Chỉ hiện loại dữ liệu mà máy chủ cho dùng (đủ quyền và tính năng / công tắc của công ty đang bật)
    final allTypes = _buildTypes(s).where((t) => _meta.containsKey(t.key)).toList();
    return Scaffold(
      appBar: AppBar(
        title: Text(s.excelScreenTitle),
        elevation: 0,
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.all(24),
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 800),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                _ExportCard(
                  allTypes: allTypes,
                  selectedTypes: _selectedTypes,
                  exporting: _exporting,
                  metaLoading: _metaLoading,
                  onToggle: (type) =>
                      setState(() => _selectedTypes.contains(type)
                          ? _selectedTypes.remove(type)
                          : _selectedTypes.add(type)),
                  onToggleMany: (keys, select) => setState(() => select ? _selectedTypes.addAll(keys) : _selectedTypes.removeAll(keys)),
                  onExport: () => _export(s),
                  s: s,
                ),
                const SizedBox(height: 20),
                _ImportCard(
                  pickedFile: _pickedFile,
                  previewing: _previewing,
                  importing: _importing,
                  lastResult: _lastResult,
                  onPick: _pickFile,
                  onClear: () => setState(() => _pickedFile = null),
                  onPreview: _preview,
                  onDownloadResult: _downloadResult,
                  onClearResult: () => setState(() => _lastResult = null),
                  s: s,
                ),
                const SizedBox(height: 20),
                _HistoryCard(
                  key: _historyKey,
                  onDownload: _downloadHistoryFile,
                  s: s,
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

// ── Export card ───────────────────────────────────────────────────────────────

bool get _aiPackEnabled => AuthService.instance.currentUser?.hasFeature('AI_PACK') ?? false;

class _ExportCard extends StatelessWidget {
  final List<_TypeEntry> allTypes;
  final Set<String> selectedTypes;
  final bool exporting;
  final bool metaLoading;
  final void Function(String) onToggle;
  final void Function(List<String> keys, bool select) onToggleMany;
  final VoidCallback onExport;
  final AppLocalizations s;

  const _ExportCard({
    required this.allTypes,
    required this.selectedTypes,
    required this.exporting,
    required this.metaLoading,
    required this.onToggle,
    required this.onToggleMany,
    required this.onExport,
    required this.s,
  });

  @override
  Widget build(BuildContext context) {
    return Card(
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
        side: BorderSide(color: AppTheme.border),
      ),
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            const Icon(Icons.upload_outlined, color: AppTheme.primary),
            const SizedBox(width: 10),
            Text(s.excelExportTitle,
                style: const TextStyle(
                    fontSize: 16, fontWeight: FontWeight.bold)),
            const SizedBox(width: 12),
            Expanded(
              child: Wrap(
                alignment: WrapAlignment.end,
                spacing: 8,
                runSpacing: 8,
                children: [
                  if (_aiPackEnabled)
                    PermissionGuard(
                      permission: 'EXCEL_IMPORT',
                      child: OutlinedButton.icon(
                        onPressed: () => showAiPackDialog(context, scope: selectedTypes.toList()),
                        icon: const Icon(Icons.auto_awesome_outlined, size: 16),
                        label: Text(s.aiPackTitle),
                      ),
                    ),
            MouseRegion(
              cursor: SystemMouseCursors.click,
              child: FilledButton.icon(
                onPressed: (exporting || metaLoading) ? null : onExport,
                icon: (exporting || metaLoading)
                    ? const SizedBox(
                        width: 14, height: 14,
                        child: CircularProgressIndicator(
                            strokeWidth: 2, color: Colors.white))
                    : const Icon(Icons.tune_outlined, size: 16),
                label: Text(selectedTypes.isEmpty
                    ? s.excelExportButton
                    : s.excelExportButtonN(selectedTypes.length)),
              ),
            ),
                ],
              ),
            ),
          ]),
          const SizedBox(height: 6),
          Text(
            s.excelExportSubtitle,
            style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
          ),
          const SizedBox(height: 16),
          _TypePicker(allTypes: allTypes, selectedTypes: selectedTypes, onToggle: onToggle, onToggleMany: onToggleMany, s: s),
          const SizedBox(height: 16),
          Container(
            padding: const EdgeInsets.all(12),
            decoration: BoxDecoration(
              color: AppTheme.tint(AppTheme.primary),
              borderRadius: BorderRadius.circular(8),
              border: Border.all(color: AppTheme.primary.withValues(alpha: 0.3)),
            ),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Icon(Icons.info_outline, size: 14, color: AppTheme.primary),
              const SizedBox(width: 8),
              Expanded(
                child: Text(
                  s.excelExportHint,
                  style: TextStyle(fontSize: 12, color: AppTheme.primary),
                ),
              ),
            ]),
          ),
        ]),
      ),
    );
  }
}

// ── Import card ───────────────────────────────────────────────────────────────

class _ImportCard extends StatelessWidget {
  final ({Uint8List bytes, String filename})? pickedFile;
  final bool previewing;
  final bool importing;
  final UniversalImportResult? lastResult;
  final VoidCallback onPick;
  final VoidCallback onClear;
  final VoidCallback onPreview;
  final VoidCallback onDownloadResult;
  final VoidCallback onClearResult;
  final AppLocalizations s;

  const _ImportCard({
    required this.pickedFile,
    required this.previewing,
    required this.importing,
    required this.lastResult,
    required this.onPick,
    required this.onClear,
    required this.onPreview,
    required this.onDownloadResult,
    required this.onClearResult,
    required this.s,
  });

  @override
  Widget build(BuildContext context) {
    return Card(
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
        side: BorderSide(color: AppTheme.border),
      ),
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            const Icon(Icons.download_outlined, color: AppTheme.secondary),
            const SizedBox(width: 10),
            Text(s.excelImportTitle,
                style: const TextStyle(
                    fontSize: 16, fontWeight: FontWeight.bold)),
          ]),
          const SizedBox(height: 6),
          Text(
            s.excelImportSubtitle,
            style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
          ),
          const SizedBox(height: 12),
          PermissionGuard(
            permission: 'EXCEL_IMPORT',
            child: Wrap(spacing: 12, runSpacing: 6, crossAxisAlignment: WrapCrossAlignment.center, children: [
              const ExcelTemplateButton(path: '/excel/template'),
              if (_aiPackEnabled)
                OutlinedButton.icon(
                  onPressed: () => showAiJsonImportDialog(context),
                  icon: const Icon(Icons.auto_awesome_outlined, size: 16),
                  label: Text(s.aiPackImportTitle),
                ),
              Text(s.excelTemplateIntro, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            ]),
          ),
          const SizedBox(height: 16),
          if (pickedFile == null)
            _DropZone(onTap: onPick, s: s)
          else
            _SelectedFile(
              filename: pickedFile!.filename,
              bytes: pickedFile!.bytes,
              onClear: onClear,
              onPreview: onPreview,
              previewing: previewing || importing,
              s: s,
            ),
          if (lastResult != null) ...[
            const SizedBox(height: 12),
            _ResultBanner(
              result: lastResult!,
              onDownload: onDownloadResult,
              onDismiss: onClearResult,
              s: s,
            ),
          ],
          const SizedBox(height: 16),
          _ImportSteps(s: s),
        ]),
      ),
    );
  }
}

class _DropZone extends StatelessWidget {
  final VoidCallback onTap;
  final AppLocalizations s;
  const _DropZone({required this.onTap, required this.s});

  @override
  Widget build(BuildContext context) {
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      child: GestureDetector(
        onTap: onTap,
        child: Container(
          height: 100,
          width: double.infinity,
          decoration: BoxDecoration(
            color: AppTheme.surfaceAlt,
            borderRadius: BorderRadius.circular(10),
            border: Border.all(
              color: AppTheme.primary.withValues(alpha: 0.3),
              style: BorderStyle.solid,
              width: 1.5,
            ),
          ),
          child: Column(
              mainAxisAlignment: MainAxisAlignment.center,
              crossAxisAlignment: CrossAxisAlignment.center,
              children: [
                Icon(Icons.cloud_download_outlined,
                    size: 32, color: AppTheme.primary.withValues(alpha: 0.6)),
                const SizedBox(height: 8),
                Text(s.excelImportDropzone,
                    style: TextStyle(
                        fontSize: 13,
                        color: AppTheme.primary.withValues(alpha: 0.8))),
              ]),
        ),
      ),
    );
  }
}

class _SelectedFile extends StatelessWidget {
  final String filename;
  final Uint8List bytes;
  final VoidCallback onClear;
  final VoidCallback onPreview;
  final bool previewing;
  final AppLocalizations s;

  const _SelectedFile({
    required this.filename,
    required this.bytes,
    required this.onClear,
    required this.onPreview,
    required this.previewing,
    required this.s,
  });

  String get _size {
    final kb = bytes.lengthInBytes / 1024;
    return kb < 1024
        ? '${kb.toStringAsFixed(1)} KB'
        : '${(kb / 1024).toStringAsFixed(1)} MB';
  }

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      decoration: BoxDecoration(
        color: AppTheme.tint(AppTheme.secondary),
        borderRadius: BorderRadius.circular(10),
        border: Border.all(color: AppTheme.secondary.withValues(alpha: 0.3)),
      ),
      child: Row(children: [
        const Icon(Icons.insert_drive_file_outlined,
            color: AppTheme.success, size: 28),
        const SizedBox(width: 12),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(filename,
                style: const TextStyle(
                    fontWeight: FontWeight.w600, fontSize: 13),
                overflow: TextOverflow.ellipsis),
            Text(_size,
                style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
          ]),
        ),
        const SizedBox(width: 12),
        MouseRegion(
          cursor: SystemMouseCursors.click,
          child: FilledButton.icon(
            onPressed: previewing ? null : onPreview,
            style: FilledButton.styleFrom(
                backgroundColor: AppTheme.secondary),
            icon: previewing
                ? const SizedBox(
                    width: 14, height: 14,
                    child: CircularProgressIndicator(
                        strokeWidth: 2, color: Colors.white))
                : const Icon(Icons.preview_outlined, size: 16),
            label: Text(s.excelImportPreviewBtn),
          ),
        ),
        const SizedBox(width: 6),
        MouseRegion(
          cursor: SystemMouseCursors.click,
          child: IconButton(
            onPressed: onClear,
            icon: const Icon(Icons.close, size: 18),
            tooltip: s.excelImportClearFile,
            color: AppTheme.textSecondary,
          ),
        ),
      ]),
    );
  }
}

class _ImportSteps extends StatelessWidget {
  final AppLocalizations s;
  const _ImportSteps({required this.s});

  @override
  Widget build(BuildContext context) {
    final steps = [
      (Icons.upload_outlined,       s.excelStepExport),
      (Icons.edit_outlined,         s.excelStepFill),
      (Icons.download_outlined,     s.excelStepPick),
      (Icons.preview_outlined,      s.excelStepPreview),
      (Icons.check_circle_outlined, s.excelStepConfirm),
    ];
    return Row(
      children: List.generate(steps.length * 2 - 1, (i) {
        if (i.isOdd) {
          return Expanded(
              child: Divider(color: AppTheme.border, thickness: 1));
        }
        final (icon, label) = steps[i ~/ 2];
        return Expanded(
          child: Column(mainAxisSize: MainAxisSize.min, children: [
            Container(
              width: 32, height: 32,
              decoration: BoxDecoration(
                color: AppTheme.primary.withValues(alpha: 0.08),
                shape: BoxShape.circle,
              ),
              child: Icon(icon, size: 16, color: AppTheme.primary),
            ),
            const SizedBox(height: 4),
            Text(label,
                textAlign: TextAlign.center,
                style: TextStyle(fontSize: 10, color: AppTheme.textSecondary)),
          ]),
        );
      }),
    );
  }
}

// ── Result banner ─────────────────────────────────────────────────────────────

class _ResultBanner extends StatelessWidget {
  final UniversalImportResult result;
  final VoidCallback onDownload;
  final VoidCallback onDismiss;
  final AppLocalizations s;

  const _ResultBanner({
    required this.result,
    required this.onDownload,
    required this.onDismiss,
    required this.s,
  });

  @override
  Widget build(BuildContext context) {
    final hasError = result.error > 0;
    final color = hasError ? AppTheme.warning : AppTheme.success;
    final parts = <String>[];
    if (result.ok    > 0) parts.add(s.excelImportResultOk(result.ok));
    if (result.error > 0) parts.add(s.excelImportResultError(result.error));
    if (result.skip  > 0) parts.add(s.excelImportResultSkip(result.skip));

    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.08),
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: color.withValues(alpha: 0.3)),
      ),
      child: Row(children: [
        Icon(hasError ? Icons.warning_amber_rounded : Icons.check_circle_outline,
            size: 18, color: color),
        const SizedBox(width: 10),
        Expanded(
          child: Text(parts.join(' · '),
              style: TextStyle(fontSize: 13, color: color, fontWeight: FontWeight.w600)),
        ),
        MouseRegion(
          cursor: SystemMouseCursors.click,
          child: TextButton.icon(
            onPressed: onDownload,
            icon: Icon(Icons.download_outlined, size: 16, color: color),
            label: Text(s.excelImportResultDownload, style: TextStyle(color: color, fontSize: 12)),
            style: TextButton.styleFrom(padding: const EdgeInsets.symmetric(horizontal: 8)),
          ),
        ),
        IconButton(
          onPressed: onDismiss,
          icon: const Icon(Icons.close, size: 16),
          color: AppTheme.textSecondary,
          visualDensity: VisualDensity.compact,
        ),
      ]),
    );
  }
}

// ── History card ──────────────────────────────────────────────────────────────

class _HistoryCard extends StatefulWidget {
  final Future<void> Function(int id, String filename) onDownload;
  final AppLocalizations s;

  const _HistoryCard({required super.key, required this.onDownload, required this.s});

  @override
  State<_HistoryCard> createState() => _HistoryCardState();
}

class _HistoryCardState extends State<_HistoryCard> {
  final _repo = UniversalExcelRepository();

  List<ExcelHistoryEntry> _items = [];
  int _total = 0;
  bool _loading = false;

  int _page = 0;
  int _pageSize = 10;
  String? _filterType;
  String? _filterModule;
  DateTime? _dateFrom;
  DateTime? _dateTo;

  @override
  void initState() {
    super.initState();
    _load();
  }

  void reload() {
    setState(() => _page = 0);
    _load();
  }

  Future<void> _load() async {
    setState(() => _loading = true);
    try {
      final result = await _repo.getHistoryPaged(
        type: _filterType,
        module: _filterModule,
        dateFrom: _dateFrom != null
            ? '${_dateFrom!.year}-${_dateFrom!.month.toString().padLeft(2,'0')}-${_dateFrom!.day.toString().padLeft(2,'0')}'
            : null,
        dateTo: _dateTo != null
            ? '${_dateTo!.year}-${_dateTo!.month.toString().padLeft(2,'0')}-${_dateTo!.day.toString().padLeft(2,'0')}'
            : null,
        page: _page,
        size: _pageSize,
      );
      if (mounted) setState(() { _items = result.items; _total = result.total; _loading = false; });
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _pickDate(bool isFrom) async {
    final now = companyNow();
    final picked = await showDatePicker(
      context: context,
      initialDate: (isFrom ? _dateFrom : _dateTo) ?? now,
      firstDate: DateTime(2020),
      lastDate: now,
    );
    if (picked == null) return;
    setState(() {
      if (isFrom) _dateFrom = picked; else _dateTo = picked;
      _page = 0;
    });
    _load();
  }

  @override
  Widget build(BuildContext context) {
    final s = widget.s;
    return Card(
      elevation: 0,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(12),
        side: BorderSide(color: AppTheme.border),
      ),
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          // Header
          Row(children: [
            Icon(Icons.history_outlined, color: AppTheme.textSecondary),
            const SizedBox(width: 10),
            Text(s.excelHistoryTitle,
                style: const TextStyle(fontSize: 16, fontWeight: FontWeight.bold)),
          ]),
          const SizedBox(height: 12),
          // Filter bar
          Wrap(spacing: 8, runSpacing: 8, children: [
            SizedBox(
              width: 130,
              child: DropdownButtonFormField<String?>(
                initialValue: _filterType,
                decoration: InputDecoration(
                  labelText: s.excelHistoryFilterType,
                  labelStyle: const TextStyle(fontSize: 12),
                  contentPadding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                  border: const OutlineInputBorder(),
                  isDense: true,
                ),
                style: TextStyle(fontSize: 12, color: AppTheme.textPrimary),
                items: [
                  DropdownMenuItem(value: null,     child: Text(s.excelHistoryModuleAll,       style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'EXPORT', child: Text(s.excelHistoryTypeExport,       style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'IMPORT', child: Text(s.excelHistoryTypeImport,       style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'REPORT', child: Text(s.excelHistoryTypeReport,       style: const TextStyle(fontSize: 12))),
                ],
                onChanged: (v) { setState(() { _filterType = v; _page = 0; }); _load(); },
              ),
            ),
            SizedBox(
              width: 160,
              child: DropdownButtonFormField<String?>(
                initialValue: _filterModule,
                decoration: InputDecoration(
                  labelText: s.excelHistoryFilterModule,
                  labelStyle: const TextStyle(fontSize: 12),
                  contentPadding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
                  border: const OutlineInputBorder(),
                  isDense: true,
                ),
                style: TextStyle(fontSize: 12, color: AppTheme.textPrimary),
                items: [
                  DropdownMenuItem(value: null,              child: Text(s.excelHistoryModuleAll,        style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'employee',        child: Text(s.excelModuleEmployee,          style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'department',      child: Text(s.excelModuleDepartment,        style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'position',        child: Text(s.excelModulePosition,          style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'shift',            child: Text(s.excelModuleShift,            style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'shift_assignment',child: Text(s.excelModuleShiftAssignment,  style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'work_location',   child: Text(s.excelModuleWorkLocation,     style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'attendance',      child: Text(s.excelModuleAttendance,       style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'salary_grade',     child: Text(s.excelModuleSalaryGrade,     style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'salary_formula',   child: Text(s.excelModuleSalaryFormula,   style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'formula_variable', child: Text(s.excelModuleFormulaVariable, style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'payroll',          child: Text(s.excelModulePayroll,          style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'leave_type',       child: Text(s.excelModuleLeaveType,       style: const TextStyle(fontSize: 12))),
                  DropdownMenuItem(value: 'leave_grant',      child: Text(s.excelModuleLeaveGrant,      style: const TextStyle(fontSize: 12))),
                ],
                onChanged: (v) { setState(() { _filterModule = v; _page = 0; }); _load(); },
              ),
            ),
            _DateChip(
              label: _dateFrom == null ? s.excelHistoryFilterFrom : _fmt(_dateFrom!),
              onTap: () => _pickDate(true),
              onClear: _dateFrom == null ? null : () { setState(() { _dateFrom = null; _page = 0; }); _load(); },
            ),
            _DateChip(
              label: _dateTo == null ? s.excelHistoryFilterTo : _fmt(_dateTo!),
              onTap: () => _pickDate(false),
              onClear: _dateTo == null ? null : () { setState(() { _dateTo = null; _page = 0; }); _load(); },
            ),
          ]),
          const SizedBox(height: 12),
          // List
          if (_loading)
            const Center(child: Padding(padding: EdgeInsets.all(16), child: CircularProgressIndicator()))
          else if (_items.isEmpty)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 12),
              child: Text(s.excelHistoryEmpty,
                  style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
            )
          else
            ..._items.map((e) => _HistoryTile(entry: e, onDownload: widget.onDownload, s: s)),
          // Pagination
          if (_total > 0) ...[
            const SizedBox(height: 8),
            PaginationBar(
              total: _total,
              page: _page,
              pageSize: _pageSize,
              onPageSizeChanged: (sz) { setState(() { _pageSize = sz; _page = 0; }); _load(); },
              onPrev: _page > 0 ? () { setState(() => _page--); _load(); } : null,
              onNext: (_page + 1) * _pageSize < _total ? () { setState(() => _page++); _load(); } : null,
            ),
          ],
        ]),
      ),
    );
  }

  String _fmt(DateTime d) =>
      '${d.day.toString().padLeft(2,'0')}/${d.month.toString().padLeft(2,'0')}/${d.year}';
}

class _DateChip extends StatelessWidget {
  final String label;
  final VoidCallback onTap;
  final VoidCallback? onClear;
  const _DateChip({required this.label, required this.onTap, this.onClear});

  @override
  Widget build(BuildContext context) {
    final active = onClear != null;
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      child: GestureDetector(
        onTap: onTap,
        child: Container(
          padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 7),
          decoration: BoxDecoration(
            border: Border.all(color: active ? AppTheme.primary : AppTheme.border),
            borderRadius: BorderRadius.circular(6),
            color: active ? AppTheme.primary.withValues(alpha: 0.06) : null,
          ),
          child: Row(mainAxisSize: MainAxisSize.min, children: [
            Icon(Icons.calendar_today_outlined, size: 13,
                color: active ? AppTheme.primary : AppTheme.textSecondary),
            const SizedBox(width: 5),
            Text(label, style: TextStyle(fontSize: 12,
                color: active ? AppTheme.primary : AppTheme.textSecondary)),
            if (onClear != null) ...[
              const SizedBox(width: 4),
              GestureDetector(
                onTap: onClear,
                child: const Icon(Icons.close, size: 13, color: AppTheme.primary),
              ),
            ],
          ]),
        ),
      ),
    );
  }
}

class _HistoryTile extends StatefulWidget {
  final ExcelHistoryEntry entry;
  final Future<void> Function(int id, String filename) onDownload;
  final AppLocalizations s;

  const _HistoryTile({
    required this.entry,
    required this.onDownload,
    required this.s,
  });

  @override
  State<_HistoryTile> createState() => _HistoryTileState();
}

class _HistoryTileState extends State<_HistoryTile> {
  bool _downloading = false;

  String _moduleLabel(AppLocalizations s) {
    final labels = <String, String>{
      'employee':        s.excelModuleEmployee,
      'department':      s.excelModuleDepartment,
      'position':        s.excelModulePosition,
      'shift':           s.excelModuleShift,
      'shift_assignment': s.excelModuleShiftAssignment,
      'work_location':   s.excelModuleWorkLocation,
      'attendance':      s.excelModuleAttendance,
      'payroll':         s.excelModulePayroll,
      'salary_grade':     s.excelModuleSalaryGrade,
      'salary_formula':   s.excelModuleSalaryFormula,
      'formula_variable': s.excelModuleFormulaVariable,
      'leave_type':       s.excelModuleLeaveType,
      'leave_grant':      s.excelModuleLeaveGrant,
    };
    return widget.entry.module
        .split(',')
        .map((m) => labels[m.trim()] ?? (m.trim() == 'universal' ? s.excelModuleUniversal : m.trim()))
        .join(', ');
  }

  Future<void> _handleDownload() async {
    if (_downloading) return;
    setState(() => _downloading = true);
    try {
      await Future.microtask(
          () => widget.onDownload(widget.entry.id, widget.entry.filename));
    } finally {
      if (mounted) setState(() => _downloading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final entry = widget.entry;
    final s = widget.s;
    final isImport = entry.type == 'IMPORT';
    final isReport = entry.type == 'REPORT';
    final Color color = isImport
        ? AppTheme.secondary
        : isReport
            ? const Color(0xFF7C3AED)
            : AppTheme.primary;
    final String typeLabel = isImport
        ? s.excelHistoryTypeImport
        : isReport
            ? s.excelHistoryTypeReport
            : s.excelHistoryTypeExport;
    final IconData icon = isImport
        ? Icons.upload_outlined
        : isReport
            ? Icons.summarize_outlined
            : Icons.download_outlined;

    final parts = <String>[];
    if ((entry.okCount ?? 0)    > 0) parts.add(s.excelHistoryOk(entry.okCount!));
    if ((entry.errorCount ?? 0) > 0) parts.add(s.excelHistoryError(entry.errorCount!));
    if ((entry.skipCount ?? 0)  > 0) parts.add(s.excelHistorySkip(entry.skipCount!));

    return Container(
      margin: const EdgeInsets.only(bottom: 8),
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
      decoration: BoxDecoration(
        color: color.withValues(alpha: 0.05),
        borderRadius: BorderRadius.circular(8),
        border: Border.all(color: color.withValues(alpha: 0.15)),
      ),
      child: Row(children: [
        Container(
          width: 32, height: 32,
          decoration: BoxDecoration(
            color: color.withValues(alpha: 0.12),
            shape: BoxShape.circle,
          ),
          child: Icon(icon, size: 16, color: color),
        ),
        const SizedBox(width: 10),
        Expanded(
          child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            // Wrap: xuất / nhập nhiều module thì chip tên module dài — xuống dòng thay vì tràn ra ngoài thẻ
            Wrap(
              spacing: 4,
              runSpacing: 4,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
                  decoration: BoxDecoration(
                    color: color.withValues(alpha: 0.15),
                    borderRadius: BorderRadius.circular(4),
                  ),
                  child: Text(typeLabel,
                      style: TextStyle(
                          fontSize: 10, fontWeight: FontWeight.w600, color: color)),
                ),
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
                  decoration: BoxDecoration(
                    color: AppTheme.border,
                    borderRadius: BorderRadius.circular(4),
                  ),
                  child: Text(_moduleLabel(s),
                      style: TextStyle(
                          fontSize: 10, color: AppTheme.textSecondary)),
                ),
                if (entry.filename.isNotEmpty)
                  Padding(
                    padding: const EdgeInsets.only(left: 2),
                    child: Text(entry.filename,
                        maxLines: 1,
                        style: const TextStyle(
                            fontSize: 12, fontWeight: FontWeight.w500),
                        overflow: TextOverflow.ellipsis),
                  ),
              ],
            ),
            if (parts.isNotEmpty) ...[
              const SizedBox(height: 2),
              Text(parts.join(' · '),
                  style: TextStyle(
                      fontSize: 11, color: AppTheme.textSecondary)),
            ],
            const SizedBox(height: 2),
            Row(children: [
              Text(_formatDate(entry.createdAt),
                  style: TextStyle(
                      fontSize: 10, color: AppTheme.textSecondary)),
              if (entry.performedBy != null) ...[
                Text(' · ',
                    style: TextStyle(fontSize: 10, color: AppTheme.textSecondary)),
                Text(entry.performedBy!,
                    style: TextStyle(
                        fontSize: 10,
                        color: AppTheme.textSecondary,
                        fontWeight: FontWeight.w500)),
              ],
            ]),
          ]),
        ),
        if (entry.fileUrl != null)
          MouseRegion(
            cursor: _downloading
                ? SystemMouseCursors.basic
                : SystemMouseCursors.click,
            child: SizedBox(
              width: 36, height: 36,
              child: _downloading
                  ? Padding(
                      padding: const EdgeInsets.all(8),
                      child: CircularProgressIndicator(
                          strokeWidth: 2, color: color),
                    )
                  : IconButton(
                      onPressed: _handleDownload,
                      icon: const Icon(Icons.download_outlined, size: 18),
                      color: color,
                      tooltip: s.excelHistoryDownload,
                      visualDensity: VisualDensity.compact,
                    ),
            ),
          ),
      ]),
    );
  }

  String _formatDate(DateTime dt) {
    return '${dt.day.toString().padLeft(2, '0')}/'
        '${dt.month.toString().padLeft(2, '0')}/'
        '${dt.year}  '
        '${dt.hour.toString().padLeft(2, '0')}:'
        '${dt.minute.toString().padLeft(2, '0')}';
  }
}

// ── Type entry ────────────────────────────────────────────────────────────────


/// Chọn loại dữ liệu theo nhóm: tiêu đề nhóm gấp / mở, đếm đã chọn, chọn cả nhóm, ô tìm kiếm không dấu.
class _TypePicker extends StatefulWidget {
  final List<_TypeEntry> allTypes;
  final Set<String> selectedTypes;
  final void Function(String) onToggle;
  final void Function(List<String> keys, bool select) onToggleMany;
  final AppLocalizations s;

  const _TypePicker({
    required this.allTypes,
    required this.selectedTypes,
    required this.onToggle,
    required this.onToggleMany,
    required this.s,
  });

  @override
  State<_TypePicker> createState() => _TypePickerState();
}

class _TypePickerState extends State<_TypePicker> {
  final _searchCtrl = TextEditingController();
  Set<String>? _open;

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = widget.s;
    final narrow = MediaQuery.sizeOf(context).width < 600;
    final q = foldSearchText(_searchCtrl.text.trim());
    final order = _typeGroup.keys.toList();
    int rank(_TypeEntry t) { final i = order.indexOf(t.key); return i < 0 ? order.length : i; }
    final sorted = [...widget.allTypes]..sort((a, b) => rank(a).compareTo(rank(b)));
    final groups = [
      for (final g in _groupOrder) (g, [for (final t in sorted) if (t.group == g) t]),
    ].where((e) => e.$2.isNotEmpty).toList();
    // Desktop mở hết; điện thoại chỉ mở nhóm đầu
    if (_open == null && groups.isNotEmpty) {
      _open = narrow ? {groups.first.$1} : {for (final e in groups) e.$1};
    }
    final openSet = _open ?? <String>{};
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      SearchTextField(controller: _searchCtrl, hint: s.search, onChanged: (_) => setState(() {}), onClear: () => setState(() {})),
      for (final (g, types) in groups)
        Builder(builder: (_) {
          final shown = q.isEmpty ? types : types.where((t) => foldSearchText(t.label).contains(q)).toList();
          if (shown.isEmpty) return const SizedBox.shrink();
          final open = q.isNotEmpty || openSet.contains(g);
          final keys = [for (final t in types) t.key];
          final on = keys.where(widget.selectedTypes.contains).length;
          final allOn = on == keys.length;
          return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
            InkWell(
              onTap: q.isNotEmpty ? null : () => setState(() { _open ??= <String>{}; open ? _open!.remove(g) : _open!.add(g); }),
              child: Padding(
                padding: const EdgeInsets.only(top: 14, bottom: 6),
                child: Row(children: [
                  Expanded(
                    child: Text(_groupLabel(s, g).toUpperCase(),
                        style: TextStyle(fontSize: 11, fontWeight: FontWeight.w700, letterSpacing: 0.6, color: AppTheme.textMuted)),
                  ),
                  if (on > 0) Text('$on/${keys.length}', style: TextStyle(fontSize: 11, color: AppTheme.textMuted)),
                  const SizedBox(width: 4),
                  Checkbox(
                    visualDensity: VisualDensity.compact,
                    value: allOn ? true : (on == 0 ? false : null),
                    tristate: true,
                    onChanged: (_) => widget.onToggleMany(keys, !allOn),
                  ),
                  Icon(open ? Icons.expand_less : Icons.expand_more, size: 18, color: AppTheme.textMuted),
                ]),
              ),
            ),
            if (open)
              Wrap(
                spacing: 10,
                runSpacing: 10,
                children: [
                  for (final t in shown)
                    MouseRegion(
                      cursor: SystemMouseCursors.click,
                      child: FilterChip(
                        avatar: Icon(t.icon, size: 16,
                            color: widget.selectedTypes.contains(t.key) ? Colors.white : AppTheme.textSecondary),
                        label: Text(t.label),
                        selected: widget.selectedTypes.contains(t.key),
                        onSelected: (_) => widget.onToggle(t.key),
                        selectedColor: AppTheme.primary,
                        labelStyle: TextStyle(
                            color: widget.selectedTypes.contains(t.key) ? Colors.white : AppTheme.textPrimary),
                        checkmarkColor: Colors.white,
                        showCheckmark: false,
                      ),
                    ),
                ],
              ),
          ]);
        }),
    ]);
  }
}

class _TypeEntry {
  final String key;
  final String label;
  final IconData icon;
  const _TypeEntry(this.key, this.label, this.icon);

  /// Nhóm hiển thị của loại dữ liệu (không có trong bảng thì vào nhóm "Nhân sự & hệ thống").
  String get group => _typeGroup[key] ?? 'CORE';
}

/// Nhóm hiển thị theo thứ tự; khoá nhóm khớp nhóm tính năng ở hộp "Sửa công ty" (riêng CORE và KPIFLOW dành cho Excel).
const List<String> _groupOrder = ['CORE', 'ATTENDANCE', 'SHIFT', 'LEAVE', 'PAYROLL', 'CONTRACT', 'KPIFLOW'];

/// Loại dữ liệu → nhóm, theo thứ tự hiển thị trong nhóm.
const Map<String, String> _typeGroup = {
  'employee': 'CORE', 'department': 'CORE', 'position': 'CORE', 'job_history': 'CORE', 'dependent': 'CORE',
  'role': 'CORE', 'user_role': 'CORE', 'company_setting': 'CORE',
  'attendance': 'ATTENDANCE', 'attendance_request': 'ATTENDANCE', 'timeclock_device': 'ATTENDANCE', 'timeclock_code': 'ATTENDANCE',
  'timeclock_punch': 'ATTENDANCE',
  'shift': 'SHIFT', 'shift_assignment': 'SHIFT', 'shift_rotation': 'SHIFT', 'shift_registration_round': 'SHIFT',
  'work_location': 'SHIFT', 'work_calendar': 'SHIFT', 'holiday': 'SHIFT',
  'leave_type': 'LEAVE', 'leave_request': 'LEAVE', 'leave_grant': 'LEAVE', 'leave_accrual_rule': 'LEAVE',
  'salary_grade': 'PAYROLL', 'salary_formula': 'PAYROLL', 'formula_variable': 'PAYROLL', 'payroll': 'PAYROLL',
  'time_band': 'PAYROLL', 'salary_grade_band_rate': 'PAYROLL', 'piece_product': 'PAYROLL', 'piece_price': 'PAYROLL',
  'piece_entry': 'PAYROLL',
  'labor_contract': 'CONTRACT', 'contract_allowance': 'CONTRACT', 'document_type': 'CONTRACT',
  'kpi_set': 'KPIFLOW', 'kpi_assignment': 'KPIFLOW', 'kpi_target': 'KPIFLOW', 'kpi_entry': 'KPIFLOW',
  'workflow_template': 'KPIFLOW',
};

String _groupLabel(AppLocalizations s, String g) => switch (g) {
      'CORE' => s.excelGroupCore,
      'ATTENDANCE' => s.featureGroupAttendance,
      'SHIFT' => s.featureGroupShift,
      'LEAVE' => s.featureGroupLeave,
      'PAYROLL' => s.featureGroupPayroll,
      'CONTRACT' => s.featureGroupContract,
      'KPIFLOW' => s.excelGroupKpiFlow,
      _ => g,
    };

