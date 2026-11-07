import 'package:bosskin_core/core/utils/time_input_utils.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('gõ nhanh 7, 17, 705, 750, 1730 → HH:mm', () {
    expect(normalizeTimeInput('7'), '07:00');
    expect(normalizeTimeInput('17'), '17:00');
    expect(normalizeTimeInput('705'), '07:05');
    expect(normalizeTimeInput('750'), '07:50');
    expect(normalizeTimeInput('1730'), '17:30');
    expect(normalizeTimeInput('0730'), '07:30');
  });

  test('có dấu phân cách: 7h, 7:5, 17h30, 7.30, 07:00', () {
    expect(normalizeTimeInput('7h'), '07:00');
    expect(normalizeTimeInput('7:5'), '07:05');
    expect(normalizeTimeInput('17h30'), '17:30');
    expect(normalizeTimeInput('7.30'), '07:30');
    expect(normalizeTimeInput('07:00'), '07:00');
    expect(normalizeTimeInput('  9 '), '09:00');
  });

  test('không hợp lệ thì giữ nguyên để báo lỗi', () {
    expect(normalizeTimeInput('25'), '25');
    expect(normalizeTimeInput('1260'), '1260');
    expect(normalizeTimeInput('789'), '789');
    expect(normalizeTimeInput('abc'), 'abc');
    expect(normalizeTimeInput(''), '');
  });
}
