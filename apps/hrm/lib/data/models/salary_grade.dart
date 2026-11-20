enum PayType { daily, hourly, monthly, piece }

class SalaryGrade {
  final int id;
  final int? departmentId;
  final String? departmentName;
  final String code;
  final String name;
  final PayType payType;
  final double baseRate;
  /// Đơn giá giờ tăng ca cơ bản (bậc theo giờ); null = dùng đơn giá cơ bản.
  final double? baseOtRate;
  /// V68: hệ số nhân đơn giá sản phẩm (bậc loại piece).
  final double pieceCoefficient;
  final DateTime? createdAt;

  const SalaryGrade({
    required this.id,
    this.departmentId,
    this.departmentName,
    required this.code,
    required this.name,
    required this.payType,
    required this.baseRate,
    this.baseOtRate,
    this.pieceCoefficient = 1,
    this.createdAt,
  });

  factory SalaryGrade.fromJson(Map<String, dynamic> j) => SalaryGrade(
        id: (j['id'] as num).toInt(),
        departmentId: j['departmentId'] != null ? (j['departmentId'] as num).toInt() : null,
        departmentName: j['departmentName'] as String?,
        code: j['code'] as String,
        name: j['name'] as String,
        payType: switch (j['payType'] as String) {
          'HOURLY' => PayType.hourly,
          'MONTHLY' => PayType.monthly,
          'PIECE' => PayType.piece,
          _ => PayType.daily,
        },
        baseRate: (j['baseRate'] as num).toDouble(),
        baseOtRate: (j['baseOtRate'] as num?)?.toDouble(),
        pieceCoefficient: (j['pieceCoefficient'] as num?)?.toDouble() ?? 1,
        createdAt: j['createdAt'] != null ? DateTime.tryParse(j['createdAt'] as String) : null,
      );
}
