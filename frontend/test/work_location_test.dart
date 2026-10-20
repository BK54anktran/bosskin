import 'dart:ui';

import 'package:bosskin/core/utils/company_feature_utils.dart';
import 'package:bosskin/core/utils/work_location_utils.dart';
import 'package:bosskin/data/models/work_location.dart';
import 'package:bosskin/data/models/work_shift.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('địa điểm: đọc JSON, gửi lại đúng thân yêu cầu', () {
    final l = WorkLocation.fromJson({
      'id': 5, 'code': 'KHO', 'name': 'Kho trung tâm', 'type': 'WAREHOUSE', 'address': '1 Lê Lợi',
      'latitude': 10.77, 'longitude': 106.7, 'color': '#2E7D32', 'note': null, 'active': false, 'assignmentCount': 3,
    });
    expect(l.label, 'KHO · Kho trung tâm');
    expect(l.active, isFalse);
    expect(l.assignmentCount, 3);
    final body = l.toJson();
    expect(body['code'], 'KHO');
    expect(body['latitude'], 10.77);
    expect(body['active'], isFalse);
    expect(body.containsKey('id'), isFalse);
  });

  test('địa điểm: thiếu loại / trạng thái thì mặc định OTHER, đang dùng', () {
    final l = WorkLocation.fromJson({'id': 1, 'code': 'A', 'name': 'Địa điểm A'});
    expect(l.type, 'OTHER');
    expect(l.active, isTrue);
    expect(l.latitude, isNull);
  });

  test('màu: #RRGGBB hợp lệ đổi qua lại, sai định dạng về màu chủ đạo', () {
    expect(workLocationColor('#2E7D32'), const Color(0xFF2E7D32));
    expect(workLocationColorHex(const Color(0xFF2E7D32)), '#2E7D32');
    expect(workLocationColor('xanh'), workLocationColor(null));
    for (final c in workLocationPalette) {
      expect(RegExp(r'^#[0-9A-F]{6}$').hasMatch(workLocationColorHex(c)), isTrue);
    }
  });

  test('phân ca: có / không có địa điểm', () {
    final a = ShiftAssignment.fromJson({
      'id': 1, 'employeeId': 2, 'employeeName': 'A', 'workDate': '2026-11-09',
      'workLocationId': 7, 'workLocationName': 'Kho', 'workLocationCode': 'KHO',
    });
    expect(a.workLocationId, 7);
    expect(a.workLocationCode, 'KHO');
    final b = ShiftAssignment.fromJson({'id': 2, 'employeeId': 2, 'employeeName': 'A', 'workDate': '2026-11-09'});
    expect(b.workLocationId, isNull);
  });

  test('tính năng SHIFT_LOCATION cần SHIFT_BASIC; tắt Ca làm cơ bản thì tắt theo', () {
    expect(companyFeatureRequires('SHIFT_LOCATION'), ['SHIFT_BASIC']);
    final m = {for (final f in companyFeatureCatalog) f.code};
    toggleCompanyFeature(m, 'SHIFT_BASIC', false);
    expect(m.contains('SHIFT_LOCATION'), isFalse);
  });
}
