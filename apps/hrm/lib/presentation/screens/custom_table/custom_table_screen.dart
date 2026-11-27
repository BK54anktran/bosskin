import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/models/department_model.dart';
import 'package:bosskin_core/data/services/department_service.dart';
import 'package:bosskin_core/core/utils/file_picker_excel_utils.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';
import '../../../data/models/custom_table.dart';
import '../../../data/repositories/custom_table_repository.dart';
import '../../../data/repositories/universal_excel_repository.dart';
import '../../widgets/ct_choice_field.dart';
import '../../widgets/ct_grouped_table.dart';
import '../../widgets/ct_info_icon.dart';
import '../../widgets/ct_employee_field.dart';
import '../../widgets/universal_import_preview_dialog.dart';
import 'custom_record_dialog.dart';

/// Màn một bảng dữ liệu tuỳ biến (mở từ menu "Dữ liệu"): tìm kiếm, lọc, phân trang, dòng tổng, thêm / sửa / xoá dòng.
class CustomTableScreen extends StatefulWidget {
  final String code;
  const CustomTableScreen({super.key, required this.code});

  @override
  State<CustomTableScreen> createState() => _CustomTableScreenState();
}

class _CustomTableScreenState extends State<CustomTableScreen> {
  final _repo = CustomTableRepository();
  final _excel = UniversalExcelRepository();
  final _search = TextEditingController();
  CtTable? _table;
  CtRecordPage? _page;
  String? _error;
  bool _loading = false;
  bool _busy = false;
  int _pageNo = 0;
  int _pageSize = 50;
  DateTime? _from;
  DateTime? _to;
  String? _deptId;
  final Set<String> _hiddenCols = {};
  final Set<String> _filterKeys = {};
  final Map<String, String> _filterValues = {};
  final Map<String, TextEditingController> _textCtrls = {};
  List<DepartmentFlat> _departments = const [];
  final Map<int, String> _employeeNames = {};

  @override
  void initState() {
    super.initState();
    _loadTable();
  }

  @override
  void dispose() {
    _search.dispose();
    for (final c in _textCtrls.values) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> _loadTable() async {
    try {
      final t = await _repo.table(widget.code);
      if (!mounted) return;
      setState(() {
        _table = t;
        ExcelTypeLabels.set(_type, t.name);
        _error = null;
        if (t.hasDate && _from == null) {
          _from = companyToday();
          _to = _from;
        }
      });
      if (t.hasEmployee || t.hasDepartment) _loadDepartments();
      await _loadHiddenCols();
      await _loadRows();
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  String? _fmt(DateTime? d) =>
      d == null ? null : DateFormat('yyyy-MM-dd').format(d);

  String get _hiddenColsPref => 'ct_hidden_cols.${widget.code}';

  /// Cột người dùng chọn ẩn (nhớ theo bảng, theo máy); khoá cột đã bị bỏ khỏi bảng thì tự rơi khỏi danh sách.
  Future<void> _loadHiddenCols() async {
    try {
      final prefs = await SharedPreferences.getInstance();
      final saved = prefs.getStringList(_hiddenColsPref) ?? const [];
      if (mounted) setState(() => _hiddenCols..clear()..addAll(saved));
    } catch (_) {}
  }

  Future<void> _toggleColumn(CtTable t, CtColumn c, bool show) async {
    final key = c.key!;
    final visibleNow = t.listColumns.where((x) => !_hiddenCols.contains(x.key)).length;
    if (!show && visibleNow <= 1) return; // luôn còn ít nhất một cột
    setState(() => show ? _hiddenCols.remove(key) : _hiddenCols.add(key));
    try {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setStringList(_hiddenColsPref, _hiddenCols.toList());
    } catch (_) {}
  }

  List<CtColumn> _visibleCols(CtTable t) {
    final v = t.listColumns.where((c) => !_hiddenCols.contains(c.key)).toList();
    return v.isEmpty ? t.listColumns : v;
  }

  Future<void> _loadRows() async {
    final t = _table;
    if (t == null) return;
    setState(() => _loading = true);
    try {
      final p = await _repo.records(widget.code,
          from: _fmt(_from),
          to: _fmt(_to),
          departmentId: _deptId == null ? null : int.tryParse(_deptId!),
          filters: _filterValues,
          keyword: _search.text,
          page: _pageNo,
          size: _pageSize);
      await _resolveEmployeeNames(t, p);
      if (mounted)
        setState(() {
          _page = p;
          _loading = false;
          _error = null;
        });
    } catch (e) {
      if (mounted)
        setState(() {
          _error = serverMsg(e);
          _loading = false;
        });
    }
  }

  /// Cột Nhân viên thứ hai trở đi chỉ có mã trong dữ liệu: tra tên một lần cho cả trang.
  Future<void> _resolveEmployeeNames(CtTable t, CtRecordPage p) async {
    final owner = t.firstOf('EMPLOYEE')?.key;
    final ids = <int>{};
    for (final c in t.activeColumns
        .where((c) => c.type == 'EMPLOYEE' && c.key != owner)) {
      for (final r in p.items) {
        final v = r.values[c.key];
        if (v is num && !_employeeNames.containsKey(v.toInt()))
          ids.add(v.toInt());
      }
    }
    if (ids.isEmpty) return;
    try {
      final res = await _repo.employeeOptions(ids: ids.toList());
      for (final o in res.items) {
        _employeeNames[o.id] = o.name;
      }
    } catch (_) {}
  }

  void _refilter() {
    _pageNo = 0;
    _loadRows();
  }

  void _snack(String msg, {bool error = false}) =>
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(
          content: Text(msg), backgroundColor: error ? AppTheme.error : null));

  Future<void> _export() async {
    setState(() => _busy = true);
    try {
      // Xuất đúng bộ lọc đang chọn trên màn hình (tìm kiếm, ngày, phòng ban, bộ lọc theo cột)
      final filters = <String, String>{
        if (_search.text.trim().isNotEmpty) 'keyword': _search.text.trim(),
        if (_from != null) 'dateFrom': _fmt(_from)!,
        if (_to != null) 'dateTo': _fmt(_to)!,
        if (_deptId != null) 'departmentIds': _deptId!,
        for (final e in _filterValues.entries) 'col.${e.key}': e.value,
      };
      final f = await _excel.exportAll(types: [_type], filters: filters.isEmpty ? null : {_type: filters});
      await saveFileToDevice(f.bytes, f.filename);
    } catch (e) {
      if (mounted) _snack(serverMsg(e), error: true);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _import() async {
    final s = AppLocalizations.of(context);
    final picked = await pickExcelFile();
    if (picked == null) return;
    setState(() => _busy = true);
    try {
      final diffs = await _excel.previewImport(picked.bytes, picked.filename);
      if (!mounted) return;
      await showInstantDialog<bool>(
        context,
        (ctx) => UniversalImportPreviewDialog(
          diffs: diffs,
          onConfirm: () => _excel.importAll(picked.bytes, picked.filename),
        ),
      );
      if (mounted) {
        _snack(s.importSuccess);
        await _loadRows();
      }
    } catch (e) {
      if (mounted) _snack(serverMsg(e), error: true);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _openRow([CtRecord? r]) async {
    final t = _table!;
    final ok = await showInstantDialog<bool>(
        context, (ctx) => CustomRecordDialog(table: t, record: r),
        barrierDismissible: false);
    if (ok == true) _loadRows();
  }

  Future<void> _deleteRow(CtRecord r) async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context,
        message: s.ctDeleteRowConfirm, confirmLabel: s.delete)) return;
    try {
      await _repo.deleteRecord(widget.code, r.id);
      _loadRows();
    } catch (e) {
      if (mounted)
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(
            content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    }
  }

  String _dateText(Object? v) {
    if (v is! String) return '';
    final d = DateTime.tryParse(v);
    return d == null ? v : DateFormat('dd/MM/yyyy').format(d);
  }

  String _numberText(num v, int decimals) =>
      NumberFormat.decimalPatternDigits(decimalDigits: decimals).format(v);

  String _cell(AppLocalizations s, CtColumn c, CtRecord r) {
    final v = r.values[c.key];
    if (v == null) return '';
    switch (c.type) {
      case 'DATE':
        return _dateText(v);
      case 'NUMBER':
        return v is num ? _numberText(v, c.decimals) : v.toString();
      case 'MONEY':
        return v is num
            ? '${_numberText(v, c.decimals)} ${currencySuffix()}'
            : v.toString();
      case 'BOOL':
        return v == true ? s.ctYes : s.ctNo;
      case 'EMPLOYEE':
        final id = v is num ? v.toInt() : null;
        if (id != null && id == r.employeeId && r.employeeName != null)
          return r.employeeName!;
        return id == null ? '' : (_employeeNames[id] ?? '#$id');
      case 'DEPARTMENT':
        final id = v is num ? v.toInt() : null;
        if (id != null && id == r.departmentId && r.departmentName != null)
          return r.departmentName!;
        return id == null ? '' : '#$id';
      default:
        return v.toString();
    }
  }

  static const _filterTypes = {'EMPLOYEE', 'DEPARTMENT', 'SELECT', 'BOOL', 'TEXT'};

  void _setFilter(String key, String? value) {
    if (value == null || value.trim().isEmpty) {
      _filterValues.remove(key);
    } else {
      _filterValues[key] = value.trim();
    }
    _refilter();
  }

  void _toggleFilter(CtColumn c, bool on) {
    final key = c.key!;
    setState(() {
      if (on) {
        _filterKeys.add(key);
        if (c.type == 'DEPARTMENT') _loadDepartments();
      } else {
        _filterKeys.remove(key);
        _textCtrls.remove(key)?.dispose();
      }
    });
    if (!on && _filterValues.remove(key) != null) _refilter();
  }

  Future<void> _loadDepartments() async {
    if (_departments.isNotEmpty) return;
    try {
      final l = await DepartmentService.instance.getFlat();
      if (mounted) setState(() => _departments = l);
    } catch (_) {}
  }

  String get _type => 'custom_table:${widget.code}';

  Future<void> _template() async {
    setState(() => _busy = true);
    try {
      final f = await _excel.template([_type]);
      await saveFileToDevice(f.bytes, f.filename);
    } catch (e) {
      if (mounted) _snack(serverMsg(e), error: true);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Widget _filterField(AppLocalizations s, CtColumn c) {
    final key = c.key!;
    final v = _filterValues[key];
    final field = switch (c.type) {
      'EMPLOYEE' => CtEmployeeField(
          label: c.displayLabel, value: v == null ? null : int.tryParse(v), filter: true, onChanged: (id) => _setFilter(key, id?.toString())),
      'DEPARTMENT' => CtChoiceField(
          label: c.displayLabel,
          value: v,
          choices: [for (final d in _departments) CtChoice(d.id.toString(), d.name)],
          onChanged: (x) => _setFilter(key, x)),
      'SELECT' => CtChoiceField(
          label: c.displayLabel, value: v, choices: [for (final o in c.options) CtChoice(o, o)], onChanged: (x) => _setFilter(key, x)),
      'BOOL' => CtChoiceField(
          label: c.displayLabel,
          value: v,
          choices: [CtChoice('true', s.ctYes), CtChoice('false', s.ctNo)],
          onChanged: (x) => _setFilter(key, x)),
      _ => TextField(
          controller: _textCtrls.putIfAbsent(key, () => TextEditingController(text: v ?? '')),
          decoration: InputDecoration(labelText: c.displayLabel, isDense: true, suffixIcon: const Icon(Icons.search, size: 18)),
          onChanged: (x) => _setFilter(key, x)),
    };
    return SizedBox(width: 220, child: field);
  }

  Widget _toolbar(AppLocalizations s, CtTable t) {
    final filterable = t.activeColumns.where((c) => _filterTypes.contains(c.type)).toList();
    final addButton = t.canEdit
        ? FilledButton.icon(
            onPressed: () => _openRow(),
            icon: const Icon(Icons.add, size: 18),
            label: Text(t.addLabel ?? s.ctAddRow))
        : null;
    final columnsButton = MenuAnchor(
      menuChildren: [
        for (final c in t.listColumns)
          CheckboxMenuButton(
            closeOnActivate: false,
            value: !_hiddenCols.contains(c.key),
            onChanged: (v) => _toggleColumn(t, c, v == true),
            child: Text(c.displayLabel),
          ),
      ],
      builder: (context, controller, _) => IconButton(
        tooltip: s.ctColumns,
        icon: const Icon(Icons.view_column_outlined),
        onPressed: () => controller.isOpen ? controller.close() : controller.open(),
      ),
    );
    final moreButton = PopupMenuButton<String>(
      tooltip: s.ctMoreActions,
      icon: const Icon(Icons.more_vert),
      enabled: !_busy,
      onSelected: (v) {
        switch (v) {
          case 'export':
            _export();
          case 'import':
            _import();
          case 'template':
            _template();
        }
      },
      itemBuilder: (_) => [
        PopupMenuItem(value: 'export', child: Text(s.exportExcel)),
        if (t.canEdit) PopupMenuItem(value: 'import', child: Text(s.importExcel)),
        if (t.canEdit) PopupMenuItem(value: 'template', child: Text(s.excelDownloadTemplate)),
      ],
    );
    final searchField = SearchTextField(
      controller: _search,
      hint: s.ctSearchHint,
      onChanged: (_) => _refilter(),
      onClear: () {
        _search.clear();
        _refilter();
      },
    );
    final fromField = t.hasDate
        ? DateField(
            label: s.ctDateFrom,
            value: _from,
            onChanged: (d) {
              if (d == null) return;
              _from = d;
              if (_to != null && _to!.isBefore(d)) _to = d;
              _refilter();
            })
        : null;
    final toField = t.hasDate
        ? DateField(
            label: s.ctDateTo,
            value: _to,
            onChanged: (d) {
              if (d == null) return;
              _to = d;
              if (_from != null && _from!.isAfter(d)) _from = d;
              _refilter();
            })
        : null;
    final deptField = (t.hasEmployee || t.hasDepartment)
        ? CtChoiceField(
            label: s.department,
            value: _deptId,
            choices: [for (final d in _departments) CtChoice(d.id.toString(), d.name)],
            onChanged: (v) {
              setState(() => _deptId = v);
              _refilter();
            })
        : null;
    final filterButton = filterable.isNotEmpty
        ? MenuAnchor(
            menuChildren: [
              for (final c in filterable)
                CheckboxMenuButton(
                  closeOnActivate: false,
                  value: _filterKeys.contains(c.key),
                  onChanged: (v) => _toggleFilter(c, v == true),
                  child: Text(c.displayLabel),
                ),
            ],
            builder: (context, controller, _) => OutlinedButton.icon(
              onPressed: () => controller.isOpen ? controller.close() : controller.open(),
              icon: const Icon(Icons.filter_list, size: 18),
              label: Text(_filterKeys.isEmpty ? s.ctFilter : '${s.ctFilter} (${_filterKeys.length})'),
            ),
          )
        : null;
    final active = [for (final c in filterable) if (_filterKeys.contains(c.key)) _filterField(s, c)];
    return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
      LayoutBuilder(builder: (context, box) {
        if (box.maxWidth >= 720) {
          // Rộng: ô lọc và nút Nhập / cột / ⋮ cùng một hàng, nút sát mép phải
          return Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
            Expanded(
                child: Wrap(spacing: 12, runSpacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: [
              SizedBox(width: 220, child: searchField),
              if (fromField != null) SizedBox(width: 145, child: fromField),
              if (toField != null) SizedBox(width: 145, child: toField),
              if (deptField != null) SizedBox(width: 160, child: deptField),
              if (filterButton != null) filterButton,
            ])),
            const SizedBox(width: 12),
            if (addButton != null) addButton,
            columnsButton,
            moreButton,
          ]);
        }
        // Điện thoại, 3 hàng: tìm kiếm + Nhập · hai ô ngày giãn đều · phòng ban + Bộ lọc + cột + ⋮
        return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Row(children: [
            Expanded(child: searchField),
            if (addButton != null) ...[const SizedBox(width: 12), addButton],
          ]),
          if (fromField != null && toField != null) ...[
            const SizedBox(height: 12),
            Row(children: [Expanded(child: fromField), const SizedBox(width: 12), Expanded(child: toField)]),
          ],
          const SizedBox(height: 12),
          Row(children: [
            if (deptField != null) Expanded(child: deptField) else const Spacer(),
            if (filterButton != null) ...[const SizedBox(width: 12), filterButton],
            columnsButton,
            moreButton,
          ]),
        ]);
      }),
      if (active.isNotEmpty) ...[
        const SizedBox(height: 12),
        Wrap(spacing: 12, runSpacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: active),
      ],
    ]);
  }

  Widget _wideTable(AppLocalizations s, CtTable t, CtRecordPage p) {
    final cols = _visibleCols(t);
    // Mọi bảng dùng chung CtGroupedTable: tiêu đề đứng yên khi cuộn dọc (có nhóm thì 2 tầng).
    return Container(
      decoration: BoxDecoration(
          color: AppTheme.background, border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(10)),
      clipBehavior: Clip.antiAlias,
      width: double.infinity,
      child: CtGroupedTable(
        columns: cols,
        rows: p.items,
        cellText: (c, r) => _cell(s, c, r),
        actions: t.canEdit
            ? (r) => r.canEdit
                ? Row(mainAxisSize: MainAxisSize.min, children: [
                    IconButton(tooltip: s.edit, icon: const Icon(Icons.edit_outlined, size: 18), onPressed: () => _openRow(r)),
                    IconButton(
                        tooltip: s.delete,
                        icon: const Icon(Icons.delete_outline, size: 18, color: AppTheme.error),
                        onPressed: () => _deleteRow(r)),
                  ])
                : const SizedBox.shrink()
            : null,
      ),
    );
  }

  Widget _cards(AppLocalizations s, CtTable t, CtRecordPage p) {
    final cols = _visibleCols(t);
    return Column(children: [
      for (final r in p.items)
        SpacedCard(
          child: Padding(
            padding: const EdgeInsets.all(12),
            child:
                Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Row(children: [
                Expanded(
                    child: Text(cols.isEmpty ? '' : _cell(s, cols.first, r),
                        style: const TextStyle(fontWeight: FontWeight.w700),
                        overflow: TextOverflow.ellipsis)),
                if (t.canEdit && r.canEdit) ...[
                  IconButton(
                      tooltip: s.edit,
                      icon: const Icon(Icons.edit_outlined, size: 18),
                      onPressed: () => _openRow(r)),
                  IconButton(
                      tooltip: s.delete,
                      icon: const Icon(Icons.delete_outline,
                          size: 18, color: AppTheme.error),
                      onPressed: () => _deleteRow(r)),
                ],
              ]),
              for (final c in cols.skip(1))
                if (_cell(s, c, r).isNotEmpty)
                  Padding(
                    padding: const EdgeInsets.only(top: 4),
                    child: Row(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Expanded(
                              flex: 2,
                              child: Row(mainAxisSize: MainAxisSize.min, children: [
                                Flexible(
                                    child: Text(c.displayLabel,
                                        style: TextStyle(fontSize: 12, color: AppTheme.textSecondary))),
                                if (c.description != null) CtInfoIcon(c.description!),
                              ])),
                          Expanded(
                              flex: 3,
                              child: Text(_cell(s, c, r),
                                  textAlign: TextAlign.end)),
                        ]),
                  ),
            ]),
          ),
        ),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_error != null && _table == null)
      return Center(
          child: Text(_error!, style: const TextStyle(color: AppTheme.error)));
    final t = _table;
    if (t == null) return const Center(child: CircularProgressIndicator());
    final p = _page;
    final wide = MediaQuery.sizeOf(context).width >= 760;
    final pager = (p == null || p.items.isEmpty)
        ? null
        : PaginationBar(
            total: p.total,
            page: _pageNo,
            pageSize: _pageSize,
            onPageSizeChanged: (v) {
              _pageSize = v;
              _pageNo = 0;
              _loadRows();
            },
            onPrev: _pageNo > 0
                ? () {
                    _pageNo--;
                    _loadRows();
                  }
                : null,
            onNext: (_pageNo + 1) * _pageSize < p.total
                ? () {
                    _pageNo++;
                    _loadRows();
                  }
                : null,
          );
    return Column(children: [
      Expanded(
        child: ListView(padding: EdgeInsets.all(wide ? 16 : 12), children: [
          _toolbar(s, t),
          const SizedBox(height: CardSpacing.gap),
          if (_error != null)
            Padding(
                padding: const EdgeInsets.only(bottom: 12),
                child: Text(_error!,
                    style: const TextStyle(color: AppTheme.error))),
          if (p == null || _loading && p.items.isEmpty)
            const Padding(
                padding: EdgeInsets.all(24),
                child: Center(child: CircularProgressIndicator()))
          else if (p.items.isEmpty)
            EmptyState(icon: Icons.table_chart_outlined, message: s.ctNoRows)
          else
            wide ? _wideTable(s, t, p) : _cards(s, t, p),
        ]),
      ),
      if (pager != null) pager,
    ]);
  }
}
