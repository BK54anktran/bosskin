import 'package:flutter/material.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_placeholder_screen.dart';
import '../../widgets/wh_shell.dart';

/// Hàng hoá: hai tab Sản phẩm / Vật tư, hộp thêm / sửa (mã khác, định mức).
class ItemsScreen extends StatelessWidget {
  const ItemsScreen({super.key});

  @override
  Widget build(BuildContext context) => WhPlaceholderScreen(title: WarehouseLocalizations.of(context).whNavItems, nav: WhNav.items);
}
