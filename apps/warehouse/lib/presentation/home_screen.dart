import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:bosskin_core/core/constants/app_constants.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/company_feature_utils.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin_core/presentation/widgets/module_not_activated.dart';
import '../main.dart' show warehouseModuleId;

/// Màn hình duy nhất của bản khung: cho thấy đã đăng nhập đúng tài khoản + công ty và module Kho đã bật.
class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key});

  Future<void> _logout(BuildContext context) async {
    await AuthService.instance.logout();
    if (context.mounted) context.go(AppRoutes.login);
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    final user = AuthService.instance.currentUser!;
    final title = appModuleLabel(s, warehouseModuleId);
    if (!user.hasAppModule(warehouseModuleId)) {
      return ModuleNotActivated(moduleLabel: title, onLogout: () => _logout(context));
    }
    return Scaffold(
      backgroundColor: AppTheme.background,
      appBar: AppBar(
        title: Text(title),
        actions: [
          IconButton(icon: const Icon(Icons.logout), onPressed: () => _logout(context)),
        ],
      ),
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.warehouse_outlined, size: 56, color: AppTheme.primary),
              const SizedBox(height: 16),
              Text(user.companyName ?? '', textAlign: TextAlign.center,
                  style: TextStyle(fontSize: 22, fontWeight: FontWeight.w600, color: AppTheme.textPrimary)),
              const SizedBox(height: 4),
              Text(user.fullName ?? user.email, textAlign: TextAlign.center,
                  style: TextStyle(color: AppTheme.textSecondary)),
            ],
          ),
        ),
      ),
    );
  }
}
