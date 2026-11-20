import '../models/salary_grade_band.dart';
import 'package:bosskin_core/data/services/api_service.dart';

/// Khung giờ tính lương của bậc lương theo giờ (V97).
class SalaryGradeBandRepository {
  final _api = ApiService.instance;

  Future<List<SalaryGradeBand>> getAll(int gradeId) => _api.get(
        '/salary-grades/$gradeId/bands',
        (d) => (d as List).map((e) => SalaryGradeBand.fromJson(e as Map<String, dynamic>)).toList(),
      );

  /// Thay toàn bộ khung của bậc (rỗng = không tính theo khung).
  Future<void> save(int gradeId, List<SalaryGradeBand> bands) => _api.put(
        '/salary-grades/$gradeId/bands',
        (_) {},
        {'bands': [for (final b in bands) b.toJson()]},
      );
}
