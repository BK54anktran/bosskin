import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import '../../../data/repositories/work_location_repository.dart';

/// Gán lại "địa điểm đã lưu" cho lượt chấm cũ trong khoảng ngày (địa điểm thêm sau lúc chấm). Trả số lượt đã gán (null khi đóng).
class WorkLocationBackfillDialog extends StatefulWidget {
  const WorkLocationBackfillDialog({super.key});

  @override
  State<WorkLocationBackfillDialog> createState() => _WorkLocationBackfillDialogState();
}

class _WorkLocationBackfillDialogState extends State<WorkLocationBackfillDialog> {
  final _repo = WorkLocationRepository();
  late DateTime _from;
  late DateTime _to;
  bool _saving = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    final now = companyToday();
    _to = now;
    _from = DateTime(now.year, now.month, 1);
  }

  Future<void> _submit() async {
    setState(() {
      _saving = true;
      _error = null;
    });
    final fmt = DateFormat('yyyy-MM-dd');
    try {
      final count = await _repo.backfill(from: fmt.format(_from), to: fmt.format(_to));
      if (mounted) Navigator.pop(context, count);
    } catch (e) {
      if (mounted) {
        setState(() {
          _saving = false;
          _error = serverMsg(e);
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.workLocationBackfillTitle),
      content: SizedBox(
        width: 320,
        child: SingleChildScrollView(
          child: FormColumn(children: [
            DateField(label: s.fromDate, value: _from, onChanged: (d) => setState(() => _from = d ?? _from)),
            DateField(label: s.toDate, value: _to, onChanged: (d) => setState(() => _to = d ?? _to)),
            if (_error != null) Text(_error!, style: TextStyle(color: AppTheme.error, fontSize: 12)),
          ]),
        ),
      ),
      actions: [
        TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving || _to.isBefore(_from) ? null : _submit,
          child: Text(s.workLocationBackfillAction),
        ),
      ],
    );
  }
}
