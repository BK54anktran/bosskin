import 'package:flutter/material.dart';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';

/// Một lựa chọn của [CtChoiceField]: giá trị gửi đi + chữ hiển thị.
class CtChoice {
  final String value;
  final String label;
  const CtChoice(this.value, this.label);
}

/// Ô chọn một giá trị trong danh sách có ô tìm kiếm (thay combobox): bấm mở hộp thoại, gõ để lọc, chọn một dòng.
/// Dùng cho bộ lọc của bảng dữ liệu tuỳ biến (lựa chọn, phòng ban, đúng-sai).
class CtChoiceField extends StatelessWidget {
  final String label;
  final String? value;
  final List<CtChoice> choices;
  final ValueChanged<String?> onChanged;

  const CtChoiceField({super.key, required this.label, required this.value, required this.choices, required this.onChanged});

  String? get _shown {
    for (final c in choices) {
      if (c.value == value) return c.label;
    }
    return value;
  }

  Future<void> _open(BuildContext context) async {
    final picked = await showInstantDialog<_Picked>(
      context,
      (ctx) => _ChoiceDialog(title: label, choices: choices, clearable: value != null),
    );
    if (picked == null) return;
    onChanged(picked.value);
  }

  @override
  Widget build(BuildContext context) {
    return MouseRegion(
      cursor: SystemMouseCursors.click,
      child: InkWell(
        onTap: () => _open(context),
        child: InputDecorator(
          decoration: InputDecoration(labelText: label, isDense: true, suffixIcon: const Icon(Icons.search, size: 18)),
          child: Text(value == null ? '—' : (_shown ?? '—'), style: Theme.of(context).textTheme.bodyLarge, overflow: TextOverflow.ellipsis),
        ),
      ),
    );
  }
}

class _Picked {
  final String? value;
  const _Picked(this.value);
}

class _ChoiceDialog extends StatefulWidget {
  final String title;
  final List<CtChoice> choices;
  final bool clearable;
  const _ChoiceDialog({required this.title, required this.choices, required this.clearable});

  @override
  State<_ChoiceDialog> createState() => _ChoiceDialogState();
}

class _ChoiceDialogState extends State<_ChoiceDialog> {
  final _ctrl = TextEditingController();

  @override
  void dispose() {
    _ctrl.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final q = foldSearchText(_ctrl.text.trim());
    final items = widget.choices.where((c) => q.isEmpty || foldSearchText(c.label).contains(q)).toList();
    return AlertDialog(
      title: Text(widget.title),
      content: SizedBox(
        width: 420,
        height: 380,
        child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          const SizedBox(height: FormSpacing.field),
          SearchTextField(controller: _ctrl, hint: s.ctChoiceSearchHint, onChanged: (_) => setState(() {})),
          const SizedBox(height: 8),
          Expanded(
            child: items.isEmpty
                ? Center(child: Text(s.ctNoMatch))
                : ListView(children: [
                    for (final c in items)
                      ListTile(dense: true, title: Text(c.label, overflow: TextOverflow.ellipsis), onTap: () => Navigator.pop(context, _Picked(c.value))),
                  ]),
          ),
        ]),
      ),
      actions: [
        if (widget.clearable) TextButton(onPressed: () => Navigator.pop(context, const _Picked(null)), child: Text(s.ctClear)),
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
      ],
    );
  }
}
