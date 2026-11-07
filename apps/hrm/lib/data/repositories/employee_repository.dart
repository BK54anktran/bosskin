import 'dart:typed_data';
import 'package:dio/dio.dart';
import '../models/employee.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin_core/core/config/server_config.dart';
import 'package:bosskin_core/core/localization/language_service.dart';


class EmployeeRepository {
  final _api = ApiService.instance;

  Dio get _dio {
    final auth = AuthService.instance;
    final token = (auth.impersonatingUser ?? auth.currentUser)?.token ?? '';
    return Dio(BaseOptions(
      baseUrl: ServerConfig.baseUrl,
      headers: {
        'Authorization': 'Bearer $token',
        'Accept-Language': LanguageService.instance.locale.toLanguageTag(),
      },
    ));
  }

  /// Toàn bộ nhân viên (cho ô chọn nhân viên) — tải lần lượt từng trang 500,
  /// không còn bị cắt ở 500 người mà không báo (F9).
  Future<List<Employee>> getAllForPicker({int? departmentId, EmployeeStatus? status}) async {
    const pageSize = 500;
    final out = <Employee>[];
    for (var page = 0; page < 100; page++) {
      final r = await getAll(page: page, size: pageSize, departmentId: departmentId, status: status);
      out.addAll(r.items);
      if (r.items.length < pageSize || out.length >= r.total) break;
    }
    return out;
  }

  Future<({List<Employee> items, int total})> getAll({
    int page = 0,
    int size = 20,
    String? search,
    int? departmentId,
    EmployeeStatus? status,
  }) async {
    final params = {
      'page': page,
      'size': size,
      if (search != null) 'search': search,
      if (departmentId != null) 'departmentId': departmentId,
      if (status != null) 'status': status.name.toUpperCase(),
    };
    return _api.get(
      '/employees',
      (data) => (
        items: (data['content'] as List)
            .map((e) => Employee.fromJson(e as Map<String, dynamic>))
            .toList(),
        total: (data['totalElements'] as num?)?.toInt() ?? 0,
      ),
      queryParams: params,
    );
  }

  Future<Employee> getById(int id) async {
    return _api.get(
      '/employees/$id',
      (data) => Employee.fromJson(data as Map<String, dynamic>),
    );
  }

  Future<Employee> create(Map<String, dynamic> data) async {
    return _api.post(
      '/employees',
      (data) => Employee.fromJson(data as Map<String, dynamic>),
      data,
    );
  }

  Future<Employee> update(int id, Map<String, dynamic> data) async {
    return _api.put(
      '/employees/$id',
      (data) => Employee.fromJson(data as Map<String, dynamic>),
      data,
    );
  }

  Future<void> delete(int id) => _api.delete('/employees/$id');

  /// Nghỉ việc (không xoá hồ sơ): [leaveDate] = ngày làm việc cuối.
  Future<void> resign(int id, DateTime leaveDate) => _api.post<void>(
        '/employees/$id/resign',
        (_) {},
        {'leaveDate': leaveDate.toIso8601String().substring(0, 10)},
      );

  /// Cho nhân viên đã nghỉ đi làm lại.
  Future<void> reinstate(int id) => _api.post<void>('/employees/$id/reinstate', (_) {}, const {});

  Future<Map<String, dynamic>> syncMissingUsers(String initialPassword) async {
    return _api.post(
      '/users/sync-from-employees',
      (data) => Map<String, dynamic>.from(data as Map),
      {'initialPassword': initialPassword},
    );
  }

  Future<({Uint8List bytes, String filename})> exportExcel() async {
    final res = await _dio.get<List<int>>(
      '/employees/export',
      options: Options(responseType: ResponseType.bytes),
    );
    final disposition = res.headers.value('content-disposition') ?? '';
    final match = RegExp(r'filename="([^"]+)"').firstMatch(disposition);
    final filename = match?.group(1) ?? 'danh_sach_nhan_vien.xlsx';
    return (bytes: Uint8List.fromList(res.data!), filename: filename);
  }

  Future<List<EmployeeImportDiff>> previewImport(
      Uint8List bytes, String filename) async {
    final formData = FormData.fromMap({
      'file': MultipartFile.fromBytes(bytes, filename: filename),
    });
    final res = await _dio.post('/employees/preview-import', data: formData);
    return (res.data as List)
        .map((e) => EmployeeImportDiff.fromJson(e))
        .toList();
  }

  Future<void> importExcel(Uint8List bytes, String filename) async {
    final formData = FormData.fromMap({
      'file': MultipartFile.fromBytes(bytes, filename: filename),
    });
    await _dio.post('/employees/import', data: formData);
  }
}
