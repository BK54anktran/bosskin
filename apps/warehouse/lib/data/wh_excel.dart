import 'dart:typed_data';

import 'package:bosskin_core/data/services/api_service.dart';
import 'package:dio/dio.dart';

/// Một dòng xem trước khi nhập Excel: CREATE / UPDATE / NO_CHANGE / WARN / ERROR.
class WhImportDiff {
  final int rowNum;
  final String action;
  final String identifier;
  final String? summary;
  final String? error;
  const WhImportDiff({required this.rowNum, required this.action, required this.identifier, this.summary, this.error});

  bool get isWarn => action == 'WARN';
  bool get isError => (error ?? '').isNotEmpty && action != 'WARN';

  factory WhImportDiff.fromJson(Map<String, dynamic> j) => WhImportDiff(
        rowNum: (j['rowNum'] as num?)?.toInt() ?? 0,
        action: j['action'] as String? ?? '',
        identifier: j['identifier'] as String? ?? '',
        summary: j['summary'] as String?,
        error: (j['error'] is String && (j['error'] as String).isNotEmpty) ? j['error'] as String : null,
      );
}

class WhImportResult {
  final Uint8List bytes;
  final String filename;
  final int ok, error, skip;
  const WhImportResult({required this.bytes, required this.filename, required this.ok, required this.error, required this.skip});
}

class WhHistoryEntry {
  final int id;
  final String type; // EXPORT | IMPORT
  final String filename;
  final bool hasFile;
  final int? ok, error, skip;
  final DateTime createdAt;
  final String? performedBy;
  const WhHistoryEntry({required this.id, required this.type, required this.filename, required this.hasFile, this.ok, this.error, this.skip, required this.createdAt, this.performedBy});

  factory WhHistoryEntry.fromJson(Map<String, dynamic> j) => WhHistoryEntry(
        id: (j['id'] as num).toInt(),
        type: j['type'] as String? ?? '',
        filename: j['filename'] as String? ?? '',
        hasFile: j['fileUrl'] != null,
        ok: (j['okCount'] as num?)?.toInt(),
        error: (j['errorCount'] as num?)?.toInt(),
        skip: (j['skipCount'] as num?)?.toInt(),
        createdAt: DateTime.parse(j['createdAt'] as String),
        performedBy: j['performedBy'] as String?,
      );
}

/// Xuất / nhập Excel của Kho qua khung Excel chung của lõi (`/api/v1/excel/**`): chỉ các loại `wh_*`.
class WhExcelRepository {
  static const types = ['wh_item', 'wh_bom', 'wh_item_code', 'wh_warehouse', 'wh_template', 'wh_template_item', 'wh_voucher_line'];

  Dio get _dio => ApiService.instance.dio;

  /// Loại dữ liệu của Kho mà tài khoản này được xuất / nhập (theo quyền và module đang bật của công ty).
  Future<Set<String>> availableTypes() async {
    final res = await _dio.get<Map<String, dynamic>>('/excel/meta');
    return {for (final k in (res.data ?? {}).keys) if (types.contains(k)) k};
  }

  static String _filename(Response<List<int>> res, String fallback) {
    final d = res.headers.value('content-disposition') ?? '';
    final m = RegExp(r"filename\*?=(?:UTF-8'')?([^;]+)").firstMatch(d);
    return Uri.decodeComponent(m?.group(1)?.trim().replaceAll('"', '') ?? fallback);
  }

  Future<({Uint8List bytes, String filename})> export(List<String> selected) async {
    final res = await _dio.post<List<int>>('/excel/export', data: {'types': selected}, options: Options(responseType: ResponseType.bytes));
    return (bytes: Uint8List.fromList(res.data ?? const []), filename: _filename(res, 'kho.xlsx'));
  }

  Future<({Uint8List bytes, String filename})> template(List<String> selected) async {
    final res = await _dio.get<List<int>>('/excel/template', queryParameters: {'types': selected}, options: Options(responseType: ResponseType.bytes));
    return (bytes: Uint8List.fromList(res.data ?? const []), filename: _filename(res, 'mau-nhap-kho.xlsx'));
  }

  Future<Map<String, List<WhImportDiff>>> preview(Uint8List bytes, String filename) async {
    final res = await _dio.post<Map<String, dynamic>>('/excel/preview-import', data: FormData.fromMap({'file': MultipartFile.fromBytes(bytes, filename: filename)}));
    return (res.data ?? {}).map((k, v) => MapEntry(k, [for (final e in v as List) WhImportDiff.fromJson(Map<String, dynamic>.from(e as Map))]));
  }

  Future<WhImportResult> import(Uint8List bytes, String filename) async {
    final res = await _dio.post<List<int>>('/excel/import', data: FormData.fromMap({'file': MultipartFile.fromBytes(bytes, filename: filename)}), options: Options(responseType: ResponseType.bytes));
    final summary = res.headers.value('x-import-summary') ?? '';
    int n(String k) => int.tryParse(RegExp('"$k"\\s*:\\s*(\\d+)').firstMatch(summary)?.group(1) ?? '') ?? 0;
    return WhImportResult(bytes: Uint8List.fromList(res.data ?? const []), filename: _filename(res, 'ket-qua-nhap.xlsx'), ok: n('ok'), error: n('error'), skip: n('skip'));
  }

  Future<({List<WhHistoryEntry> items, int total})> history({int page = 0, int size = 10}) async {
    final res = await _dio.get<Map<String, dynamic>>('/excel/history', queryParameters: {'page': page, 'size': size});
    final d = res.data!;
    return (items: [for (final e in d['items'] as List) WhHistoryEntry.fromJson(Map<String, dynamic>.from(e as Map))], total: (d['total'] as num).toInt());
  }

  Future<Uint8List> downloadHistory(int id) async {
    final res = await _dio.get<List<int>>('/excel/history/$id/download', options: Options(responseType: ResponseType.bytes));
    return Uint8List.fromList(res.data ?? const []);
  }
}
