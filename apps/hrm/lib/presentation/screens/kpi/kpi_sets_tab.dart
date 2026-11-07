import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../core/utils/kpi_utils.dart';
import '../../../data/models/kpi.dart';
import '../../../data/repositories/kpi_repository.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'kpi_set_dialog.dart';

/// Danh sách bộ KPI của công ty (quyền KPI_MANAGE): thêm, sửa, xoá.
class KpiSetsTab extends StatelessWidget {
  final List<KpiSet> sets;
  final Future<void> Function() onChanged;

  const KpiSetsTab({super.key, required this.sets, required this.onChanged});

  Future<void> _open(BuildContext context, [KpiSet? set]) async {
    final ok = await showInstantDialog<bool>(context, (ctx) => KpiSetDialog(set: set), barrierDismissible: false);
    if (ok == true) await onChanged();
  }

  Future<void> _delete(BuildContext context, KpiSet set) async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.kpiDeleteSetConfirm(set.name), confirmLabel: s.delete)) return;
    try {
      await KpiRepository().deleteSet(set.id!);
      await onChanged();
    } catch (e) {
      if (context.mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return ListView(padding: const EdgeInsets.all(16), children: [
      Align(
        alignment: Alignment.centerLeft,
        child: FilledButton.icon(onPressed: () => _open(context), icon: const Icon(Icons.add, size: 18), label: Text(s.kpiAddSet)),
      ),
      const SizedBox(height: 12),
      if (sets.isEmpty) EmptyState(icon: Icons.track_changes_outlined, message: s.kpiNoSets),
      for (final set in sets)
        Card(
          margin: const EdgeInsets.only(bottom: 8),
          child: ListTile(
            onTap: () => _open(context, set),
            title: Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
              Text(set.name, style: const TextStyle(fontWeight: FontWeight.w700)),
              Text(set.code, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
              if (!set.active) StatusBadge(label: s.kpiInactive, color: AppTheme.textMuted),
            ]),
            subtitle: Text('${kpiPeriodLabel(s, set.periodType)} · ${s.kpiCalcMonths}: ${set.calcMonths.join(', ')}'),
            trailing: IconButton(icon: const Icon(Icons.delete_outline, color: AppTheme.error), onPressed: () => _delete(context, set)),
          ),
        ),
    ]);
  }
}
