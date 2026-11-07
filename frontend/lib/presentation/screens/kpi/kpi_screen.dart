import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import '../../../data/models/kpi.dart';
import '../../../data/repositories/kpi_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/presentation/widgets/empty_state.dart';
import 'kpi_assign_tab.dart';
import 'kpi_entries_tab.dart';
import 'kpi_sets_tab.dart';

/// KPI tuỳ biến: bản ghi + kết quả (mọi người có quyền), dựng bộ KPI và áp dụng + mục tiêu (KPI_MANAGE).
class KpiScreen extends StatefulWidget {
  const KpiScreen({super.key});

  @override
  State<KpiScreen> createState() => _KpiScreenState();
}

class _KpiScreenState extends State<KpiScreen> with SingleTickerProviderStateMixin {
  final _repo = KpiRepository();
  List<KpiSet>? _sets;
  String? _error;
  int? _setId;
  late final TabController _tabs;

  bool get _manage => AuthService.instance.currentUser?.can('KPI_MANAGE') ?? false;

  @override
  void initState() {
    super.initState();
    _tabs = TabController(length: _manage ? 3 : 1, vsync: this);
    _load();
  }

  @override
  void dispose() {
    _tabs.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    try {
      final l = await _repo.getSets();
      if (!mounted) return;
      setState(() {
        _sets = l;
        _error = null;
        if (_setId == null || !l.any((x) => x.id == _setId)) {
          final active = l.where((x) => x.active).toList();
          _setId = (active.isNotEmpty ? active.first : (l.isNotEmpty ? l.first : null))?.id;
        }
      });
    } catch (e) {
      if (mounted) setState(() => _error = serverMsg(e));
    }
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (_error != null) return Center(child: Text(_error!, style: const TextStyle(color: AppTheme.error)));
    final sets = _sets;
    if (sets == null) return const Center(child: CircularProgressIndicator());
    final selected = sets.where((x) => x.id == _setId).firstOrNull;
    final entries = sets.isEmpty && !_manage
        ? EmptyState(icon: Icons.track_changes_outlined, message: s.kpiNoSets)
        : KpiEntriesTab(sets: sets, selected: selected, onSelect: (id) => setState(() => _setId = id));
    if (!_manage) return entries;
    return Column(children: [
      TabBar(
        controller: _tabs,
        isScrollable: true,
        tabAlignment: TabAlignment.start,
        tabs: [Tab(text: s.kpiTabEntries), Tab(text: s.kpiTabSets), Tab(text: s.kpiTabAssign)],
      ),
      Expanded(
        child: TabBarView(controller: _tabs, children: [
          entries,
          KpiSetsTab(sets: sets, onChanged: _load),
          KpiAssignTab(sets: sets, selected: selected, onSelect: (id) => setState(() => _setId = id)),
        ]),
      ),
    ]);
  }
}
