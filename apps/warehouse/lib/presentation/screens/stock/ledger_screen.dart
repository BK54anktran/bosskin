import 'package:flutter/material.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_placeholder_screen.dart';
import '../../widgets/wh_shell.dart';

/// Thẻ kho của một hàng (`itemId` bắt buộc, `warehouseId` tuỳ chọn).
class LedgerScreen extends StatelessWidget {
  final int? itemId;
  final int? warehouseId;
  const LedgerScreen({super.key, this.itemId, this.warehouseId});

  @override
  Widget build(BuildContext context) => WhPlaceholderScreen(title: WarehouseLocalizations.of(context).whNavStock, nav: WhNav.stock);
}
