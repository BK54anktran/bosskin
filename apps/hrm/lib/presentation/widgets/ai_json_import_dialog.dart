import 'dart:convert';
import 'dart:typed_data';

import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../data/repositories/ai_pack_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'ai_pack_dialog.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'universal_import_preview_dialog.dart';

/// Hộp "Nhập kết quả từ AI": dán JSON → xem trước bằng chính hộp xem trước của nhập Excel → xác nhận. Trả true khi đã nhập.
/// File tải lên là JSON của gói AI (bắt đầu bằng "{") chứ không phải .xlsx — nhập chung dùng để chuyển sang luồng AI.
bool looksLikeAiJson(Uint8List bytes) {
  for (final b in bytes) {
    if (b == 0x20 || b == 0x0A || b == 0x0D || b == 0x09) continue;
    return b == 0x7B || b == 0xEF;
  }
  return false;
}

/// Xem trước + nhập kết quả AI từ file .json đã chọn ở đường nhập chung. Trả true khi đã nhập.
Future<bool> showAiJsonFilePreview(BuildContext context, Uint8List bytes) async {
  final json = utf8.decode(bytes, allowMalformed: true);
  final today = companyToday();
  final first = DateTime(today.year, today.month + 1, 1);
  final pv = await AiPackRepository().preview(json, _fmt(first));
  if (!context.mounted) return false;
  final done = await showInstantDialog<bool>(
    context,
    (ctx) => _AiPreviewDialog(json: json, first: pv, initialDate: first),
  );
  return done == true;
}

Future<bool> showAiJsonImportDialog(BuildContext context) async {
  final r = await showInstantDialog<bool>(context, (ctx) => const _AiJsonImportDialog());
  return r == true;
}

class _AiJsonImportDialog extends StatefulWidget {
  const _AiJsonImportDialog();

  @override
  State<_AiJsonImportDialog> createState() => _AiJsonImportDialogState();
}

class _AiJsonImportDialogState extends State<_AiJsonImportDialog> {
  final _repo = AiPackRepository();
  final _ctrl = TextEditingController();
  bool _busy = false;
  String? _error;

  @override
  void dispose() {
    _ctrl.dispose();
    super.dispose();
  }

  Future<void> _preview() async {
    setState(() { _busy = true; _error = null; });
    try {
      final today = companyToday();
      final first = DateTime(today.year, today.month + 1, 1);
      final pv = await _repo.preview(_ctrl.text, _fmt(first));
      if (!mounted) return;
      setState(() => _busy = false);
      final done = await showInstantDialog<bool>(
        context,
        (ctx) => _AiPreviewDialog(json: _ctrl.text, first: pv, initialDate: first),
      );
      if (done == true && mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) setState(() { _busy = false; _error = serverMsg(e); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return AlertDialog(
      title: Row(children: [
        const Icon(Icons.auto_awesome_outlined, size: 20),
        const SizedBox(width: 8),
        Expanded(child: Text(s.aiPackImportTitle)),
      ]),
      content: SizedBox(
        width: 560,
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.start, children: [
          TextField(
            controller: _ctrl,
            minLines: 10,
            maxLines: 14,
            style: const TextStyle(fontFamily: 'monospace', fontSize: 12.5),
            decoration: InputDecoration(labelText: s.aiPackPaste, alignLabelWithHint: true),
            onChanged: (_) => setState(() {}),
          ),
          if (_error != null) ...[
            const SizedBox(height: 10),
            Text(_error!, style: TextStyle(color: AppTheme.error, fontSize: 12.5)),
          ],
        ]),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: Text(s.cancel)),
        FilledButton.icon(
          onPressed: (_busy || _ctrl.text.trim().isEmpty) ? null : _preview,
          icon: _busy
              ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
              : const Icon(Icons.preview_outlined, size: 18),
          label: Text(s.aiPackPreview),
        ),
      ],
    );
  }
}

String _fmt(DateTime d) =>
    '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

/// Bọc [UniversalImportPreviewDialog]: thêm cảnh báo rủi ro AI, giả định của AI, ô chọn ngày hiệu lực công thức
/// (đổi ngày → xem trước lại) và ô đồng ý trước khi xác nhận nhập.
class _AiPreviewDialog extends StatefulWidget {
  final String json;
  final AiPackPreview first;
  final DateTime initialDate;
  const _AiPreviewDialog({required this.json, required this.first, required this.initialDate});

  @override
  State<_AiPreviewDialog> createState() => _AiPreviewDialogState();
}

class _AiPreviewDialogState extends State<_AiPreviewDialog> {
  final _repo = AiPackRepository();
  late AiPackPreview _pv = widget.first;
  late DateTime _date = widget.initialDate;
  bool _consent = false;
  int _version = 0;
  String? _error;

  bool get _hasErrors => _pv.diffs.values.any((l) => l.any((d) => d.isError));

  Future<void> _changeDate(DateTime d) async {
    setState(() { _date = d; _error = null; });
    try {
      final pv = await _repo.preview(widget.json, _fmt(d));
      if (mounted) setState(() { _pv = pv; _version++; });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _apply() async {
    final n = await _repo.apply(widget.json, _pv.hasFormula ? _fmt(_date) : null);
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(AppLocalizations.of(context).aiPackImported(n.toString()))));
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final header = Padding(
      padding: const EdgeInsets.only(bottom: 14),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        const AiRiskNotice(),
        if (_pv.assumptions.isNotEmpty) ...[
          const SizedBox(height: 10),
          Text(s.aiPackAssumptions, style: const TextStyle(fontWeight: FontWeight.w600, fontSize: 12.5)),
          for (final a in _pv.assumptions)
            Text('• $a', style: TextStyle(color: AppTheme.textSecondary, fontSize: 12.5)),
        ],
        if (_pv.hasFormula) ...[
          const SizedBox(height: 12),
          SizedBox(
            width: 260,
            child: DateField(
              label: s.aiPackEffectiveDate,
              value: _date,
              firstDate: companyToday(),
              onChanged: (d) { if (d != null) _changeDate(d); },
            ),
          ),
        ],
        if (_error != null)
          Padding(
            padding: const EdgeInsets.only(top: 8),
            child: Text(_error!, style: TextStyle(color: AppTheme.error, fontSize: 12.5)),
          ),
        CheckboxListTile(
          contentPadding: EdgeInsets.zero,
          controlAffinity: ListTileControlAffinity.leading,
          dense: true,
          value: _consent,
          onChanged: (v) => setState(() => _consent = v ?? false),
          title: Text(s.aiPackReviewConsent),
        ),
      ]),
    );
    return UniversalImportPreviewDialog(
      key: ValueKey(_version),
      diffs: _pv.diffs,
      header: header,
      confirmEnabled: _consent && !_hasErrors,
      onConfirm: _apply,
    );
  }
}
