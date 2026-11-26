import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/localization/language_service.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/theme/theme_controller.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../core/wh_permissions.dart';
import '../../core/wh_routes.dart';
import '../../core/wh_scope.dart';
import '../../l10n/warehouse_localizations.dart';
import 'wh_ui.dart';

/// Mục menu của app Kho.
enum WhNav { dashboard, profile, roles, users, items, warehouses, vouchers, stock, usage, templates }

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
  _NavDef(WhNav.profile, WhRoutes.profile, Icons.person_outline, () => true, (s) => s.whNavProfile),
  _NavDef(WhNav.roles, WhRoutes.roles, Icons.admin_panel_settings_outlined, () => WhPerm.can('ROLE_VIEW'), (s) => s.whNavRoles),
  _NavDef(WhNav.users, WhRoutes.users, Icons.manage_accounts_outlined, () => WhPerm.can('USER_MANAGE'), (s) => s.whNavUsers),
  _NavDef(WhNav.items, WhRoutes.items, Icons.inventory_2_outlined, () => WhPerm.canView, (s) => s.whNavItems),
  _NavDef(WhNav.warehouses, WhRoutes.warehouses, Icons.warehouse_outlined, () => WhPerm.canView, (s) => s.whNavWarehouses),
  _NavDef(WhNav.vouchers, WhRoutes.vouchers, Icons.description_outlined, () => WhPerm.canView, (s) => s.whNavVouchers),
  _NavDef(WhNav.stock, WhRoutes.stock, Icons.layers_outlined, () => WhPerm.canView, (s) => s.whNavStock),
  _NavDef(WhNav.usage, WhRoutes.usage, Icons.bar_chart_outlined, () => WhPerm.canView, (s) => s.whNavUsage),
  _NavDef(WhNav.templates, WhRoutes.templates, Icons.playlist_add_check_outlined, () => WhPerm.canView, (s) => s.whNavTemplates),
];

/// Bốn mục hiện ở thanh dưới trên điện thoại; các mục còn lại vào qua nút ☰.
const _bottomKeys = [WhNav.dashboard, WhNav.items, WhNav.vouchers, WhNav.stock];

/// Nhóm mục menu (giống menu nhóm của app Nhân sự): tiêu đề có thể thu gọn; nhóm không tiêu đề luôn mở.
class _NavGroup {
  final String id;
  final String Function(WarehouseLocalizations)? title;
  final List<WhNav> keys;
  const _NavGroup(this.id, this.title, this.keys);
}

const _navGroups = <_NavGroup>[
  _NavGroup('home', null, [WhNav.dashboard]),
  _NavGroup('mine', _titleMine, [WhNav.profile]),
  _NavGroup('catalog', _titleCatalog, [WhNav.items, WhNav.warehouses]),
  _NavGroup('docs', _titleDocs, [WhNav.vouchers, WhNav.templates]),
  _NavGroup('reports', _titleReports, [WhNav.stock, WhNav.usage]),
  _NavGroup('system', _titleSystem, [WhNav.users, WhNav.roles]),
];

String _titleSystem(WarehouseLocalizations s) => s.whNavGroupSystem;
String _titleMine(WarehouseLocalizations s) => s.whNavGroupMine;
String _titleCatalog(WarehouseLocalizations s) => s.whNavGroupCatalog;
String _titleDocs(WarehouseLocalizations s) => s.whNavGroupDocs;
String _titleReports(WarehouseLocalizations s) => s.whNavGroupReports;

/// Trạng thái menu giữ qua các lần chuyển màn (mỗi màn dựng lại WhShell): menu trái mở / đóng và các nhóm đang thu gọn.
final ValueNotifier<bool> _sidebarOpen = ValueNotifier(true);
final ValueNotifier<Set<String>> _collapsed = ValueNotifier(<String>{});

/// Khung màn hình của app Kho (giống app Nhân sự): thanh trên có nút ☰ + "BossKin | tên màn", menu trái có nhóm (desktop, từ 900 dp) hoặc ngăn kéo + thanh dưới (điện thoại).
class WhShell extends StatelessWidget {
  final String title;
  final WhNav selected;
  final Widget body;
  final List<Widget> actions;
  final Widget? floatingActionButton;

  const WhShell({super.key, required this.title, required this.selected, required this.body, this.actions = const [], this.floatingActionButton});

  static const double _desktopBreakpoint = 900;
  static const double _sidebarWidth = 220;

  Future<void> _logout(BuildContext context) async {
    await AuthService.instance.logout();
    if (context.mounted) context.go(AppRoutes.login);
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final core = CoreLocalizations.of(context);
    final wide = MediaQuery.sizeOf(context).width >= _desktopBreakpoint;
    final items = _navDefs.where((n) => n.visible()).toList();
    final nav = _NavList(items: items, selected: selected, s: s, onPick: (r) {
      if (!wide) Navigator.of(context).maybePop();
      context.go(r);
    });
    final bottom = items.where((n) => _bottomKeys.contains(n.key)).toList();
    final bottomIndex = bottom.indexWhere((n) => n.key == selected);

    return Scaffold(
      backgroundColor: AppTheme.surface,
      appBar: AppBar(
        automaticallyImplyLeading: false,
        titleSpacing: 0,
        leading: Builder(
          builder: (ctx) => IconButton(
            icon: const Icon(Icons.menu),
            tooltip: s.whMenu,
            onPressed: wide ? () => _sidebarOpen.value = !_sidebarOpen.value : () => Scaffold.of(ctx).openDrawer(),
          ),
        ),
        title: Row(children: [
          Text(core.appName, style: TextStyle(fontWeight: FontWeight.w800, color: AppTheme.accent)),
          const SizedBox(width: 10),
          Container(width: 1, height: 18, color: AppTheme.border),
          const SizedBox(width: 10),
          Flexible(child: Text(title, overflow: TextOverflow.ellipsis)),
        ]),
        actions: [...actions, const _ScopePicker(), const SizedBox(width: 8), _ProfileMenu(onLogout: () => _logout(context)), const SizedBox(width: 8)],
      ),
      drawer: wide ? null : Drawer(child: SafeArea(child: nav)),
      body: wide
          ? Row(children: [
              ValueListenableBuilder<bool>(
                valueListenable: _sidebarOpen,
                builder: (_, open, child) => AnimatedContainer(
                  duration: const Duration(milliseconds: 200),
                  curve: Curves.easeInOut,
                  width: open ? _sidebarWidth + 1 : 0,
                  clipBehavior: Clip.hardEdge,
                  decoration: const BoxDecoration(),
                  child: OverflowBox(alignment: Alignment.centerLeft, minWidth: _sidebarWidth + 1, maxWidth: _sidebarWidth + 1, child: child),
                ),
                child: Row(children: [
                  Container(width: _sidebarWidth, color: AppTheme.background, child: nav),
                  const VerticalDivider(width: 1, thickness: 1),
                ]),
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
    return ValueListenableBuilder<Set<String>>(
      valueListenable: _collapsed,
      builder: (_, collapsedSet, __) {
        final children = <Widget>[];
        for (final g in _navGroups) {
          final entries = [for (final k in g.keys) ...items.where((n) => n.key == k)];
          if (entries.isEmpty) continue;
          final hasActive = entries.any((n) => n.key == selected);
          // Nhóm chứa màn đang mở luôn mở ra, để người dùng thấy mình đang ở đâu.
          final collapsed = g.title != null && !hasActive && collapsedSet.contains(g.id);
          if (g.title != null) children.add(_header(g, g.title!(s), collapsed, hasActive));
          if (!collapsed) {
            for (final n in entries) {
              children.add(_NavTile(def: n, label: n.label(s), selected: n.key == selected, onTap: () => onPick(n.route)));
            }
          }
        }
        return ListView(padding: const EdgeInsets.fromLTRB(6, 6, 6, 12), children: children);
      },
    );
  }

  Widget _header(_NavGroup g, String title, bool collapsed, bool hasActive) {
    return Padding(
      padding: const EdgeInsets.only(top: 10, bottom: 2),
      child: InkWell(
        borderRadius: BorderRadius.circular(6),
        onTap: hasActive
            ? null
            : () {
                final next = {..._collapsed.value};
                next.contains(g.id) ? next.remove(g.id) : next.add(g.id);
                _collapsed.value = next;
              },
        child: Padding(
          padding: const EdgeInsets.fromLTRB(12, 6, 8, 6),
          child: Row(children: [
            Expanded(
              child: Text(title.toUpperCase(), maxLines: 1, overflow: TextOverflow.ellipsis,
                  style: TextStyle(fontSize: 11, letterSpacing: 0.6, fontWeight: FontWeight.w600, color: AppTheme.textSecondary)),
            ),
            if (!hasActive) Icon(collapsed ? Icons.chevron_right : Icons.expand_more, size: 16, color: AppTheme.textSecondary),
          ]),
        ),
      ),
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
    final color = AppTheme.accent;
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 1),
      child: Material(
        color: selected ? color.withValues(alpha: 0.1) : Colors.transparent,
        borderRadius: BorderRadius.circular(8),
        child: ListTile(
          dense: true,
          visualDensity: const VisualDensity(vertical: -2),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
          contentPadding: const EdgeInsets.symmetric(horizontal: 12),
          minLeadingWidth: 20,
          horizontalTitleGap: 12,
          leading: Icon(def.icon, size: 20, color: selected ? color : AppTheme.textSecondary),
          title: Text(label, maxLines: 1, overflow: TextOverflow.ellipsis,
              style: TextStyle(fontSize: 13, fontWeight: selected ? FontWeight.w600 : FontWeight.w500, color: selected ? color : AppTheme.textPrimary)),
          onTap: onTap,
        ),
      ),
    );
  }
}

/// Ô lọc kho dùng chung (mọi màn hình): chọn một kho hoặc tất cả kho người dùng được thấy.
class _ScopePicker extends StatefulWidget {
  const _ScopePicker();

  @override
  State<_ScopePicker> createState() => _ScopePickerState();
}

class _ScopePickerState extends State<_ScopePicker> {
  @override
  void initState() {
    super.initState();
    WhScope.instance.addListener(_changed);
    WhScope.instance.ensureLoaded();
  }

  @override
  void dispose() {
    WhScope.instance.removeListener(_changed);
    super.dispose();
  }

  void _changed() {
    if (mounted) setState(() {});
  }

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    final scope = WhScope.instance;
    if (scope.warehouses.isEmpty) return const SizedBox.shrink();
    final sel = scope.selectedWarehouse;
    final narrow = MediaQuery.sizeOf(context).width < 600;
    final label = sel == null ? s.whAllWarehouses : '${sel.text('code')}${narrow ? '' : ' · ${sel.text('name')}'}';
    return PopupMenuButton<int>(
      tooltip: s.whScopeTooltip,
      enabled: !scope.single || scope.warehouses.length > 1,
      offset: const Offset(0, 44),
      onSelected: (v) => scope.select(v == 0 ? null : v),
      itemBuilder: (_) => [
        if (!scope.single) PopupMenuItem(value: 0, child: Text(s.whAllWarehouses, style: TextStyle(fontWeight: sel == null ? FontWeight.w700 : FontWeight.w400))),
        for (final w in scope.warehouses)
          PopupMenuItem(value: w.integer('id')!, child: Text('${w.text('code')} · ${w.text('name')}', style: TextStyle(fontWeight: sel != null && w.integer('id') == sel.integer('id') ? FontWeight.w700 : FontWeight.w400))),
      ],
      child: Container(
        height: 34,
        constraints: BoxConstraints(maxWidth: narrow ? 120 : 260),
        padding: const EdgeInsets.symmetric(horizontal: 10),
        decoration: BoxDecoration(border: Border.all(color: AppTheme.border), borderRadius: BorderRadius.circular(8)),
        child: Row(mainAxisSize: MainAxisSize.min, children: [
          Icon(Icons.warehouse_outlined, size: 16, color: AppTheme.accent),
          const SizedBox(width: 6),
          Flexible(child: Text(label, overflow: TextOverflow.ellipsis, style: const TextStyle(fontSize: 13, fontWeight: FontWeight.w600))),
          if (!scope.single) Icon(Icons.arrow_drop_down, size: 18, color: AppTheme.textSecondary),
        ]),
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
        if (v.startsWith('theme:')) {
          await ThemeController.instance.setMode(switch (v.substring(6)) { 'light' => ThemeMode.light, 'dark' => ThemeMode.dark, _ => ThemeMode.system });
        }
        if (v == 'lang') {
          final en = LanguageService.instance.isEnglish;
          await LanguageService.instance.setLocale(en ? LanguageService.vi : LanguageService.en);
        }
      },
      itemBuilder: (_) => [
        PopupMenuItem(enabled: false, child: Text('$name\n${user?.companyName ?? ''}', style: TextStyle(fontSize: 13, color: AppTheme.textSecondary))),
        const PopupMenuDivider(),
        PopupMenuItem(value: 'lang', child: Text('${s.whLanguage}: ${LanguageService.instance.isEnglish ? 'Tiếng Việt' : 'English'}')),
        const PopupMenuDivider(),
        for (final m in const [ThemeMode.system, ThemeMode.light, ThemeMode.dark])
          PopupMenuItem(
            value: 'theme:${m.name}',
            child: Row(children: [
              SizedBox(width: 24, child: ThemeController.instance.mode == m ? Icon(Icons.check, size: 18, color: AppTheme.accent) : null),
              Text('${s.whAppearanceTitle}: ${switch (m) { ThemeMode.light => s.whAppearanceLight, ThemeMode.dark => s.whAppearanceDark, _ => s.whAppearanceSystem }}'),
            ]),
          ),
        const PopupMenuDivider(),
        PopupMenuItem(value: 'logout', child: Text(core.logout)),
      ],
      child: CircleAvatar(radius: 17, backgroundColor: AppTheme.accent, child: Text(initial, style: const TextStyle(color: Colors.white, fontWeight: FontWeight.w600))),
    );
  }
}
