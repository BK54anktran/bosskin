import '../models/work_location.dart';
import 'package:bosskin_core/data/services/api_service.dart';

/// Địa điểm làm việc (V35): danh mục + gán vào phân ca.
class WorkLocationRepository {
  final _api = ApiService.instance;

  /// Danh sách địa điểm; mặc định chỉ địa điểm đang dùng.
  Future<List<WorkLocation>> getAll({bool includeInactive = false}) => _api.get(
        '/work-locations',
        (d) => (d as List).map((e) => WorkLocation.fromJson(e as Map<String, dynamic>)).toList(),
        queryParams: {'includeInactive': includeInactive},
      );

  Future<WorkLocation> create(WorkLocation l) =>
      _api.post('/work-locations', (d) => WorkLocation.fromJson(d as Map<String, dynamic>), l.toJson());

  Future<WorkLocation> update(int id, WorkLocation l) =>
      _api.put('/work-locations/$id', (d) => WorkLocation.fromJson(d as Map<String, dynamic>), l.toJson());

  Future<void> delete(int id) => _api.delete('/work-locations/$id');

  /// Gán / bỏ ([locationId] null) địa điểm cho một phân ca đã có.
  Future<void> setAssignmentLocation(int assignmentId, int? locationId) =>
      _api.patch('/shifts/assignments/$assignmentId/location', (_) {}, {'workLocationId': locationId});

  /// Gán / bỏ địa điểm cho các phân ca đã có của nhiều nhân viên trong khoảng ngày; trả số phân ca đã đổi.
  Future<int> bulkSetLocation({
    required List<int> employeeIds,
    required String startDate,
    required String endDate,
    required List<int> excludeWeekdays,
    required int? locationId,
  }) =>
      _api.post(
        '/shifts/assignments/location',
        (d) => ((d as Map<String, dynamic>)['updated'] as num?)?.toInt() ?? 0,
        {
          'employeeIds': employeeIds,
          'startDate': startDate,
          'endDate': endDate,
          if (excludeWeekdays.isNotEmpty) 'excludeWeekdays': excludeWeekdays,
          'workLocationId': locationId,
        },
      );
}
