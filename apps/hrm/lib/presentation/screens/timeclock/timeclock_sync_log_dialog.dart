import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/timeclock_utils.dart';
import '../../../data/models/timeclock.dart';
import '../../../data/repositories/timeclock_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';

/// Lịch sử đồng bộ của một máy (V63): mỗi lần gọi vào máy / đổi trạng thái kết nối, kết quả, số lượt theo trạng thái, thời gian.
class TimeclockSyncLogDialog extends StatefulWidget {
  final TimeclockDevice device;
  const TimeclockSyncLogDialog({required this.device, super.key});

  @override
  State<TimeclockSyncLogDialog> createState() => _TimeclockSyncLogDialogState();
}

class _TimeclockSyncLogDialogState extends State<TimeclockSyncLogDialog> {
  final _repo = TimeclockRepository();
  List<TimeclockSyncLog> _items = [];
  int _total = 0;
  int _page = 0;
  int _size = 10;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final r = await _repo.getSyncLogs(widget.device.id, page: _page, size: _size);
      if (mounted) {
        setState(() {
          _items = r.items;
          _total = r.total;
        });
      }
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Dialog(
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 560, maxHeight: 640),
        child: Column(mainAxisSize: MainAxisSize.min, crossAxisAlignment: CrossAxisAlignment.stretch, children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(24, 20, 12, 8),
            child: Row(children: [
              Expanded(child: Text('${s.timeclockSyncHistory} · ${widget.device.name}', style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w700))),
              IconButton(icon: const Icon(Icons.close), onPressed: () => Navigator.pop(context)),
            ]),
          ),
          Flexible(
            child: _loading
                ? const Center(child: Padding(padding: EdgeInsets.all(24), child: CircularProgressIndicator()))
                : _error != null
                    ? EmptyState(icon: Icons.error_outline, message: _error!, actionLabel: s.retry, onAction: _load)
                    : _items.isEmpty
                        ? EmptyState(icon: Icons.history, message: s.timeclockSyncEmpty)
                        : ListView.separated(
                            shrinkWrap: true,
                            padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
                            itemCount: _items.length,
                            separatorBuilder: (_, __) => Divider(height: 1, color: AppTheme.border),
                            itemBuilder: (_, i) => _LogRow(log: _items[i]),
                          ),
          ),
          PaginationBar(
            total: _total,
            page: _page,
            pageSize: _size,
            onPageSizeChanged: (v) {
              _size = v;
              _page = 0;
              _load();
            },
            onPrev: _page > 0
                ? () {
                    _page--;
                    _load();
                  }
                : null,
            onNext: (_page + 1) * _size < _total
                ? () {
                    _page++;
                    _load();
                  }
                : null,
          ),
        ]),
      ),
    );
  }
}

class _LogRow extends StatelessWidget {
  final TimeclockSyncLog log;
  const _LogRow({required this.log});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final l = log;
    final parts = <String>[
      s.timeclockSyncReceived(l.received),
      s.timeclockSyncApplied(l.applied),
      if (l.existing > 0) s.timeclockSyncExisting(l.existing),
      if (l.duplicate > 0) s.timeclockSyncDuplicate(l.duplicate),
      if (l.unmapped > 0) s.timeclockSyncUnmapped(l.unmapped),
      if (l.rejected > 0) s.timeclockSyncRejected(l.rejected),
      if (l.invalid > 0) s.timeclockSyncInvalid(l.invalid),
    ];
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 8),
      child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
        Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
          Text(timeclockDateTime(l.at), style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600)),
          StatusBadge(label: l.ok ? s.timeclockSyncOk : s.timeclockSyncFailed, color: l.ok ? AppTheme.secondary : AppTheme.error),
          StatusBadge(label: l.runBy == 'MANUAL' ? s.timeclockSyncManual : s.timeclockSyncAuto, color: AppTheme.textSecondary),
          Text('${l.durationMs} ms', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
        ]),
        const SizedBox(height: 2),
        if (l.ok)
          Text(parts.join(' · '), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary))
        else
          Text(timeclockPullErrorLabel(s, l.errorCode ?? ''), style: const TextStyle(fontSize: 12, color: AppTheme.error)),
      ]),
    );
  }
}
