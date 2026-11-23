import 'dart:async';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:flutter/material.dart';

import '../../data/models/wh_item_hit.dart';
import '../../data/models/wh_page.dart';
import '../../data/wh_item_search.dart';
import '../../l10n/warehouse_localizations.dart';

/// Bảng chọn hàng có lọc (tìm, nhóm, loại), tick nhiều hàng, phân trang ở server; trả danh sách hàng đã chọn (null nếu huỷ).
Future<List<WhItemHit>?> showWhItemPicker(BuildContext context, {String? kind, Set<int> excludeIds = const {}}) {
  return showInstantDialog<List<WhItemHit>>(context, (ctx) => _WhItemPickerDialog(kind: kind, excludeIds: excludeIds));
}

class _WhItemPickerDialog extends StatefulWidget {
  final String? kind;
  final Set<int> excludeIds;
  const _WhItemPickerDialog({this.kind, required this.excludeIds});

  @override
  State<_WhItemPickerDialog> createState() => _WhItemPickerDialogState();
}

class _WhItemPickerDialogState extends State<_WhItemPickerDialog> {
  final _search = TextEditingController();
  Timer? _debounce;
  String? _kind;
  String? _group;
  List<String> _groups = const [];
  WhPage<WhItemHit> _page = WhPage.empty();
  final Map<int, WhItemHit> _selected = {};
  int _pageNo = 0;
  bool _loading = true;
  String? _error;
  int _seq = 0;

  @override
  void initState() {
    super.initState();
    _kind = widget.kind;
    WhItemSearch.groups().then((g) {
      if (mounted) setState(() => _groups = g);
    }).catchError((_) {});
    _load();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    _search.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final my = ++_seq;
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final p = await WhItemSearch.list(kind: _kind, keyword: _search.text.trim(), group: _group, page: _pageNo, size: 50);
      if (!mounted || my != _seq) return;
      setState(() {
        _page = p;
        _loading = false;
      });
    } catch (e) {
      if (!mounted || my != _seq) return;
      setState(() {
        _error = serverMsg(e);
        _loading = false;
      });
    }
  }

  void _onSearchChanged(String _) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 300), () {
      _pageNo = 0;
      _load();
    });
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final rows = _page.content.where((h) => !widget.excludeIds.contains(h.id)).toList();
    final allChecked = rows.isNotEmpty && rows.every((h) => _selected.containsKey(h.id));
    return Dialog(
      backgroundColor: AppTheme.background,
      insetPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 24),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 720, maxHeight: 640),
        child: Padding(
          padding: const EdgeInsets.all(20),
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(s.whPickerTitle, style: const TextStyle(fontSize: 18, fontWeight: FontWeight.w600)),
            const SizedBox(height: 16),
            Wrap(spacing: 8, runSpacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: [
              SizedBox(
                width: 280,
                child: TextField(
                  controller: _search,
                  autofocus: true,
                  onChanged: _onSearchChanged,
                  decoration: InputDecoration(hintText: s.whSearchItemHint, prefixIcon: const Icon(Icons.search, size: 18)),
                ),
              ),
              if (widget.kind == null)
                SizedBox(
                  width: 150,
                  child: DropdownButtonFormField<String?>(
                    // ignore: deprecated_member_use
                    value: _kind,
                    isExpanded: true,
                    items: [
                      DropdownMenuItem(value: null, child: Text(s.whKindAll)),
                      DropdownMenuItem(value: 'PRODUCT', child: Text(s.whKindProduct)),
                      DropdownMenuItem(value: 'ITEM', child: Text(s.whKindItem)),
                    ],
                    onChanged: (v) {
                      _kind = v;
                      _pageNo = 0;
                      _load();
                    },
                  ),
                ),
              if (_groups.isNotEmpty)
                SizedBox(
                  width: 170,
                  child: DropdownButtonFormField<String?>(
                    // ignore: deprecated_member_use
                    value: _group,
                    isExpanded: true,
                    items: [
                      DropdownMenuItem(value: null, child: Text(s.whPickerGroupAll)),
                      for (final g in _groups) DropdownMenuItem(value: g, child: Text(g, overflow: TextOverflow.ellipsis)),
                    ],
                    onChanged: (v) {
                      _group = v;
                      _pageNo = 0;
                      _load();
                    },
                  ),
                ),
            ]),
            const SizedBox(height: 12),
            Flexible(
              child: Container(
                decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(8)),
                child: _error != null
                    ? Center(child: Padding(padding: const EdgeInsets.all(24), child: Text(_error!, style: TextStyle(color: AppTheme.error))))
                    : _loading && rows.isEmpty
                        ? const Center(child: Padding(padding: EdgeInsets.all(24), child: CircularProgressIndicator()))
                        : rows.isEmpty
                            ? Center(child: Padding(padding: const EdgeInsets.all(24), child: Text(s.whNoResults, style: TextStyle(color: AppTheme.textSecondary))))
                            : Column(children: [
                                Container(
                                  color: AppTheme.surfaceAlt,
                                  padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
                                  child: Row(children: [
                                    Checkbox(
                                      value: allChecked,
                                      onChanged: (v) => setState(() {
                                        for (final h in rows) {
                                          if (v == true) {
                                            _selected[h.id] = h;
                                          } else {
                                            _selected.remove(h.id);
                                          }
                                        }
                                      }),
                                    ),
                                    SizedBox(width: 110, child: Text(s.whColCode, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary, fontWeight: FontWeight.w600))),
                                    Expanded(child: Text(s.whColName, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary, fontWeight: FontWeight.w600))),
                                    SizedBox(width: 60, child: Text(s.whColUnit, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary, fontWeight: FontWeight.w600))),
                                  ]),
                                ),
                                Expanded(
                                  child: ListView.separated(
                                    itemCount: rows.length,
                                    separatorBuilder: (_, __) => Divider(height: 1, color: AppTheme.border),
                                    itemBuilder: (_, i) {
                                      final h = rows[i];
                                      final on = _selected.containsKey(h.id);
                                      return InkWell(
                                        onTap: () => setState(() => on ? _selected.remove(h.id) : _selected[h.id] = h),
                                        child: Padding(
                                          padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 2),
                                          child: Row(children: [
                                            Checkbox(value: on, onChanged: (v) => setState(() => v == true ? _selected[h.id] = h : _selected.remove(h.id))),
                                            SizedBox(width: 110, child: Text(h.code, style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis)),
                                            Expanded(child: Text(h.name, overflow: TextOverflow.ellipsis)),
                                            SizedBox(width: 60, child: Text(h.unit, style: TextStyle(color: AppTheme.textSecondary))),
                                          ]),
                                        ),
                                      );
                                    },
                                  ),
                                ),
                              ]),
              ),
            ),
            const SizedBox(height: 8),
            Row(children: [
              Expanded(child: Text(s.whTotalItems(_page.totalElements), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary))),
              IconButton(icon: const Icon(Icons.chevron_left), onPressed: _pageNo > 0 && !_loading ? () { _pageNo--; _load(); } : null),
              Text(s.whPageOf(_pageNo + 1, _page.totalPages == 0 ? 1 : _page.totalPages), style: const TextStyle(fontSize: 13)),
              IconButton(icon: const Icon(Icons.chevron_right), onPressed: !_page.last && !_loading ? () { _pageNo++; _load(); } : null),
            ]),
            const SizedBox(height: 8),
            Row(children: [
              Expanded(child: Text(s.whPickerSelected(_selected.length), style: TextStyle(fontSize: 13, color: AppTheme.textSecondary))),
              TextButton(onPressed: () => Navigator.pop(context), child: Text(s.whCancel)),
              const SizedBox(width: 8),
              FilledButton(
                onPressed: _selected.isEmpty ? null : () => Navigator.pop(context, _selected.values.toList()),
                child: Text(s.whPickerAdd(_selected.length)),
              ),
            ]),
          ]),
        ),
      ),
    );
  }
}
