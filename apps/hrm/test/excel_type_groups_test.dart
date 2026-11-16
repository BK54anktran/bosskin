import 'dart:io';

import 'package:flutter_test/flutter_test.dart';

/// Mỗi loại dữ liệu ở màn Xuất / Nhập Excel phải thuộc đúng một nhóm hiển thị (loại mới thêm mà quên nhóm sẽ rơi vào "Nhân sự & hệ thống").
void main() {
  test('mọi _TypeEntry đều có trong bảng nhóm _typeGroup', () {
    final src = File('lib/presentation/screens/excel/excel_import_export_screen.dart').readAsStringSync();
    final entries = RegExp(r"_TypeEntry\('(\w+)'").allMatches(src).map((m) => m.group(1)!).toSet();
    final mapStart = src.indexOf('const Map<String, String> _typeGroup');
    final mapBlock = src.substring(mapStart, src.indexOf('};', mapStart));
    final grouped = RegExp(r"'(\w+)': '[A-Z]+'").allMatches(mapBlock).map((m) => m.group(1)!).toList();
    expect(grouped.toSet().length, grouped.length, reason: 'không loại nào có hai nhóm');
    expect(entries.difference(grouped.toSet()), isEmpty, reason: 'loại chưa có nhóm');
    expect(grouped.toSet().difference(entries), isEmpty, reason: 'nhóm trỏ tới loại không còn');
  });
}
