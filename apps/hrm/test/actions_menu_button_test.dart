import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin/presentation/widgets/actions_menu_button.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';

Widget _host(Widget child) => MaterialApp(
      locale: const Locale('vi'),
      supportedLocales: AppLocalizations.supportedLocales,
      localizationsDelegates: const [
        AppLocalizations.delegate,
        GlobalMaterialLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
        GlobalCupertinoLocalizations.delegate,
      ],
      home: Scaffold(body: Align(alignment: Alignment.topRight, child: child)),
    );

void main() {
  testWidgets('nút ⋯ xổ danh sách; chọn mục gọi đúng hàm', (tester) async {
    var exported = 0;
    await tester.pumpWidget(_host(ActionsMenuButton(items: [
      ActionMenuItem(icon: Icons.upload_outlined, label: 'Xuất', onTap: () => exported++),
      ActionMenuItem(icon: Icons.download_outlined, label: 'Nhập', onTap: () {}),
    ])));
    expect(find.text('Xuất'), findsNothing);

    await tester.tap(find.byType(PopupMenuButton<int>));
    await tester.pumpAndSettle();
    expect(find.text('Xuất'), findsOneWidget);
    expect(find.text('Nhập'), findsOneWidget);

    await tester.tap(find.text('Xuất'));
    await tester.pumpAndSettle();
    expect(exported, 1);
    expect(find.text('Xuất'), findsNothing, reason: 'chọn xong menu đóng');
  });

  testWidgets('mục đang chạy bị khoá', (tester) async {
    await tester.pumpWidget(_host(ActionsMenuButton(items: [
      ActionMenuItem(icon: Icons.upload_outlined, label: 'Xuất', onTap: () {}, loading: true),
      ActionMenuItem(icon: Icons.download_outlined, label: 'Nhập', onTap: () {}),
    ])));
    await tester.tap(find.byType(PopupMenuButton<int>));
    await tester.pump(const Duration(milliseconds: 500));
    final items = tester.widgetList<PopupMenuItem<int>>(find.byType(PopupMenuItem<int>)).toList();
    expect(items.map((e) => e.enabled), [false, true]);
  });

  testWidgets('không có mục nào thì không hiện nút', (tester) async {
    await tester.pumpWidget(_host(const ActionsMenuButton(items: [])));
    expect(find.byType(PopupMenuButton<int>), findsNothing);
  });
}
