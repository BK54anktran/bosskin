import 'wh_page.dart';

/// Gợi ý hàng khi tìm (`GET /items/search`, `/items/by-code`).
class WhItemHit {
  final int id;
  final String code;
  final String name;
  final String unit;
  final String kind; // PRODUCT | ITEM
  final bool hasBom;
  final double? stock;
  final String? matchedCode;
  final String? matchedType;

  const WhItemHit({required this.id, required this.code, required this.name, required this.unit, required this.kind, required this.hasBom, this.stock, this.matchedCode, this.matchedType});

  bool get isProduct => kind == 'PRODUCT';

  factory WhItemHit.fromJson(Map<String, dynamic> j) => WhItemHit(
        id: (j['id'] as num).toInt(),
        code: j['code'] as String? ?? '',
        name: j['name'] as String? ?? '',
        unit: j['unit'] as String? ?? '',
        kind: j['kind'] as String? ?? 'ITEM',
        hasBom: j['hasBom'] as bool? ?? false,
        stock: whNum(j['stock']),
        matchedCode: j['matchedCode'] as String?,
        matchedType: j['matchedType'] as String?,
      );
}
