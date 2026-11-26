import 'dart:typed_data';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/file_picker_excel_utils.dart';
import 'package:bosskin_core/core/utils/file_saver_utils.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/widgets/form_column.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';
import 'package:flutter/material.dart';

import '../../../core/wh_permissions.dart';
import '../../../data/wh_excel.dart';
import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_shell.dart';
import '../../widgets/wh_ui.dart';

String whExcelTypeLabel(WarehouseLocalizations s, String t) => switch (t) {
      'wh_item' => s.whExcelType_wh_item,
      'wh_bom' => s.whExcelType_wh_bom,
      'wh_item_code' => s.whExcelType_wh_item_code,
      'wh_warehouse' => s.whExcelType_wh_warehouse,
      'wh_template' => s.whExcelType_wh_template,
      'wh_template_item' => s.whExcelType_wh_template_item,
      'wh_voucher_line' => s.whExcelType_wh_voucher_line,
      _ => t,
    };

/// Xuất / Nhập Excel của Kho (giống màn Xuất / Nhập của app Nhân sự): xuất theo loại dữ liệu, file mẫu, nhập có xem trước, lịch sử.
class ExcelScreen extends StatefulWidget {
  const ExcelScreen({super.key});

  @override
  State<ExcelScreen> createState() => _ExcelScreenState();
}

class _ExcelScreenState extends State<ExcelScreen> {
  final _repo = WhExcelRepository();
  Set<String> _available = {};
  final Set<String> _selected = {};
  bool _loadingMeta = true, _busy = false;
  ({Uint8List bytes, String filename})? _file;
  WhImportResult? _last;
  final _historyKey = GlobalKey<_HistoryCardState>();

  bool get _canExport => WhPerm.can('EXCEL_EXPORT');
  bool get _canImport => WhPerm.can('EXCEL_IMPORT');

  @override
  void initState() {
    super.initState();
    _repo.availableTypes().then((t) {
      if (mounted) setState(() { _available = t; _selected.addAll(t); _loadingMeta = false; });
    }).catchError((_) {
      if (mounted) setState(() => _loadingMeta = false);
    });
  }

  List<String> get _typeList => [for (final t in WhExcelRepository.types) if (_available.contains(t)) t];

  Future<void> _run(Future<void> Function() job) async {
    setState(() => _busy = true);
    try {
      await job();
    } catch (e) {
      if (mounted) whError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _export() => _run(() async {
        final r = await _repo.export(_selected.toList());
        await saveFileToDevice(r.bytes, r.filename);
        if (mounted) {
          whToast(context, '${WarehouseLocalizations.of(context).whExcelExported}: ${r.filename}');
          _historyKey.currentState?.reload();
        }
      });

  Future<void> _template() => _run(() async {
        final r = await _repo.template(_selected.toList());
        await saveFileToDevice(r.bytes, r.filename);
      });

  Future<void> _pick() async {
    final f = await pickExcelFile();
    if (f != null && mounted) setState(() { _file = f; _last = null; });
  }

  Future<void> _preview() async {
    final f = _file;
    if (f == null) return;
    await _run(() async {
      final diffs = await _repo.preview(f.bytes, f.filename);
      if (!mounted) return;
      final ok = await showInstantDialog<bool>(context, (_) => _PreviewDialog(diffs: diffs));
      if (ok == true) await _import(f);
    });
  }

  Future<void> _import(({Uint8List bytes, String filename}) f) async {
    final r = await _repo.import(f.bytes, f.filename);
    if (!mounted) return;
    setState(() { _file = null; _last = r; });
    _historyKey.currentState?.reload();
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final types = _typeList;
    Widget chips() => Wrap(spacing: 8, runSpacing: 8, children: [
          for (final t in types)
            FilterChip(
              label: Text(whExcelTypeLabel(s, t)),
              selected: _selected.contains(t),
              onSelected: (v) => setState(() => v ? _selected.add(t) : _selected.remove(t)),
            ),
        ]);
    return WhShell(
      title: s.whNavExcel,
      selected: WhNav.excel,
      body: _loadingMeta
          ? const Center(child: CircularProgressIndicator())
          : types.isEmpty
              ? Center(child: Text(s.whExcelNoTypes, style: TextStyle(color: AppTheme.textSecondary)))
              : ListView(padding: const EdgeInsets.all(16), children: [
                  if (_canExport)
                    SpacedCard(
                      child: Padding(
                        padding: const EdgeInsets.all(16),
                        child: FormColumn(children: [
                          Text(s.whExcelExportTitle, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
                          chips(),
                          Align(alignment: Alignment.centerRight, child: FilledButton.icon(onPressed: _busy || _selected.isEmpty ? null : _export, icon: const Icon(Icons.download_outlined, size: 18), label: Text(s.whExcelExportButton))),
                        ]),
                      ),
                    ),
                  if (_canImport)
                    SpacedCard(
                      child: Padding(
                        padding: const EdgeInsets.all(16),
                        child: FormColumn(children: [
                          Text(s.whExcelImportTitle, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
                          if (!_canExport) chips(),
                          Wrap(spacing: 8, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
                            OutlinedButton.icon(onPressed: _busy || _selected.isEmpty ? null : _template, icon: const Icon(Icons.description_outlined, size: 18), label: Text(s.whExcelTemplate)),
                            OutlinedButton.icon(onPressed: _busy ? null : _pick, icon: const Icon(Icons.attach_file, size: 18), label: Text(s.whExcelPick)),
                            Text(_file?.filename ?? s.whExcelNoFile, style: TextStyle(fontSize: 13, color: AppTheme.textSecondary)),
                          ]),
                          Align(alignment: Alignment.centerRight, child: FilledButton(onPressed: _busy || _file == null ? null : _preview, child: Text(s.whExcelPreviewButton))),
                          if (_last != null)
                            Row(children: [
                              Expanded(child: Text(s.whExcelResult(_last!.ok, _last!.error, _last!.skip), style: TextStyle(color: _last!.error > 0 ? AppTheme.warning : AppTheme.accent, fontWeight: FontWeight.w600))),
                              TextButton(onPressed: () => saveFileToDevice(_last!.bytes, _last!.filename), child: Text(s.whExcelDownloadResult)),
                            ]),
                        ]),
                      ),
                    ),
                  SpacedCard(child: _HistoryCard(key: _historyKey, repo: _repo)),
                  if (_busy) const LinearProgressIndicator(),
                ]),
    );
  }
}

class _PreviewDialog extends StatelessWidget {
  final Map<String, List<WhImportDiff>> diffs;
  const _PreviewDialog({required this.diffs});

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    String actionLabel(WhImportDiff d) => d.isError ? s.whExcelActionError : switch (d.action) {
          'CREATE' => s.whExcelActionCreate,
          'UPDATE' => s.whExcelActionUpdate,
          'MERGE' => s.whExcelActionMerge,
          'REPLACE' => s.whExcelActionReplace,
          'DELETE' => s.whExcelActionDelete,
          'NO_CHANGE' => s.whExcelActionNoChange,
          'WARN' => s.whExcelActionWarn,
          _ => d.action,
        };
    Color colorOf(WhImportDiff d) => d.isError ? AppTheme.error : switch (d.action) {
          'CREATE' || 'MERGE' || 'REPLACE' => AppTheme.accent,
          'UPDATE' => AppTheme.primary,
          'DELETE' => AppTheme.error,
          'WARN' => AppTheme.warning,
          _ => AppTheme.textSecondary,
        };
    final all = [for (final e in diffs.values) ...e];
    final writable = all.where((d) => !d.isError && d.action != 'NO_CHANGE').length;
    return WhDialog(
      title: s.whExcelPreviewTitle,
      width: 760,
      actions: [
        TextButton(onPressed: () => Navigator.pop(context, false), child: Text(core.cancel)),
        FilledButton(onPressed: writable == 0 ? null : () => Navigator.pop(context, true), child: Text(s.whExcelImportButton)),
      ],
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        if (all.isEmpty) Text(s.whExcelNoChanges),
        for (final e in diffs.entries) if (e.value.isNotEmpty) ...[
          Padding(padding: const EdgeInsets.only(top: 8, bottom: 6), child: Text('${whExcelTypeLabel(s, e.key)} (${e.value.length})', style: const TextStyle(fontWeight: FontWeight.w600))),
          for (final d in e.value)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 3),
              child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
                SizedBox(width: 56, child: Text('${s.whExcelRow} ${d.rowNum}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary))),
                SizedBox(width: 92, child: WhChip(actionLabel(d), colorOf(d))),
                const SizedBox(width: 8),
                Expanded(child: Text([d.identifier, d.error ?? d.summary ?? ''].where((x) => x.isNotEmpty).join(' — '), style: const TextStyle(fontSize: 13))),
              ]),
            ),
        ],
      ]),
    );
  }
}

class _HistoryCard extends StatefulWidget {
  final WhExcelRepository repo;
  const _HistoryCard({super.key, required this.repo});

  @override
  State<_HistoryCard> createState() => _HistoryCardState();
}

class _HistoryCardState extends State<_HistoryCard> {
  List<WhHistoryEntry> _items = [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    reload();
  }

  Future<void> reload() async {
    try {
      final r = await widget.repo.history(size: 10);
      if (mounted) setState(() { _items = r.items; _loading = false; });
    } catch (_) {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _download(WhHistoryEntry e) async {
    try {
      await saveFileToDevice(await widget.repo.downloadHistory(e.id), e.filename);
    } catch (err) {
      if (mounted) whError(context, err);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.all(16),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Text(s.whExcelHistory, style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
        const SizedBox(height: 12),
        if (_loading) const Center(child: CircularProgressIndicator())
        else if (_items.isEmpty) Text(s.whExcelHistoryEmpty, style: TextStyle(color: AppTheme.textSecondary))
        else for (final e in _items)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 4),
            child: Row(children: [
              WhChip(e.type == 'EXPORT' ? s.whExcelKindExport : s.whExcelKindImport, e.type == 'EXPORT' ? AppTheme.textSecondary : AppTheme.accent),
              const SizedBox(width: 10),
              Expanded(child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(e.filename, overflow: TextOverflow.ellipsis, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600)),
                Text([whDateTime(e.createdAt.toIso8601String(), Localizations.localeOf(context).languageCode), e.performedBy ?? '', if (e.type == 'IMPORT' && e.ok != null) s.whExcelResult(e.ok ?? 0, e.error ?? 0, e.skip ?? 0)].where((x) => x.isNotEmpty).join(' · '),
                    style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ])),
              if (e.hasFile) IconButton(tooltip: s.whExcelDownload, icon: const Icon(Icons.download_outlined, size: 18), onPressed: () => _download(e)),
            ]),
          ),
      ]),
    );
  }
}
