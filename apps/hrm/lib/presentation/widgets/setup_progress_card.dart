import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'package:bosskin_core/core/constants/app_constants.dart';
import '../../core/navigation/nav_access.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import '../../data/models/setup_progress.dart';
import '../../data/repositories/setup_repository.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

/// Thẻ tiến độ Thiết lập nhanh ở màn Tổng quan: chỉ hiện cho người dùng được vào Thiết lập nhanh khi công ty còn bước chưa xong
/// và chưa bấm "Ẩn" (nhớ theo máy, theo công ty).
class SetupProgressCard extends StatefulWidget {
  const SetupProgressCard({super.key});

  @override
  State<SetupProgressCard> createState() => _SetupProgressCardState();
}

class _SetupProgressCardState extends State<SetupProgressCard> {
  SetupProgress? _progress;
  bool _hidden = false;

  String get _prefKey => 'setup_card_hidden_${AuthService.instance.currentUser?.companyCode ?? ''}';

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    if (!canAccessRoute(AuthService.instance.currentUser, AppRoutes.quickSetup)) return;
    try {
      final prefs = await SharedPreferences.getInstance();
      if (prefs.getBool(_prefKey) ?? false) {
        if (mounted) setState(() => _hidden = true);
        return;
      }
    } catch (_) {}
    try {
      final p = await SetupRepository().getProgress();
      if (mounted) setState(() => _progress = p);
    } catch (_) {
      // Thẻ phụ: lỗi tải thì thôi, không làm hỏng màn Tổng quan
    }
  }

  Future<void> _hide() async {
    setState(() => _hidden = true);
    try {
      final prefs = await SharedPreferences.getInstance();
      await prefs.setBool(_prefKey, true);
    } catch (_) {}
  }

  @override
  Widget build(BuildContext context) {
    final p = _progress;
    if (_hidden || p == null || p.complete) return const SizedBox.shrink();
    final s = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.only(bottom: 16),
      child: Container(
        padding: const EdgeInsets.all(16),
        decoration: BoxDecoration(
          color: AppTheme.background,
          border: Border.all(color: AppTheme.primary.withValues(alpha: 0.4)),
          borderRadius: BorderRadius.circular(12),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(s.quickSetupCardTitle(p.done, p.total), style: const TextStyle(fontSize: 16, fontWeight: FontWeight.w600)),
            const SizedBox(height: 4),
            Text(s.quickSetupCardBody, style: TextStyle(color: AppTheme.textSecondary, fontSize: 13)),
            const SizedBox(height: 12),
            ClipRRect(
              borderRadius: BorderRadius.circular(4),
              child: LinearProgressIndicator(value: p.total == 0 ? 0 : p.done / p.total, minHeight: 8),
            ),
            const SizedBox(height: 12),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                FilledButton(onPressed: () => context.go(AppRoutes.quickSetup), child: Text(s.quickSetupCardAction)),
                TextButton(onPressed: _hide, child: Text(s.quickSetupCardHide)),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
