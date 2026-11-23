import 'package:flutter/material.dart';

import '../../../l10n/warehouse_localizations.dart';
import '../../widgets/wh_placeholder_screen.dart';
import '../../widgets/wh_shell.dart';

/// Sửa một mẫu phiếu (ba tab: Thông tin, Hàng, Trường).
class TemplateEditorScreen extends StatelessWidget {
  final int id;
  const TemplateEditorScreen({super.key, required this.id});

  @override
  Widget build(BuildContext context) => WhPlaceholderScreen(title: WarehouseLocalizations.of(context).whNavTemplates, nav: WhNav.templates);
}
