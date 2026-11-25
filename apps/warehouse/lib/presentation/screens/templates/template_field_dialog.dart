import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:flutter/material.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_ui.dart';

/// Hộp thêm / sửa một trường tuỳ chọn của mẫu; trả về map trường (cùng dạng `TemplateDTO.FieldDef`).
class TemplateFieldDialog extends StatefulWidget {
  final Map<String, dynamic>? field;
  const TemplateFieldDialog({super.key, this.field});

  @override
  State<TemplateFieldDialog> createState() => _TemplateFieldDialogState();
}

class _TemplateFieldDialogState extends State<TemplateFieldDialog> {
  late final _code = TextEditingController(text: widget.field?.text('code'));
  late final _label = TextEditingController(text: widget.field?.text('label'));
  late final _labelEn = TextEditingController(text: widget.field?.text('labelEn'));
  late final _options = TextEditingController(text: [for (final o in widget.field?.maps('options') ?? const <Map<String, dynamic>>[]) o.text('labelEn').isEmpty ? '${o.text('value')}|${o.text('label')}' : '${o.text('value')}|${o.text('label')}|${o.text('labelEn')}'].join('\n'));
  late String _scope = widget.field?.text('scope').isNotEmpty == true ? widget.field!.text('scope') : 'HEADER';
  late String _type = widget.field?.text('fieldType').isNotEmpty == true ? widget.field!.text('fieldType') : 'TEXT';
  late bool _required = widget.field?.flag('required') ?? false, _print = widget.field == null || widget.field!.flag('showInPrint'), _filter = widget.field?.flag('filterEnabled') ?? false;

  void _ok() {
    final s = WarehouseLocalizations.of(context);
    if (_code.text.trim().isEmpty || _label.text.trim().isEmpty) { whToast(context, s.whRequiredFields); return; }
    final options = <Map<String, dynamic>>[];
    if (_type == 'SELECT') {
      for (final line in _options.text.split('\n')) {
        final p = line.split('|').map((e) => e.trim()).toList();
        if (p.first.isEmpty) continue;
        options.add({'value': p[0], 'label': p.length > 1 && p[1].isNotEmpty ? p[1] : p[0], if (p.length > 2 && p[2].isNotEmpty) 'labelEn': p[2]});
      }
    }
    Navigator.pop(context, {
      if (widget.field?['id'] != null) 'id': widget.field!['id'],
      'scope': _scope, 'code': _code.text.trim(), 'label': _label.text.trim(), 'labelEn': _labelEn.text.trim().isEmpty ? null : _labelEn.text.trim(),
      'fieldType': _type, 'required': _required, 'options': options, 'showInPrint': _print, 'filterEnabled': _filter,
    });
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    final types = {'TEXT': s.whFieldTypeText, 'NUMBER': s.whFieldTypeNumber, 'DATE': s.whFieldTypeDate, 'SELECT': s.whFieldTypeSelect, 'BOOLEAN': s.whFieldTypeBoolean};
    return WhDialog(
      title: widget.field == null ? s.whFieldAdd : s.whFieldEdit, width: 520,
      actions: [TextButton(onPressed: () => Navigator.pop(context), child: Text(core.cancel)), FilledButton(onPressed: _ok, child: Text(core.save))],
      child: Column(mainAxisSize: MainAxisSize.min, children: [
        const SizedBox(height: 8),
        SegmentedButton<String>(
          segments: [ButtonSegment(value: 'HEADER', label: Text(s.whFieldScopeHeader)), ButtonSegment(value: 'LINE', label: Text(s.whFieldScopeLine))],
          selected: {_scope}, onSelectionChanged: (v) => setState(() => _scope = v.first),
        ),
        whGap,
        TextField(controller: _code, decoration: InputDecoration(labelText: s.whFieldKey)),
        whGap,
        TextField(controller: _label, decoration: InputDecoration(labelText: s.whFieldLabel)),
        whGap,
        TextField(controller: _labelEn, decoration: InputDecoration(labelText: s.whFieldLabelEn)),
        whGap,
        DropdownButtonFormField<String>(
          // ignore: deprecated_member_use
          value: _type, isExpanded: true, decoration: InputDecoration(labelText: s.whFieldType),
          items: [for (final e in types.entries) DropdownMenuItem(value: e.key, child: Text(e.value))],
          onChanged: (v) => setState(() => _type = v ?? 'TEXT'),
        ),
        if (_type == 'SELECT') ...[whGap, TextField(controller: _options, minLines: 3, maxLines: 6, decoration: InputDecoration(labelText: s.whFieldOptions))],
        whGap,
        Wrap(spacing: 8, children: [
          FilterChip(label: Text(s.whFieldRequired), selected: _required, onSelected: (v) => setState(() => _required = v)),
          FilterChip(label: Text(s.whFieldShowInPrint), selected: _print, onSelected: (v) => setState(() => _print = v)),
          if (_type != 'BOOLEAN') FilterChip(label: Text(s.whFieldFilter), selected: _filter, onSelected: (v) => setState(() => _filter = v)),
        ]),
      ]),
    );
  }
}
