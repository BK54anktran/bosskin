import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/localization/language_service.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../core/wh_permissions.dart';
import '../../core/wh_routes.dart';
import '../../l10n/warehouse_localizations.dart';

/// Mục menu của app Kho.
enum WhNav { dashboard, items, warehouses, vouchers, stock, report, costAdjust, usage, templates }

class _NavDef {
  final WhNav key;
  final String route;
  final IconData icon;
  final bool Function() visible;
  final String Function(WarehouseLocalizations) label;
  const _NavDef(this.key, this.route, this.icon, this.visible, this.label);
}

final _navDefs = <_NavDef>[
  _NavDef(WhNav.dashboard, WhRoutes.dashboard, Icons.dashboard_outlined, () => WhPerm.canView, (s) => s.whNavDashboard),
  _NavDef(WhNav.items, WhRoutes.items, Icons.inventory_2_outlined, () => WhPerm.canView, (s) => s.whNavItems),
  _NavDef(WhNav.warehouses, WhRoutes.warehouses, Icons.warehouse_outlined, () => WhPerm.canView, (s) => s.whNavWarehouses),
  _NavDef(WhNav.vouchers, WhRoutes.vouchers, Icons.description_outlined, () => WhPerm.canView, (s) => s.whNavVouchers),
  _NavDef(WhNav.stock, WhRoutes.stock, Icons.layers_outlined, () => WhPerm.canView, (s) => s.whNavStock),
  _NavDef(WhNav.report, WhRoutes.report, Icons.summarize_outlined, () => WhPerm.canView, (s) => s.whNavReport),
  _NavDef(WhNav.costAdjust, WhRoutes.costAdjustments, Icons.price_change_outlined, () => WhPerm.canSeeCost, (s) => s.whNavCostAdjust),
  _NavDef(WhNav.usage, WhRoutes.usage, Icons.bar_chart_outlined, () => WhPerm.canView, (s) => s.whNavUsage),
  _NavDef(WhNav.templates, WhRoutes.templates, Icons.playlist_add_check_outlined, () => WhPerm.canView, (s) => s.whNavTemplates),
];

/// Bốn mục hiện ở thanh dưới trên điện thoại; các mục còn lại vào qua nút ☰.
const _bottomKeys = [WhNav.dashboard, WhNav.items, WhNav.vouchers, WhNav.stock];

/// Khung màn hình của app Kho: thanh trên + menu trái (desktop, từ 900 dp) hoặc ngăn kéo + thanh dưới (điện thoại).
class WhShell extends StatelessWidget {
  final String title;
  final WhNav selected;
  final Widget body;
  final List<Widget> actions;
  final Widget? floatingActionButton;

  const WhShell({super.key, required this.title, required this.selected, required this.body, this.actions = const [], this.floatingActionButton});

  static const double _desktopBreakpoint = 900;

  Future<void> _logout(BuildContext context) async {
    await AuthService.instance.logout();
    if (context.mounted) context.go(AppRoutes.login);
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final wide = MediaQuery.sizeOf(context).width >= _desktopBreakpoint;
    final items = _navDefs.where((n) => n.visible()).toList();
    final drawer = _NavList(items: items, selected: selected, s: s, onPick: (r) {
      if (!wide) Navigator.of(context).maybePop();
      context.go(r);
    });
    final bottom = items.where((n) => _bottomKeys.contains(n.key)).toList();
    final bottomIndex = bottom.indexWhere((n) => n.key == selected);

    return Scaffold(
      backgroundColor: AppTheme.surface,
      appBar: AppBar(
        title: Text(title),
        actions: [...actions, _ProfileMenu(onLogout: () => _logout(context)), const SizedBox(width: 8)],
      ),
      drawer: wide ? null : Drawer(child: SafeArea(child: drawer)),
      body: wide
          ? Row(children: [
              Container(
                width: 220,
                decoration: BoxDecoration(color: AppTheme.background, border: Border(right: BorderSide(color: AppTheme.border))),
                child: drawer,
              ),
              Expanded(child: body),
            ])
          : body,
      floatingActionButton: floatingActionButton,
      bottomNavigationBar: wide || bottom.length < 2
          ? null
          : NavigationBar(
              height: 60,
              selectedIndex: bottomIndex < 0 ? 0 : bottomIndex,
              backgroundColor: AppTheme.background,
              labelBehavior: NavigationDestinationLabelBehavior.alwaysShow,
              onDestinationSelected: (i) => context.go(bottom[i].route),
              destinations: [
                for (final n in bottom)
                  NavigationDestination(icon: Icon(n.icon), selectedIcon: Icon(n.icon, color: AppTheme.accent), label: n.label(s)),
              ],
            ),
    );
  }
}

class _NavList extends StatelessWidget {
  final List<_NavDef> items;
  final WhNav selected;
  final WarehouseLocalizations s;
  final void Function(String route) onPick;
  const _NavList({required this.items, required this.selected, required this.s, required this.onPick});

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 8),
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(12, 14, 12, 6),
          child: Text(s.whMenuSection, style: TextStyle(fontSize: 11, fontWeight: FontWeight.w600, letterSpacing: .4, color: AppTheme.textSecondary)),
        ),
        for (final n in items)
          _NavTile(def: n, label: n.label(s), selected: n.key == selected, onTap: () => onPick(n.route)),
      ],
    );
  }
}

class _NavTile extends StatelessWidget {
  final _NavDef def;
  final String label;
  final bool selected;
  final VoidCallback onTap;
  const _NavTile({required this.def, required this.label, required this.selected, required this.onTap});

  @override
  Widget build(BuildContext context) {
    final color = selected ? AppTheme.accent : AppTheme.textPrimary;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 2),
      child: MouseRegion(
        cursor: SystemMouseCursors.click,
        child: InkWell(
          borderRadius: BorderRadius.circular(18),
          onTap: onTap,
          child: Container(
            height: 36,
            padding: const EdgeInsets.symmetric(horizontal: 12),
            decoration: BoxDecoration(color: selected ? AppTheme.tint(AppTheme.accent) : null, borderRadius: BorderRadius.circular(18)),
            child: Row(children: [
              Icon(def.icon, size: 18, color: color),
              const SizedBox(width: 14),
              Expanded(child: Text(label, overflow: TextOverflow.ellipsis, style: TextStyle(fontSize: 14, fontWeight: selected ? FontWeight.w600 : FontWeight.w400, color: color))),
            ]),
          ),
        ),
      ),
    );
  }
}

class _ProfileMenu extends StatelessWidget {
  final VoidCallback onLogout;
  const _ProfileMenu({required this.onLogout});

  @override
  Widget build(BuildContext context) {
    final user = AuthService.instance.currentUser;
    final core = CoreLocalizations.of(context);
    final s = WarehouseLocalizations.of(context);
    final name = (user?.fullName?.trim().isNotEmpty ?? false) ? user!.fullName! : (user?.email ?? '');
    final initial = name.isEmpty ? '?' : name.characters.first.toUpperCase();
    return PopupMenuButton<String>(
      tooltip: name,
      offset: const Offset(0, 44),
      onSelected: (v) async {
        if (v == 'logout') onLogout();
        if (v == 'lang') {
          final en = LanguageService.instance.isEnglish;
          await LanguageService.instance.setLocale(en ? LanguageService.vi : LanguageService.en);
        }
      },
      itemBuilder: (_) => [
        PopupMenuItem(enabled: false, child: Text('$name\n${user?.companyName ?? ''}', style: TextStyle(fontSize: 13, color: AppTheme.textSecondary))),
        const PopupMenuDivider(),
        PopupMenuItem(value: 'lang', child: Text('${s.whLanguage}: ${LanguageService.instance.isEnglish ? 'Tiếng Việt' : 'English'}')),
        PopupMenuItem(value: 'logout', child: Text(core.logout)),
      ],
      child: CircleAvatar(radius: 17, backgroundColor: AppTheme.accent, child: Text(initial, style: const TextStyle(color: Colors.white, fontWeight: FontWeight.w600))),
    );
  }
}
