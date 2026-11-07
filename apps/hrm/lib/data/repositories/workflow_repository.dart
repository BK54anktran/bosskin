import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:http_parser/http_parser.dart';

import '../models/employee_document.dart';
import '../models/workflow.dart';
import 'package:bosskin_core/data/services/api_service.dart';
import 'document_repository.dart';

/// Quy trình tự tạo (V52): /workflows/templates, /workflows/requests, /workflows/files.
class WorkflowRepository {
  final _api = ApiService.instance;

  // ── Mẫu ──
  Future<List<WorkflowTemplate>> getTemplates({bool forSubmit = false}) => _api.get(
        '/workflows/templates',
        (d) => (d as List).map((e) => WorkflowTemplate.fromJson(e as Map<String, dynamic>)).toList(),
        queryParams: {'forSubmit': forSubmit},
      );

  Future<WorkflowTemplate> createTemplate(WorkflowTemplate t) =>
      _api.post('/workflows/templates', (d) => WorkflowTemplate.fromJson(d as Map<String, dynamic>), t.toJson());

  Future<WorkflowTemplate> updateTemplate(int id, WorkflowTemplate t) =>
      _api.put('/workflows/templates/$id', (d) => WorkflowTemplate.fromJson(d as Map<String, dynamic>), t.toJson());

  Future<void> deleteTemplate(int id) => _api.delete('/workflows/templates/$id');

  /// Vai trò + người dùng có thể chọn làm người duyệt: ({id, name}) mỗi loại.
  Future<({List<({int id, String name, String description})> roles, List<({int id, String name, String description})> users})> getApproverOptions() => _api.get(
        '/workflows/approver-options',
        (d) {
          List<({int id, String name, String description})> pick(dynamic l) => ((l as List?) ?? const [])
              .map((e) => (id: ((e as Map)['id'] as num).toInt(), name: e['name'].toString(), description: (e['description'] ?? '').toString()))
              .toList();
          final m = d as Map<String, dynamic>;
          return (roles: pick(m['roles']), users: pick(m['users']));
        },
      );

  /// Danh sách có sẵn cho ô "Chọn một" lấy từ nguồn (DEPARTMENT, POSITION, SALARY_GRADE, LEAVE_TYPE, WORK_SHIFT, WORK_LOCATION).
  Future<List<({int id, String label})>> getSourceOptions(String source) => _api.get(
        '/workflows/source-options',
        (d) => (d as List).map((e) => (id: ((e as Map)['id'] as num).toInt(), label: e['name'].toString())).toList(),
        queryParams: {'source': source},
      );

  // ── Đơn ──
  /// scope: mine | pending | all (all cần WORKFLOW_MANAGE).
  Future<WorkflowPage> getRequests({required String scope, String? status, int? templateId, String? keyword, int page = 0, int size = 20}) => _api.get(
        '/workflows/requests',
        (d) {
          final m = d as Map<String, dynamic>;
          return WorkflowPage(
            (m['content'] as List).map((e) => WorkflowSummary.fromJson(e as Map<String, dynamic>)).toList(),
            (m['total'] as num?)?.toInt() ?? 0,
          );
        },
        queryParams: {'scope': scope, if (status != null) 'status': status, if (templateId != null) 'templateId': templateId, if (keyword != null && keyword.isNotEmpty) 'keyword': keyword, 'page': page, 'size': size},
      );

  Future<WorkflowDetail> getRequest(int id) =>
      _api.get('/workflows/requests/$id', (d) => WorkflowDetail.fromJson(d as Map<String, dynamic>));

  Future<WorkflowDetail> submit(int templateId, Map<String, dynamic> values) => _api.post(
      '/workflows/requests', (d) => WorkflowDetail.fromJson(d as Map<String, dynamic>), {'templateId': templateId, 'values': values});

  Future<WorkflowDetail> resubmit(int id, Map<String, dynamic> values) =>
      _api.put('/workflows/requests/$id', (d) => WorkflowDetail.fromJson(d as Map<String, dynamic>), {'values': values});

  Future<WorkflowDetail> act(int id, String action, {String? note}) => _api.post(
      '/workflows/requests/$id/$action', (d) => WorkflowDetail.fromJson(d as Map<String, dynamic>), {'note': note});

  // ── Tệp ──
  Future<WorkflowFile> upload(Uint8List bytes, String filename) async {
    final form = FormData.fromMap({
      'file': MultipartFile.fromBytes(bytes,
          filename: filename, contentType: MediaType.parse(DocumentRepository.contentTypeOf(filename))),
    });
    final res = await _api.dio.post('/workflows/files', data: form);
    return WorkflowFile.fromJson(res.data as Map<String, dynamic>);
  }

  Future<DocumentLink> fileLink(int id) =>
      _api.get('/workflows/files/$id/link', (d) => DocumentLink.fromJson(d as Map<String, dynamic>));
}
