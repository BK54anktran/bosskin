import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/timeclock_utils.dart';
import '../../../data/models/timeclock.dart';
import '../../../data/repositories/timeclock_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/permission_guard.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'timeclock_device_dialog.dart';
import 'timeclock_sync_log_dialog.dart';
import 'timeclock_token_dialog.dart';

/// Tab "Máy" (V59): danh sách máy chấm công đã khai báo. Máy chưa khai báo thì dữ liệu bị bỏ qua.
class TimeclockDevicesTab extends StatefulWidget {
  const TimeclockDevicesTab({super.key});

  @override
  State<TimeclockDevicesTab> createState() => _TimeclockDevicesTabState();
}

class _TimeclockDevicesTabState extends State<TimeclockDevicesTab> {
  final _repo = TimeclockRepository();
  List<TimeclockDevice> _items = [];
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
      final list = await _repo.getDevices();
      if (mounted) setState(() => _items = list);
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _openForm([TimeclockDevice? d]) async {
    final saved = await showInstantDialog<TimeclockDevice>(context, (_) => TimeclockDeviceDialog(device: d));
    if (saved != null) await _load();
  }

  Future<void> _poll(TimeclockDevice d) async {
    final s = AppLocalizations.of(context);
    try {
      final r = await _repo.poll(d.id);
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s.timeclockPollResult(r.received, r.applied))));
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
      }
    }
    await _load();
  }

  Future<void> _history(TimeclockDevice d) => showInstantDialog<void>(context, (_) => TimeclockSyncLogDialog(device: d));

  Future<void> _regenerate(TimeclockDevice d) async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.timeclockRegenPrompt, confirmLabel: s.timeclockRegenToken)) return;
    try {
      final saved = await _repo.regenerateToken(d.id);
      final token = saved.ingestToken;
      if (token != null && mounted) await showInstantDialog<void>(context, (_) => TimeclockTokenDialog(token: token));
      await _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
      }
    }
  }

  Future<void> _delete(TimeclockDevice d) async {
    final s = AppLocalizations.of(context);
    final ok = await confirmDialog(context, message: s.timeclockDeviceDeletePrompt(d.name), confirmLabel: s.delete);
    if (!ok) return;
    try {
      await _repo.deleteDevice(d.id);
      await _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(12, 8, 12, 8),
        child: Wrap(spacing: 8, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
          PermissionGuard(
            permission: 'TIMECLOCK_MANAGE',
            child: FilledButton.icon(
              onPressed: () => _openForm(),
              icon: const Icon(Icons.add, size: 18),
              label: Text(s.timeclockDeviceAdd),
            ),
          ),
        ]),
      ),
      Expanded(
        child: _loading
            ? const Center(child: CircularProgressIndicator())
            : _error != null
                ? EmptyState(icon: Icons.error_outline, message: _error!, actionLabel: s.retry, onAction: _load)
                : _items.isEmpty
                    ? EmptyState(icon: Icons.sensors, message: s.timeclockDevicesEmpty)
                    : ListView.separated(
                        padding: const EdgeInsets.fromLTRB(12, 0, 12, 16),
                        itemCount: _items.length,
                        separatorBuilder: (_, __) => const SizedBox(height: 8),
                        itemBuilder: (_, i) => _DeviceCard(
                          device: _items[i],
                          onEdit: () => _openForm(_items[i]),
                          onPoll: () => _poll(_items[i]),
                          onHistory: () => _history(_items[i]),
                          onRegenerate: () => _regenerate(_items[i]),
                          onDelete: () => _delete(_items[i]),
                        ),
                      ),
      ),
    ]);
  }
}

class _DeviceCard extends StatelessWidget {
  final TimeclockDevice device;
  final VoidCallback onEdit;
  final VoidCallback onDelete;
  final VoidCallback onPoll;
  final VoidCallback onHistory;
  final VoidCallback onRegenerate;
  const _DeviceCard(
      {required this.device, required this.onEdit, required this.onDelete, required this.onPoll, required this.onHistory, required this.onRegenerate});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final d = device;
    return Card(
      margin: EdgeInsets.zero,
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Container(
            width: 40,
            height: 40,
            decoration: BoxDecoration(color: AppTheme.tint(AppTheme.primary), borderRadius: BorderRadius.circular(10)),
            child: const Icon(Icons.fingerprint, color: AppTheme.primary, size: 22),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
                Text(d.name, style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w700)),
                StatusBadge(label: timeclockDeviceStatusLabel(s, d.status), color: timeclockDeviceStatusColor(d.status)),
                StatusBadge(label: timeclockVendorLabel(s, d.vendor), color: AppTheme.primary),
                if (d.serialNo != null) StatusBadge(label: d.serialNo!, color: AppTheme.textSecondary),
              ]),
              const SizedBox(height: 4),
              if (d.isPull || d.isDriver) ...[
                if (d.pullLastAt != null)
                  Text(s.timeclockLastPoll(timeclockDateTime(d.pullLastAt!)), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                if (d.pullLastError != null)
                  Text(timeclockPullErrorLabel(s, d.pullLastError!), style: const TextStyle(fontSize: 12, color: AppTheme.error)),
                if (d.pullLastError != null && d.lastSyncOkAt != null)
                  Text(s.timeclockLastSyncOk(timeclockDateTime(d.lastSyncOkAt!)), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              ] else if (d.lastSeenAt != null)
                Text(s.timeclockLastSeen(timeclockDateTime(d.lastSeenAt!)), style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              Text(
                s.timeclockAcceptFromValue(DateFormat('dd/MM/yyyy').format(d.acceptFrom)),
                style: TextStyle(fontSize: 12, color: AppTheme.textSecondary),
              ),
            ]),
          ),
          PermissionGuard(
            permission: 'TIMECLOCK_MANAGE',
            child: Row(mainAxisSize: MainAxisSize.min, children: [
              if (d.isPull || d.isDriver)
                MouseRegion(
                  cursor: SystemMouseCursors.click,
                  child: IconButton(tooltip: s.timeclockSyncHistory, icon: const Icon(Icons.history, size: 20), onPressed: onHistory),
                ),
              if (d.isPull || d.vendor == 'ZK_TCP' || d.vendor == 'SOCKET')
                MouseRegion(
                  cursor: SystemMouseCursors.click,
                  child: IconButton(tooltip: s.timeclockPollNow, icon: const Icon(Icons.sync, size: 20), onPressed: onPoll),
                ),
              if (d.isGeneric || d.isPull)
                MouseRegion(
                  cursor: SystemMouseCursors.click,
                  child: IconButton(tooltip: s.timeclockRegenToken, icon: const Icon(Icons.key_outlined, size: 20), onPressed: onRegenerate),
                ),
              MouseRegion(
                cursor: SystemMouseCursors.click,
                child: IconButton(tooltip: s.edit, icon: const Icon(Icons.edit_outlined, size: 20), onPressed: onEdit),
              ),
              MouseRegion(
                cursor: SystemMouseCursors.click,
                child: IconButton(
                    tooltip: s.delete, icon: const Icon(Icons.delete_outline, size: 20, color: AppTheme.error), onPressed: onDelete),
              ),
            ]),
          ),
        ]),
      ),
    );
  }
}
