import '../models/piece.dart';
import 'package:bosskin_core/data/services/api_service.dart';

/// Lương theo sản phẩm (V68): /piece/products, /piece/entries, /piece/employees.
class PieceRepository {
  final _api = ApiService.instance;

  Future<List<PieceProduct>> getProducts() =>
      _api.get('/piece/products', (d) => (d as List).map((e) => PieceProduct.fromJson(e as Map<String, dynamic>)).toList());

  Future<PieceProduct> createProduct(String code, String name, String unit, bool active) => _api.post(
      '/piece/products', (d) => PieceProduct.fromJson(d as Map<String, dynamic>), {'code': code, 'name': name, 'unit': unit, 'active': active});

  Future<PieceProduct> updateProduct(int id, String name, String unit, bool active) => _api.put(
      '/piece/products/$id', (d) => PieceProduct.fromJson(d as Map<String, dynamic>), {'name': name, 'unit': unit, 'active': active});

  Future<void> deleteProduct(int id) => _api.delete('/piece/products/$id');

  Future<PieceProduct> addPrice(int productId, String effectiveFrom, double price) => _api.post(
      '/piece/products/$productId/prices', (d) => PieceProduct.fromJson(d as Map<String, dynamic>), {'effectiveFrom': effectiveFrom, 'price': price});

  Future<PieceProduct> deletePrice(int productId, int priceId) async {
    await _api.delete('/piece/products/$productId/prices/$priceId');
    return (await getProducts()).firstWhere((p) => p.id == productId);
  }

  Future<List<PieceEmployeeOption>> getEmployees() =>
      _api.get('/piece/employees', (d) => (d as List).map((e) => PieceEmployeeOption.fromJson(e as Map<String, dynamic>)).toList());

  Future<PieceEntryPage> getEntries({String? from, String? to, int? employeeId, int? departmentId, int? productId, String? status, String? keyword, int page = 0, int size = 25}) =>
      _api.get(
        '/piece/entries',
        (d) => PieceEntryPage.fromJson(d as Map<String, dynamic>),
        queryParams: {
          'from': from,
          'to': to,
          'employeeId': employeeId,
          'departmentId': departmentId,
          'productId': productId,
          'status': status,
          'keyword': (keyword == null || keyword.trim().isEmpty) ? null : keyword.trim(),
          'page': page,
          'size': size,
        }..removeWhere((_, v) => v == null),
      );

  Future<PieceEntry> createEntry(int employeeId, String workDate, int productId, int quantity, String? note) => _api.post(
      '/piece/entries',
      (d) => PieceEntry.fromJson(d as Map<String, dynamic>),
      {'employeeId': employeeId, 'workDate': workDate, 'productId': productId, 'quantity': quantity, 'note': note});

  Future<PieceEntry> updateEntry(int id, int employeeId, String workDate, int productId, int quantity, String? note) => _api.put(
      '/piece/entries/$id',
      (d) => PieceEntry.fromJson(d as Map<String, dynamic>),
      {'employeeId': employeeId, 'workDate': workDate, 'productId': productId, 'quantity': quantity, 'note': note});

  Future<void> deleteEntry(int id) => _api.delete('/piece/entries/$id');

  Future<PieceEntry> approve(int id) => _api.post('/piece/entries/$id/approve', (d) => PieceEntry.fromJson(d as Map<String, dynamic>), {});

  Future<PieceEntry> reject(int id, String? reason) =>
      _api.post('/piece/entries/$id/reject', (d) => PieceEntry.fromJson(d as Map<String, dynamic>), {'reason': reason});

  Future<({int approved, int skipped})> approveBulk(String from, String to) => _api.post(
        '/piece/entries/approve-bulk',
        (d) {
          final m = d as Map<String, dynamic>;
          return (approved: (m['approved'] as num?)?.toInt() ?? 0, skipped: (m['skipped'] as num?)?.toInt() ?? 0);
        },
        {'from': from, 'to': to},
      );
}
