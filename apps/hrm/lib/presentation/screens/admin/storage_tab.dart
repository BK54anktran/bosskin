import 'dart:async';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:dio/dio.dart';
import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin/core/utils/storage_utils.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';

/// Tab "Lưu trữ" ở trang system admin: dung lượng tệp theo công ty và theo loại (từ sổ tệp `storage_files`), nút quét đối chiếu kho.
class StorageTab extends StatefulWidget {
  final Dio dio;
  const StorageTab({super.key, required this.dio});

  @override
  State<StorageTab> createState() => _StorageTabState();
}

class _StorageTabState extends State<StorageTab> {
  Map<String, dynamic>? _data;
  bool _loading = true;
  String? _error;
  Timer? _poll;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _poll?.cancel();
    super.dispose();
  }

  bool get _scanning => (_data?['scan'] as Map?)?['running'] == true;

  Future<void> _load() async {
    try {
      final r = await widget.dio.get<Map<String, dynamic>>('/storage/summary');
      if (!mounted) return;
      setState(() { _data = r.data; _error = null; });
      _poll?.cancel();
      if (_scanning) _poll = Timer(const Duration(seconds: 3), _load);
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _scan() async {
    try {
      await widget.dio.post('/storage/scan');
      await _load();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e))));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_loading) return const Center(child: CircularProgressIndicator());
    final d = _data;
    if (d == null) return EmptyState(icon: Icons.cloud_outlined, message: _error ?? s.adminStorageEmpty);
    final companies = (d['companies'] as List).cast<Map<String, dynamic>>();
    final lastScan = (d['scan'] as Map?)?['finishedAt'] as String?;
    return ListView(padding: const EdgeInsets.all(24), children: [
      Wrap(spacing: 12, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
        Text('${s.adminStorageTotal}: ${storageUsageText(s, d['bytes'] as num, d['files'] as num)}',
            style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
        FilledButton.icon(
          onPressed: _scanning ? null : _scan,
          icon: _scanning
              ? const SizedBox(width: 14, height: 14, child: CircularProgressIndicator(strokeWidth: 2))
              : const Icon(Icons.sync, size: 18),
          label: Text(_scanning ? s.adminStorageScanning : s.adminStorageScan),
        ),
        if (lastScan != null)
          Text('${s.adminStorageLastScan}: ${lastScan.substring(0, 16).replaceFirst('T', ' ')}',
              style: TextStyle(color: AppTheme.textSecondary, fontSize: 12)),
      ]),
      const SizedBox(height: 16),
      if (companies.isEmpty) EmptyState(icon: Icons.cloud_outlined, message: s.adminStorageEmpty),
      for (final c in companies)
        Card(
          margin: const EdgeInsets.only(bottom: 12),
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Row(children: [
                Expanded(
                  child: Text('${c['name'] ?? '—'}${c['code'] != null ? '  (${c['code']})' : ''}',
                      style: const TextStyle(fontWeight: FontWeight.w600), overflow: TextOverflow.ellipsis),
                ),
                Text(storageUsageText(s, c['bytes'] as num, c['files'] as num), style: const TextStyle(fontWeight: FontWeight.w600)),
              ]),
              const SizedBox(height: 8),
              Wrap(spacing: 8, runSpacing: 6, children: [
                for (final k in (c['categories'] as List).cast<Map<String, dynamic>>())
                  Chip(
                    visualDensity: VisualDensity.compact,
                    label: Text('${storageCategoryLabel(s, k['category'] as String)}: ${storageUsageText(s, k['bytes'] as num, k['files'] as num)}',
                        style: const TextStyle(fontSize: 12)),
                  ),
              ]),
            ]),
          ),
        ),
    ]);
  }
}
