import 'package:intl/intl.dart';

import 'models/wh_item_hit.dart';
import 'models/wh_page.dart';
import 'wh_api.dart';

/// Tìm hàng dùng chung cho ô tìm hàng (phiếu, BOM, thẻ kho, mã phụ, mẫu phiếu).
class WhItemSearch {
  /// Gợi ý theo mã / tên / mã vạch / mã nhà cung cấp, tối đa [limit] (≤ 20).
  static Future<List<WhItemHit>> search(String q, {String? kind, int? warehouseId, int limit = 20}) async {
    final data = await WhApi.get('/items/search', query: {'q': q, 'kind': kind, 'warehouseId': warehouseId, 'limit': limit});
    return (data as List).map((e) => WhItemHit.fromJson(e as Map<String, dynamic>)).toList();
  }

  /// Tra một mã đúng (quét mã vạch, nhập theo mã nhà cung cấp).
  static Future<List<WhItemHit>> byCode(String code) async {
    final data = await WhApi.get('/items/by-code', query: {'code': code});
    return (data as List).map((e) => WhItemHit.fromJson(e as Map<String, dynamic>)).toList();
  }

  /// Danh sách hàng có lọc, phân trang ở server (bảng chọn hàng).
  static Future<WhPage<WhItemHit>> list({String? kind, String? keyword, String? group, bool? active = true, int page = 0, int size = 50, int? warehouseId}) async {
    final data = await WhApi.get('/items', query: {'kind': kind, 'keyword': keyword, 'group': group, 'active': active, 'page': page, 'size': size});
    return WhPage.fromJson(data, WhItemHit.fromJson);
  }

  static Future<List<String>> groups() async => ((await WhApi.get('/items/groups')) as List).map((e) => '$e').toList();
}

/// Định dạng số lượng (tối đa 3 số lẻ, bỏ số 0 thừa) theo ngôn ngữ hiện tại.
String whFormatQty(num? v, String locale) {
  if (v == null) return '';
  return NumberFormat('#,##0.###', locale).format(v);
}
