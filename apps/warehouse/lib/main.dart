import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_web_plugins/url_strategy.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:bosskin_core/core/config/server_config.dart';
import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/localization/language_service.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/theme/theme_controller.dart';
import 'package:bosskin_core/core/navigation/navigator_keys.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/presentation/screens/auth/force_change_password_screen.dart';
import 'package:bosskin_core/presentation/screens/auth/login_screen.dart';
import 'presentation/home_screen.dart';

/// Mã module của app này (khớp `FeatureModule.id()` ở backend).
const warehouseModuleId = 'WAREHOUSE';

/// App Kho (bản khung): đăng nhập bằng tài khoản BossKin chung, rồi một màn hình. Nghiệp vụ kho làm ở các bước sau.
void main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await ServerConfig.load();
  usePathUrlStrategy();
  await initializeDateFormatting('vi', null);
  await initializeDateFormatting('en', null);
  await LanguageService.instance.load();
  await ThemeController.instance.load();
  await AuthService.instance.restoreAndVerify();
  runApp(const WarehouseApp());
}

const _homeRoute = '/';

final _router = GoRouter(
  navigatorKey: rootNavigatorKey,
  initialLocation: _homeRoute,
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
    if (onChange) return _homeRoute;
    if (onLogin) return _homeRoute;
    return null;
  },
  routes: [
    GoRoute(path: AppRoutes.login, builder: (_, __) => const LoginScreen(homeRoute: _homeRoute)),
    GoRoute(path: AppRoutes.changePassword, builder: (_, __) => const ForceChangePasswordScreen()),
    GoRoute(path: _homeRoute, builder: (_, __) => const HomeScreen()),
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
          onGenerateTitle: (context) => CoreLocalizations.of(context).appModuleWarehouse,
          theme: dark ? AppTheme.dark : AppTheme.light,
          routerConfig: _router,
          locale: LanguageService.instance.locale,
          supportedLocales: CoreLocalizations.supportedLocales,
          localizationsDelegates: const [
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
