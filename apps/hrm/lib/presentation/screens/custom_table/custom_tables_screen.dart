import 'package:flutter/material.dart';

import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/dialog_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'package:bosskin_core/presentation/widgets/spaced_card.dart';
import '../../../data/models/custom_table.dart';
import '../../../data/repositories/custom_table_repository.dart';
import '../../../data/services/custom_table_menu_service.dart';
import 'custom_table_dialog.dart';

/// Cài đặt → Bảng dữ liệu: danh sách bảng tuỳ biến của công ty, thêm / sửa / xoá (quyền CUSTOM_TABLE_MANAGE).
class CustomTablesScreen extends StatefulWidget {
  const CustomTablesScreen({super.key});

  @override
  State<CustomTablesScreen> createState() => _CustomTablesScreenState();
}

class _CustomTablesScreenState extends State<CustomTablesScreen> {
  final _repo = CustomTableRepository();
  List<CtTable>? _items;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    try {
      final l = await _repo.tables();
      if (mounted) setState(() { _items = l; _error = null; });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  Future<void> _open([CtTable? t]) async {
    final ok = await showInstantDialog<bool>(context, (ctx) => CustomTableDialog(table: t), barrierDismissible: false);
    if (ok == true) {
      _load();
      CustomTableMenuService.instance.refresh();
    }
  }

  Future<void> _delete(CtTable t) async {
    final s = AppLocalizations.of(context);
    if (!await confirmDialog(context, message: s.ctDeleteConfirm(t.name), confirmLabel: s.delete)) return;
    try {
      await _repo.deleteTable(t.code);
      _load();
      CustomTableMenuService.instance.refresh();
    } catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(serverMsg(e)), backgroundColor: AppTheme.error));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_error != null) return Center(child: Text(_error!, style: const TextStyle(color: AppTheme.error)));
    final items = _items;
    if (items == null) return const Center(child: CircularProgressIndicator());
    return ListView(padding: const EdgeInsets.all(16), children: [
      Align(
        alignment: Alignment.centerLeft,
        child: MouseRegion(
          cursor: SystemMouseCursors.click,
          child: FilledButton.icon(onPressed: () => _open(), icon: const Icon(Icons.add, size: 18), label: Text(s.ctAdd)),
        ),
      ),
      const SizedBox(height: CardSpacing.gap),
      if (items.isEmpty) EmptyState(icon: Icons.table_chart_outlined, message: s.ctEmpty),
      for (final t in items)
        SpacedCard(
          child: ListTile(
            onTap: () => _open(t),
            title: Text(t.name, style: const TextStyle(fontWeight: FontWeight.w700), overflow: TextOverflow.ellipsis),
            subtitle: Padding(
              padding: const EdgeInsets.only(top: 2),
              child: Wrap(spacing: 8, runSpacing: 6, crossAxisAlignment: WrapCrossAlignment.center, children: [
                Text(s.ctColumnsCount(t.activeColumns.length)),
                if (t.showInMenu)
                  Chip(
                    avatar: const Icon(Icons.check, size: 14, color: AppTheme.primary),
                    label: Text(s.ctShowInMenu, style: const TextStyle(fontSize: 12, color: AppTheme.primary)),
                    backgroundColor: AppTheme.tint(AppTheme.primary),
                    side: BorderSide.none,
                    visualDensity: VisualDensity.compact,
                    materialTapTargetSize: MaterialTapTargetSize.shrinkWrap,
                  ),
              ]),
            ),
            trailing: IconButton(
              tooltip: s.delete,
              icon: const Icon(Icons.delete_outline, color: AppTheme.error),
              onPressed: () => _delete(t),
            ),
          ),
        ),
    ]);
  }
}
