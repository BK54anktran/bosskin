import 'package:bosskin_core/data/services/api_service.dart';
import 'dart:typed_data';

import 'package:bosskin_core/core/config/server_config.dart';
import 'package:dio/dio.dart';

/// Gọi API Kho (`/api/v1/warehouse/**`; Dio của gói lõi đã có tiền tố `/api/v1`) qua Dio dùng chung của gói lõi (đã gắn token, làm mới phiên, ngôn ngữ).
/// Lỗi ném `DioException`: hiển thị bằng `serverMsg(e)` của gói lõi (khoá `error.warehouse.*` dịch ở wh_error_messages.dart).
class WhApi {
  static const base = '/warehouse';

  static Dio get _dio => ApiService.instance.dio;

  static Future<dynamic> get(String path, {Map<String, dynamic>? query}) async =>
      (await _dio.get('$base$path', queryParameters: _clean(query))).data;

  static Future<dynamic> post(String path, {Object? body, Map<String, dynamic>? query}) async =>
      (await _dio.post('$base$path', data: body, queryParameters: _clean(query))).data;

  static Future<dynamic> put(String path, {Object? body}) async => (await _dio.put('$base$path', data: body)).data;

  static Future<dynamic> patch(String path, {Object? body}) async => (await _dio.patch('$base$path', data: body)).data;

  static Future<dynamic> delete(String path, {Object? body}) async => (await _dio.delete('$base$path', data: body)).data;

  /// Tải byte từ link ký tạm của kho tệp (`{url, fileName}`): link bắt đầu bằng `/` thì nối vào địa chỉ máy chủ.
  static Future<Uint8List> fetchLink(Map link) async {
    final u = '${link['url']}';
    final res = await Dio().get<List<int>>(u.startsWith('/') ? '${ServerConfig.host}$u' : u, options: Options(responseType: ResponseType.bytes));
    return Uint8List.fromList(res.data!);
  }

  /// Bỏ tham số null / rỗng để không gửi `?keyword=`.
  static Map<String, dynamic>? _clean(Map<String, dynamic>? q) {
    if (q == null) return null;
    final out = <String, dynamic>{};
    q.forEach((k, v) {
      if (v == null) return;
      if (v is String && v.isEmpty) return;
      out[k] = v;
    });
    return out;
  }
}
