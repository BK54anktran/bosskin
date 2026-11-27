import 'package:bosskin/core/constants/hrm_routes.dart';
import 'package:bosskin_core/core/utils/error_utils.dart';
import 'core/utils/hrm_error_messages.dart';
import 'data/services/shift_notification_service.dart';
import 'package:flutter/material.dart';
import 'core/navigation/nav_access.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_web_plugins/url_strategy.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/navigation/navigator_keys.dart';
import 'package:bosskin_core/core/config/server_config.dart';
import 'package:bosskin_core/core/localization/language_service.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/presentation/widgets/notification_tile.dart';
import 'package:bosskin_core/core/theme/theme_controller.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/data/services/device_service.dart';
import 'package:bosskin_core/data/services/notification_service.dart';
import 'package:bosskin_core/core/utils/app_module_utils.dart';
import 'package:bosskin_core/presentation/widgets/module_not_activated.dart';
import 'package:bosskin_core/presentation/screens/auth/force_change_password_screen.dart';
import 'package:bosskin_core/presentation/screens/auth/login_screen.dart';
import 'presentation/screens/dashboard/dashboard_screen.dart';
import 'presentation/screens/profile/profile_screen.dart';
import 'presentation/screens/notifications/notifications_screen.dart';
import 'presentation/screens/profile/edit_requests_screen.dart';
import 'presentation/screens/admin/admin_login_screen.dart';
import 'presentation/screens/admin/admin_dashboard_screen.dart';
import 'presentation/screens/department/department_screen.dart';
import 'presentation/screens/employee/employee_screen.dart';
import 'presentation/screens/attendance/attendance_screen.dart';
import 'presentation/screens/attendance/check_in_out_screen.dart';
import 'presentation/screens/attendance/attendance_requests_screen.dart';
import 'presentation/screens/shift/shift_screen.dart';
import 'presentation/screens/roles/roles_screen.dart';
import 'presentation/screens/leaves/leaves_screen.dart';
import 'presentation/screens/company_settings/company_settings_screen.dart';
import 'presentation/screens/payroll/payroll_tab_screen.dart';
import 'presentation/screens/payroll/self_payroll_screen.dart';
import 'presentation/screens/excel/excel_import_export_screen.dart';
import 'presentation/screens/setup/quick_setup_screen.dart';
import 'presentation/screens/report/report_screen.dart';
import 'presentation/screens/audit/audit_log_screen.dart';
import 'presentation/screens/shift/shift_swap_screen.dart';
import 'presentation/screens/shift/my_shift_registration_screen.dart';
import 'presentation/screens/employee/org_chart_screen.dart';
import 'presentation/screens/contracts/contracts_screen.dart';
import 'presentation/screens/documents/documents_screen.dart';
import 'presentation/screens/storage/storage_files_screen.dart';
import 'presentation/screens/timeclock/timeclock_screen.dart';
import 'presentation/screens/shift/work_location_tab.dart';
import 'presentation/screens/team_approvals/team_approvals_screen.dart';
import 'presentation/screens/workflows/workflow_requests_screen.dart';
import 'presentation/screens/workflows/workflow_templates_screen.dart';
import 'presentation/screens/custom_table/custom_table_screen.dart';
import 'presentation/screens/custom_table/custom_tables_screen.dart';
import 'presentation/screens/kpi/kpi_screen.dart';
import 'presentation/screens/piece/piece_screen.dart';
import 'presentation/widgets/app_shell.dart';
import 'package:bosskin/l10n/app_localizations.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';

void main() async {
  WidgetsFlutterBinding.ensureInitialized();
  registerErrorMessages(vi: hrmErrorMessagesVi, en: hrmErrorMessagesEn);
  notificationTypeStyles['ATTENDANCE_CHECK_IN'] = NotificationTypeStyle(Icons.login_outlined, () => AppTheme.secondary);
  notificationTypeStyles['ATTENDANCE_CHECK_OUT'] = NotificationTypeStyle(Icons.logout_outlined, () => AppTheme.secondary);
  await ServerConfig.load();
  usePathUrlStrategy();
  await initializeDateFormatting('vi', null);
  await initializeDateFormatting('en', null);
  await LanguageService.instance.load();
  await ThemeController.instance.load();
  await DeviceService.instance.getOrCreateDeviceId();
  await NotificationService.instance.initialize(hooks: shiftNotificationHooks);
  AuthService.instance.deviceFcmToken = NotificationService.instance.deviceToken;
  await AuthService.instance.restoreAndVerify();
  _wireNotificationLifecycle();
  runApp(const ProviderScope(child: BossKinApp()));
}

/// F10 — vòng đời FCM token theo phiên đăng nhập:
/// đăng nhập/khôi phục phiên → gắn token máy này; đăng xuất → backend gỡ token;
/// FCM đổi token khi đang đăng nhập → cập nhật lại.
void _wireNotificationLifecycle() {
  final auth = AuthService.instance;
  final notif = NotificationService.instance;
  notif.onTokenRefreshWhileSignedIn = () {
    final u = auth.currentUser;
    return u != null && !u.isSystemAdmin;
  };
  String? keyOf(AuthUser? u) =>
      (u == null || u.isSystemAdmin) ? null : '${u.companyId}:${u.email}';
  var lastUserKey = keyOf(auth.currentUser);
  if (lastUserKey != null) notif.syncDeviceToken(); // phiên khôi phục khi mở app
  auth.addListener(() {
    final key = keyOf(auth.currentUser);
    if (key != null && key != lastUserKey) notif.syncDeviceToken();
    lastUserKey = key;
  });
}

final _router = GoRouter(
  navigatorKey: rootNavigatorKey,
  initialLocation: AppRoutes.login,
  redirect: (context, state) {
    final path = state.matchedLocation;
    final user = AuthService.instance.currentUser;

    // Notification action button tapped while app was killed → navigate after login
    final pending = NotificationService.instance.consumePendingRoute();
    if (pending != null && user != null && !AuthService.instance.mustChangePassword && _canAccessPath(user, pending)) {
      return pending;
    }

    if (path == '/') {
      return user != null ? _firstAccessibleRoute(user) : AppRoutes.login;
    }

    // V7: tài khoản phải đổi mật khẩu → chỉ được ở màn đổi mật khẩu bắt buộc.
    final mustChange = user != null &&
        !user.isSystemAdmin &&
        AuthService.instance.mustChangePassword;
    if (path == AppRoutes.changePassword) {
      if (user == null) return AppRoutes.login;
      return mustChange ? null : _firstAccessibleRoute(user);
    }
    if (mustChange) return AppRoutes.changePassword;

    // V74: công ty chưa được bật module Nhân sự → chỉ vào được màn "chưa kích hoạt"
    final noHrm = user != null && !user.isSystemAdmin && !user.hasAppModule('HRM');
    if (path == AppRoutes.moduleDisabled) {
      if (user == null) return AppRoutes.login;
      return noHrm ? null : _firstAccessibleRoute(user);
    }
    if (noHrm && !path.startsWith('/admin') && path != AppRoutes.login) return AppRoutes.moduleDisabled;

    final isAdminPath = path.startsWith('/admin');
    final isAdminLogin = path == AppRoutes.adminLogin;
    final isLoginPage = path == AppRoutes.login;

    // Đã đăng nhập → bỏ qua màn login
    if (isLoginPage && user != null) {
      return _firstAccessibleRoute(user);
    }

    if (isAdminPath && !isAdminLogin) {
      if (user == null || !user.isSystemAdmin) return AppRoutes.adminLogin;
    }

    if (!isLoginPage && !isAdminPath) {
      if (user == null) return AppRoutes.login;

      // Block access to permission-guarded routes
      if (!user.isSystemAdmin && !_canAccessPath(user, path)) {
        return _firstAccessibleRoute(user);
      }
    }

    return null;
  },
  routes: [
    GoRoute(
      path: AppRoutes.login,
      builder: (_, __) => const LoginScreen(),
    ),
    GoRoute(
      path: AppRoutes.changePassword,
      builder: (_, __) => const ForceChangePasswordScreen(),
    ),
    GoRoute(
      path: AppRoutes.moduleDisabled,
      builder: (ctx, __) => ModuleNotActivated(
        moduleLabel: appModuleLabel(CoreLocalizations.of(ctx), 'HRM'),
        onLogout: () async {
          await AuthService.instance.logout();
          if (ctx.mounted) ctx.go(AppRoutes.login);
        },
      ),
    ),
    // Admin routes (outside shell)
    GoRoute(
      path: AppRoutes.adminLogin,
      builder: (_, __) => const AdminLoginScreen(),
    ),
    GoRoute(
      path: AppRoutes.adminDashboard,
      builder: (_, __) => const AdminDashboardScreen(),
    ),
    // Authenticated company routes (inside persistent shell)
    ShellRoute(
      navigatorKey: shellNavigatorKey,
      builder: (context, state, child) => AppShell(
        location: state.uri.path,
        child: child,
      ),
      routes: [
        GoRoute(
          path: AppRoutes.dashboard,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: DashboardScreen()),
        ),
        GoRoute(
          path: HrmRoutes.employees,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: EmployeeScreen()),
        ),
        GoRoute(
          path: HrmRoutes.contracts,
          pageBuilder: (_, __) => const NoTransitionPage(child: ContractsScreen()),
        ),
        GoRoute(
          path: HrmRoutes.workLocations,
          pageBuilder: (_, __) => const NoTransitionPage(child: WorkLocationTab()),
        ),
        GoRoute(
          path: HrmRoutes.timeclock,
          pageBuilder: (_, __) => const NoTransitionPage(child: TimeclockScreen()),
        ),
        GoRoute(
          path: HrmRoutes.storageFiles,
          pageBuilder: (_, __) => const NoTransitionPage(child: StorageFilesScreen()),
        ),
        GoRoute(
          path: HrmRoutes.documents,
          pageBuilder: (_, __) => const NoTransitionPage(child: DocumentsScreen()),
        ),
        GoRoute(
          path: HrmRoutes.orgChart,
          pageBuilder: (_, __) => const NoTransitionPage(child: OrgChartScreen()),
        ),
        GoRoute(
          path: HrmRoutes.teamApprovals,
          pageBuilder: (_, __) => const NoTransitionPage(child: TeamApprovalsScreen()),
        ),
        GoRoute(
          path: HrmRoutes.workflows,
          pageBuilder: (_, __) => const NoTransitionPage(child: WorkflowRequestsScreen()),
        ),
        GoRoute(
          path: HrmRoutes.kpi,
          pageBuilder: (_, __) => const NoTransitionPage(child: KpiScreen()),
        ),
        GoRoute(
          path: HrmRoutes.piece,
          pageBuilder: (_, __) => const NoTransitionPage(child: PieceScreen()),
        ),
        GoRoute(
          path: HrmRoutes.workflowTemplates,
          pageBuilder: (_, __) => const NoTransitionPage(child: WorkflowTemplatesScreen()),
        ),
        GoRoute(
          path: HrmRoutes.customTables,
          pageBuilder: (_, __) => const NoTransitionPage(child: CustomTablesScreen()),
        ),
        GoRoute(
          path: '${HrmRoutes.tablesPrefix}:code',
          pageBuilder: (_, state) {
            final code = state.pathParameters['code'] ?? '';
            return NoTransitionPage(child: CustomTableScreen(key: ValueKey(code), code: code));
          },
        ),
        GoRoute(
          path: AppRoutes.departments,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: DepartmentScreen()),
        ),
        GoRoute(
          path: HrmRoutes.attendance,
          pageBuilder: (_, state) {
            final q = state.uri.queryParameters; // ?date=yyyy-MM-dd&employeeId=&kind=in|out — từ thông báo chấm công
            return NoTransitionPage(
                key: ValueKey(state.uri.toString()),
                child: AttendanceScreen(
                    initialDate: DateTime.tryParse(q['date'] ?? ''),
                    focusEmployeeId: int.tryParse(q['employeeId'] ?? ''),
                    focusIsIn: q['kind'] == 'in' ? true : q['kind'] == 'out' ? false : null));
          },
        ),
        GoRoute(
          path: HrmRoutes.checkInOut,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: CheckInOutScreen()),
        ),
        GoRoute(
          path: HrmRoutes.attendanceRequests,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: AttendanceRequestsScreen()),
        ),
        GoRoute(
          path: HrmRoutes.shifts,
          pageBuilder: (_, __) => const NoTransitionPage(child: ShiftScreen()),
        ),
        GoRoute(
          path: HrmRoutes.shiftSwaps,
          pageBuilder: (_, __) => const NoTransitionPage(child: ShiftSwapScreen()),
        ),
        GoRoute(
          path: HrmRoutes.shiftRegistration,
          pageBuilder: (_, __) => const NoTransitionPage(child: MyShiftRegistrationScreen()),
        ),
        GoRoute(
          path: AppRoutes.roles,
          pageBuilder: (_, __) => const NoTransitionPage(child: RolesScreen()),
        ),
        GoRoute(
          path: HrmRoutes.leaves,
          pageBuilder: (_, __) => const NoTransitionPage(child: LeavesScreen()),
        ),
        GoRoute(
          path: HrmRoutes.payroll,
          pageBuilder: (_, __) => const NoTransitionPage(child: PayrollTabScreen()),
        ),
        GoRoute(
          path: HrmRoutes.selfPayroll,
          pageBuilder: (_, __) => const NoTransitionPage(child: SelfPayrollScreen()),
        ),
        GoRoute(
          path: AppRoutes.companySettings,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: CompanySettingsScreen()),
        ),
        GoRoute(
          path: AppRoutes.notifications,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: NotificationsScreen()),
        ),
        GoRoute(
          path: AppRoutes.profile,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: ProfileScreen()),
        ),
        GoRoute(
          path: HrmRoutes.editRequests,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: EditRequestsScreen()),
        ),
        GoRoute(
          path: AppRoutes.excelImportExport,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: ExcelImportExportScreen()),
        ),
        GoRoute(
          path: AppRoutes.quickSetup,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: QuickSetupScreen()),
        ),
        GoRoute(
          path: AppRoutes.reports,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: ReportScreen()),
        ),
        GoRoute(
          path: AppRoutes.auditLogs,
          pageBuilder: (_, __) =>
              const NoTransitionPage(child: AuditLogScreen()),
        ),
      ],
    ),
  ],
);

bool _canAccessPath(AuthUser? user, String path) => canAccessRoute(user, path);

String _firstAccessibleRoute(dynamic user) {
  if (user == null) return AppRoutes.login;
  if (user.isSystemAdmin) return AppRoutes.adminDashboard;

  final routes = <String>[
    AppRoutes.dashboard,
    HrmRoutes.employees,
    AppRoutes.departments,
    HrmRoutes.shifts,
    AppRoutes.roles,
    HrmRoutes.leaves,
    AppRoutes.companySettings,
    // Check-in/out trước bảng công: nhân viên có cả quyền xem bảng công lẫn tự chấm công thì mở app vào chấm công ngay
    HrmRoutes.checkInOut,
    HrmRoutes.attendance,
    HrmRoutes.attendanceRequests,
    HrmRoutes.payroll,
    AppRoutes.profile,
  ];

  for (final route in routes) {
    if (_canAccessPath(user, route)) {
      return route;
    }
  }

  return AppRoutes.login;
}

class BossKinApp extends StatelessWidget {
  const BossKinApp({super.key});

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: Listenable.merge([LanguageService.instance, ThemeController.instance]),
      builder: (_, __) {
        final locale = LanguageService.instance.locale;
        final dark = ThemeController.instance.effectiveDark;
        return MaterialApp.router(
          onGenerateTitle: (context) => AppLocalizations.of(context).appName,
          theme: dark ? AppTheme.dark : AppTheme.light,
          routerConfig: _router,
          locale: locale,
          supportedLocales: AppLocalizations.supportedLocales,
          localizationsDelegates: const [
            AppLocalizations.delegate,
            CoreLocalizations.delegate,
            GlobalMaterialLocalizations.delegate,
            GlobalCupertinoLocalizations.delegate,
            GlobalWidgetsLocalizations.delegate,
          ],
          debugShowCheckedModeBanner: false,
          builder: (context, child) {
            final mq = MediaQuery.of(context);
            final width = mq.size.width;
            // mobile < 600: scale 0.9, tablet 600-900: scale 0.95, desktop: 1.0
            final scale = width < 600 ? 0.9 : (width < 900 ? 0.95 : 1.0);
            // F12 — tôn trọng cỡ chữ hệ thống (người lớn tuổi / thị lực kém), nhân thêm
            // hệ số theo màn hình; chặn trên 1.4 để bảng biểu không vỡ.
            // Điện thoại (< 600) chặn ở 1.3 để thẻ / thanh nav không phình quá; màn rộng giữ 1.4
            final system = mq.textScaler.clamp(maxScaleFactor: width < 600 ? 1.3 : 1.4).scale(1.0);
            return MediaQuery(
              data: mq.copyWith(
                textScaler: TextScaler.linear(system * scale),
              ),
              // Bước F: màu AppTheme đọc theo AppTheme.isDark, không qua Theme.of → đổi chế độ thì dựng lại cả cây
              child: Theme(
                // Điện thoại: nút / ô nhập / combobox / tab gọn lại (AppTheme.compact)
                data: width < 600 ? AppTheme.compact(Theme.of(context)) : Theme.of(context),
                child: KeyedSubtree(key: ValueKey(dark), child: child!),
              ),
            );
          },
        );
      },
    );
  }
}
