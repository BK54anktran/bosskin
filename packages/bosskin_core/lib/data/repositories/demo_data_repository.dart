import 'package:dio/dio.dart';

import '../services/api_service.dart';

/// Dữ liệu mẫu của công ty. Mặc định gọi `/demo-data` của công ty đang đăng nhập; màn quản trị hệ thống truyền Dio của cổng /admin
/// và đường dẫn `/companies/{id}/demo-data`.
class DemoDataRepository {
  DemoDataRepository({Dio? dio, String basePath = '/demo-data'})
      : _dio = dio ?? ApiService.instance.dio,
        _base = basePath;

  final Dio _dio;
  final String _base;

  Future<DemoDataStatus> status() async => DemoDataStatus.fromJson((await _dio.get(_base)).data);

  Future<void> add() async {
    await _dio.post(_base);
  }

  Future<DemoClearPlan> clearPreview() async => DemoClearPlan.fromJson((await _dio.get('$_base/clear-preview')).data);

  Future<DemoClearPlan> clear() async {
    final r = await _dio.delete(_base);
    final d = Map<String, dynamic>.from(r.data as Map);
    return DemoClearPlan(
      rows: (d['deleted'] as Map? ?? {}).values.fold<int>(0, (a, b) => a + (b as num).toInt()),
      kept: (d['kept'] as List? ?? const []).length,
    );
  }
}

class DemoDataStatus {
  final bool present;
  final String status; // NONE | RUNNING | DONE | FAILED
  const DemoDataStatus({required this.present, required this.status});

  bool get running => status == 'RUNNING';
  bool get failed => status == 'FAILED';

  factory DemoDataStatus.fromJson(dynamic json) {
    final m = Map<String, dynamic>.from(json as Map);
    return DemoDataStatus(present: m['present'] == true, status: (m['status'] ?? 'NONE') as String);
  }
}

class DemoClearPlan {
  final int rows;
  final int kept;
  const DemoClearPlan({required this.rows, required this.kept});

  factory DemoClearPlan.fromJson(dynamic json) {
    final m = Map<String, dynamic>.from(json as Map);
    final rows = (m['delete'] as Map? ?? {}).values.fold<int>(0, (a, b) => a + (b as num).toInt());
    return DemoClearPlan(rows: rows, kept: (m['kept'] as List? ?? const []).length);
  }
}
