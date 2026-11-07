import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import 'package:bosskin_core/data/services/auth_service.dart';
import 'piece_entries_tab.dart';
import 'piece_products_tab.dart';

/// Lương theo sản phẩm: ghi + duyệt sản lượng (mọi người có quyền), sản phẩm và đơn giá (PIECE_MANAGE).
class PieceScreen extends StatefulWidget {
  const PieceScreen({super.key});

  @override
  State<PieceScreen> createState() => _PieceScreenState();
}

class _PieceScreenState extends State<PieceScreen> with SingleTickerProviderStateMixin {
  late final TabController _tabs;

  bool get _manage => AuthService.instance.currentUser?.can('PIECE_MANAGE') ?? false;

  @override
  void initState() {
    super.initState();
    _tabs = TabController(length: _manage ? 2 : 1, vsync: this);
  }

  @override
  void dispose() {
    _tabs.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    if (!_manage) return const PieceEntriesTab();
    return Column(children: [
      TabBar(
        controller: _tabs,
        isScrollable: true,
        tabAlignment: TabAlignment.start,
        tabs: [Tab(text: s.pieceTabEntries), Tab(text: s.pieceTabProducts)],
      ),
      Expanded(child: TabBarView(controller: _tabs, children: const [PieceEntriesTab(), PieceProductsTab()])),
    ]);
  }
}
