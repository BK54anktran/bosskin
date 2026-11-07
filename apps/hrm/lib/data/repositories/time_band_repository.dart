import '../models/time_band.dart';
import 'package:bosskin_core/data/services/api_service.dart';

/// Khung giờ tính công + đơn giá theo khung của bậc lương (V38).
class TimeBandRepository {
  final _api = ApiService.instance;

  Future<List<TimeBand>> getAll() => _api.get(
        '/time-bands',
        (d) => (d as List).map((e) => TimeBand.fromJson(e as Map<String, dynamic>)).toList(),
      );

  Future<TimeBand> create({required String code, required String name, required String start, required String end}) =>
      _api.post('/time-bands', (d) => TimeBand.fromJson(d as Map<String, dynamic>),
          {'code': code, 'name': name, 'startTime': start, 'endTime': end});

  Future<TimeBand> update(int id,
          {required String name, required String start, required String end, required bool active}) =>
      _api.put('/time-bands/$id', (d) => TimeBand.fromJson(d as Map<String, dynamic>),
          {'name': name, 'startTime': start, 'endTime': end, 'active': active});

  Future<List<GradeBandRate>> gradeRates(int gradeId) => _api.get(
        '/salary-grades/$gradeId/band-rates',
        (d) => (d as List).map((e) => GradeBandRate.fromJson(e as Map<String, dynamic>)).toList(),
      );

  Future<void> saveGradeRates(int gradeId, Map<int, double?> rates) => _api.put(
        '/salary-grades/$gradeId/band-rates',
        (_) {},
        {
          'rates': [
            for (final e in rates.entries) {'bandId': e.key, 'rate': e.value},
          ],
        },
      );

  /// Tính lại giờ theo khung cho công ĐÃ DUYỆT trong khoảng ngày; trả {recalculated, locked, failed, ...}.
  Future<Map<String, dynamic>> recalculate(DateTime from, DateTime to) {
    String ymd(DateTime d) =>
        '${d.year.toString().padLeft(4, '0')}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';
    return _api.post('/attendances/recalculate-bands', (d) => Map<String, dynamic>.from(d as Map),
        {'from': ymd(from), 'to': ymd(to)});
  }
}
