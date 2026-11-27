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

part 'excel_import_export_cards.dart';
part 'excel_import_export_history.dart';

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
    _TypeEntry('salary_grade_band', s.excelModuleGradeBand,        Icons.timelapse_outlined),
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
    final allTypes = [
      ..._buildTypes(s).where((t) => _meta.containsKey(t.key)),
      // Loại động theo công ty (mỗi bảng dữ liệu tuỳ biến một loại), tên lấy từ máy chủ
      for (final k in _meta.keys.where(ExcelTypeLabels.isDynamic)) _TypeEntry(k, _meta[k]!.label ?? k, Icons.table_chart_outlined),
    ];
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
  String get group => ExcelTypeLabels.isDynamic(key) ? 'DATA' : (_typeGroup[key] ?? 'CORE');
}

/// Nhóm hiển thị theo thứ tự; khoá nhóm khớp nhóm tính năng ở hộp "Sửa công ty" (riêng CORE và KPIFLOW dành cho Excel).
const List<String> _groupOrder = ['CORE', 'ATTENDANCE', 'SHIFT', 'LEAVE', 'PAYROLL', 'CONTRACT', 'KPIFLOW', 'DATA'];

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
  'salary_grade_band': 'PAYROLL', 'piece_product': 'PAYROLL', 'piece_price': 'PAYROLL',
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
      'DATA' => s.ctTitle,
      _ => g,
    };

