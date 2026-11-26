import 'package:bosskin_core/core/config/server_config.dart';
import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/localization/language_service.dart';
import 'package:bosskin_core/core/navigation/navigator_keys.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/theme/theme_controller.dart';
import 'package:bosskin_core/core/utils/app_module_utils.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/screens/auth/force_change_password_screen.dart';
import 'package:bosskin_core/presentation/screens/auth/login_screen.dart';
import 'package:bosskin_core/presentation/widgets/module_not_activated.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_web_plugins/url_strategy.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/date_symbol_data_local.dart';

import 'core/wh_error_messages.dart';
import 'core/wh_routes.dart';
import 'l10n/warehouse_localizations.dart';
import 'presentation/screens/dashboard/dashboard_screen.dart';
import 'presentation/screens/items/items_screen.dart';
import 'presentation/screens/stock/ledger_screen.dart';
import 'presentation/screens/excel/excel_screen.dart';
import 'presentation/screens/profile/profile_screen.dart';
import 'presentation/screens/roles/roles_screen.dart';
import 'presentation/screens/users/users_screen.dart';
import 'presentation/screens/stock/stock_screen.dart';
import 'presentation/screens/stock/usage_screen.dart';
import 'presentation/screens/templates/template_editor_screen.dart';
import 'presentation/screens/templates/templates_screen.dart';
import 'presentation/screens/vouchers/voucher_editor_screen.dart';
import 'presentation/screens/vouchers/vouchers_screen.dart';
import 'presentation/screens/warehouses/warehouses_screen.dart';

/// Mã module của app này (khớp `FeatureModule.id()` ở backend).
const warehouseModuleId = 'WAREHOUSE';

/// Màu chủ đạo của app Kho: xanh lá (app Nhân sự giữ xanh dương).
const warehouseBrandColor = Color(0xFF059669); // ui: ok

const _moduleOffRoute = '/module-off';

/// App Kho: đăng nhập bằng tài khoản BossKin chung (backend Kho riêng, cùng database), rồi hàng hoá, phiếu, tồn kho, thẻ kho.
void main() async {
  WidgetsFlutterBinding.ensureInitialized();
  AppTheme.setBrandColor(warehouseBrandColor);
  registerErrorMessages(vi: whErrorMessagesVi, en: whErrorMessagesEn);
  await ServerConfig.load();
  usePathUrlStrategy();
  await initializeDateFormatting('vi', null);
  await initializeDateFormatting('en', null);
  await LanguageService.instance.load();
  await ThemeController.instance.load();
  await AuthService.instance.restoreAndVerify();
  runApp(const WarehouseApp());
}

/// Chuyển màn trong menu chính không hiệu ứng (như app Nhân sự): tránh bóng mờ của màn cũ chồng lên màn mới.
Page<void> _noAnim(Widget child) => NoTransitionPage<void>(child: child);

int? _intParam(String? v) => v == null ? null : int.tryParse(v);

final _router = GoRouter(
  navigatorKey: rootNavigatorKey,
  initialLocation: WhRoutes.dashboard,
  refreshListenable: AuthService.instance,
  redirect: (context, state) {
    final user = AuthService.instance.currentUser;
    final onLogin = state.matchedLocation == AppRoutes.login;
    // System admin không dùng app kho (đăng nhập quản trị ở app Nhân sự)
    if (user == null || user.isSystemAdmin) return onLogin ? null : AppRoutes.login;
    // Tài khoản bị ép đổi mật khẩu (V7): chỉ được ở màn đổi mật khẩu, nếu không mọi API trả 403 error.auth.password_change_required
    final mustChange = AuthService.instance.mustChangePassword;
    final onChange = state.matchedLocation == AppRoutes.changePassword;
    if (mustChange) return onChange ? null : AppRoutes.changePassword;
    if (onChange) return WhRoutes.dashboard;
    final moduleOn = user.hasAppModule(warehouseModuleId);
    if (!moduleOn) return state.matchedLocation == _moduleOffRoute ? null : _moduleOffRoute;
    if (onLogin || state.matchedLocation == _moduleOffRoute) return WhRoutes.dashboard;
    return null;
  },
  routes: [
    GoRoute(path: AppRoutes.login, builder: (_, __) => const LoginScreen(homeRoute: WhRoutes.dashboard)),
    GoRoute(path: AppRoutes.changePassword, builder: (_, __) => const ForceChangePasswordScreen()),
    GoRoute(
      path: _moduleOffRoute,
      builder: (context, __) => ModuleNotActivated(
        moduleLabel: appModuleLabel(CoreLocalizations.of(context), warehouseModuleId),
        onLogout: () async {
          await AuthService.instance.logout();
          if (context.mounted) context.go(AppRoutes.login);
        },
      ),
    ),
    GoRoute(path: WhRoutes.dashboard, pageBuilder: (_, __) => _noAnim(const DashboardScreen())),
    GoRoute(path: WhRoutes.items, pageBuilder: (_, __) => _noAnim(const ItemsScreen())),
    GoRoute(path: WhRoutes.warehouses, pageBuilder: (_, __) => _noAnim(const WarehousesScreen())),
    GoRoute(path: WhRoutes.vouchers, pageBuilder: (_, __) => _noAnim(const VouchersScreen())),
    GoRoute(path: WhRoutes.voucherPattern, pageBuilder: (_, st) => _noAnim(VoucherEditorScreen(id: _intParam(st.pathParameters['id']) ?? 0))),
    GoRoute(path: WhRoutes.stock, pageBuilder: (_, __) => _noAnim(const StockScreen())),
    GoRoute(
      path: WhRoutes.ledger,
      pageBuilder: (_, st) => _noAnim(LedgerScreen(itemId: _intParam(st.uri.queryParameters['itemId']), warehouseId: _intParam(st.uri.queryParameters['warehouseId']))),
    ),
    GoRoute(path: WhRoutes.usage, pageBuilder: (_, __) => _noAnim(const UsageScreen())),
    GoRoute(path: WhRoutes.excel, pageBuilder: (_, __) => _noAnim(const ExcelScreen())),
    GoRoute(path: WhRoutes.roles, pageBuilder: (_, __) => _noAnim(const RolesScreen())),
    GoRoute(path: WhRoutes.users, pageBuilder: (_, __) => _noAnim(const UsersScreen())),
    GoRoute(path: WhRoutes.profile, pageBuilder: (_, __) => _noAnim(const ProfileScreen())),
    GoRoute(path: WhRoutes.templates, pageBuilder: (_, __) => _noAnim(const TemplatesScreen())),
    GoRoute(path: WhRoutes.templatePattern, pageBuilder: (_, st) => _noAnim(TemplateEditorScreen(id: _intParam(st.pathParameters['id']) ?? 0))),
  ],
);

class WarehouseApp extends StatelessWidget {
  const WarehouseApp({super.key});

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: Listenable.merge([LanguageService.instance, ThemeController.instance]),
      builder: (_, __) {
        final dark = ThemeController.instance.effectiveDark;
        return MaterialApp.router(
          onGenerateTitle: (context) => WarehouseLocalizations.of(context).whAppTitle,
          theme: dark ? AppTheme.dark : AppTheme.light,
          routerConfig: _router,
          locale: LanguageService.instance.locale,
          supportedLocales: WarehouseLocalizations.supportedLocales,
          localizationsDelegates: const [
            WarehouseLocalizations.delegate,
            CoreLocalizations.delegate,
            GlobalMaterialLocalizations.delegate,
            GlobalCupertinoLocalizations.delegate,
            GlobalWidgetsLocalizations.delegate,
          ],
          debugShowCheckedModeBanner: false,
          builder: (context, child) => KeyedSubtree(key: ValueKey(dark), child: child!),
        );
      },
    );
  }
}
