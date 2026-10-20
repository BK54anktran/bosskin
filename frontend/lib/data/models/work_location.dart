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
    this.color,
    this.note,
    this.active = true,
    this.assignmentCount = 0,
  });

  static const types = ['OFFICE', 'WAREHOUSE', 'SITE', 'HOME', 'OTHER'];

  factory WorkLocation.fromJson(Map<String, dynamic> m) => WorkLocation(
        id: (m['id'] as num).toInt(),
        code: m['code'] as String,
        name: m['name'] as String,
        type: (m['type'] as String?) ?? 'OTHER',
        address: m['address'] as String?,
        latitude: (m['latitude'] as num?)?.toDouble(),
        longitude: (m['longitude'] as num?)?.toDouble(),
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
        'color': color,
        'note': note,
        'active': active,
      };

  /// "KHO · Kho trung tâm".
  String get label => '$code · $name';
}
