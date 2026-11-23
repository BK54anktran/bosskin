import 'package:flutter/material.dart';

import '../../widgets/wh_ui.dart';

/// Ô nhập một trường tuỳ chọn của phiếu (đầu phiếu hoặc dòng) theo kiểu dữ liệu; gọi [onChanged] khi người dùng xong (rời ô / chọn).
class VoucherFieldEditor extends StatefulWidget {
  final Map<String, dynamic> def;
  final dynamic value;
  final bool enabled;
  final bool compact;
  final ValueChanged<dynamic> onChanged;
  const VoucherFieldEditor({super.key, required this.def, required this.value, required this.enabled, required this.onChanged, this.compact = false});

  @override
  State<VoucherFieldEditor> createState() => _VoucherFieldEditorState();
}

class _VoucherFieldEditorState extends State<VoucherFieldEditor> {
  late final TextEditingController _ctrl = TextEditingController(text: _show(widget.value));
  final FocusNode _focus = FocusNode();
  String _committed = '';

  String _show(dynamic v) => v == null ? '' : (v is num ? whQty(v) : '$v');

  @override
  void initState() {
    super.initState();
    _committed = _ctrl.text;
    _focus.addListener(() { if (!_focus.hasFocus) _commit(); });
  }

  @override
  void didUpdateWidget(covariant VoucherFieldEditor old) {
    super.didUpdateWidget(old);
    if (!_focus.hasFocus && _show(widget.value) != _committed) { _ctrl.text = _show(widget.value); _committed = _ctrl.text; }
  }

  @override
  void dispose() {
    _ctrl.dispose();
    _focus.dispose();
    super.dispose();
  }

  void _commit() {
    final t = _ctrl.text.trim();
    if (t == _committed) return;
    _committed = t;
    final type = widget.def.text('fieldType');
    widget.onChanged(t.isEmpty ? null : (type == 'NUMBER' ? num.tryParse(t.replaceAll(',', '.')) : t));
  }

  @override
  Widget build(BuildContext context) {
    final type = widget.def.text('fieldType');
    final en = Localizations.localeOf(context).languageCode == 'en';
    final label = (en && widget.def.text('labelEn').isNotEmpty ? widget.def.text('labelEn') : widget.def.text('label')) + (widget.def.flag('required') ? ' *' : '');
    final deco = InputDecoration(labelText: widget.compact ? null : label, hintText: widget.compact ? label : null);
    switch (type) {
      case 'SELECT':
        final opts = widget.def.maps('options');
        final cur = opts.any((o) => o.text('value') == widget.value) ? widget.value as String : null;
        return DropdownButtonFormField<String?>(
          // ignore: deprecated_member_use
          value: cur, isExpanded: true, decoration: deco,
          items: [const DropdownMenuItem(value: null, child: Text('—')), for (final o in opts) DropdownMenuItem(value: o.text('value'), child: Text(en && o.text('labelEn').isNotEmpty ? o.text('labelEn') : o.text('label'), overflow: TextOverflow.ellipsis))],
          onChanged: widget.enabled ? (v) => widget.onChanged(v) : null,
        );
      case 'BOOLEAN':
        return CheckboxListTile(dense: true, contentPadding: EdgeInsets.zero, controlAffinity: ListTileControlAffinity.leading, title: Text(label), value: widget.value == true, onChanged: widget.enabled ? (v) => widget.onChanged(v == true) : null);
      case 'DATE':
        final d = widget.value is String ? DateTime.tryParse(widget.value as String) : null;
        return OutlinedButton.icon(
          onPressed: widget.enabled ? () async {
            final p = await showDatePicker(context: context, initialDate: d ?? DateTime.now(), firstDate: DateTime(2000), lastDate: DateTime(2100));
            if (p != null) widget.onChanged(whIsoDate(p));
          } : null,
          icon: const Icon(Icons.calendar_today_outlined, size: 16),
          label: Text('$label: ${d == null ? '—' : whDate(widget.value as String)}'),
        );
      default:
        return TextField(controller: _ctrl, focusNode: _focus, enabled: widget.enabled, keyboardType: type == 'NUMBER' ? TextInputType.number : TextInputType.text, decoration: deco, onSubmitted: (_) => _commit());
    }
  }
}
