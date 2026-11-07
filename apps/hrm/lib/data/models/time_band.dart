/// Khung giờ tính công của công ty (V38). [code] là tên biến công thức.
class TimeBand {
  final int id;
  final String code;
  final String name;
  final String startTime; // HH:mm
  final String endTime;
  final bool overnight;
  final int sortOrder;
  final bool active;

  const TimeBand({
    required this.id,
    required this.code,
    required this.name,
    required this.startTime,
    required this.endTime,
    this.overnight = false,
    this.sortOrder = 0,
    this.active = true,
  });

  factory TimeBand.fromJson(Map<String, dynamic> j) => TimeBand(
        id: (j['id'] as num).toInt(),
        code: j['code'] as String? ?? '',
        name: j['name'] as String? ?? '',
        startTime: j['startTime'] as String? ?? '00:00',
        endTime: j['endTime'] as String? ?? '00:00',
        overnight: j['overnight'] == true,
        sortOrder: (j['sortOrder'] as num?)?.toInt() ?? 0,
        active: j['active'] != false,
      );

  String get range => '$startTime – $endTime';
}

/// Đơn giá mỗi giờ của một bậc lương theo một khung ([rate] null = chưa nhập).
class GradeBandRate {
  final int bandId;
  final String code;
  final String name;
  final double? rate;

  const GradeBandRate({required this.bandId, required this.code, required this.name, this.rate});

  factory GradeBandRate.fromJson(Map<String, dynamic> j) => GradeBandRate(
        bandId: (j['bandId'] as num).toInt(),
        code: j['code'] as String? ?? '',
        name: j['name'] as String? ?? '',
        rate: (j['rate'] as num?)?.toDouble(),
      );
}
