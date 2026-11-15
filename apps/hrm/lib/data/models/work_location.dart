/// Địa điểm làm việc của công ty (V35): nhà, kho, cửa hàng, công trình… — gắn vào phân ca.
class WorkLocation {
  final int id;
  final String code;
  final String name;

  /// OFFICE | WAREHOUSE | SITE | HOME | OTHER
  final String type;
  final String? address;
  final double? latitude;
  final double? longitude;

  /// Bán kính vùng chấm công quanh toạ độ (m); chỉ có nghĩa khi có toạ độ.
  final int radiusMeters;
  final String? color;
  final String? note;
  final bool active;

  /// Số phân ca đang dùng địa điểm này (địa điểm đã dùng không xoá được, chỉ ngừng dùng).
  final int assignmentCount;

  const WorkLocation({
    required this.id,
    required this.code,
    required this.name,
    this.type = 'OTHER',
    this.address,
    this.latitude,
    this.longitude,
    this.radiusMeters = 100,
    this.color,
    this.note,
    this.active = true,
    this.assignmentCount = 0,
  });

  static const types = ['OFFICE', 'WAREHOUSE', 'SITE', 'HOME', 'OTHER'];

  factory WorkLocation.fromJson(Map<String, dynamic> m) => WorkLocation(
        id: (m['id'] as num).toInt(),
        code: (m['code'] as String?) ?? '',
        name: m['name'] as String,
        type: (m['type'] as String?) ?? 'OTHER',
        address: m['address'] as String?,
        latitude: (m['latitude'] as num?)?.toDouble(),
        longitude: (m['longitude'] as num?)?.toDouble(),
        radiusMeters: (m['radiusMeters'] as num?)?.toInt() ?? 100,
        color: m['color'] as String?,
        note: m['note'] as String?,
        active: m['active'] != false,
        assignmentCount: (m['assignmentCount'] as num?)?.toInt() ?? 0,
      );

  /// Thân yêu cầu tạo / sửa.
  Map<String, dynamic> toJson() => {
        'code': code,
        'name': name,
        'type': type,
        'address': address,
        'latitude': latitude,
        'longitude': longitude,
        'radiusMeters': radiusMeters,
        'color': color,
        'note': note,
        'active': active,
      };

  /// "KHO · Kho trung tâm".
  /// Địa điểm nhập trực tiếp tại ca không có mã → chỉ hiện tên.
  String get label => code.isEmpty ? name : '$code · $name';
}
