import 'package:bosskin/core/constants/hrm_routes.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/file_picker_excel_utils.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin/data/services/company_feature_service.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import '../../../data/models/salary_grade.dart';
import '../../../data/models/setup_progress.dart';
import '../../../data/repositories/salary_grade_repository.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import 'package:bosskin_core/data/services/position_service.dart';
import '../../../data/repositories/setup_repository.dart';
import '../../../data/repositories/universal_excel_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import '../../widgets/ai_json_import_dialog.dart';
import '../../widgets/ai_pack_dialog.dart';
import '../../widgets/editable_rows_grid.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import '../../widgets/excel_template_button.dart';
import '../../widgets/universal_import_preview_dialog.dart';

/// Thiết lập nhanh cho công ty mới: 5 bước (công ty → phòng ban → chức vụ → bậc lương và ca → nhân viên).
/// Mỗi bước nhập bằng bảng tại chỗ, file Excel hoặc mở màn quản lý; bảng và file đều đi qua đúng đường xem trước / nhập của Excel chung.
/// Route: /quick-setup
class QuickSetupScreen extends StatefulWidget {
  const QuickSetupScreen({super.key});

  @override
  State<QuickSetupScreen> createState() => _QuickSetupScreenState();
}

enum _Mode { grid, excel, form }

/// Một bảng nhập của bước: module Excel + các cột hiện trong bảng.
class _TableDef {
  final String type;
  final List<String> columns;
  final String route;
  const _TableDef(this.type, this.columns, this.route);
}

class _StepDef {
  final String key;
  final List<_TableDef> tables;
  const _StepDef(this.key, this.tables);
}

const _steps = <_StepDef>[
  _StepDef('company', []),
  _StepDef('departments', [
    _TableDef(
        'department',
        ['department.code', 'department.name', 'department.parentCode'],
        AppRoutes.departments),
  ]),
  _StepDef('positions', [
    _TableDef(
        'position',
        ['position.code', 'position.name', 'position.departmentCode'],
        AppRoutes.departments),
  ]),
  _StepDef('payShift', [
    _TableDef(
        'salary_grade',
        ['grade.code', 'grade.name', 'grade.payType', 'grade.baseRate'],
        HrmRoutes.payroll),
    _TableDef(
        'shift',
        [
          'shift.code',
          'shift.name',
          'shift.startTime',
          'shift.endTime',
          'shift.breakStart',
          'shift.breakEnd'
        ],
        HrmRoutes.shifts),
  ]),
  _StepDef('employees', [
    _TableDef(
        'employee',
        [
          'employee.fullName',
          'employee.email',
          'employee.joinDate',
          'employee.phone',
          'employee.departmentCode',
          'employee.positionCode',
          'employee.salaryGradeCode',
        ],
        HrmRoutes.employees),
  ]),
];

class _QuickSetupScreenState extends State<QuickSetupScreen> {
  final _setupRepo = SetupRepository();
  final _excelRepo = UniversalExcelRepository();

  final _deptService = DepartmentService.instance;
  final _positionService = PositionService.instance;
  final _gradeRepo = SalaryGradeRepository();
  List<DepartmentFlat> _depts = const [];
  List<PositionModel> _positions = const [];
  List<SalaryGrade> _grades = const [];

  SetupProgress? _progress;
  Map<String, List<ExcelColumnMeta>> _meta = const {};
  bool _loading = true;
  bool _featureOff = false;
  int _stepIndex = 0;
  int _tableIndex = 0;
  _Mode _mode = _Mode.grid;
  final Map<String, GlobalKey<EditableRowsGridState>> _gridKeys = {};

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final results =
          await Future.wait([_setupRepo.getProgress(), _setupRepo.getColumns()]);
      if (!mounted) return;
      final progress = results[0] as SetupProgress;
      _loadOptions();
      setState(() {
        _progress = progress;
        _meta = results[1] as Map<String, List<ExcelColumnMeta>>;
        _loading = false;
        // Mở đúng bước đầu tiên chưa xong (lần đầu vào màn)
        if (_stepIndex == 0) {
          final i = _steps.indexWhere((st) => !progress.isDone(st.key));
          _stepIndex = i < 0 ? 0 : i;
        }
      });
    } catch (e) {
      if (!mounted) return;
      final msg = serverMsg(e);
      // Công ty chưa bật tính năng Excel: màn này dùng chung API nhập Excel nên hiện thông báo trong màn, không báo lỗi đỏ.
      final off = msg == serverKeyMsg('error.company.feature_disabled');
      setState(() {
        _loading = false;
        _featureOff = off;
      });
      if (!off) _showError(msg);
    }
  }

  bool get _aiEnabled => AuthService.instance.currentUser?.hasFeature('AI_PACK') ?? false;

  Future<void> _refreshProgress() async {
    try {
      final p = await _setupRepo.getProgress();
      if (mounted) setState(() => _progress = p);
    } catch (_) {}
    await _loadOptions();
  }

  /// Danh sách phòng ban / chức vụ / bậc lương đã có, để các cột tham chiếu trong bảng là ô chọn. Thiếu quyền xem thì để trống (vẫn dán / gõ được).
  Future<void> _loadOptions() async {
    Future<T> safe<T>(Future<T> f, T fallback) async {
      try {
        return await f;
      } catch (_) {
        return fallback;
      }
    }

    final r = await Future.wait([
      safe<List<DepartmentFlat>>(_deptService.getFlat(), const []),
      safe<List<PositionModel>>(_positionService.getAll(), const []),
      safe<List<SalaryGrade>>(_gradeRepo.getAll(), const []),
    ]);
    if (!mounted) return;
    setState(() {
      _depts = r[0] as List<DepartmentFlat>;
      _positions = r[1] as List<PositionModel>;
      _grades = r[2] as List<SalaryGrade>;
    });
  }

  void _showError(String msg) {
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
          content: Text(msg),
          backgroundColor: AppTheme.error,
          behavior: SnackBarBehavior.floating),
    );
  }

  String _stepName(AppLocalizations s, String key) => switch (key) {
        'company' => s.quickSetupStepCompany,
        'departments' => s.quickSetupStepDepartments,
        'positions' => s.quickSetupStepPositions,
        'payShift' => s.quickSetupStepPayShift,
        'employees' => s.quickSetupStepEmployees,
        _ => key,
      };

  String _tableName(AppLocalizations s, String type) => switch (type) {
        'salary_grade' => s.quickSetupGrades,
        'shift' => s.quickSetupShifts,
        _ => '',
      };

  List<GridOption> _deptOptions() => [for (final d in _depts) GridOption(d.code, '${d.code} — ${d.name}')];

  List<GridOption> _payTypeOptions(AppLocalizations s) => [
        GridOption('DAILY', s.payTypeDaily),
        GridOption('HOURLY', s.payTypeHourly),
        GridOption('MONTHLY', s.payTypeMonthly),
        if (CompanyFeatureService.instance.piece) GridOption('PIECE', s.payTypePiece),
      ];

  List<GridColumn> _columnsOf(_TableDef t) {
    final s = AppLocalizations.of(context);
    final cols = _meta[t.type] ?? const <ExcelColumnMeta>[];
    return t.columns.map((k) {
      final found = cols.where((c) => c.key == k);
      final label = found.isEmpty ? k : found.first.label;
      switch (k) {
        case 'department.parentCode':
          return GridColumn(key: k, label: label, options: _deptOptions(), alsoFromColumn: 'department.code');
        case 'position.departmentCode':
        case 'employee.departmentCode':
          return GridColumn(key: k, label: label, options: _deptOptions());
        case 'employee.positionCode':
          return GridColumn(key: k, label: label, options: [
            for (final p in _positions)
              GridOption(p.code, p.common ? '${p.code} — ${p.name}' : '${p.code} — ${p.name} (${p.departmentName})'),
          ]);
        case 'employee.salaryGradeCode':
          return GridColumn(key: k, label: label, options: [for (final g in _grades) GridOption(g.code, '${g.code} — ${g.name}')]);
        case 'grade.payType':
          return GridColumn(key: k, label: label, width: 170, options: _payTypeOptions(s));
        case 'employee.joinDate':
          return GridColumn(key: k, label: label, width: 170, isDate: true);
      }
      return GridColumn(key: k, label: label);
    }).toList();
  }

  // ── Xem trước + nhập ────────────────────────────────────────────────────────

  Future<void> _submitRows(_TableDef t, List<Map<String, String>> rows) async {
    final s = AppLocalizations.of(context);
    try {
      final diffs = await _excelRepo.previewRows(t.type, rows);
      if (!mounted) return;
      await showInstantDialog<bool>(
        context,
        (ctx) => UniversalImportPreviewDialog(
          diffs: diffs,
          onConfirm: () async {
            final result = await _excelRepo.importRows(t.type, rows);
            if (!mounted) return;
            _gridKeys[t.type]?.currentState?.clear();
            _showSaved(s.quickSetupSaved(result.ok));
            await _refreshProgress();
          },
        ),
      );
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    }
  }

  void _showSaved(String msg) {
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
          content: Text(msg),
          backgroundColor: AppTheme.success,
          behavior: SnackBarBehavior.floating),
    );
  }

  Future<void> _pickAndPreviewFile() async {
    final s = AppLocalizations.of(context);
    final file = await pickExcelFile();
    if (file == null || !mounted) return;
    try {
      if (looksLikeAiJson(file.bytes)) {
        if (await showAiJsonFilePreview(context, file.bytes)) await _refreshProgress();
        return;
      }
      final diffs = await _excelRepo.previewImport(file.bytes, file.filename);
      if (!mounted) return;
      await showInstantDialog<bool>(
        context,
        (ctx) => UniversalImportPreviewDialog(
          diffs: diffs,
          onConfirm: () async {
            final result =
                await _excelRepo.importAll(file.bytes, file.filename);
            if (!mounted) return;
            _showSaved(s.quickSetupSaved(result.ok));
            await _refreshProgress();
          },
        ),
      );
    } catch (e) {
      if (mounted) _showError(serverMsg(e));
    }
  }

  void _goStep(int i) {
    setState(() {
      _stepIndex = i.clamp(0, _steps.length - 1);
      _tableIndex = 0;
      _mode = _Mode.grid;
    });
    _refreshProgress();
  }

  // ── Giao diện ───────────────────────────────────────────────────────────────

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Scaffold(
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : _featureOff
              ? EmptyState(
                  icon: Icons.lock_outline,
                  message: serverKeyMsg('error.company.feature_disabled'),
                )
              : LayoutBuilder(builder: (context, c) {
                  final wide = c.maxWidth >= 860;
                  final content = _content(s);
                  if (wide) {
                    return Row(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        SizedBox(width: 280, child: _stepList(s)),
                        VerticalDivider(width: 1, color: AppTheme.border),
                        Expanded(child: content),
                      ],
                    );
                  }
                  return Column(
                    children: [
                      _stepChips(s),
                      Divider(height: 1, color: AppTheme.border),
                      Expanded(child: content),
                    ],
                  );
                }),
    );
  }

  Widget _stepIcon(int i, bool done, bool selected) {
    if (done) {
      return CircleAvatar(
        radius: 14,
        backgroundColor: AppTheme.success,
        child: const Icon(Icons.check, size: 16, color: Colors.white),
      );
    }
    return CircleAvatar(
      radius: 14,
      backgroundColor: selected ? AppTheme.primary : AppTheme.surfaceAlt,
      child: Text('${i + 1}',
          style: TextStyle(
              fontSize: 13,
              color: selected ? Colors.white : AppTheme.textSecondary)),
    );
  }

  int get _doneCount => _steps.where((st) => _progress?.isDone(st.key) ?? false).length;

  Widget _progressBar({double height = 6}) => ClipRRect(
        borderRadius: BorderRadius.circular(height),
        child: LinearProgressIndicator(
          value: _doneCount / _steps.length,
          minHeight: height,
          backgroundColor: AppTheme.surfaceAlt,
          color: AppTheme.success,
        ),
      );

  Widget _stepList(AppLocalizations s) {
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        Container(
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            color: AppTheme.background,
            borderRadius: BorderRadius.circular(12),
            border: Border.all(color: AppTheme.border),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(children: [
                Icon(Icons.rocket_launch_outlined, size: 18, color: AppTheme.primary),
                const SizedBox(width: 8),
                Text('$_doneCount/${_steps.length}',
                    style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
              ]),
              const SizedBox(height: 10),
              _progressBar(),
              const SizedBox(height: 10),
              Text(s.quickSetupIntro, style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
            ],
          ),
        ),
        const SizedBox(height: 14),
        for (var i = 0; i < _steps.length; i++)
          ListTile(
            selected: i == _stepIndex,
            selectedTileColor: AppTheme.tint(AppTheme.primary),
            shape:
                RoundedRectangleBorder(borderRadius: BorderRadius.circular(10)),
            leading: _stepIcon(
                i, _progress?.isDone(_steps[i].key) ?? false, i == _stepIndex),
            title: Text(_stepName(s, _steps[i].key),
                style: TextStyle(
                    fontWeight:
                        i == _stepIndex ? FontWeight.w600 : FontWeight.w400)),
            subtitle: _steps[i].key == 'positions'
                ? Text(s.quickSetupStepOptional)
                : null,
            onTap: () => _goStep(i),
          ),
      ],
    );
  }

  Widget _stepChips(AppLocalizations s) {
    return Column(mainAxisSize: MainAxisSize.min, children: [
      _chipRow(s),
      _progressBar(height: 3),
    ]);
  }

  Widget _chipRow(AppLocalizations s) {
    return SizedBox(
      height: 56,
      child: ListView.separated(
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 10),
        itemCount: _steps.length,
        separatorBuilder: (_, __) => const SizedBox(width: 8),
        itemBuilder: (_, i) {
          final done = _progress?.isDone(_steps[i].key) ?? false;
          return ChoiceChip(
            selected: i == _stepIndex,
            avatar: done
                ? Icon(Icons.check, size: 16, color: AppTheme.success)
                : null,
            label: Text('${i + 1}. ${_stepName(s, _steps[i].key)}'),
            onSelected: (_) => _goStep(i),
          );
        },
      ),
    );
  }

  Widget _content(AppLocalizations s) {
    final step = _steps[_stepIndex];
    final last = _stepIndex == _steps.length - 1;
    return Padding(
      padding: const EdgeInsets.all(20),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(s.quickSetupStepOf(_stepIndex + 1, _steps.length),
              style: TextStyle(
                  color: AppTheme.primary,
                  fontSize: 13,
                  fontWeight: FontWeight.w600)),
          const SizedBox(height: 4),
          Text(_stepName(s, step.key),
              style:
                  const TextStyle(fontSize: 22, fontWeight: FontWeight.w700)),
          const SizedBox(height: 14),
          if (step.tables.isEmpty)
            Expanded(child: _companyStep(s))
          else ...[
            _modeBar(s, step),
            const SizedBox(height: 12),
            Expanded(child: _modeBody(s, step)),
          ],
          const SizedBox(height: 12),
          Divider(height: 1, color: AppTheme.border),
          const SizedBox(height: 12),
          Row(
            children: [
              OutlinedButton.icon(
                onPressed: _stepIndex == 0 ? null : () => _goStep(_stepIndex - 1),
                icon: const Icon(Icons.arrow_back, size: 18),
                label: Text(s.quickSetupBack),
              ),
              const Spacer(),
              if (!last && step.tables.isNotEmpty)
                TextButton(onPressed: () => _goStep(_stepIndex + 1), child: Text(s.quickSetupSkip)),
              const SizedBox(width: 8),
              FilledButton.icon(
                onPressed: () => last ? context.go(AppRoutes.dashboard) : _goStep(_stepIndex + 1),
                icon: Icon(last ? Icons.check : Icons.arrow_forward, size: 18),
                iconAlignment: IconAlignment.end,
                label: Text(last ? s.quickSetupFinish : s.quickSetupNext),
              ),
            ],
          ),
        ],
      ),
    );
  }

  Widget _companyStep(AppLocalizations s) {
    return Align(
      alignment: Alignment.topLeft,
      child: Container(
        constraints: const BoxConstraints(maxWidth: 560),
        padding: const EdgeInsets.all(20),
        decoration: BoxDecoration(
          color: AppTheme.background,
          borderRadius: BorderRadius.circular(14),
          border: Border.all(color: AppTheme.border),
        ),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            CircleAvatar(
              radius: 22,
              backgroundColor: AppTheme.tint(AppTheme.primary),
              child: Icon(Icons.business_outlined, color: AppTheme.primary),
            ),
            const SizedBox(height: 14),
            Text(s.quickSetupFormHint, style: TextStyle(color: AppTheme.textSecondary)),
            const SizedBox(height: 16),
            FilledButton.icon(
              onPressed: () => context.go(AppRoutes.companySettings),
              icon: const Icon(Icons.settings_outlined, size: 18),
              label: Text(s.companySettings),
            ),
          ],
        ),
      ),
    );
  }

  Widget _modeBar(AppLocalizations s, _StepDef step) {
    return Wrap(
      spacing: 12,
      runSpacing: 8,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        SegmentedButton<_Mode>(
          showSelectedIcon: false,
          segments: [
            ButtonSegment(value: _Mode.grid, label: Text(s.quickSetupModeGrid)),
            ButtonSegment(value: _Mode.form, label: Text(s.quickSetupModeForm)),
            ButtonSegment(
                value: _Mode.excel, label: Text(s.quickSetupModeExcel)),
          ],
          selected: {_mode},
          onSelectionChanged: (v) => setState(() => _mode = v.first),
        ),
        if (step.tables.length > 1 && _mode != _Mode.excel)
          SegmentedButton<int>(
            showSelectedIcon: false,
            segments: [
              for (var i = 0; i < step.tables.length; i++)
                ButtonSegment(
                    value: i, label: Text(_tableName(s, step.tables[i].type))),
            ],
            selected: {_tableIndex},
            onSelectionChanged: (v) => setState(() => _tableIndex = v.first),
          ),
      ],
    );
  }

  Widget _modeBody(AppLocalizations s, _StepDef step) {
    final tableIdx = _tableIndex.clamp(0, step.tables.length - 1);
    final table = step.tables[tableIdx];
    // Giữ mọi bảng của bước luôn nằm trong cây (ẩn đi khi không dùng) để chuyển bảng / chế độ không mất dòng đang gõ.
    final grids = Offstage(
      offstage: _mode != _Mode.grid,
      child: IndexedStack(
        index: tableIdx,
        children: [
          for (final t in step.tables)
            EditableRowsGrid(
              key: _gridKeys.putIfAbsent(
                  t.type, () => GlobalKey<EditableRowsGridState>()),
              columns: _columnsOf(t),
              submitLabel: s.quickSetupPreview,
              onSubmit: (rows) => _submitRows(t, rows),
            ),
        ],
      ),
    );
    final existing = _progress?.counts[table.type] ?? 0;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (existing > 0 && _mode == _Mode.grid)
          Container(
            width: double.infinity,
            margin: const EdgeInsets.only(bottom: 10),
            padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
            decoration: BoxDecoration(
              color: AppTheme.tint(AppTheme.primary),
              borderRadius: BorderRadius.circular(10),
            ),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Icon(Icons.info_outline, size: 16, color: AppTheme.primary),
              const SizedBox(width: 8),
              Expanded(
                child: Text(s.quickSetupExisting(existing),
                    style: TextStyle(color: AppTheme.textPrimary, fontSize: 13)),
              ),
            ]),
          ),
        Expanded(
          child: Stack(fit: StackFit.expand, children: [
            grids,
            if (_mode != _Mode.grid) _otherModeBody(s, step, table),
          ]),
        ),
      ],
    );
  }

  Widget _otherModeBody(AppLocalizations s, _StepDef step, _TableDef table) {
    switch (_mode) {
      case _Mode.grid:
        return const SizedBox.shrink();
      case _Mode.excel:
        return Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.quickSetupExcelHint,
                style: TextStyle(color: AppTheme.textSecondary)),
            const SizedBox(height: 12),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                ExcelTemplateButton(
                    path: '/excel/template',
                    query: {'types': step.tables.map((t) => t.type).toList()}),
                if (_aiEnabled)
                  OutlinedButton.icon(
                    onPressed: () => showAiPackDialog(context,
                        scope: step.tables.map((t) => t.type).toList(), mode: 'SETUP'),
                    icon: const Icon(Icons.auto_awesome_outlined, size: 18),
                    label: Text(s.aiPackTitle),
                  ),
                FilledButton(
                    onPressed: _pickAndPreviewFile,
                    child: Text(s.quickSetupModeExcel)),
              ],
            ),
          ],
        );
      case _Mode.form:
        return Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.quickSetupFormHint,
                style: TextStyle(color: AppTheme.textSecondary)),
            const SizedBox(height: 12),
            OutlinedButton(
                onPressed: () => context.go(table.route),
                child: Text(s.quickSetupOpenScreen)),
          ],
        );
    }
  }
}
