import 'dart:convert';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import '../../data/repositories/ai_pack_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

/// Khối cảnh báo rủi ro AI dùng chung (hộp tạo gói + hộp xem trước kết quả).
class AiRiskNotice extends StatelessWidget {
  const AiRiskNotice({super.key});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final lines = s.aiPackRiskBody.split('\n');
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.all(12),
      decoration: BoxDecoration(
        color: AppTheme.tint(AppTheme.warning),
        borderRadius: BorderRadius.circular(10),
      ),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Row(children: [
          Icon(Icons.warning_amber_rounded, size: 18, color: AppTheme.warning),
          const SizedBox(width: 8),
          Text(s.aiPackRiskTitle, style: TextStyle(fontWeight: FontWeight.w700, color: AppTheme.textPrimary)),
        ]),
        const SizedBox(height: 6),
        for (final l in lines)
          Padding(
            padding: const EdgeInsets.only(bottom: 3),
            child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Text('• ', style: TextStyle(color: AppTheme.textSecondary, fontSize: 12.5)),
              Expanded(child: Text(l, style: TextStyle(color: AppTheme.textSecondary, fontSize: 12.5))),
            ]),
          ),
      ]),
    );
  }
}

/// Hộp "Tạo gói cho AI". [scope] cố định (vd. Thiết lập nhanh) thì không hiện danh sách chọn phần dữ liệu.
/// Loại dữ liệu theo người: chọn chúng ở phần Xuất thì gói mặc định kèm dữ liệu thật (vẫn bỏ tích được).
const _personalTypes = {'employee', 'leave_grant', 'shift_assignment', 'attendance', 'payroll'};

Future<void> showAiPackDialog(BuildContext context, {List<String>? scope, String mode = 'ADJUST'}) {
  return showInstantDialog<void>(context, (ctx) => _AiPackDialog(scope: scope, mode: mode));
}

class _AiPackDialog extends StatefulWidget {
  final List<String>? scope;
  final String mode;
  const _AiPackDialog({this.scope, required this.mode});

  @override
  State<_AiPackDialog> createState() => _AiPackDialogState();
}

class _AiPackDialogState extends State<_AiPackDialog> {
  final _repo = AiPackRepository();
  final _needCtrl = TextEditingController();
  final Set<String> _selected = {};
  late String _mode = widget.mode;
  bool _includeMoney = true;
  late bool _includePersonal = widget.scope?.any(_personalTypes.contains) ?? false;
  bool _consent = false;
  bool _loading = true;
  bool _building = false;
  String? _error;
  AiPackBuild? _built;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _needCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    try {
      final list = await _repo.sections();
      if (!mounted) return;
      setState(() {
        _selected.addAll(widget.scope != null && widget.scope!.isNotEmpty ? widget.scope! : list.map((e) => e.key));
        _loading = false;
      });
    } catch (e) {
      if (mounted) setState(() { _loading = false; _error = serverMsg(e); });
    }
  }

  Future<void> _build() async {
    setState(() { _building = true; _error = null; });
    try {
      final b = await _repo.build(
        mode: _mode,
        scope: _selected.toList(),
        need: _needCtrl.text,
        includeMoney: _includeMoney,
        includePersonal: _includePersonal,
      );
      if (mounted) setState(() { _built = b; _building = false; });
    } catch (e) {
      if (mounted) setState(() { _building = false; _error = serverMsg(e); });
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final built = _built;
    return AlertDialog(
      title: Row(children: [
        const Icon(Icons.auto_awesome_outlined, size: 20),
        const SizedBox(width: 8),
        Expanded(child: Text(s.aiPackTitle)),
      ]),
      content: SizedBox(
        width: 560,
        child: _loading
            ? const SizedBox(height: 120, child: Center(child: CircularProgressIndicator()))
            : SingleChildScrollView(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  if (built == null) ..._form(s) else ..._result(s, built),
                  if (_error != null) ...[
                    const SizedBox(height: 10),
                    Text(_error!, style: TextStyle(color: AppTheme.error, fontSize: 12.5)),
                  ],
                ]),
              ),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.pop(context), child: Text(s.close)),
        if (built == null)
          FilledButton.icon(
            onPressed: (_consent && !_building && _selected.isNotEmpty) ? _build : null,
            icon: _building
                ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white))
                : const Icon(Icons.auto_awesome_outlined, size: 18),
            label: Text(s.aiPackBuild),
          ),
      ],
    );
  }

  List<Widget> _form(AppLocalizations s) => [
        ...[
          Text(s.aiPackMode, style: const TextStyle(fontWeight: FontWeight.w600)),
          const SizedBox(height: 6),
          SegmentedButton<String>(
            showSelectedIcon: false,
            segments: [
              ButtonSegment(value: 'SETUP', label: Text(s.aiPackModeSetup)),
              ButtonSegment(value: 'ADJUST', label: Text(s.aiPackModeAdjust)),
            ],
            selected: {_mode},
            onSelectionChanged: (v) => setState(() => _mode = v.first),
          ),
          const SizedBox(height: 14),
        ],
        TextField(
          controller: _needCtrl,
          minLines: 3,
          maxLines: 6,
          maxLength: 4000,
          decoration: InputDecoration(labelText: s.aiPackNeed, alignLabelWithHint: true),
        ),
        CheckboxListTile(
          contentPadding: EdgeInsets.zero,
          controlAffinity: ListTileControlAffinity.leading,
          dense: true,
          value: _includeMoney,
          onChanged: (v) => setState(() => _includeMoney = v ?? true),
          title: Text(s.aiPackIncludeMoney),
        ),
        CheckboxListTile(
          contentPadding: EdgeInsets.zero,
          controlAffinity: ListTileControlAffinity.leading,
          dense: true,
          value: _includePersonal,
          onChanged: (v) => setState(() => _includePersonal = v ?? false),
          title: Text(s.aiPackIncludePersonal),
        ),
        const SizedBox(height: 6),
        const AiRiskNotice(),
        CheckboxListTile(
          contentPadding: EdgeInsets.zero,
          controlAffinity: ListTileControlAffinity.leading,
          dense: true,
          value: _consent,
          onChanged: (v) => setState(() => _consent = v ?? false),
          title: Text(s.aiPackConsent),
        ),
      ];

  List<Widget> _result(AppLocalizations s, AiPackBuild b) => [
        Row(children: [
          Icon(Icons.check_circle, size: 20, color: AppTheme.secondary),
          const SizedBox(width: 8),
          Expanded(child: Text(s.aiPackReady(b.markdown.length.toString()),
              style: const TextStyle(fontWeight: FontWeight.w600))),
        ]),
        const SizedBox(height: 14),
        Wrap(spacing: 8, runSpacing: 8, children: [
          FilledButton.icon(
            onPressed: () => saveFileToDevice(Uint8List.fromList(utf8.encode(b.markdown)), b.fileName),
            icon: const Icon(Icons.download_outlined, size: 18),
            label: Text(s.aiPackDownload),
          ),
          OutlinedButton.icon(
            onPressed: () async {
              await Clipboard.setData(ClipboardData(text: b.markdown));
              if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s.aiPackCopied)));
            },
            icon: const Icon(Icons.copy_outlined, size: 18),
            label: Text(s.aiPackCopy),
          ),
        ]),
        const SizedBox(height: 12),
        Text(s.aiPackAttachNote, style: TextStyle(color: AppTheme.textSecondary, fontSize: 12.5)),
      ];
}
