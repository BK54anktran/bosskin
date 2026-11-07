/// Lương theo sản phẩm (V68): sản phẩm + đơn giá theo ngày hiệu lực, sản lượng từng người / ngày.
DateTime? _date(dynamic v) => v == null ? null : DateTime.tryParse(v.toString());

class PiecePrice {
  final int id;
  final DateTime effectiveFrom;
  final double price;

  PiecePrice({required this.id, required this.effectiveFrom, required this.price});

  factory PiecePrice.fromJson(Map<String, dynamic> j) => PiecePrice(
        id: (j['id'] as num).toInt(),
        effectiveFrom: _date(j['effectiveFrom']) ?? DateTime.now(),
        price: (j['price'] as num).toDouble(),
      );
}

class PieceProduct {
  final int id;
  final String code;
  final String name;
  final String unit;
  final bool active;
  final double? currentPrice;
  final List<PiecePrice> prices;

  PieceProduct({
    required this.id,
    required this.code,
    required this.name,
    required this.unit,
    required this.active,
    this.currentPrice,
    this.prices = const [],
  });

  factory PieceProduct.fromJson(Map<String, dynamic> j) => PieceProduct(
        id: (j['id'] as num).toInt(),
        code: j['code'] as String? ?? '',
        name: j['name'] as String? ?? '',
        unit: j['unit'] as String? ?? '',
        active: j['active'] != false,
        currentPrice: (j['currentPrice'] as num?)?.toDouble(),
        prices: ((j['prices'] as List?) ?? const []).map((e) => PiecePrice.fromJson(e as Map<String, dynamic>)).toList(),
      );
}

class PieceEntry {
  final int id;
  final int employeeId;
  final String employeeCode;
  final String employeeName;
  final String departmentName;
  final DateTime workDate;
  final int productId;
  final String productCode;
  final String productName;
  final String unit;
  final int quantity;
  final String note;
  final String status; // PENDING | APPROVED | REJECTED
  final double? amount;
  final String rejectReason;
  final bool canEdit;
  final bool canReview;

  PieceEntry({
    required this.id,
    required this.employeeId,
    required this.employeeCode,
    required this.employeeName,
    required this.departmentName,
    required this.workDate,
    required this.productId,
    required this.productCode,
    required this.productName,
    required this.unit,
    required this.quantity,
    required this.note,
    required this.status,
    this.amount,
    required this.rejectReason,
    required this.canEdit,
    required this.canReview,
  });

  factory PieceEntry.fromJson(Map<String, dynamic> j) => PieceEntry(
        id: (j['id'] as num).toInt(),
        employeeId: (j['employeeId'] as num).toInt(),
        employeeCode: j['employeeCode'] as String? ?? '',
        employeeName: j['employeeName'] as String? ?? '',
        departmentName: j['departmentName'] as String? ?? '',
        workDate: _date(j['workDate']) ?? DateTime.now(),
        productId: (j['productId'] as num).toInt(),
        productCode: j['productCode'] as String? ?? '',
        productName: j['productName'] as String? ?? '',
        unit: j['unit'] as String? ?? '',
        quantity: (j['quantity'] as num?)?.toInt() ?? 0,
        note: j['note'] as String? ?? '',
        status: j['status'] as String? ?? 'PENDING',
        amount: (j['amount'] as num?)?.toDouble(),
        rejectReason: j['rejectReason'] as String? ?? '',
        canEdit: j['canEdit'] == true,
        canReview: j['canReview'] == true,
      );
}

class PieceEntryPage {
  final List<PieceEntry> items;
  final int total;
  final double pageAmount;

  PieceEntryPage({required this.items, required this.total, required this.pageAmount});

  factory PieceEntryPage.fromJson(Map<String, dynamic> j) => PieceEntryPage(
        items: ((j['content'] as List?) ?? const []).map((e) => PieceEntry.fromJson(e as Map<String, dynamic>)).toList(),
        total: (j['total'] as num?)?.toInt() ?? 0,
        pageAmount: (j['pageAmount'] as num?)?.toDouble() ?? 0,
      );
}

class PieceEmployeeOption {
  final int id;
  final String code;
  final String name;
  final String departmentName;

  PieceEmployeeOption({required this.id, required this.code, required this.name, required this.departmentName});

  factory PieceEmployeeOption.fromJson(Map<String, dynamic> j) => PieceEmployeeOption(
        id: (j['id'] as num).toInt(),
        code: j['code'] as String? ?? '',
        name: j['name'] as String? ?? '',
        departmentName: j['departmentName'] as String? ?? '',
      );
}
