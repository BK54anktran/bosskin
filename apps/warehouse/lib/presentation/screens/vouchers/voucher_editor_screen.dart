import 'package:flutter/material.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_placeholder_screen.dart';
import '../../widgets/wh_shell.dart';

/// Màn lập / xem một phiếu (đầy đủ, hàng nghìn dòng).
class VoucherEditorScreen extends StatelessWidget {
  final int id;
  const VoucherEditorScreen({super.key, required this.id});

  @override
  Widget build(BuildContext context) => WhPlaceholderScreen(title: WarehouseLocalizations.of(context).whNavVouchers, nav: WhNav.vouchers);
}
