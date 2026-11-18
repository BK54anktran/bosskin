import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../data/models/time_band.dart';
import '../../../data/repositories/time_band_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';

/// Danh sách + thêm / sửa khung giờ tính công (V38). Chỉ dùng khi công ty đã bật (đã lưu) và người dùng có TIME_BAND_MANAGE.
class TimeBandSection extends StatefulWidget {
  const TimeBandSection({super.key});

  @override
  State<TimeBandSection> createState() => _TimeBandSectionState();
}

class _TimeBandSectionState extends State<TimeBandSection> {
  final _repo = TimeBandRepository();
  List<TimeBand> _bands = [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final list = await _repo.getAll();
      if (mounted) setState(() { _bands = list; _loading = false; });
    } catch (e) {
      if (mounted) setState(() { _error = serverMsg(e); _loading = false; });
    }
  }

  Future<void> _openForm([TimeBand? band]) async {
    final saved = await showDialog<bool>(
      context: context,
      builder: (_) => _TimeBandDialog(repo: _repo, existing: band),
    );
    if (saved == true) _load();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_loading) return const Padding(padding: EdgeInsets.all(16), child: Center(child: CircularProgressIndicator()));
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (_error != null)
          Padding(padding: const EdgeInsets.only(bottom: 8), child: Text(_error!, style: const TextStyle(color: AppTheme.error))),
        if (_bands.isEmpty)
          EmptyState(icon: Icons.schedule_outlined, message: s.timeBandEmpty)
        else
          for (final b in _bands)
            Padding(
              padding: const EdgeInsets.only(bottom: 6),
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 8),
                decoration: BoxDecoration(
                  color: AppTheme.surface,
                  borderRadius: BorderRadius.circular(8),
                  border: Border.all(color: AppTheme.border),
                ),
                child: Row(children: [
                  Expanded(
                    child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                      Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
                        Text(b.name, style: const TextStyle(fontWeight: FontWeight.w700, fontSize: 14)),
                        StatusBadge(label: b.code, color: AppTheme.primary),
                        if (!b.active) StatusBadge(label: s.timeBandInactive, color: AppTheme.warning),
                      ]),
                      const SizedBox(height: 2),
                      Text(b.overnight ? '${b.range} · ${s.timeBandOvernight}' : b.range,
                          style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                      Text(s.timeBandVarsLine(b.code),
                          style: TextStyle(fontSize: 11, color: AppTheme.textMuted)),
                    ]),
                  ),
                  MouseRegion(
                    cursor: SystemMouseCursors.click,
                    child: IconButton(
                      tooltip: s.edit,
                      icon: const Icon(Icons.edit_outlined, size: 20),
                      onPressed: () => _openForm(b),
                    ),
                  ),
                ]),
              ),
            ),
        const SizedBox(height: 4),
        Align(
          alignment: Alignment.centerLeft,
          child: OutlinedButton.icon(
            onPressed: () => _openForm(),
            icon: const Icon(Icons.add, size: 18),
            label: Text(s.timeBandAdd),
          ),
        ),
        const SizedBox(height: 8),
        Align(
          alignment: Alignment.centerLeft,
          child: OutlinedButton.icon(
            onPressed: _bands.isEmpty ? null : _recalculate,
            icon: const Icon(Icons.refresh, size: 18),
            label: Text(s.timeBandRecalcButton),
          ),
        ),
      ],
    );
  }

  Future<void> _recalculate() async {
    final result = await showDialog<Map<String, dynamic>>(
      context: context,
      builder: (_) => _RecalcDialog(repo: _repo),
    );
    if (result == null || !mounted) return;
    final s = AppLocalizations.of(context);
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(
      content: Text(s.timeBandRecalcDone(
          (result['recalculated'] as num?)?.toInt() ?? 0, (result['locked'] as num?)?.toInt() ?? 0, (result['failed'] as num?)?.toInt() ?? 0)),
    ));
  }
}

class _RecalcDialog extends StatefulWidget {
  final TimeBandRepository repo;
  const _RecalcDialog({required this.repo});

  @override
  State<_RecalcDialog> createState() => _RecalcDialogState();
}

class _RecalcDialogState extends State<_RecalcDialog> {
  DateTime? _from = DateTime(companyNow().year, companyNow().month, 1);
  DateTime? _to = DateTime(companyNow().year, companyNow().month, companyNow().day);
  bool _running = false;
  String? _error;

  Future<void> _run() async {
    final s = AppLocalizations.of(context);
    if (_from == null || _to == null || _to!.isBefore(_from!)) {
      setState(() => _error = s.payrollRangeInvalid);
      return;
    }
    setState(() { _running = true; _error = null; });
    try {
      final r = await widget.repo.recalculate(_from!, _to!);
      if (mounted) Navigator.pop(context, r);
    } catch (e) {
      if (mounted) setState(() { _running = false; _error = serverMsg(e); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Text(s.timeBandRecalcButton),
      content: SizedBox(
        width: 360,
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (_error != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 13)),
              ),
            Text(s.timeBandRecalcHelp, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
            const SizedBox(height: 12),
            Row(children: [
              Expanded(child: DateField(label: s.payrollRangeFrom, value: _from, onChanged: (d) => setState(() => _from = d))),
              const SizedBox(width: 12),
              Expanded(child: DateField(label: s.payrollRangeTo, value: _to, onChanged: (d) => setState(() => _to = d))),
            ]),
          ],
        ),
      ),
      actions: [
        TextButton(onPressed: _running ? null : () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _running ? null : _run,
          child: _running
              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : Text(s.timeBandRecalcRun),
        ),
      ],
    );
  }
}

class _TimeBandDialog extends StatefulWidget {
  final TimeBandRepository repo;
  final TimeBand? existing;
  const _TimeBandDialog({required this.repo, this.existing});

  @override
  State<_TimeBandDialog> createState() => _TimeBandDialogState();
}

class _TimeBandDialogState extends State<_TimeBandDialog> {
  final _codeCtrl = TextEditingController();
  final _nameCtrl = TextEditingController();
  TimeOfDay _start = const TimeOfDay(hour: 7, minute: 0);
  TimeOfDay _end = const TimeOfDay(hour: 17, minute: 0);
  bool _active = true;
  bool _saving = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    final e = widget.existing;
    if (e != null) {
      _codeCtrl.text = e.code;
      _nameCtrl.text = e.name;
      _start = _parse(e.startTime);
      _end = _parse(e.endTime);
      _active = e.active;
    }
  }

  @override
  void dispose() {
    _codeCtrl.dispose();
    _nameCtrl.dispose();
    super.dispose();
  }

  static TimeOfDay _parse(String hm) {
    final p = hm.split(':');
    return TimeOfDay(hour: int.tryParse(p[0]) ?? 0, minute: p.length > 1 ? int.tryParse(p[1]) ?? 0 : 0);
  }

  static String _fmt(TimeOfDay t) =>
      '${t.hour.toString().padLeft(2, '0')}:${t.minute.toString().padLeft(2, '0')}';

  Future<void> _pick(bool start) async {
    final t = await showTimePicker(
      context: context,
      initialTime: start ? _start : _end,
      builder: (ctx, child) => MediaQuery(
        data: MediaQuery.of(ctx).copyWith(alwaysUse24HourFormat: true),
        child: child!,
      ),
    );
    if (t != null) setState(() => start ? _start = t : _end = t);
  }

  Future<void> _save() async {
    final s = AppLocalizations.of(context);
    if (_nameCtrl.text.trim().isEmpty || (widget.existing == null && _codeCtrl.text.trim().isEmpty)) {
      setState(() => _error = s.payFillAllInfo);
      return;
    }
    setState(() { _saving = true; _error = null; });
    try {
      if (widget.existing == null) {
        await widget.repo.create(
            code: _codeCtrl.text.trim().toUpperCase(), name: _nameCtrl.text.trim(), start: _fmt(_start), end: _fmt(_end));
      } else {
        await widget.repo.update(widget.existing!.id,
            name: _nameCtrl.text.trim(), start: _fmt(_start), end: _fmt(_end), active: _active);
      }
      if (mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) setState(() { _saving = false; _error = serverMsg(e); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final isEdit = widget.existing != null;
    return AlertDialog(
      title: Text(isEdit ? s.timeBandEdit : s.timeBandAdd),
      content: SizedBox(
        width: 360,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (_error != null)
                Padding(
                  padding: const EdgeInsets.only(bottom: 8),
                  child: Text(_error!, style: const TextStyle(color: AppTheme.error, fontSize: 13)),
                ),
              TextFormField(
                controller: _codeCtrl,
                enabled: !isEdit,
                maxLength: 30,
                textCapitalization: TextCapitalization.characters,
                decoration: InputDecoration(labelText: s.timeBandCode, helperText: s.timeBandCodeHint, helperMaxLines: 2),
              ),
              const SizedBox(height: FormSpacing.field),
              TextFormField(
                controller: _nameCtrl,
                maxLength: 100,
                decoration: InputDecoration(labelText: s.timeBandName, counterText: ''),
              ),
              const SizedBox(height: 12),
              Wrap(spacing: 12, runSpacing: 8, children: [
                OutlinedButton.icon(
                  onPressed: () => _pick(true),
                  icon: const Icon(Icons.schedule, size: 18),
                  label: Text('${s.timeBandStart}: ${_fmt(_start)}'),
                ),
                OutlinedButton.icon(
                  onPressed: () => _pick(false),
                  icon: const Icon(Icons.schedule, size: 18),
                  label: Text('${s.timeBandEnd}: ${_fmt(_end)}'),
                ),
              ]),
              if (isEdit)
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  value: _active,
                  onChanged: (v) => setState(() => _active = v),
                  title: Text(s.timeBandActive),
                ),
            ],
          ),
        ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.cancel)),
        FilledButton(
          onPressed: _saving ? null : _save,
          child: _saving
              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : Text(s.save),
        ),
      ],
    );
  }
}
