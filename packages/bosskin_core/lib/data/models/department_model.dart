class DepartmentNode {
  final int id;
  final String name;
  final String code;
  final String? description;
  final int? parentId;
  final String? parentName;
  final int level;
  final int employeeCount;
  final int? managerId;
  final String? managerName;
  final List<DepartmentNode> children;
  final double? checkInLatitude;
  final double? checkInLongitude;
  final int checkInRadiusMeters;
  final int? checkInToleranceMinutes;
  final int? checkOutToleranceMinutes;
  final int? roundingCheckInMinutes;
  final int? roundingCheckOutMinutes;
  final int? roundingWorkMinutes;
  final String? allowedIps;

  const DepartmentNode({
    required this.id,
    required this.name,
    required this.code,
    this.description,
    this.parentId,
    this.parentName,
    required this.level,
    required this.employeeCount,
    this.managerId,
    this.managerName,
    required this.children,
    this.checkInLatitude,
    this.checkInLongitude,
    this.checkInRadiusMeters = 100,
    this.checkInToleranceMinutes,
    this.checkOutToleranceMinutes,
    this.roundingCheckInMinutes,
    this.roundingCheckOutMinutes,
    this.roundingWorkMinutes,
    this.allowedIps,
  });

  factory DepartmentNode.fromJson(Map<String, dynamic> j) => DepartmentNode(
        id: j['id'],
        name: j['name'],
        code: j['code'],
        description: j['description'],
        parentId: j['parentId'],
        parentName: j['parentName'],
        level: j['level'] ?? 0,
        employeeCount: j['employeeCount'] ?? 0,
        managerId: j['managerId'],
        managerName: j['managerName'],
        children: (j['children'] as List? ?? [])
            .map((e) => DepartmentNode.fromJson(e))
            .toList(),
        checkInLatitude: (j['checkInLatitude'] as num?)?.toDouble(),
        checkInLongitude: (j['checkInLongitude'] as num?)?.toDouble(),
        checkInRadiusMeters: (j['checkInRadiusMeters'] as num?)?.toInt() ?? 100,
        checkInToleranceMinutes: (j['checkInToleranceMinutes'] as num?)?.toInt(),
        checkOutToleranceMinutes: (j['checkOutToleranceMinutes'] as num?)?.toInt(),
        roundingCheckInMinutes: (j['roundingCheckInMinutes'] as num?)?.toInt(),
        roundingCheckOutMinutes: (j['roundingCheckOutMinutes'] as num?)?.toInt(),
        roundingWorkMinutes: (j['roundingWorkMinutes'] as num?)?.toInt(),
        allowedIps: j['allowedIps'] as String?,
      );
}

class DepartmentImportDiff {
  final String action; // "CREATE" | "UPDATE" | "NO_CHANGE" | "DELETE"
  final String code;
  final String name;
  final String? parentCode;
  final String? description;
  final String? latitude;
  final String? longitude;
  final String? radiusMeters;
  final List<DepartmentFieldChange> changes;
  final List<String> warnings;

  const DepartmentImportDiff({
    required this.action,
    required this.code,
    required this.name,
    this.parentCode,
    this.description,
    this.latitude,
    this.longitude,
    this.radiusMeters,
    required this.changes,
    this.warnings = const [],
  });

  factory DepartmentImportDiff.fromJson(Map<String, dynamic> j) =>
      DepartmentImportDiff(
        action: j['action'],
        code: j['code'],
        name: j['name'],
        parentCode: j['parentCode'],
        description: j['description'],
        latitude: j['latitude'],
        longitude: j['longitude'],
        radiusMeters: j['radiusMeters'],
        changes: (j['changes'] as List? ?? [])
            .map((e) => DepartmentFieldChange.fromJson(e))
            .toList(),
        warnings: (j['warnings'] as List? ?? []).cast<String>(),
      );
}

class DepartmentFieldChange {
  final String field;
  final String oldValue;
  final String newValue;

  const DepartmentFieldChange({
    required this.field,
    required this.oldValue,
    required this.newValue,
  });

  factory DepartmentFieldChange.fromJson(Map<String, dynamic> j) =>
      DepartmentFieldChange(
        field: j['field'],
        oldValue: j['oldValue'] ?? '',
        newValue: j['newValue'] ?? '',
      );
}

class DepartmentFlat {
  final int id;
  final String name;
  final String code;
  final int? parentId;
  final int level;
  final int employeeCount;

  const DepartmentFlat({
    required this.id,
    required this.name,
    required this.code,
    this.parentId,
    required this.level,
    required this.employeeCount,
  });

  factory DepartmentFlat.fromJson(Map<String, dynamic> j) => DepartmentFlat(
        id: j['id'],
        name: j['name'],
        code: j['code'],
        parentId: j['parentId'],
        level: j['level'] ?? 0,
        employeeCount: j['employeeCount'] ?? 0,
      );
}

class PositionImportDiff {
  final String action; // "CREATE" | "UPDATE" | "NO_CHANGE" | "DELETE"
  final String code;
  final String name;
  final String? departmentCode;
  final String? description;
  final List<DepartmentFieldChange> changes;
  final List<String> warnings;

  const PositionImportDiff({
    required this.action,
    required this.code,
    required this.name,
    this.departmentCode,
    this.description,
    required this.changes,
    this.warnings = const [],
  });

  factory PositionImportDiff.fromJson(Map<String, dynamic> j) =>
      PositionImportDiff(
        action: j['action'],
        code: j['code'],
        name: j['name'],
        departmentCode: j['departmentCode'],
        description: j['description'],
        changes: (j['changes'] as List? ?? [])
            .map((e) => DepartmentFieldChange.fromJson(e))
            .toList(),
        warnings: (j['warnings'] as List? ?? []).cast<String>(),
      );
}

/// Id của phòng ban [id] và mọi phòng ban con cháu của nó (để lọc nhân viên theo cả nhánh).
Set<int> departmentWithChildren(List<DepartmentFlat> departments, int id) {
  final out = {id};
  var added = true;
  while (added) {
    added = false;
    for (final d in departments) {
      if (d.parentId != null && out.contains(d.parentId) && out.add(d.id)) added = true;
    }
  }
  return out;
}
