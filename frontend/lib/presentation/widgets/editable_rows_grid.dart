import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../core/theme/app_theme.dart';
import '../../l10n/app_localizations.dart';

/// Một cột của bảng nhập: [key] là khoá gửi lên máy chủ, [label] là đầu cột hiện cho người dùng.
class GridColumn {
  final String key;
  final String label;
  final double width;

  const GridColumn({required this.key, required this.label, this.width = 190});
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

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final filled = _rows.where((r) => !_isBlank(r)).length;
    final tableWidth = 44.0 + widget.columns.fold<double>(0, (sum, c) => sum + c.width);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(s.quickSetupGridHint, style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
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
                                child: Text(c.label,
                                    maxLines: 1,
                                    overflow: TextOverflow.ellipsis,
                                    style: TextStyle(
                                        fontSize: 12, fontWeight: FontWeight.w600, color: AppTheme.textSecondary)),
                              ),
                            ),
                        ],
                      ),
                    ),
                    Divider(height: 1, color: AppTheme.border),
                    Expanded(
                      child: ListView.builder(
                        itemCount: _rows.length,
                        itemBuilder: (_, r) => Padding(
                          padding: const EdgeInsets.symmetric(vertical: 3),
                          child: Row(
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
                                    child: TextField(
                                      controller: _rows[r][i],
                                      onChanged: (_) => setState(() {}),
                                      decoration: const InputDecoration(isDense: true),
                                    ),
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
        const SizedBox(height: 10),
        Wrap(
          spacing: 8,
          runSpacing: 8,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            OutlinedButton(onPressed: () => setState(() => _addRows(5)), child: Text(s.quickSetupAddRows)),
            OutlinedButton(onPressed: _paste, child: Text(s.quickSetupPaste)),
            TextButton(onPressed: filled == 0 ? null : clear, child: Text(s.quickSetupClearRows)),
            Text(s.quickSetupRowCount(filled), style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
            FilledButton(
              onPressed: filled == 0 || _busy ? null : _submit,
              child: _busy
                  ? const SizedBox(width: 18, height: 18, child: CircularProgressIndicator(strokeWidth: 2))
                  : Text(widget.submitLabel),
            ),
          ],
        ),
      ],
    );
  }
}
