// Bảng dữ liệu tuỳ biến (mini database) — khớp CustomTableDTO của backend (V115).

/// Các kiểu cột; mã gửi lên backend.
const ctColumnTypes = ['TEXT', 'TEXTAREA', 'NUMBER', 'MONEY', 'DATE', 'TIME', 'BOOL', 'SELECT', 'EMPLOYEE', 'DEPARTMENT'];

/// Biểu tượng bảng: chỉ chọn trong danh sách cố định (mã khớp backend `ICONS`).
const ctIconNames = ['table', 'people', 'build', 'inventory', 'assignment', 'event', 'place', 'receipt', 'folder', 'star'];

class CtColumn {
  String? key;
  String label;
  String? groupLabel;
  String? description;
  String type;
  bool required;
  List<String> options;
  int decimals;
  bool showInList;
  bool archived;

  CtColumn({
    this.key,
    this.label = '',
    this.groupLabel,
    this.description,
    this.type = 'TEXT',
    this.required = false,
    List<String>? options,
    this.decimals = 0,
    this.showInList = true,
    this.archived = false,
  }) : options = options ?? [];

  factory CtColumn.fromJson(Map<String, dynamic> j) => CtColumn(
        key: j['key'] as String?,
        label: (j['label'] ?? '') as String,
        groupLabel: (j['groupLabel'] as String?)?.trim().isEmpty ?? true ? null : (j['groupLabel'] as String).trim(),
        description: (j['description'] as String?)?.trim().isEmpty ?? true ? null : (j['description'] as String).trim(),
        type: (j['type'] ?? 'TEXT') as String,
        required: j['required'] == true,
        options: ((j['options'] as List?) ?? const []).map((e) => e.toString()).toList(),
        decimals: (j['decimals'] as num?)?.toInt() ?? 0,
        showInList: j['showInList'] != false,
        archived: j['archived'] == true,
      );

  /// Tên đầy đủ khi không có chỗ hiện nhóm tiêu đề (thẻ điện thoại, form, bộ lọc): "Nhóm – Tên cột".
  String get displayLabel => groupLabel == null ? label : '$groupLabel – $label';

  Map<String, dynamic> toJson() => {
        if (key != null) 'key': key,
        'label': label.trim(),
        'groupLabel': (groupLabel ?? '').trim(),
        'description': (description ?? '').trim(),
        'type': type,
        'required': required,
        if (type == 'SELECT') 'options': options,
        if (type == 'NUMBER' || type == 'MONEY') 'decimals': decimals,
        'showInList': showInList,
      };
}

class CtTable {
  final int? id;
  final String code;
  final String name;
  final String icon;
  final bool showInMenu;
  final int menuOrder;
  final List<int> viewRoleIds;
  final List<int> editRoleIds;
  final String selfEntry;
  final String? addLabel;
  final List<CtColumn> columns;
  final int recordCount;
  final bool canView;
  final bool canEdit;
  final bool canManage;
  final bool hasEmployee;
  final bool hasDepartment;
  final bool hasDate;

  const CtTable({
    this.id,
    required this.code,
    required this.name,
    this.icon = 'table',
    this.showInMenu = false,
    this.menuOrder = 0,
    this.viewRoleIds = const [],
    this.editRoleIds = const [],
    this.selfEntry = 'NONE',
    this.addLabel,
    this.columns = const [],
    this.recordCount = 0,
    this.canView = false,
    this.canEdit = false,
    this.canManage = false,
    this.hasEmployee = false,
    this.hasDepartment = false,
    this.hasDate = false,
  });

  factory CtTable.fromJson(Map<String, dynamic> j) => CtTable(
        id: (j['id'] as num?)?.toInt(),
        code: j['code'] as String,
        name: (j['name'] ?? '') as String,
        icon: (j['icon'] ?? 'table') as String,
        showInMenu: j['showInMenu'] == true,
        menuOrder: (j['menuOrder'] as num?)?.toInt() ?? 0,
        viewRoleIds: ((j['viewRoleIds'] as List?) ?? const []).map((e) => (e as num).toInt()).toList(),
        editRoleIds: ((j['editRoleIds'] as List?) ?? const []).map((e) => (e as num).toInt()).toList(),
        selfEntry: (j['selfEntry'] ?? 'NONE') as String,
        addLabel: j['addLabel'] as String?,
        columns: ((j['columns'] as List?) ?? const []).map((e) => CtColumn.fromJson(e as Map<String, dynamic>)).toList(),
        recordCount: (j['recordCount'] as num?)?.toInt() ?? 0,
        canView: j['canView'] == true,
        canEdit: j['canEdit'] == true,
        canManage: j['canManage'] == true,
        hasEmployee: j['hasEmployee'] == true,
        hasDepartment: j['hasDepartment'] == true,
        hasDate: j['hasDate'] == true,
      );

  /// Cột đang dùng (chưa ẩn), theo thứ tự.
  List<CtColumn> get activeColumns => columns.where((c) => !c.archived).toList();

  /// Cột hiện ở danh sách.
  List<CtColumn> get listColumns => activeColumns.where((c) => c.showInList).toList();

  /// Cột kiểu [type] đầu tiên (nguồn của nhân viên / phòng ban / ngày của dòng).
  CtColumn? firstOf(String type) {
    for (final c in activeColumns) {
      if (c.type == type) return c;
    }
    return null;
  }
}

class CtMenuItem {
  final String code;
  final String name;
  final String icon;
  const CtMenuItem({required this.code, required this.name, required this.icon});

  factory CtMenuItem.fromJson(Map<String, dynamic> j) =>
      CtMenuItem(code: j['code'] as String, name: (j['name'] ?? '') as String, icon: (j['icon'] ?? 'table') as String);
}

class CtRecord {
  final int id;
  final Map<String, dynamic> values;
  final int? employeeId;
  final String? employeeName;
  final int? departmentId;
  final String? departmentName;
  final String? recordDate;
  final bool canEdit;

  const CtRecord({
    required this.id,
    required this.values,
    this.employeeId,
    this.employeeName,
    this.departmentId,
    this.departmentName,
    this.recordDate,
    this.canEdit = false,
  });

  factory CtRecord.fromJson(Map<String, dynamic> j) => CtRecord(
        id: (j['id'] as num).toInt(),
        values: Map<String, dynamic>.from((j['values'] as Map?) ?? const {}),
        employeeId: (j['employeeId'] as num?)?.toInt(),
        employeeName: j['employeeName'] as String?,
        departmentId: (j['departmentId'] as num?)?.toInt(),
        departmentName: j['departmentName'] as String?,
        recordDate: j['recordDate'] as String?,
        canEdit: j['canEdit'] == true,
      );
}

class CtRecordPage {
  final List<CtRecord> items;
  final int total;
  final int page;
  final int size;

  const CtRecordPage({
    required this.items,
    required this.total,
    required this.page,
    required this.size,
  });

  factory CtRecordPage.fromJson(Map<String, dynamic> j) => CtRecordPage(
        items: ((j['items'] as List?) ?? const []).map((e) => CtRecord.fromJson(e as Map<String, dynamic>)).toList(),
        total: (j['total'] as num?)?.toInt() ?? 0,
        page: (j['page'] as num?)?.toInt() ?? 0,
        size: (j['size'] as num?)?.toInt() ?? 50,
      );
}

class CtEmployeeOption {
  final int id;
  final String code;
  final String name;
  final String? department;
  const CtEmployeeOption({required this.id, required this.code, required this.name, this.department});

  factory CtEmployeeOption.fromJson(Map<String, dynamic> j) => CtEmployeeOption(
        id: (j['id'] as num).toInt(),
        code: (j['code'] ?? '') as String,
        name: (j['name'] ?? '') as String,
        department: j['department'] as String?,
      );

  /// "Tên · MÃ · Phòng ban" — nhãn hiển thị ở ô chọn.
  String get label => [name, if (code.isNotEmpty) code, if (department != null && department!.isNotEmpty) department!].join(' · ');
}

class CtEmployeePage {
  final List<CtEmployeeOption> items;
  final int total;
  const CtEmployeePage({required this.items, required this.total});

  factory CtEmployeePage.fromJson(Map<String, dynamic> j) => CtEmployeePage(
        items: ((j['items'] as List?) ?? const []).map((e) => CtEmployeeOption.fromJson(e as Map<String, dynamic>)).toList(),
        total: (j['total'] as num?)?.toInt() ?? 0,
      );
}
