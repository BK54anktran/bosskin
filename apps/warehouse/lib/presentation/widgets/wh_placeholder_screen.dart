import 'package:flutter/material.dart';

import '../../l10n/warehouse_localizations.dart';
import 'wh_shell.dart';

/// Màn tạm trong lúc các màn thật chưa làm xong (thay bằng màn thật rồi xoá khỏi router).
class WhPlaceholderScreen extends StatelessWidget {
  final String title;
  final WhNav nav;
  const WhPlaceholderScreen({super.key, required this.title, required this.nav});

  @override
  Widget build(BuildContext context) {
    final s = WarehouseLocalizations.of(context);
    return WhShell(title: title, selected: nav, body: Center(child: Text(s.whComingSoon)));
  }
}
