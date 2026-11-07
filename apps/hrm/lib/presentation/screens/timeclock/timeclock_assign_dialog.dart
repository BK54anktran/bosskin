import 'package:flutter/material.dart';

import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../data/models/timeclock.dart';
import '../../../data/repositories/timeclock_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import '../../widgets/manager_dropdown.dart';

/// Gán mã chưa ánh xạ cho một nhân viên (V59); các lượt quẹt của mã đó được ghi vào công ngay. Trả kết quả (null khi huỷ).
class TimeclockAssignDialog extends StatefulWidget {
  final String code;
  const TimeclockAssignDialog({required this.code, super.key});

  @override
  State<TimeclockAssignDialog> createState() => _TimeclockAssignDialogState();
}

class _TimeclockAssignDialogState extends State<TimeclockAssignDialog> {
  final _repo = TimeclockRepository();
  int? _employeeId;
  bool _saving = false;
  String? _error;

  Future<void> _save() async {
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      final r = await _repo.assign(widget.code, _employeeId!);
      if (mounted) Navigator.pop<TimeclockReprocessResult>(context, r);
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
    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 420),
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
            Text(s.timeclockAssignTitle(widget.code), style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700)),
            const SizedBox(height: 20),
            ManagerDropdown(
              value: _employeeId,
              allowNone: false,
              label: s.employee,
              onChanged: (v) => setState(() => _employeeId = v),
            ),
            if (_error != null) ...[
              const SizedBox(height: 8),
              Text(_error!, style: TextStyle(color: Theme.of(context).colorScheme.error, fontSize: 12)),
            ],
            const SizedBox(height: 16),
            Row(mainAxisAlignment: MainAxisAlignment.end, children: [
              TextButton(onPressed: _saving ? null : () => Navigator.pop(context), child: Text(s.cancel)),
              const SizedBox(width: 8),
              FilledButton(
                onPressed: _saving || _employeeId == null ? null : _save,
                child: _saving
                    ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2))
                    : Text(s.timeclockAssign),
              ),
            ]),
          ]),
        ),
      ),
    );
  }
}
