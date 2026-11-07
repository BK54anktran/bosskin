import 'dart:typed_data';

import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:dio/dio.dart';
import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';

/// Tab "Nhật ký máy chủ" ở trang system admin: tải file log và tìm bản ghi theo mã request / chữ bất kỳ.
class ServerLogsTab extends StatefulWidget {
  final Dio dio;
  const ServerLogsTab({super.key, required this.dio});

  @override
  State<ServerLogsTab> createState() => _ServerLogsTabState();
}

class _ServerLogsTabState extends State<ServerLogsTab> {
  final _queryCtrl = TextEditingController();
  List<String> _files = [];
  String? _result;
  bool _loading = true;
  bool _searching = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _queryCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() { _loading = true; _error = null; });
    try {
      final r = await widget.dio.get('/logs/files');
      setState(() => _files = (r.data as List).cast<String>());
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _search() async {
    setState(() { _searching = true; _error = null; });
    try {
      final q = _queryCtrl.text.trim();
      final r = await widget.dio.get<String>('/logs',
          queryParameters: {if (q.isNotEmpty) 'q': q, 'entries': 100},
          options: Options(responseType: ResponseType.plain));
      setState(() => _result = r.data ?? '');
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _searching = false);
    }
  }

  Future<void> _download(String name) async {
    try {
      final r = await widget.dio.get<List<int>>('/logs/download',
          queryParameters: {'name': name}, options: Options(responseType: ResponseType.bytes));
      await saveFileToDevice(Uint8List.fromList(r.data ?? const []), name);
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e))));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_loading) return const Center(child: CircularProgressIndicator());
    if (_files.isEmpty) return EmptyState(icon: Icons.description_outlined, message: _error ?? s.adminLogsNone);
    return ListView(padding: const EdgeInsets.all(24), children: [
      Card(
        child: Column(children: [
          for (final f in _files)
            ListTile(
              dense: true,
              leading: const Icon(Icons.description_outlined, size: 20),
              title: Text(f, style: const TextStyle(fontFamily: 'monospace', fontSize: 13)),
              trailing: TextButton.icon(
                onPressed: () => _download(f),
                icon: const Icon(Icons.download_outlined, size: 18),
                label: Text(s.adminLogsDownload),
              ),
            ),
        ]),
      ),
      const SizedBox(height: 16),
      Row(children: [
        Expanded(
          child: SearchTextField(
            controller: _queryCtrl,
            hint: s.adminLogsSearchHint,
            onChanged: (_) => setState(() {}),
            onClear: _search,
          ),
        ),
        const SizedBox(width: 8),
        FilledButton(onPressed: _searching ? null : _search, child: Text(s.adminLogsSearch)),
      ]),
      const SizedBox(height: 12),
      if (_error != null) Text(_error!, style: const TextStyle(color: AppTheme.error)),
      if (_result != null)
        Container(
          width: double.infinity,
          padding: const EdgeInsets.all(12),
          decoration: BoxDecoration(color: AppTheme.surface, borderRadius: BorderRadius.circular(8), border: Border.all(color: AppTheme.border)),
          child: SelectableText(_result!.isEmpty ? s.adminLogsEmpty : _result!,
              style: const TextStyle(fontFamily: 'monospace', fontSize: 12, height: 1.4)),
        ),
    ]);
  }
}
