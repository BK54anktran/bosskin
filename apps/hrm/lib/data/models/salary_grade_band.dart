/// Khung giờ tính lương của một bậc lương theo giờ (V97): giờ bắt đầu / kết thúc tròn giờ + đơn giá một giờ.
/// [endHour] > 24 = qua nửa đêm (22 → 5 lưu 29); máy chủ nhận cả 22 → 5 và chuẩn hoá.
class SalaryGradeBand {
  final String code;
  final int startHour;
  final int endHour;
  final double rate;

  const SalaryGradeBand({required this.code, required this.startHour, required this.endHour, required this.rate});

  factory SalaryGradeBand.fromJson(Map<String, dynamic> j) => SalaryGradeBand(
        code: j['code'] as String? ?? '',
        startHour: (j['startHour'] as num).toInt(),
        endHour: (j['endHour'] as num).toInt(),
        rate: (j['rate'] as num?)?.toDouble() ?? 0,
      );

  Map<String, dynamic> toJson() => {'code': code, 'name': code, 'startHour': startHour, 'endHour': endHour, 'rate': rate};
}
