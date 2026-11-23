import 'package:flutter/material.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_placeholder_screen.dart';
import '../../widgets/wh_shell.dart';

/// Tồn kho: 5 cột mặc định, bộ chọn cột, xem gộp theo hàng.
class StockScreen extends StatelessWidget {
  const StockScreen({super.key});

  @override
  Widget build(BuildContext context) => WhPlaceholderScreen(title: WarehouseLocalizations.of(context).whNavStock, nav: WhNav.stock);
}
