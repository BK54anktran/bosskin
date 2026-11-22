import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';
import '../../../core/utils/work_location_utils.dart';
import '../../../data/models/work_location.dart';
import '../../../data/repositories/work_location_repository.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import '../../widgets/open_maps_link.dart';
import 'package:bosskin_core/presentation/widgets/permission_guard.dart';
import 'package:bosskin_core/presentation/widgets/search_text_field.dart';
import 'package:bosskin_core/presentation/widgets/status_badge.dart';
import 'work_location_backfill_dialog.dart';
import 'work_location_form_dialog.dart';

/// Màn "Địa điểm làm việc" (menu Ca & chấm công, V35): danh mục nhà / kho / cửa hàng / công trình… để gắn vào phân ca.
class WorkLocationTab extends StatefulWidget {
  const WorkLocationTab({super.key});

  @override
  State<WorkLocationTab> createState() => _WorkLocationTabState();
}

class _WorkLocationTabState extends State<WorkLocationTab> {
  final _repo = WorkLocationRepository();
  final _searchCtrl = TextEditingController();
  List<WorkLocation> _items = [];
  bool _loading = true;
  bool _showInactive = false;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _searchCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final list = await _repo.getAll(includeInactive: true);
      if (mounted) setState(() => _items = list);
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  List<WorkLocation> get _filtered {
    final q = foldSearchText(_searchCtrl.text);
    return _items.where((l) {
      if (!_showInactive && !l.active) return false;
      if (q.isEmpty) return true;
      return foldSearchText(l.name).contains(q) ||
          foldSearchText(l.code).contains(q) ||
          foldSearchText(l.address ?? '').contains(q);
    }).toList();
  }

  Future<void> _openForm([WorkLocation? l]) async {
    final saved = await showInstantDialog<WorkLocation>(context, (_) => WorkLocationFormDialog(location: l));
    if (saved != null) {
      await _load();
    }
  }

  Future<void> _backfill() async {
    final count = await showInstantDialog<int>(context, (_) => const WorkLocationBackfillDialog());
    if (count != null && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(AppLocalizations.of(context).workLocationBackfillDone(count))));
    }
  }

  Future<void> _delete(WorkLocation l) async {
    final s = AppLocalizations.of(context);
    final ok = await confirmDialog(context, message: s.workLocationDeletePrompt(l.name), confirmLabel: s.delete);
    if (!ok) return;
    try {
      await _repo.delete(l.id);
      await _load();
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final items = _filtered;
    return Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
      Padding(
        padding: const EdgeInsets.fromLTRB(16, 12, 16, 12),
        child: Wrap(spacing: 8, runSpacing: 12, crossAxisAlignment: WrapCrossAlignment.center, children: [
          SizedBox(
            width: 280,
            child: SearchTextField(
              controller: _searchCtrl,
              onChanged: (_) => setState(() {}),
              onClear: () => setState(() {}),
            ),
          ),
          FilterChip(
            label: Text(s.workLocationShowInactive),
            selected: _showInactive,
            onSelected: (v) => setState(() => _showInactive = v),
          ),
          PermissionGuard(
            permission: 'WORK_LOCATION_MANAGE',
            child: OutlinedButton(onPressed: _backfill, child: Text(s.workLocationBackfill)),
          ),
          PermissionGuard(
            permission: 'WORK_LOCATION_MANAGE',
            child: FilledButton.icon(
              onPressed: () => _openForm(),
              icon: const Icon(Icons.add, size: 18),
              label: Text(s.workLocationCreate),
            ),
          ),
        ]),
      ),
      Padding(
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 12),
        child: Text(s.workLocationTabHelper, style: TextStyle(fontSize: 12, color: AppTheme.textSecondary)),
      ),
      Expanded(
        child: _loading
            ? const Center(child: CircularProgressIndicator())
            : _error != null
                ? EmptyState(
                    icon: Icons.error_outline, message: _error!, actionLabel: s.retry, onAction: _load)
                : items.isEmpty
                    ? EmptyState(icon: Icons.place_outlined, message: s.workLocationEmpty)
                    : ListView.separated(
                        padding: const EdgeInsets.fromLTRB(16, 0, 16, 16),
                        itemCount: items.length,
                        separatorBuilder: (_, __) => const SizedBox(height: 8),
                        itemBuilder: (_, i) => _LocationCard(
                          location: items[i],
                          onEdit: () => _openForm(items[i]),
                          onDelete: () => _delete(items[i]),
                        ),
                      ),
      ),
    ]);
  }
}

class _LocationCard extends StatelessWidget {
  final WorkLocation location;
  final VoidCallback onEdit;
  final VoidCallback onDelete;

  const _LocationCard({required this.location, required this.onEdit, required this.onDelete});

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final l = location;
    final color = workLocationColor(l.color);
    return Card(
      margin: EdgeInsets.zero,
      child: Padding(
        padding: const EdgeInsets.all(12),
        child: Row(crossAxisAlignment: CrossAxisAlignment.start, children: [
          Container(
            width: 40,
            height: 40,
            decoration: BoxDecoration(color: color.withValues(alpha: 0.14), borderRadius: BorderRadius.circular(10)),
            child: Icon(workLocationTypeIcon(l.type), color: color, size: 22),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
              Wrap(spacing: 8, runSpacing: 4, crossAxisAlignment: WrapCrossAlignment.center, children: [
                Text(l.name, style: const TextStyle(fontSize: 14, fontWeight: FontWeight.w700)),
                StatusBadge(label: l.code, color: color),
                StatusBadge(label: workLocationTypeLabel(s, l.type), color: AppTheme.textSecondary),
                if (!l.active) StatusBadge(label: s.workLocationInactive, color: AppTheme.warning),
              ]),
              if ((l.address ?? '').isNotEmpty || (l.latitude != null && l.longitude != null)) ...[
                const SizedBox(height: 4),
                OpenMapsLink(
                  latitude: l.latitude,
                  longitude: l.longitude,
                  address: l.address,
                  child: Row(mainAxisSize: MainAxisSize.min, children: [
                    const Icon(Icons.place_outlined, size: 14, color: AppTheme.primary),
                    const SizedBox(width: 4),
                    Flexible(
                      child: Text(
                        (l.address ?? '').isNotEmpty
                            ? l.address!
                            : '${l.latitude!.toStringAsFixed(5)}, ${l.longitude!.toStringAsFixed(5)}',
                        style: const TextStyle(fontSize: 12, color: AppTheme.primary),
                      ),
                    ),
                    const SizedBox(width: 4),
                    const Icon(Icons.open_in_new, size: 12, color: AppTheme.primary),
                  ]),
                ),
              ],
              if ((l.note ?? '').isNotEmpty) ...[
                const SizedBox(height: 2),
                Text(l.note!, style: TextStyle(fontSize: 12, color: AppTheme.textMuted)),
              ],
              const SizedBox(height: 4),
              Text(s.workLocationUsedIn(l.assignmentCount),
                  style: TextStyle(fontSize: 11, color: AppTheme.textSecondary)),
            ]),
          ),
          PermissionGuard(
            permission: 'WORK_LOCATION_MANAGE',
            child: Row(mainAxisSize: MainAxisSize.min, children: [
              MouseRegion(
                cursor: SystemMouseCursors.click,
                child: IconButton(
                    tooltip: s.edit, icon: const Icon(Icons.edit_outlined, size: 20), onPressed: onEdit),
              ),
              MouseRegion(
                cursor: SystemMouseCursors.click,
                child: IconButton(
                  tooltip: l.assignmentCount > 0 ? s.workLocationInUseHint : s.delete,
                  icon: Icon(Icons.delete_outline,
                      size: 20, color: l.assignmentCount > 0 ? AppTheme.textMuted : AppTheme.error),
                  onPressed: l.assignmentCount > 0 ? null : onDelete,
                ),
              ),
            ]),
          ),
        ]),
      ),
    );
  }
}
