import 'package:bosskin_core/data/services/api_service.dart';
import 'package:dio/dio.dart';

import '../models/custom_table.dart';

/// Bảng dữ liệu tuỳ biến (V115): /custom-tables.
class CustomTableRepository {
  final _api = ApiService.instance;

  Future<List<CtTable>> tables() => _api.get(
        '/custom-tables',
        (d) => (d as List).map((e) => CtTable.fromJson(e as Map<String, dynamic>)).toList(),
      );

  Future<CtTable> table(String code) =>
      _api.get('/custom-tables/$code', (d) => CtTable.fromJson(d as Map<String, dynamic>));

  Future<CtTable> createTable(Map<String, dynamic> body) =>
      _api.post('/custom-tables', (d) => CtTable.fromJson(d as Map<String, dynamic>), body);

  Future<CtTable> updateTable(String code, Map<String, dynamic> body) =>
      _api.put('/custom-tables/$code', (d) => CtTable.fromJson(d as Map<String, dynamic>), body);

  Future<void> deleteTable(String code) => _api.delete('/custom-tables/$code');

  Future<List<CtMenuItem>> menu() => _api.get(
        '/custom-tables/menu',
        (d) => (d as List).map((e) => CtMenuItem.fromJson(e as Map<String, dynamic>)).toList(),
      );

  Future<CtRecordPage> records(
    String code, {
    String? from,
    String? to,
    int? employeeId,
    int? departmentId,
    String? keyword,
    Map<String, String> filters = const {},
    int page = 0,
    int size = 50,
  }) =>
      _api.get(
        '/custom-tables/$code/records',
        (d) => CtRecordPage.fromJson(d as Map<String, dynamic>),
        queryParams: {
          if (from != null) 'from': from,
          if (to != null) 'to': to,
          if (employeeId != null) 'employeeId': employeeId,
          if (departmentId != null) 'departmentId': departmentId,
          if (keyword != null && keyword.trim().isNotEmpty) 'keyword': keyword.trim(),
          for (final f in filters.entries) 'col.${f.key}': f.value,
          'page': page,
          'size': size,
        },
      );

  Future<CtRecord> createRecord(String code, Map<String, dynamic> values) =>
      _api.post('/custom-tables/$code/records', (d) => CtRecord.fromJson(d as Map<String, dynamic>), {'values': values});

  Future<CtRecord> updateRecord(String code, int id, Map<String, dynamic> values) =>
      _api.put('/custom-tables/$code/records/$id', (d) => CtRecord.fromJson(d as Map<String, dynamic>), {'values': values});

  Future<void> deleteRecord(String code, int id) => _api.delete('/custom-tables/$code/records/$id');

  /// Ô chọn nhân viên: tìm kiếm + phân trang phía server; [ids] = lấy nhãn của giá trị đã chọn.
  Future<CtEmployeePage> employeeOptions({String? keyword, int page = 0, int size = 20, List<int>? ids}) => _api.get(
        '/custom-tables/options/employees',
        (d) => CtEmployeePage.fromJson(d as Map<String, dynamic>),
        queryParams: {
          if (keyword != null && keyword.trim().isNotEmpty) 'keyword': keyword.trim(),
          'page': page,
          'size': size,
          if (ids != null && ids.isNotEmpty) 'ids': ids.join(','),
        },
      );

  Future<Response<List<int>>> exportExcel(String code) => _api.dio.get<List<int>>(
        '/custom-tables/$code/export',
        options: Options(responseType: ResponseType.bytes),
      );

  Future<List<dynamic>> previewImport(String code, List<int> bytes, String filename) async {
    final r = await _api.dio.post('/custom-tables/$code/preview-import',
        data: FormData.fromMap({'file': MultipartFile.fromBytes(bytes, filename: filename)}));
    return r.data as List<dynamic>;
  }

  Future<void> importExcel(String code, List<int> bytes, String filename) => _api.dio.post('/custom-tables/$code/import',
      data: FormData.fromMap({'file': MultipartFile.fromBytes(bytes, filename: filename)}));

  Future<Response<List<int>>> templateExcel(String code) => _api.dio.get<List<int>>(
        '/custom-tables/$code/template',
        options: Options(responseType: ResponseType.bytes),
      );
}
