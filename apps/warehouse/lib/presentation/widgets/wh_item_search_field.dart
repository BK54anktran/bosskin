import 'dart:async';

import 'package:bosskin_core/core/localization/language_service.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:flutter/material.dart';

import '../../data/models/wh_item_hit.dart';
import '../../data/wh_item_search.dart';
import '../../l10n/warehouse_localizations.dart';

/// Ô tìm hàng dùng chung (phiếu, định mức, thẻ kho, mã phụ, mẫu phiếu): gõ mã / tên / mã vạch / mã nhà cung cấp,
/// gợi ý lấy từ server (tối đa 20, không phân biệt hoa thường và dấu). Enter khi đã gõ đúng một mã (quét mã vạch) chọn ngay hàng đó.
class WhItemSearchField extends StatefulWidget {
  final void Function(WhItemHit hit) onSelected;
  final String? kind;
  final int? warehouseId;
  final String? hint;
  final bool autofocus;
  /// Xoá ô và giữ focus sau mỗi lần chọn (nhập nhiều dòng liên tiếp).
  final bool clearOnSelect;
  /// Không gợi ý các hàng đã có (id).
  final Set<int> excludeIds;
  final IconData prefixIcon;
  /// Để bên ngoài đưa con trỏ về ô này (vd. sau khi nhập xong số lượng).
  final FocusNode? focusNode;

  const WhItemSearchField({
    super.key,
    required this.onSelected,
    this.kind,
    this.warehouseId,
    this.hint,
    this.autofocus = false,
    this.clearOnSelect = true,
    this.excludeIds = const {},
    this.prefixIcon = Icons.search,
    this.focusNode,
  });

  @override
  State<WhItemSearchField> createState() => _WhItemSearchFieldState();
}

class _WhItemSearchFieldState extends State<WhItemSearchField> {
  final _ctrl = TextEditingController();
  late final FocusNode _focus = widget.focusNode ?? FocusNode();
  int _seq = 0;

  @override
  void dispose() {
    _ctrl.dispose();
    if (widget.focusNode == null) _focus.dispose();
    super.dispose();
  }

  Future<Iterable<WhItemHit>> _options(TextEditingValue v) async {
    final q = v.text.trim();
    if (q.isEmpty) return const [];
    final my = ++_seq;
    await Future<void>.delayed(const Duration(milliseconds: 250)); // debounce
    if (my != _seq) return const [];
    try {
      final hits = await WhItemSearch.search(q, kind: widget.kind, warehouseId: widget.warehouseId);
      return my == _seq ? hits.where((h) => !widget.excludeIds.contains(h.id)) : const [];
    } catch (_) {
      return const [];
    }
  }

  void _select(WhItemHit hit) {
    widget.onSelected(hit);
    if (widget.clearOnSelect) {
      _ctrl.clear();
      _focus.requestFocus();
    } else {
      _ctrl.text = hit.code;
    }
  }

  /// Enter: tra đúng mã (máy quét mã vạch gõ xong gửi Enter); một kết quả thì chọn luôn.
  Future<void> _submit(String text) async {
    final code = text.trim();
    if (code.isEmpty) return;
    try {
      final hits = (await WhItemSearch.byCode(code)).where((h) => !widget.excludeIds.contains(h.id)).toList();
      if (hits.length == 1) _select(hits.first);
    } catch (_) {/* để người dùng chọn từ gợi ý */}
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final locale = LanguageService.instance.locale.toLanguageTag();
    return LayoutBuilder(builder: (context, c) {
      return RawAutocomplete<WhItemHit>(
        textEditingController: _ctrl,
        focusNode: _focus,
        optionsBuilder: _options,
        displayStringForOption: (o) => o.code,
        onSelected: _select,
        fieldViewBuilder: (context, ctrl, focus, onFieldSubmitted) => TextField(
          controller: ctrl,
          focusNode: focus,
          autofocus: widget.autofocus,
          onSubmitted: (t) => _submit(t),
          decoration: InputDecoration(
            hintText: widget.hint ?? s.whSearchItemHint,
            prefixIcon: Icon(widget.prefixIcon, size: 18),
            suffixIcon: ValueListenableBuilder<TextEditingValue>(
              valueListenable: ctrl,
              builder: (_, v, __) => v.text.isEmpty
                  ? const SizedBox.shrink()
                  : IconButton(icon: const Icon(Icons.close, size: 16), tooltip: s.whCancel, onPressed: ctrl.clear),
            ),
          ),
        ),
        optionsViewBuilder: (context, onSelected, options) => Align(
          alignment: Alignment.topLeft,
          child: Material(
            elevation: 6,
            borderRadius: BorderRadius.circular(10),
            color: AppTheme.background,
            child: ConstrainedBox(
              constraints: BoxConstraints(maxHeight: 320, maxWidth: c.maxWidth.isFinite ? c.maxWidth : 560, minWidth: 260),
              child: ListView.builder(
                padding: const EdgeInsets.symmetric(vertical: 6),
                shrinkWrap: true,
                itemCount: options.length,
                itemBuilder: (_, i) {
                  final o = options.elementAt(i);
                  return InkWell(
                    onTap: () => onSelected(o),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 8),
                      child: Row(children: [
                        SizedBox(width: 96, child: Text(o.code, style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis)),
                        Expanded(child: Text(o.name, overflow: TextOverflow.ellipsis)),
                        if (o.matchedCode != null && o.matchedCode != o.code)
                          Padding(padding: const EdgeInsets.only(left: 8), child: Text(o.matchedCode!, style: TextStyle(fontSize: 11, color: AppTheme.textMuted))),
                        if (o.stock != null)
                          Padding(
                            padding: const EdgeInsets.only(left: 10),
                            child: Text('${s.whColStock.toLowerCase()} ${whFormatQty(o.stock, locale)}',
                                style: TextStyle(fontSize: 12, color: o.stock! < 0 ? AppTheme.error : AppTheme.textSecondary)),
                          ),
                      ]),
                    ),
                  );
                },
              ),
            ),
          ),
        ),
      );
    });
  }
}
