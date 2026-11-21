part of 'excel_import_export_screen.dart';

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
            ? const Color(0xFF7C3AED) // ui: ok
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
                          fontSize: 11, fontWeight: FontWeight.w600, color: color)),
                ),
                Container(
                  padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 1),
                  decoration: BoxDecoration(
                    color: AppTheme.border,
                    borderRadius: BorderRadius.circular(4),
                  ),
                  child: Text(_moduleLabel(s),
                      style: TextStyle(
                          fontSize: 11, color: AppTheme.textSecondary)),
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
                      fontSize: 11, color: AppTheme.textSecondary)),
              if (entry.performedBy != null) ...[
                Text(' · ',
                    style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
                Text(entry.performedBy!,
                    style: TextStyle(
                        fontSize: 11,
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
