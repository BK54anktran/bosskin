import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_currency_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/timeclock_utils.dart';
import '../../../data/models/timeclock.dart';
import '../../../data/repositories/timeclock_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/app_dropdown.dart';
import 'package:bosskin_core/presentation/widgets/date_field.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/pagination_bar.dart';
import 'package:bosskin_core/presentation/widgets/permission_guard.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';

/// Tab "Lượt quẹt" (V59): lượt quẹt nhận từ máy, lọc theo ngày / trạng thái / máy; xử lý lại các lượt bị từ chối.
class TimeclockPunchesTab extends StatefulWidget {
  const TimeclockPunchesTab({super.key});

  @override
  State<TimeclockPunchesTab> createState() => _TimeclockPunchesTabState();
}

class _TimeclockPunchesTabState extends State<TimeclockPunchesTab> {
  final _repo = TimeclockRepository();
  late DateTime _from;
  late DateTime _to;
  String? _status;
  int? _deviceId;
  int _page = 0;
  int _size = 20;
  List<TimeclockDevice> _devices = [];
  TimeclockPunchPage _data = const TimeclockPunchPage([], 0);
  bool _loading = true;
  bool _busy = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _to = companyToday();
    _from = _to.subtract(const Duration(days: 6));
    _repo.getDevices().then((d) {
      if (mounted) setState(() => _devices = d);
    }).catchError((_) {});
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final d = await _repo.getPunches(
          from: _from, to: _to, status: _status, deviceId: _deviceId, page: _page, size: _size);
      if (mounted) setState(() => _data = d);
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  void _filter(VoidCallback change) {
    setState(() {
      change();
      _page = 0;
    });
    _load();
  }

  Future<void> _reprocess() async {
    final s = AppLocalizations.of(context);
    setState(() => _busy = true);
    try {
      final r = await _repo.reprocess(_from, _to);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s.timeclockReprocessResult(r.applied, r.rejected))));
      await _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
      }
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(12, 8, 12, 8),
        child: Wrap(spacing: 8, runSpacing: 8, crossAxisAlignment: WrapCrossAlignment.center, children: [
          SizedBox(
            width: 165,
            child: DateField(
              label: s.fromDate,
              value: _from,
              onChanged: (d) => _filter(() => _from = d ?? _from),
            ),
          ),
          SizedBox(
            width: 165,
            child: DateField(
              label: s.toDate,
              value: _to,
              onChanged: (d) => _filter(() => _to = d ?? _to),
            ),
          ),
          SizedBox(
            width: 170,
            child: AppDropdown<String?>(
              value: _status,
              label: s.status,
              items: [
                DropdownMenuItem(value: null, child: Text(s.all)),
                for (final st in TimeclockPunch.statuses)
                  DropdownMenuItem(value: st, child: Text(timeclockStatusLabel(s, st))),
              ],
              onChanged: (v) => _filter(() => _status = v),
            ),
          ),
          SizedBox(
            width: 190,
            child: AppDropdown<int?>(
              value: _deviceId,
              label: s.timeclockDevice,
              items: [
                DropdownMenuItem(value: null, child: Text(s.all)),
                for (final d in _devices) DropdownMenuItem(value: d.id, child: Text(d.name, overflow: TextOverflow.ellipsis)),
              ],
              onChanged: (v) => _filter(() => _deviceId = v),
            ),
          ),
          IconButton(tooltip: s.refresh, icon: const Icon(Icons.refresh), onPressed: _loading ? null : _load),
          PermissionGuard(
            permission: 'TIMECLOCK_MANAGE',
            child: OutlinedButton.icon(
              onPressed: _busy ? null : _reprocess,
              icon: const Icon(Icons.replay, size: 18),
              label: Text(s.timeclockReprocess),
            ),
          ),
        ]),
      ),
      Expanded(
        child: _loading
            ? const Center(child: CircularProgressIndicator())
            : _error != null
                ? EmptyState(icon: Icons.error_outline, message: _error!, actionLabel: s.retry, onAction: _load)
                : _data.items.isEmpty
                    ? EmptyState(icon: Icons.fingerprint, message: s.timeclockPunchesEmpty)
                    : ListView.separated(
                        padding: const EdgeInsets.fromLTRB(12, 0, 12, 12),
                        itemCount: _data.items.length,
                        separatorBuilder: (_, __) => const SizedBox(height: 8),
                        itemBuilder: (_, i) => _PunchCard(punch: _data.items[i]),
                      ),
      ),
      PaginationBar(
        total: _data.total,
        page: _page,
        pageSize: _size,
        onPageSizeChanged: (v) {
          _size = v;
          _filter(() {});
        },
        onPrev: _page > 0
            ? () {
                setState(() => _page--);
                _load();
              }
            : null,
        onNext: (_page + 1) * _size < _data.total
            ? () {
                setState(() => _page++);
                _load();
              }
            : null,
      ),
    ]);
  }
}

class _PunchCard extends StatelessWidget {
  final TimeclockPunch punch;
  const _PunchCard({required this.punch});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final p = punch;
    final who = p.employeeName == null ? '—' : '${p.employeeName} · ${p.employeeCode ?? ''}';
    final badge = StatusBadge(label: timeclockStatusLabel(s, p.status), color: timeclockStatusColor(p.status));
    return Card(
      margin: EdgeInsets.zero,
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: LayoutBuilder(builder: (context, c) {
          final narrow = c.maxWidth < 600;
          final reason = p.reason == null
              ? null
              : Text(serverKeyMsg(p.reason!), style: const TextStyle(fontSize: 12, color: AppTheme.error));
          final time = Text(timeclockDateTime(p.punchedAt), style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w700));
          final meta = Text('${p.code} · ${p.deviceName}', style: TextStyle(fontSize: 12, color: AppTheme.textSecondary));
          if (narrow) {
            return Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Row(children: [Expanded(child: time), badge]),
              const SizedBox(height: 4),
              Text(who, style: const TextStyle(fontSize: 13)),
              meta,
              if (reason != null) ...[const SizedBox(height: 2), reason],
            ]);
          }
          return Row(crossAxisAlignment: CrossAxisAlignment.center, children: [
            SizedBox(width: 170, child: time),
            Expanded(
              child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                Text(who, style: const TextStyle(fontSize: 13)),
                meta,
              ]),
            ),
            Column(crossAxisAlignment: CrossAxisAlignment.end, children: [
              badge,
              if (reason != null) ...[const SizedBox(height: 2), reason],
            ]),
          ]);
        }),
      ),
    );
  }
}
