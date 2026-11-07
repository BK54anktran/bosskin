import 'package:flutter/material.dart';

import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'timeclock_devices_tab.dart';
import 'timeclock_punches_tab.dart';
import 'timeclock_unmapped_tab.dart';

/// Máy chấm công (V59): lượt quẹt, máy, mã chưa gán. Tab "Mã chưa gán" cần quyền quản lý.
class TimeclockScreen extends StatefulWidget {
  const TimeclockScreen({super.key});

  @override
  State<TimeclockScreen> createState() => _TimeclockScreenState();
}

class _TimeclockScreenState extends State<TimeclockScreen> with SingleTickerProviderStateMixin {
  late final bool _canManage = AuthService.instance.currentUser?.can('TIMECLOCK_MANAGE') ?? false;
  late final TabController _tab = TabController(length: _canManage ? 3 : 2, vsync: this, animationDuration: Duration.zero);

  @override
  void dispose() {
    _tab.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final s = AppLocalizations.of(context);
    return Column(children: [
      Container(
        color: AppTheme.background,
        child: TabBar(
          controller: _tab,
          labelColor: AppTheme.primary,
          unselectedLabelColor: AppTheme.textSecondary,
          indicatorColor: AppTheme.primary,
          tabs: [
            Tab(text: s.timeclockTabPunches),
            Tab(text: s.timeclockTabDevices),
            if (_canManage) Tab(text: s.timeclockTabUnmapped),
          ],
        ),
      ),
      Expanded(
        child: TabBarView(
          controller: _tab,
          physics: const NeverScrollableScrollPhysics(),
          children: [
            const TimeclockPunchesTab(),
            const TimeclockDevicesTab(),
            if (_canManage) const TimeclockUnmappedTab(),
          ],
        ),
      ),
    ]);
  }
}
