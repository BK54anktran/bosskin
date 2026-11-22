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

  /// Địa điểm nhập trực tiếp tại ca (tên + vị trí + bán kính, không vào danh mục): trả địa điểm (id) để gắn vào phân ca.
  Future<WorkLocation> resolveDirect({
    required String name,
    double? latitude,
    double? longitude,
    required int radiusMeters,
  }) =>
      _api.post('/shifts/locations/direct', (d) => WorkLocation.fromJson(d as Map<String, dynamic>), {
        'name': name,
        'latitude': latitude,
        'longitude': longitude,
        'radiusMeters': radiusMeters,
      });

  /// Bù địa điểm đã lưu cho lượt chấm cũ trong khoảng ngày; trả tổng số lượt vào + ra đã gán.
  Future<int> backfill({required String from, required String to}) => _api.post(
        '/work-locations/backfill',
        (d) {
          final m = d as Map<String, dynamic>;
          return ((m['checkIn'] as num?)?.toInt() ?? 0) + ((m['checkOut'] as num?)?.toInt() ?? 0);
        },
        {'from': from, 'to': to},
      );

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
