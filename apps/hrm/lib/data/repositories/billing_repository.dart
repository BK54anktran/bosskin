import 'dart:typed_data';

import 'package:dio/dio.dart';

/// Gọi `/admin/billing/**` (system admin): bảng giá, gói công ty, đề nghị thanh toán. [dio] là Dio của trang admin (baseUrl /admin, token system admin).
class BillingRepository {
  final Dio dio;
  BillingRepository(this.dio);

  List<Map<String, dynamic>> _list(dynamic data) => (data as List).cast<Map<String, dynamic>>();

  // ── bảng giá ───────────────────────────────────────────────────────
  Future<List<Map<String, dynamic>>> getItems() async => _list((await dio.get('/billing/items')).data);
  Future<void> createItem(Map<String, dynamic> body) => dio.post('/billing/items', data: body);
  Future<void> updateItem(int id, Map<String, dynamic> body) => dio.put('/billing/items/$id', data: body);

  // ── gói công ty ────────────────────────────────────────────────────
  Future<List<Map<String, dynamic>>> getSubscriptions() async => _list((await dio.get('/billing/subscriptions')).data);
  Future<void> putSubscription(int companyId, Map<String, dynamic> body) => dio.put('/billing/subscriptions/$companyId', data: body);

  // ── phiếu ──────────────────────────────────────────────────────────
  Future<Map<String, dynamic>> getSummary() async => (await dio.get('/billing/summary')).data as Map<String, dynamic>;

  Future<Map<String, dynamic>> getRequests({String? status, String? q, int page = 0, int size = 20, String? sort, bool asc = true}) async {
    final r = await dio.get('/billing/requests', queryParameters: {
      'page': page, 'size': size,
      if (sort != null) ...{'sort': sort, 'dir': asc ? 'asc' : 'desc'},
      if (status != null) 'status': status,
      if (q != null && q.isNotEmpty) 'q': q,
    });
    return r.data as Map<String, dynamic>;
  }

  Future<Map<String, dynamic>> getRequest(int id) async => (await dio.get('/billing/requests/$id')).data as Map<String, dynamic>;
  Future<Map<String, dynamic>> createRequest(Map<String, dynamic> body) async => (await dio.post('/billing/requests', data: body)).data as Map<String, dynamic>;
  Future<Map<String, dynamic>> updateRequest(int id, Map<String, dynamic> body) async => (await dio.put('/billing/requests/$id', data: body)).data as Map<String, dynamic>;
  Future<void> deleteRequest(int id) => dio.delete('/billing/requests/$id');
  Future<Map<String, dynamic>> send(int id) async => (await dio.post('/billing/requests/$id/send')).data as Map<String, dynamic>;
  Future<Map<String, dynamic>> pay(int id, Map<String, dynamic> body) async => (await dio.post('/billing/requests/$id/pay', data: body)).data as Map<String, dynamic>;
  Future<Map<String, dynamic>> cancel(int id, String? reason) async =>
      (await dio.post('/billing/requests/$id/cancel', data: {if (reason != null && reason.isNotEmpty) 'reason': reason})).data as Map<String, dynamic>;
  Future<Map<String, dynamic>> patchNote(int id, Map<String, dynamic> body) async => (await dio.patch('/billing/requests/$id/note', data: body)).data as Map<String, dynamic>;
  Future<Map<String, dynamic>> fromSubscription(int companyId, Map<String, dynamic> body) async =>
      (await dio.post('/billing/requests/from-subscription/$companyId', data: body)).data as Map<String, dynamic>;

  /// Trang in (HTML) của phiếu.
  Future<Uint8List> printHtml(int id) async {
    final r = await dio.get('/billing/requests/$id/print', options: Options(responseType: ResponseType.bytes, headers: {'Accept': 'text/html'}));
    return Uint8List.fromList((r.data as List).cast<int>());
  }

  /// Tệp PDF của phiếu (dựng ở máy chủ), để tải về luôn.
  Future<Uint8List> pdf(int id) async {
    final r = await dio.get('/billing/requests/$id/pdf', options: Options(responseType: ResponseType.bytes, headers: {'Accept': 'application/pdf, application/json'}));
    return Uint8List.fromList((r.data as List).cast<int>());
  }
}
