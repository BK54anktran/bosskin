import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:http_parser/http_parser.dart';

import '../models/employee_document.dart';
import '../models/kpi.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'document_repository.dart';

/// KPI tuỳ biến (V65): /kpi/sets, /kpi/assignments, /kpi/entries, /kpi/files.
class KpiRepository {
  final _api = ApiService.instance;

  Future<List<KpiSet>> getSets() => _api.get('/kpi/sets', (d) => (d as List).map((e) => KpiSet.fromJson(e as Map<String, dynamic>)).toList());

  Future<KpiSet> createSet(KpiSet s) => _api.post('/kpi/sets', (d) => KpiSet.fromJson(d as Map<String, dynamic>), s.toJson());

  Future<KpiSet> updateSet(int id, KpiSet s) => _api.put('/kpi/sets/$id', (d) => KpiSet.fromJson(d as Map<String, dynamic>), s.toJson());

  Future<void> deleteSet(int id) => _api.delete('/kpi/sets/$id');

  Future<List<KpiRoleOption>> getRoleOptions() => _api.get(
        '/kpi/role-options',
        (d) => (d as List)
            .map((e) => KpiRoleOption(id: (e['id'] as num).toInt(), name: e['name'].toString(), description: (e['description'] ?? '').toString()))
            .toList(),
      );

  Future<List<KpiAssignment>> getAssignments(int setId) =>
      _api.get('/kpi/sets/$setId/assignments', (d) => (d as List).map((e) => KpiAssignment.fromJson(e as Map<String, dynamic>)).toList());

  Future<void> assign(int setId, int employeeId, String fromDate, String? toDate) => _api.post(
      '/kpi/sets/$setId/assignments', (_) {}, {'employeeId': employeeId, 'fromDate': fromDate, 'toDate': toDate});

  /// Gán nhiều người cùng khoảng ngày; trả số người đã gán + danh sách người bị bỏ qua (kèm mã lỗi).
  Future<({int created, List<({String name, String code, String error})> skipped})> assignBulk(
          int setId, List<int> employeeIds, String fromDate, String? toDate) =>
      _api.post(
        '/kpi/sets/$setId/assignments/bulk',
        (d) {
          final m = d as Map<String, dynamic>;
          return (
            created: (m['created'] as num?)?.toInt() ?? 0,
            skipped: [
              for (final e in (m['skipped'] as List? ?? const []))
                (
                  name: (e as Map)['employeeName'] as String? ?? '',
                  code: e['employeeCode'] as String? ?? '',
                  error: e['error'] as String? ?? '',
                ),
            ],
          );
        },
        {'employeeIds': employeeIds, 'fromDate': fromDate, 'toDate': toDate},
      );

  Future<void> unassign(int assignmentId) => _api.delete('/kpi/assignments/$assignmentId');

  Future<List<KpiTargetRow>> getTargets(int setId, int year, int month) => _api.get(
        '/kpi/sets/$setId/targets',
        (d) => (d as List).map((e) => KpiTargetRow.fromJson(e as Map<String, dynamic>)).toList(),
        queryParams: {'year': year, 'month': month},
      );

  Future<void> setTargets(int setId, int employeeId, int year, int month, Map<String, num?> targets) =>
      _api.put('/kpi/sets/$setId/targets', (_) {}, {'employeeId': employeeId, 'year': year, 'month': month, 'targets': targets});

  Future<KpiResultPage> getResults(int setId, int year, int month, {int? departmentId, String? keyword, int page = 0, int size = 25}) => _api.get(
        '/kpi/sets/$setId/results',
        (d) => KpiResultPage.fromJson(d as Map<String, dynamic>),
        queryParams: {
          'year': year,
          'month': month,
          'page': page,
          'size': size,
          if (departmentId != null) 'departmentId': departmentId,
          if (keyword != null && keyword.trim().isNotEmpty) 'keyword': keyword.trim(),
        },
      );

  Future<({List<KpiEntry> items, int total})> getEntries(int setId, {String? from, String? to, int? employeeId, int? departmentId, String? keyword, int page = 0, int size = 50}) => _api.get(
        '/kpi/sets/$setId/entries',
        (d) {
          final m = d as Map<String, dynamic>;
          return (
            items: ((m['content'] as List?) ?? const []).map((e) => KpiEntry.fromJson(e as Map<String, dynamic>)).toList(),
            total: (m['total'] as num?)?.toInt() ?? 0,
          );
        },
        queryParams: {
          'from': from,
          'to': to,
          'employeeId': employeeId,
          'departmentId': departmentId,
          'keyword': (keyword == null || keyword.trim().isEmpty) ? null : keyword.trim(),
          'page': page,
          'size': size,
        }..removeWhere((_, v) => v == null),
      );

  Future<KpiEntry> createEntry(int setId, int employeeId, String date, Map<String, dynamic> values) => _api.post(
      '/kpi/sets/$setId/entries', (d) => KpiEntry.fromJson(d as Map<String, dynamic>), {'employeeId': employeeId, 'entryDate': date, 'values': values});

  Future<KpiEntry> updateEntry(int id, int employeeId, String date, Map<String, dynamic> values) => _api.put(
      '/kpi/entries/$id', (d) => KpiEntry.fromJson(d as Map<String, dynamic>), {'employeeId': employeeId, 'entryDate': date, 'values': values});

  Future<void> deleteEntry(int id) => _api.delete('/kpi/entries/$id');

  Future<KpiFile> upload(int setId, Uint8List bytes, String filename) async {
    final form = FormData.fromMap({
      'file': MultipartFile.fromBytes(bytes, filename: filename, contentType: MediaType.parse(DocumentRepository.contentTypeOf(filename))),
    });
    final res = await _api.dio.post('/kpi/sets/$setId/files', data: form);
    return KpiFile.fromJson(res.data as Map<String, dynamic>);
  }

  Future<DocumentLink> fileLink(int id) => _api.get('/kpi/files/$id/link', (d) => DocumentLink.fromJson(d as Map<String, dynamic>));
}
