import 'package:flutter/material.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import '../../../data/models/salary_grade.dart';
import '../../../data/models/salary_grade_band.dart';
import '../../../data/repositories/salary_grade_repository.dart';
import '../../../data/repositories/salary_grade_band_repository.dart';
import 'package:bosskin/data/services/company_feature_service.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import '../../widgets/department_picker_field.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:bosskin/l10n/app_localizations.dart';

NumberFormat get _currFmt => moneyNumberFormat();

class SalaryGradeTab extends StatefulWidget {
  const SalaryGradeTab({super.key});

  @override
  State<SalaryGradeTab> createState() => _SalaryGradeTabState();
}

class _SalaryGradeTabState extends State<SalaryGradeTab> {
  final _repo = SalaryGradeRepository();

  bool _loading = true;
  String? _error;
  List<SalaryGrade> _grades = [];
  List<DepartmentFlat> _depts = [];
  int? _filterDeptId;
  int _page = 0;
  int _pageSize = 20;

  List<SalaryGrade> get _pagedGrades {
    final start = _page * _pageSize;
    final end = (start + _pageSize).clamp(0, _grades.length);
    return start >= _grades.length ? [] : _grades.sublist(start, end);
  }
  bool _canEdit = false;

  @override
  void initState() {
    super.initState();
    final user = AuthService.instance.currentUser;
    _canEdit = (user?.isSystemAdmin ?? false) || (user?.can('PAYROLL_CREATE') ?? false);
    _loadDepts();
    _load();
  }

  Future<void> _loadDepts() async {
    try {
      final depts = await DepartmentService.instance.getFlat();
      if (mounted) setState(() => _depts = depts);
    } catch (_) {}
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final grades = await _repo.getAll(departmentId: _filterDeptId);
      if (mounted) setState(() => _grades = grades);
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _openForm([SalaryGrade? existing, SalaryGrade? copyFrom]) async {
    final result = await showDialog<SalaryGrade>(
      context: context,
      builder: (_) => _SalaryGradeDialog(
        existing: existing,
        copyFrom: copyFrom,
        repo: _repo,
      ),
    );
    if (result != null) _load();
  }

  Future<void> _delete(SalaryGrade g) async {
    final s = AppLocalizations.of(context);
    final ok = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        content: Text(s.payGradeDeleteConfirm('${g.code} - ${g.name}')),
        actions: [
          TextButton(onPressed: () => Navigator.pop(ctx, false), child: Text(s.cancel)),
          FilledButton(
            style: FilledButton.styleFrom(backgroundColor: AppTheme.error),
            onPressed: () => Navigator.pop(ctx, true),
            child: Text(s.delete),
          ),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await _repo.delete(g.id);
      _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        // Filter bar
        Container(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 8),
          color: AppTheme.background,
          child: Row(
            children: [
              Expanded(
                child: DepartmentPickerField(
                  departments: _depts,
                  value: _filterDeptId,
                  label: s.department,
                  allowAll: true,
                  compact: true,
                  onChanged: (v) {
                    setState(() => _filterDeptId = v);
                    _load();
                  },
                ),
              ),
              const SizedBox(width: 12),
              if (_canEdit)
                FilledButton.icon(
                  onPressed: () => _openForm(),
                  icon: const Icon(Icons.add, size: 16),
                  label: Text(s.salaryGradeAdd),
                ),
            ],
          ),
        ),
        if (_error != null)
          Padding(
            padding: const EdgeInsets.all(16),
            child: Text(_error!, style: const TextStyle(color: AppTheme.error)),
          ),
        Expanded(
          child: _loading
              ? const Center(child: CircularProgressIndicator())
              : _grades.isEmpty
                  ? Center(child: Text(s.noResults))
                  : RefreshIndicator(
                      onRefresh: _load,
                      child: ListView.separated(
                        padding: const EdgeInsets.all(16),
                        itemCount: _pagedGrades.length,
                        separatorBuilder: (_, __) => const SizedBox(height: 8),
                        itemBuilder: (_, i) => _GradeCard(
                          grade: _pagedGrades[i],
                          canEdit: _canEdit,
                          onEdit: () => _openForm(_pagedGrades[i]),
                          onDuplicate: () => _openForm(null, _pagedGrades[i]),
                          onDelete: () => _delete(_pagedGrades[i]),
                        ),
                      ),
                    ),
        ),
        if (!_loading && _grades.isNotEmpty)
          PaginationBar(
            total: _grades.length,
            page: _page,
            pageSize: _pageSize,
            onPageSizeChanged: (v) => setState(() { _pageSize = v; _page = 0; }),
            onPrev: _page > 0 ? () => setState(() => _page--) : null,
            onNext: (_page + 1) * _pageSize < _grades.length
                ? () => setState(() => _page++)
                : null,
          ),
      ],
    );
  }
}

Color _typeColor(PayType t) => switch (t) {
      PayType.hourly => AppTheme.warning,
      PayType.monthly => AppTheme.secondary,
      PayType.piece => AppTheme.error,
      PayType.daily => AppTheme.primary,
    };

class _GradeCard extends StatelessWidget {
  final SalaryGrade grade;
  final bool canEdit;
  final VoidCallback onEdit, onDuplicate, onDelete;

  const _GradeCard({
    required this.grade,
    required this.canEdit,
    required this.onEdit,
    required this.onDuplicate,
    required this.onDelete,
  });

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final g = grade;
    return Card(
      margin: EdgeInsets.zero,
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Row(
          children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      Text(
                        g.code,
                        style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 15),
                      ),
                      const SizedBox(width: 8),
                      Container(
                        padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                        decoration: BoxDecoration(
                          color: _typeColor(g.payType).withValues(alpha: 0.12),
                          borderRadius: BorderRadius.circular(12),
                        ),
                        child: Text(
                          switch (g.payType) {
                            PayType.hourly => s.payHourShort,
                            PayType.monthly => s.payMonthShort,
                            PayType.daily => s.payDayShort,
                            PayType.piece => s.payPieceShort,
                          },
                          style: TextStyle(
                            fontSize: 11,
                            fontWeight: FontWeight.w600,
                            color: _typeColor(g.payType),
                          ),
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 2),
                  Text(g.name, style: const TextStyle(fontSize: 13)),
                  Text(
                    g.departmentName ?? s.scopeCompanyLabel,
                    style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
                  ),
                  const SizedBox(height: 4),
                  Text(
                    g.payType == PayType.piece
                        ? s.pieceGradeCoefficient(g.pieceCoefficient.toStringAsFixed(4).replaceFirst(RegExp(r'\.?0+$'), ''))
                        : '${_currFmt.format(g.baseRate)}${currencySuffix()} / ${switch (g.payType) { PayType.hourly => s.unitHour, PayType.monthly => s.unitMonth, PayType.daily => s.unitDay, PayType.piece => '' }}',
                    style: const TextStyle(
                      fontWeight: FontWeight.w700,
                      color: AppTheme.secondary,
                      fontSize: 14,
                    ),
                  ),
                ],
              ),
            ),
            if (canEdit) ...[
              IconButton(
                onPressed: onEdit,
                icon: const Icon(Icons.edit_outlined, size: 20),
                color: AppTheme.textSecondary,
              ),
              IconButton(
                onPressed: onDuplicate,
                icon: const Icon(Icons.copy_outlined, size: 20),
                color: AppTheme.textSecondary,
              ),
              IconButton(
                onPressed: onDelete,
                icon: const Icon(Icons.delete_outline, size: 20),
                color: AppTheme.error,
              ),
            ],
          ],
        ),
      ),
    );
  }
}

class _SalaryGradeDialog extends StatefulWidget {
  final SalaryGrade? existing;

  /// Nhân bản: điền sẵn từ bậc này (kể cả khung giờ), chỉ mã bậc để trống; lưu = tạo bậc mới.
  final SalaryGrade? copyFrom;
  final SalaryGradeRepository repo;

  const _SalaryGradeDialog({
    required this.repo,
    this.existing,
    this.copyFrom,
  });

  @override
  State<_SalaryGradeDialog> createState() => _SalaryGradeDialogState();
}

class _SalaryGradeDialogState extends State<_SalaryGradeDialog> {
  final _codeCtrl = TextEditingController();
  final _nameCtrl = TextEditingController();
  final _rateCtrl = TextEditingController();
  final _coefCtrl = TextEditingController(text: '1');
  final _otBaseCtrl = TextEditingController();
  String _payType = 'DAILY';
  bool _saving = false;
  String? _error;

  List<DepartmentFlat> _depts = [];
  int? _deptId;

  /// V97: khung giờ tính lương của bậc theo giờ (khai thẳng ở đây); công tắc tắt = không có khung.
  final _bandRepo = SalaryGradeBandRepository();
  final List<_BandRow> _bands = [];
  bool _bandsOn = false;
  // Tính năng PAY_BAND do system admin bật / tắt cho công ty: tắt thì ẩn khung giờ và không gọi API khung
  bool get _bandFeature => AuthService.instance.currentUser?.hasFeature('PAY_BAND') ?? true;
  bool _hadBands = false;

  @override
  void initState() {
    super.initState();
    _loadDepts();
    final e = widget.existing ?? widget.copyFrom;
    if (e != null) {
      if (widget.existing != null) _codeCtrl.text = e.code;
      _nameCtrl.text = e.name;
      _rateCtrl.text = e.baseRate.toStringAsFixed(0);
      _otBaseCtrl.text = e.baseOtRate == null ? '' : e.baseOtRate!.toStringAsFixed(0);
      _payType = switch (e.payType) {
        PayType.hourly => 'HOURLY',
        PayType.monthly => 'MONTHLY',
        PayType.daily => 'DAILY',
        PayType.piece => 'PIECE',
      };
      _coefCtrl.text = e.pieceCoefficient.toStringAsFixed(4).replaceFirst(RegExp(r'\.?0+$'), '');
      _deptId = e.departmentId;
      if (_payType == 'HOURLY' && _bandFeature) _loadBands(e.id);
    }
  }

  Future<void> _loadBands(int gradeId) async {
    try {
      final list = await _bandRepo.getAll(gradeId);
      if (!mounted) return;
      setState(() {
        for (final b in list) {
          _bands.add(_BandRow(code: b.code, start: b.startHour, end: b.endHour % 24, rate: b.rate.toStringAsFixed(0), otRate: b.otRate == null ? '' : b.otRate!.toStringAsFixed(0)));
        }
        _bandsOn = list.isNotEmpty;
        _hadBands = list.isNotEmpty;
      });
    } catch (_) {}
  }

  Future<void> _loadDepts() async {
    try {
      final depts = await DepartmentService.instance.getFlat();
      if (mounted) setState(() => _depts = depts);
    } catch (_) {}
  }

  @override
  void dispose() {
    _codeCtrl.dispose();
    _nameCtrl.dispose();
    _rateCtrl.dispose();
    _coefCtrl.dispose();
    _otBaseCtrl.dispose();
    for (final b in _bands) {
      b.dispose();
    }
    super.dispose();
  }

  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    if (_codeCtrl.text.isEmpty || _nameCtrl.text.isEmpty) {
      setState(() => _error = s.payFillAllInfo);
      return;
    }
    final isPiece = _payType == 'PIECE';
    final rate = isPiece ? 0.0 : double.tryParse(_rateCtrl.text.replaceAll(',', ''));
    if (rate == null || (!isPiece && rate <= 0)) {
      setState(() => _error = s.payInvalidRate);
      return;
    }
    final coef = isPiece ? double.tryParse(_coefCtrl.text.replaceAll(',', '.').trim()) : null;
    if (isPiece && (coef == null || coef <= 0 || coef > 10)) {
      setState(() => _error = s.pieceCoefficientInvalid);
      return;
    }
    // đơn giá OT cơ bản: bậc theo giờ + công ty bật tăng ca → ghi theo ô (trống = bỏ); đổi sang loại khác → xoá; tăng ca tắt → giữ nguyên
    final otOn = CompanyFeatureService.instance.otEnabled;
    final setOt = _payType != 'HOURLY' ? widget.existing?.baseOtRate != null : otOn;
    final otBase = _payType == 'HOURLY' && otOn ? double.tryParse(_otBaseCtrl.text.replaceAll(',', '').trim()) : null;
    setState(() { _saving = true; _error = null; });
    try {
      SalaryGrade result;
      if (widget.existing == null) {
        result = await widget.repo.create(
          departmentId: _deptId,
          code: _codeCtrl.text.trim(),
          name: _nameCtrl.text.trim(),
          payType: _payType,
          baseRate: rate,
          pieceCoefficient: coef,
          setBaseOtRate: setOt,
          baseOtRate: otBase,
        );
      } else {
        result = await widget.repo.update(
          widget.existing!.id,
          name: _nameCtrl.text.trim(),
          payType: _payType,
          baseRate: rate,
          pieceCoefficient: coef,
          setBaseOtRate: setOt,
          baseOtRate: otBase,
        );
      }
      final useBands = _payType == 'HOURLY' && _bandsOn;
      if (_bandFeature && (useBands || _hadBands)) {
        await _bandRepo.save(result.id, useBands ? [for (final b in _bands) b.toBand(CompanyFeatureService.instance.otEnabled)] : const []);
      }
      if (mounted) Navigator.pop(context, result);
    } catch (e) {
      if (mounted) setState(() { _saving = false; _error = serverMsg(e); });
    }
  }

  Widget _bandRow(AppLocalizations s, int i) {
    final b = _bands[i];
    final hours = [for (var h = 0; h < 24; h++) DropdownMenuItem(value: h, child: Text('${h.toString().padLeft(2, '0')}:00'))];
    final code = TextFormField(
      controller: b.codeCtrl,
      textCapitalization: TextCapitalization.characters,
      decoration: InputDecoration(labelText: s.gradeBandCode),
    );
    final from = AppDropdown<int>(
      value: b.start, label: s.gradeBandFrom, items: hours, onChanged: (v) => setState(() => b.start = v ?? b.start));
    final to = AppDropdown<int>(
      value: b.end, label: s.gradeBandTo, items: hours, onChanged: (v) => setState(() => b.end = v ?? b.end));
    final rate = TextFormField(
      controller: b.rateCtrl,
      decoration: InputDecoration(labelText: s.gradeBandRate, suffixText: currencySuffix()),
      keyboardType: TextInputType.number,
    );
    final ot = CompanyFeatureService.instance.otEnabled;
    final otRate = ot
        ? TextFormField(
            controller: b.otRateCtrl,
            decoration: InputDecoration(labelText: s.gradeBandOtRate, suffixText: currencySuffix()),
            keyboardType: TextInputType.number,
          )
        : null;
    final remove = IconButton(
      icon: const Icon(Icons.delete_outline),
      onPressed: () => setState(() => _bands.removeAt(i).dispose()),
    );
    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: LayoutBuilder(builder: (context, c) {
        if (c.maxWidth >= (ot ? 560 : 440)) {
          // rộng: một hàng
          return Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(flex: 3, child: code),
              const SizedBox(width: 8),
              Expanded(flex: 3, child: from),
              const SizedBox(width: 8),
              Expanded(flex: 3, child: to),
              const SizedBox(width: 8),
              Expanded(flex: 4, child: rate),
              if (otRate != null) ...[const SizedBox(width: 8), Expanded(flex: 4, child: otRate)],
              remove,
            ],
          );
        }
        // hẹp (điện thoại): mỗi khung một thẻ
        return Container(
          padding: const EdgeInsets.fromLTRB(12, 14, 4, 0),
          decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(12)),
          child: Column(
            children: [
              Row(children: [Expanded(child: code), remove]),
              const SizedBox(height: 12),
              Padding(
                padding: const EdgeInsets.only(right: 8),
                child: Row(children: [Expanded(child: from), const SizedBox(width: 8), Expanded(child: to)]),
              ),
              const SizedBox(height: 12),
              Padding(
                padding: const EdgeInsets.only(right: 8, bottom: 12),
                child: otRate == null
                    ? rate
                    : Row(children: [Expanded(child: rate), const SizedBox(width: 8), Expanded(child: otRate)]),
              ),
            ],
          ),
        );
      }),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isEdit = widget.existing != null;
    return AlertDialog(
      title: Text(isEdit ? s.salaryGradeEdit : s.salaryGradeAdd),
      content: SizedBox(
        width: _payType == 'HOURLY' && _bandsOn ? (CompanyFeatureService.instance.otEnabled ? 680 : 560) : 360,
        child: SingleChildScrollView(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (_error != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 13)),
              ),
            if (!isEdit) ...[
              DepartmentPickerField(
                departments: _depts,
                value: _deptId,
                label: s.department,
                allowAll: true,
                allLabel: s.scopeCompanyLabel,
                compact: true,
                onChanged: (v) => setState(() => _deptId = v),
              ),
              const SizedBox(height: 12),
            ],
            if (!isEdit)
              TextFormField(
                controller: _codeCtrl,
                decoration: InputDecoration(labelText: s.salaryGradeCode),
              ),
            if (!isEdit) const SizedBox(height: 12),
            TextFormField(
              controller: _nameCtrl,
              decoration: InputDecoration(labelText: s.salaryGradeName),
            ),
            const SizedBox(height: 12),
            AppDropdown<String>(
              value: _payType,
              label: s.salaryGradePayType,
              items: [
                DropdownMenuItem(value: 'DAILY', child: Text(s.payTypeDaily)),
                DropdownMenuItem(value: 'HOURLY', child: Text(s.payTypeHourly)),
                DropdownMenuItem(value: 'MONTHLY', child: Text(s.payTypeMonthly)),
                if (CompanyFeatureService.instance.piece || _payType == 'PIECE') DropdownMenuItem(value: 'PIECE', child: Text(s.payTypePiece)),
              ],
              onChanged: (v) => setState(() => _payType = v ?? _payType),
            ),
            const SizedBox(height: 12),
            if (_payType == 'PIECE')
              TextFormField(
                controller: _coefCtrl,
                decoration: InputDecoration(labelText: s.pieceCoefficient),
                keyboardType: const TextInputType.numberWithOptions(decimal: true),
              )
            else
              TextFormField(
                controller: _rateCtrl,
                decoration: InputDecoration(
                  labelText: s.baseRate,
                  suffixText: currencySuffix(),
                ),
                keyboardType: TextInputType.number,
              ),
            if (_payType == 'HOURLY' && CompanyFeatureService.instance.otEnabled) ...[
              const SizedBox(height: 12),
              TextFormField(
                controller: _otBaseCtrl,
                decoration: InputDecoration(labelText: s.baseOtRate, suffixText: currencySuffix()),
                keyboardType: TextInputType.number,
              ),
            ],
            if (_payType == 'HOURLY' && _bandFeature) ...[
              SwitchListTile(
                contentPadding: EdgeInsets.zero,
                value: _bandsOn,
                onChanged: (v) => setState(() {
                  _bandsOn = v;
                  if (v && _bands.isEmpty) _bands.add(_BandRow());
                }),
                title: Text(s.gradeBandSwitch),
              ),
              if (_bandsOn) ...[
                const SizedBox(height: 12),
                for (var i = 0; i < _bands.length; i++) _bandRow(s, i),
                Align(
                  alignment: Alignment.centerLeft,
                  child: TextButton.icon(
                    onPressed: () => setState(() => _bands.add(_BandRow())),
                    icon: const Icon(Icons.add, size: 18),
                    label: Text(s.gradeBandAdd),
                  ),
                ),
              ],
            ],
          ],
        ),
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: _saving
              ? const SizedBox(width: 16, height: 16,
                  child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : Text(s.save),
        ),
      ],
    );
  }
}

/// Một dòng khung giờ trong hộp Bậc lương: mã khung, giờ bắt đầu / kết thúc (tròn giờ; kết thúc ≤ bắt đầu = qua nửa đêm), đơn giá một giờ.
class _BandRow {
  final TextEditingController codeCtrl;
  final TextEditingController rateCtrl;
  final TextEditingController otRateCtrl;
  int start;
  int end;

  _BandRow({String code = '', this.start = 7, this.end = 17, String rate = '', String otRate = ''})
      : codeCtrl = TextEditingController(text: code),
        rateCtrl = TextEditingController(text: rate),
        otRateCtrl = TextEditingController(text: otRate);

  /// [withOt]: công ty bật tăng ca → gửi đơn giá OT (trống = dùng đơn giá thường); tắt → giữ nguyên giá trị đã có.
  SalaryGradeBand toBand(bool withOt) => SalaryGradeBand(
        code: codeCtrl.text.trim().toUpperCase(),
        startHour: start,
        endHour: end,
        rate: double.tryParse(rateCtrl.text.replaceAll(',', '').trim()) ?? 0,
        otRate: double.tryParse(otRateCtrl.text.replaceAll(',', '').trim()),
      );

  void dispose() {
    codeCtrl.dispose();
    rateCtrl.dispose();
    otRateCtrl.dispose();
  }
}
