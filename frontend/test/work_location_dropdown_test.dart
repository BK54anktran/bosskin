import 'package:bosskin/data/models/work_location.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';
import 'package:bosskin/presentation/widgets/work_location_dropdown.dart';
import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:flutter_test/flutter_test.dart';

const _kho = WorkLocation(id: 1, code: 'K0', name: 'Kho');
const _moi = WorkLocation(id: 9, code: 'K1', name: 'Kho mới');

Widget _host(Widget child) => MaterialApp(
      locale: const Locale('vi'),
      supportedLocales: AppLocalizations.supportedLocales,
      localizationsDelegates: const [
        AppLocalizations.delegate,
        GlobalMaterialLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
        GlobalCupertinoLocalizations.delegate,
      ],
      home: Scaffold(body: Padding(padding: const EdgeInsets.all(16), child: child)),
    );

void main() {
  testWidgets('có onCreate → mục "Thêm địa điểm"; tạo xong tự chọn địa điểm mới và báo onCreated', (tester) async {
    int? picked;
    WorkLocation? created;
    await tester.pumpWidget(_host(StatefulBuilder(
      builder: (context, setState) => WorkLocationDropdown(
        locations: const [_kho],
        value: picked,
        onChanged: (v) => setState(() => picked = v),
        onCreate: () async => _moi,
        onCreated: (l) => created = l,
      ),
    )));

    await tester.tap(find.byType(DropdownButtonFormField<int?>));
    await tester.pumpAndSettle();
    expect(find.text('Thêm địa điểm'), findsOneWidget);

    await tester.tap(find.text('Thêm địa điểm'));
    await tester.pumpAndSettle();

    expect(picked, 9);
    expect(created, _moi);
    expect(find.text('Thêm địa điểm'), findsNothing, reason: 'ô phải hiện địa điểm vừa tạo, không giữ mục "Thêm"');
    expect(find.textContaining('Kho mới'), findsOneWidget);
  });

  testWidgets('huỷ hộp tạo địa điểm → không đổi lựa chọn', (tester) async {
    int? picked = 1;
    await tester.pumpWidget(_host(StatefulBuilder(
      builder: (context, setState) => WorkLocationDropdown(
        locations: const [_kho],
        value: picked,
        onChanged: (v) => setState(() => picked = v),
        onCreate: () async => null,
      ),
    )));
    await tester.tap(find.byType(DropdownButtonFormField<int?>));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Thêm địa điểm'));
    await tester.pumpAndSettle();
    expect(picked, 1);
    expect(find.text('Thêm địa điểm'), findsNothing, reason: 'huỷ thì ô không được hiện mục "Thêm" như đang chọn');
    expect(find.textContaining('Kho'), findsOneWidget);
  });

  testWidgets('không có onCreate (thiếu quyền) → không có mục "Thêm địa điểm"', (tester) async {
    await tester.pumpWidget(_host(WorkLocationDropdown(locations: const [_kho], value: null, onChanged: (_) {})));
    await tester.tap(find.byType(DropdownButtonFormField<int?>));
    await tester.pumpAndSettle();
    expect(find.text('Thêm địa điểm'), findsNothing);
    expect(find.text('Không gắn địa điểm'), findsWidgets);
  });
}
