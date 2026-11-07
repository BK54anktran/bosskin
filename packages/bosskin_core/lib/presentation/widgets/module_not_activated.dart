import 'package:flutter/material.dart';
import 'package:bosskin_core/l10n/core_localizations.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';

/// Màn hiện khi công ty chưa được bật module của app này (system admin bật ở /admin → Sửa công ty → Module).
class ModuleNotActivated extends StatelessWidget {
  final String moduleLabel;
  final VoidCallback onLogout;
  const ModuleNotActivated({super.key, required this.moduleLabel, required this.onLogout});

  @override
  Widget build(BuildContext context) {
    final s = CoreLocalizations.of(context);
    return Scaffold(
      backgroundColor: AppTheme.surface,
      body: Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 420),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Icon(Icons.lock_outline, size: 48, color: AppTheme.textMuted),
                const SizedBox(height: 16),
                Text(moduleLabel, textAlign: TextAlign.center,
                    style: TextStyle(fontSize: 20, fontWeight: FontWeight.w600, color: AppTheme.textPrimary)),
                const SizedBox(height: 8),
                Text(s.moduleNotActivated, textAlign: TextAlign.center,
                    style: TextStyle(color: AppTheme.textSecondary)),
                const SizedBox(height: 24),
                OutlinedButton(onPressed: onLogout, child: Text(s.logout)),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
