import 'package:flutter/material.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_placeholder_screen.dart';
import '../../widgets/wh_shell.dart';

/// Danh sách phiếu (lọc loại / trạng thái / kho / ngày / mẫu).
class VouchersScreen extends StatelessWidget {
  const VouchersScreen({super.key});

  @override
  Widget build(BuildContext context) => WhPlaceholderScreen(title: WarehouseLocalizations.of(context).whNavVouchers, nav: WhNav.vouchers);
}
