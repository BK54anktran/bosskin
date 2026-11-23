import 'package:flutter/material.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_placeholder_screen.dart';
import '../../widgets/wh_shell.dart';

/// Tổng quan: số hàng, số kho, phiếu nháp, hàng dưới mức tối thiểu, hàng đang âm (`GET /overview`).
class DashboardScreen extends StatelessWidget {
  const DashboardScreen({super.key});

  @override
  Widget build(BuildContext context) => WhPlaceholderScreen(title: WarehouseLocalizations.of(context).whNavDashboard, nav: WhNav.dashboard);
}
