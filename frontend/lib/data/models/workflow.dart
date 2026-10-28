/// Quy trình tự tạo (V52): mẫu đơn do công ty dựng + đơn đã gửi.
const workflowFieldTypes = ['TEXT', 'TEXTAREA', 'NUMBER', 'MONEY', 'DATE', 'SELECT', 'BOOL', 'FILE', 'EMPLOYEE'];
const workflowSelectSources = ['CUSTOM', 'DEPARTMENT', 'POSITION', 'SALARY_GRADE', 'LEAVE_TYPE', 'WORK_SHIFT', 'WORK_LOCATION'];
const workflowActionKinds = {'SET_SALARY_GRADE': 'SALARY_GRADE', 'SET_POSITION': 'POSITION', 'TRANSFER_DEPARTMENT': 'DEPARTMENT'};
const workflowStepKinds = ['DIRECT_MANAGER', 'MANAGER_LEVEL', 'ROLE', 'USER'];

class WorkflowField {
  final String key;
  final String label;
  final String type;
  final bool required;
  final List<String> options;

  /// Ô SELECT: CUSTOM = tự nhập [options]; còn lại lấy từ danh sách có sẵn của công ty (giá trị lưu là id).
  final String source;

  bool get fromSource => type == 'SELECT' && source != 'CUSTOM';

  const WorkflowField({
    required this.key,
    required this.label,
    required this.type,
    this.required = false,
    this.options = const [],
    this.source = 'CUSTOM',
  });

  factory WorkflowField.fromJson(Map<String, dynamic> j) => WorkflowField(
        key: j['key'] as String,
        label: j['label'] as String? ?? '',
        type: j['type'] as String? ?? 'TEXT',
        required: j['required'] as bool? ?? false,
        options: ((j['options'] as List?) ?? const []).map((e) => e.toString()).toList(),
        source: j['source'] as String? ?? 'CUSTOM',
      );

  Map<String, dynamic> toJson() => {
        'key': key,
        'label': label,
        'type': type,
        'required': required,
        if (type == 'SELECT') 'source': source,
        if (type == 'SELECT' && source == 'CUSTOM') 'options': options,
      };
}

class WorkflowStep {
  final String name;
  final String kind;
  final int? level;
  final int? roleId;
  final int? userId;

  /// Tên vai trò / người được chỉ định (chỉ có ở phản hồi).
  final String? targetName;

  /// ACTION = hành động tự đổi dữ liệu; APPROVE = bước duyệt.
  final String type;

  /// Bước ACTION: mã hành động + tham số → khoá ô (employee, value, date).
  final String? action;
  final Map<String, String> params;

  bool get isAction => type == 'ACTION';

  const WorkflowStep({
    required this.name,
    this.kind = 'DIRECT_MANAGER',
    this.level,
    this.roleId,
    this.userId,
    this.targetName,
    this.type = 'APPROVE',
    this.action,
    this.params = const {},
  });

  factory WorkflowStep.fromJson(Map<String, dynamic> j) => WorkflowStep(
        name: j['name'] as String? ?? '',
        kind: j['kind'] as String? ?? 'DIRECT_MANAGER',
        level: (j['level'] as num?)?.toInt(),
        roleId: (j['roleId'] as num?)?.toInt(),
        userId: (j['userId'] as num?)?.toInt(),
        targetName: j['targetName'] as String?,
        type: j['type'] as String? ?? 'APPROVE',
        action: j['action'] as String?,
        params: Map<String, String>.from((j['params'] as Map? ?? const {}).map((k, v) => MapEntry(k.toString(), v.toString()))),
      );

  Map<String, dynamic> toJson() => isAction
      ? {'name': name, 'type': 'ACTION', 'action': action, 'params': params}
      : {
          'name': name,
          'type': 'APPROVE',
          'kind': kind,
          if (kind == 'MANAGER_LEVEL') 'level': level,
          if (kind == 'ROLE') 'roleId': roleId,
          if (kind == 'USER') 'userId': userId,
        };
}

class WorkflowTemplate {
  final int? id;
  final String name;
  final String? description;
  final bool active;
  final int version;
  final List<WorkflowField> fields;
  final List<WorkflowStep> steps;
  final List<int> submitRoleIds;
  final List<int> viewRoleIds;

  const WorkflowTemplate({
    this.id,
    required this.name,
    this.description,
    this.active = true,
    this.version = 1,
    required this.fields,
    required this.steps,
    this.submitRoleIds = const [],
    this.viewRoleIds = const [],
  });

  factory WorkflowTemplate.fromJson(Map<String, dynamic> j) => WorkflowTemplate(
        id: (j['id'] as num?)?.toInt(),
        name: j['name'] as String? ?? '',
        description: j['description'] as String?,
        active: j['active'] as bool? ?? true,
        version: (j['version'] as num?)?.toInt() ?? 1,
        fields: ((j['fields'] as List?) ?? const []).map((e) => WorkflowField.fromJson(e as Map<String, dynamic>)).toList(),
        steps: ((j['steps'] as List?) ?? const []).map((e) => WorkflowStep.fromJson(e as Map<String, dynamic>)).toList(),
        submitRoleIds: ((j['submitRoleIds'] as List?) ?? const []).map((e) => (e as num).toInt()).toList(),
        viewRoleIds: ((j['viewRoleIds'] as List?) ?? const []).map((e) => (e as num).toInt()).toList(),
      );

  Map<String, dynamic> toJson() => {
        'submitRoleIds': submitRoleIds,
        'viewRoleIds': viewRoleIds,
        'name': name,
        'description': description,
        'active': active,
        'fields': fields.map((f) => f.toJson()).toList(),
        'steps': steps.map((s) => s.toJson()).toList(),
      };
}

class WorkflowSummary {
  final int id;
  final String templateName;
  final String status;
  final int requesterUserId;
  final String requesterName;
  final int currentStep;
  final int stepCount;
  final String? currentStepName;
  final DateTime? createdAt;

  const WorkflowSummary({
    required this.id,
    required this.templateName,
    required this.status,
    required this.requesterUserId,
    required this.requesterName,
    required this.currentStep,
    required this.stepCount,
    this.currentStepName,
    this.createdAt,
  });

  factory WorkflowSummary.fromJson(Map<String, dynamic> j) => WorkflowSummary(
        id: (j['id'] as num).toInt(),
        templateName: j['templateName'] as String? ?? '',
        status: j['status'] as String? ?? 'PENDING',
        requesterUserId: (j['requesterUserId'] as num?)?.toInt() ?? 0,
        requesterName: j['requesterName'] as String? ?? '',
        currentStep: (j['currentStep'] as num?)?.toInt() ?? 0,
        stepCount: (j['stepCount'] as num?)?.toInt() ?? 0,
        currentStepName: j['currentStepName'] as String?,
        createdAt: j['createdAt'] == null ? null : DateTime.tryParse(j['createdAt'] as String),
      );
}

class WorkflowStepView {
  final String name;
  final String kind;

  /// APPROVE | ACTION
  final String type;
  final String? action;

  /// DONE | CURRENT | WAITING | REJECTED | CANCELLED | FAILED
  final String state;
  final List<String> approvers;

  const WorkflowStepView({
    required this.name,
    required this.kind,
    this.type = 'APPROVE',
    this.action,
    required this.state,
    required this.approvers,
  });

  factory WorkflowStepView.fromJson(Map<String, dynamic> j) => WorkflowStepView(
        name: j['name'] as String? ?? '',
        kind: j['kind'] as String? ?? '',
        type: j['type'] as String? ?? 'APPROVE',
        action: j['action'] as String?,
        state: j['state'] as String? ?? 'WAITING',
        approvers: ((j['approvers'] as List?) ?? const []).map((e) => e.toString()).toList(),
      );
}

class WorkflowActionView {
  final int step;
  final String action;
  final String actorName;
  final String? note;
  final DateTime? at;

  const WorkflowActionView({required this.step, required this.action, required this.actorName, this.note, this.at});

  factory WorkflowActionView.fromJson(Map<String, dynamic> j) => WorkflowActionView(
        step: (j['step'] as num?)?.toInt() ?? 0,
        action: j['action'] as String? ?? '',
        actorName: j['actorName'] as String? ?? '',
        note: j['note'] as String?,
        at: j['at'] == null ? null : DateTime.tryParse(j['at'] as String),
      );
}

class WorkflowFile {
  final int id;
  final String? fieldKey;
  final String fileName;
  final String contentType;
  final int size;

  const WorkflowFile({required this.id, this.fieldKey, required this.fileName, required this.contentType, required this.size});

  factory WorkflowFile.fromJson(Map<String, dynamic> j) => WorkflowFile(
        id: (j['id'] as num).toInt(),
        fieldKey: j['fieldKey'] as String?,
        fileName: j['fileName'] as String? ?? '',
        contentType: j['contentType'] as String? ?? '',
        size: (j['size'] as num?)?.toInt() ?? 0,
      );
}

class WorkflowDetail {
  final int id;
  final String templateName;
  final String status;
  final int currentStep;
  final int requesterUserId;
  final String requesterName;
  final DateTime? createdAt;
  final List<WorkflowField> fields;
  final Map<String, dynamic> values;
  final Map<String, String> valueLabels;
  final List<WorkflowStepView> steps;
  final List<WorkflowActionView> actions;
  final List<WorkflowFile> files;
  final bool canAct;
  final bool canResubmit;
  final bool canCancel;
  final bool canRetry;

  const WorkflowDetail({
    required this.id,
    required this.templateName,
    required this.status,
    required this.currentStep,
    required this.requesterUserId,
    required this.requesterName,
    this.createdAt,
    required this.fields,
    required this.values,
    required this.valueLabels,
    required this.steps,
    required this.actions,
    required this.files,
    required this.canAct,
    required this.canResubmit,
    required this.canCancel,
    this.canRetry = false,
  });

  factory WorkflowDetail.fromJson(Map<String, dynamic> j) => WorkflowDetail(
        id: (j['id'] as num).toInt(),
        templateName: j['templateName'] as String? ?? '',
        status: j['status'] as String? ?? 'PENDING',
        currentStep: (j['currentStep'] as num?)?.toInt() ?? 0,
        requesterUserId: (j['requesterUserId'] as num?)?.toInt() ?? 0,
        requesterName: j['requesterName'] as String? ?? '',
        createdAt: j['createdAt'] == null ? null : DateTime.tryParse(j['createdAt'] as String),
        fields: ((j['fields'] as List?) ?? const []).map((e) => WorkflowField.fromJson(e as Map<String, dynamic>)).toList(),
        values: Map<String, dynamic>.from(j['values'] as Map? ?? const {}),
        valueLabels: Map<String, String>.from((j['valueLabels'] as Map? ?? const {}).map((k, v) => MapEntry(k.toString(), v.toString()))),
        steps: ((j['steps'] as List?) ?? const []).map((e) => WorkflowStepView.fromJson(e as Map<String, dynamic>)).toList(),
        actions: ((j['actions'] as List?) ?? const []).map((e) => WorkflowActionView.fromJson(e as Map<String, dynamic>)).toList(),
        files: ((j['files'] as List?) ?? const []).map((e) => WorkflowFile.fromJson(e as Map<String, dynamic>)).toList(),
        canAct: j['canAct'] as bool? ?? false,
        canResubmit: j['canResubmit'] as bool? ?? false,
        canCancel: j['canCancel'] as bool? ?? false,
        canRetry: j['canRetry'] as bool? ?? false,
      );
}

class WorkflowPage {
  final List<WorkflowSummary> items;
  final int total;
  const WorkflowPage(this.items, this.total);
}
