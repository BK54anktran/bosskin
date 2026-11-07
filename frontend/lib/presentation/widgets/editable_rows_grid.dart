import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

/// Một lựa chọn của cột dạng danh sách: [value] là giá trị gửi lên máy chủ, [label] là chữ hiện trong ô chọn.
class GridOption {
  final String value;
  final String label;
  const GridOption(this.value, this.label);
}

/// Một cột của bảng nhập: [key] là khoá gửi lên máy chủ, [label] là đầu cột hiện cho người dùng.
/// [options] != null → ô là ô chọn (combobox) thay vì gõ tay; [alsoFromColumn] thêm vào danh sách chọn các giá trị đang gõ ở cột khác
/// của cùng bảng (vd. phòng ban cha có thể là phòng ban đang nhập trong cùng lượt). [isDate] → ô có nút chọn ngày (dd/MM/yyyy).
class GridColumn {
  final String key;
  final String label;
  final double width;
  final List<GridOption>? options;
  final String? alsoFromColumn;
  final bool isDate;

  const GridColumn({
    required this.key,
    required this.label,
    this.width = 190,
    this.options,
    this.alsoFromColumn,
    this.isDate = false,
  });
}

/// Bảng nhập tại chỗ kiểu Excel: gõ từng ô hoặc dán cả bảng từ Excel / Google Sheets (nút "Dán từ Excel").
/// Dòng trống bị bỏ qua; bấm nút gửi thì [onSubmit] nhận các dòng không trống (khoá cột → giá trị).
/// Dùng ở Thiết lập nhanh; muốn xoá bảng sau khi lưu thì gọi [EditableRowsGridState.clear] qua GlobalKey.
class EditableRowsGrid extends StatefulWidget {
  final List<GridColumn> columns;
  final Future<void> Function(List<Map<String, String>> rows) onSubmit;
  final String submitLabel;
  final int maxRows;

  const EditableRowsGrid({
    super.key,
    required this.columns,
    required this.onSubmit,
    required this.submitLabel,
    this.maxRows = 500,
  });

  @override
  State<EditableRowsGrid> createState() => EditableRowsGridState();
}

class EditableRowsGridState extends State<EditableRowsGrid> {
  static const _startRows = 5;
  final List<List<TextEditingController>> _rows = [];
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    _addRows(_startRows);
  }

  @override
  void dispose() {
    for (final r in _rows) {
      for (final c in r) {
        c.dispose();
      }
    }
    super.dispose();
  }

  List<TextEditingController> _newRow() =>
      List.generate(widget.columns.length, (_) => TextEditingController());

  void _addRows(int n) {
    for (var i = 0; i < n && _rows.length < widget.maxRows; i++) {
      _rows.add(_newRow());
    }
  }

  bool _isBlank(List<TextEditingController> r) => r.every((c) => c.text.trim().isEmpty);

  /// Xoá hết dữ liệu đã nhập, còn lại vài dòng trống.
  void clear() {
    for (final r in _rows) {
      for (final c in r) {
        c.dispose();
      }
    }
    setState(() {
      _rows.clear();
      _addRows(_startRows);
    });
  }

  List<Map<String, String>> _collect() {
    final out = <Map<String, String>>[];
    for (final r in _rows) {
      if (_isBlank(r)) continue;
      final m = <String, String>{};
      for (var i = 0; i < widget.columns.length; i++) {
        final v = r[i].text.trim();
        if (v.isNotEmpty) m[widget.columns[i].key] = v;
      }
      out.add(m);
    }
    return out;
  }

  /// Dán bảng từ clipboard (cột cách nhau bằng tab, dòng cách nhau bằng xuống dòng) vào các dòng trống đầu tiên.
  Future<void> _paste() async {
    final data = await Clipboard.getData(Clipboard.kTextPlain);
    final text = data?.text;
    if (text == null || text.trim().isEmpty) return;
    final lines = text.split('\n').map((l) => l.replaceAll('\r', '')).where((l) => l.trim().isNotEmpty).toList();
    if (lines.isEmpty) return;
    // Bỏ dòng tiêu đề nếu người dùng copy cả đầu cột
    final first = lines.first.split('\t').map((e) => e.trim().toLowerCase()).toList();
    final labels = widget.columns.map((c) => c.label.toLowerCase().replaceAll(' *', '').trim()).toList();
    if (first.isNotEmpty && first.every((cell) => labels.contains(cell.replaceAll(' *', '').trim()))) {
      lines.removeAt(0);
    }
    setState(() {
      var target = _rows.indexWhere(_isBlank);
      if (target < 0) target = _rows.length;
      for (final line in lines) {
        while (_rows.length <= target && _rows.length < widget.maxRows) {
          _rows.add(_newRow());
        }
        if (target >= _rows.length) break;
        final cells = line.split('\t');
        for (var i = 0; i < widget.columns.length && i < cells.length; i++) {
          _rows[target][i].text = cells[i].trim();
        }
        target++;
      }
      if (_rows.every((r) => !_isBlank(r))) _addRows(1);
    });
  }

  Future<void> _submit() async {
    final rows = _collect();
    if (rows.isEmpty || _busy) return;
    setState(() => _busy = true);
    try {
      await widget.onSubmit(rows);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  /// Đầu cột bỏ dấu (*) (đã có sao đỏ riêng) và, với ô chọn, bỏ phần ghi chú trong ngoặc (vd. "(DAILY/HOURLY/…)").
  String _headerLabel(GridColumn c) {
    var t = c.label.replaceAll(' (*)', '').replaceAll(' *', '');
    if (c.options != null) t = t.replaceAll(RegExp(r'\s*\(.*?\)'), '');
    return t;
  }

  static const _cellPad = EdgeInsets.symmetric(horizontal: 10, vertical: 9);

  /// Các lựa chọn của ô: danh sách cố định của cột + giá trị đang gõ ở cột khác của bảng (nếu cột khai báo [GridColumn.alsoFromColumn]).
  List<GridOption> _optionsFor(GridColumn col, int row) {
    final base = List<GridOption>.of(col.options ?? const []);
    final from = col.alsoFromColumn;
    if (from == null) return base;
    final j = widget.columns.indexWhere((c) => c.key == from);
    if (j < 0) return base;
    final seen = base.map((o) => o.value).toSet();
    for (var r = 0; r < _rows.length; r++) {
      if (r == row) continue;
      final v = _rows[r][j].text.trim();
      if (v.isNotEmpty && seen.add(v)) base.add(GridOption(v, v));
    }
    return base;
  }

  Widget _optionCell(int r, int i, GridColumn col) {
    final ctrl = _rows[r][i];
    final cur = ctrl.text.trim();
    final items = <DropdownMenuItem<String>>[
      DropdownMenuItem(value: '', child: Text('—', style: TextStyle(color: AppTheme.textMuted))),
      for (final o in _optionsFor(col, r))
        DropdownMenuItem(value: o.value, child: Text(o.label, maxLines: 1, overflow: TextOverflow.ellipsis)),
    ];
    // Giá trị dán từ Excel không có trong danh sách vẫn hiện để người dùng thấy và đổi
    if (cur.isNotEmpty && !items.any((e) => e.value == cur)) {
      items.add(DropdownMenuItem(value: cur, child: Text(cur, maxLines: 1, overflow: TextOverflow.ellipsis)));
    }
    return DropdownButtonFormField<String>(
      key: ValueKey('opt-$r-$i-$cur-${items.length}'),
      initialValue: cur,
      isExpanded: true,
      isDense: true,
      borderRadius: BorderRadius.circular(12),
      decoration: const InputDecoration(isDense: true, contentPadding: _cellPad),
      items: items,
      onChanged: (v) {
        ctrl.text = v ?? '';
        setState(() {});
      },
    );
  }

  Future<void> _pickDate(TextEditingController ctrl) async {
    final m = RegExp(r'^(\d{1,2})/(\d{1,2})/(\d{4})$').firstMatch(ctrl.text.trim());
    DateTime initial = DateTime.now();
    if (m != null) {
      initial = DateTime(int.parse(m.group(3)!), int.parse(m.group(2)!), int.parse(m.group(1)!));
    }
    final d = await showDatePicker(
      context: context,
      initialDate: initial,
      firstDate: DateTime(1950),
      lastDate: DateTime(2100),
    );
    if (d == null || !mounted) return;
    ctrl.text = '${d.day.toString().padLeft(2, '0')}/${d.month.toString().padLeft(2, '0')}/${d.year}';
    setState(() {});
  }

  Widget _cell(int r, int i) {
    final col = widget.columns[i];
    if (col.options != null) return _optionCell(r, i, col);
    return TextField(
      controller: _rows[r][i],
      onChanged: (_) => setState(() {}),
      decoration: InputDecoration(
        isDense: true,
        contentPadding: _cellPad,
        suffixIcon: col.isDate
            ? IconButton(
                icon: Icon(Icons.calendar_today_outlined, size: 16, color: AppTheme.textSecondary),
                onPressed: () => _pickDate(_rows[r][i]),
              )
            : null,
        suffixIconConstraints: const BoxConstraints(minWidth: 36, minHeight: 32),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final filled = _rows.where((r) => !_isBlank(r)).length;
    final tableWidth = 44.0 + widget.columns.fold<double>(0, (sum, c) => sum + c.width);
    final submit = FilledButton.icon(
      onPressed: filled == 0 || _busy ? null : _submit,
      icon: _busy
          ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
          : const Icon(Icons.fact_check_outlined, size: 18),
      label: Text(widget.submitLabel),
    );
    final count = Text(s.quickSetupRowCount(filled),
        style: TextStyle(color: AppTheme.textSecondary, fontSize: 13, fontWeight: FontWeight.w600));
    final tools = Wrap(
      spacing: 8,
      runSpacing: 8,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        OutlinedButton.icon(
            onPressed: () => setState(() => _addRows(5)),
            icon: const Icon(Icons.add, size: 18),
            label: Text(s.quickSetupAddRows)),
        OutlinedButton.icon(
            onPressed: _paste,
            icon: const Icon(Icons.content_paste_outlined, size: 18),
            label: Text(s.quickSetupPaste)),
        TextButton(onPressed: filled == 0 ? null : clear, child: Text(s.quickSetupClearRows)),
      ],
    );
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(children: [
          Icon(Icons.edit_note_outlined, size: 18, color: AppTheme.textSecondary),
          const SizedBox(width: 6),
          Expanded(child: Text(s.quickSetupGridHint, style: TextStyle(color: AppTheme.textSecondary, fontSize: 13))),
        ]),
        const SizedBox(height: 10),
        Expanded(
          child: Container(
            decoration: BoxDecoration(
              color: AppTheme.background,
              border: Border.all(color: AppTheme.border),
              borderRadius: BorderRadius.circular(12),
            ),
            clipBehavior: Clip.antiAlias,
            child: SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              child: SizedBox(
                width: tableWidth,
                child: Column(
                  children: [
                    Container(
                      color: AppTheme.surfaceAlt,
                      padding: const EdgeInsets.symmetric(vertical: 10),
                      child: Row(
                        children: [
                          const SizedBox(width: 44),
                          for (final c in widget.columns)
                            SizedBox(
                              width: c.width,
                              child: Padding(
                                padding: const EdgeInsets.symmetric(horizontal: 8),
                                child: Row(children: [
                                  Flexible(
                                    child: Text(_headerLabel(c),
                                        maxLines: 1,
                                        overflow: TextOverflow.ellipsis,
                                        style: TextStyle(
                                            fontSize: 12, fontWeight: FontWeight.w700, color: AppTheme.textSecondary)),
                                  ),
                                  if (c.label.contains('*'))
                                    const Text(' *', style: TextStyle(color: AppTheme.error, fontWeight: FontWeight.w700)),
                                ]),
                              ),
                            ),
                        ],
                      ),
                    ),
                    Divider(height: 1, color: AppTheme.border),
                    Expanded(
                      child: ListView.builder(
                        itemCount: _rows.length,
                        itemBuilder: (_, r) => Container(
                          color: r.isOdd ? AppTheme.surface : AppTheme.background,
                          padding: const EdgeInsets.symmetric(vertical: 4),
                          child: Row(
                            crossAxisAlignment: CrossAxisAlignment.center,
                            children: [
                              SizedBox(
                                width: 44,
                                child: Center(
                                  child: Text('${r + 1}', style: TextStyle(fontSize: 12, color: AppTheme.textMuted)),
                                ),
                              ),
                              for (var i = 0; i < widget.columns.length; i++)
                                SizedBox(
                                  width: widget.columns[i].width,
                                  child: Padding(
                                    padding: const EdgeInsets.symmetric(horizontal: 4),
                                    child: _cell(r, i),
                                  ),
                                ),
                            ],
                          ),
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
        const SizedBox(height: 12),
        LayoutBuilder(builder: (context, c) {
          if (c.maxWidth >= 620) {
            return Row(children: [Expanded(child: tools), count, const SizedBox(width: 12), submit]);
          }
          return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
            tools,
            const SizedBox(height: 10),
            Row(children: [count, const Spacer(), submit]),
          ]);
        }),
      ],
    );
  }
}
