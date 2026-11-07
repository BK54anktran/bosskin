import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/timeclock_utils.dart';
import '../../../data/models/timeclock.dart';
import '../../../data/repositories/timeclock_repository.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'timeclock_assign_dialog.dart';

/// Tab "Mã chưa gán" (V59): mã người dùng trên máy chưa gán cho nhân viên; gán xong các lượt quẹt được ghi vào công.
class TimeclockUnmappedTab extends StatefulWidget {
  const TimeclockUnmappedTab({super.key});

  @override
  State<TimeclockUnmappedTab> createState() => _TimeclockUnmappedTabState();
}

class _TimeclockUnmappedTabState extends State<TimeclockUnmappedTab> {
  final _repo = TimeclockRepository();
  List<TimeclockUnmapped> _items = [];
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
      final list = await _repo.getUnmapped();
      if (mounted) setState(() => _items = list);
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _assign(TimeclockUnmapped u) async {
    final s = AppLocalizations.of(context);
    final r = await showInstantDialog<TimeclockReprocessResult>(context, (_) => TimeclockAssignDialog(code: u.code));
    if (r == null || !mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(s.timeclockReprocessResult(r.applied, r.rejected))));
    await _load();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_loading) return const Center(child: CircularProgressIndicator());
    if (_error != null) return EmptyState(icon: Icons.error_outline, message: _error!, actionLabel: s.retry, onAction: _load);
    if (_items.isEmpty) return EmptyState(icon: Icons.link_off, message: s.timeclockUnmappedEmpty);
    return ListView.separated(
      padding: const EdgeInsets.all(12),
      itemCount: _items.length,
      separatorBuilder: (_, __) => const SizedBox(height: 8),
      itemBuilder: (_, i) {
        final u = _items[i];
        return Card(
          margin: EdgeInsets.zero,
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: Row(children: [
              Expanded(
                child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                  Text(u.code, style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w700)),
                  const SizedBox(height: 2),
                  Text(s.timeclockUnmappedInfo(u.punchCount, timeclockDateTime(u.lastPunchAt)),
                      style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
                ]),
              ),
              OutlinedButton(onPressed: () => _assign(u), child: Text(s.timeclockAssign)),
            ]),
          ),
        );
      },
    );
  }
}
