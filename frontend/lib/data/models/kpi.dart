/// KPI tuỳ biến theo công ty (V65): bộ KPI (Nội dung + Mục tiêu), phân công, bản ghi, kết quả.
const kpiFieldTypes = ['NUMBER', 'MONEY', 'PERCENT', 'TEXT', 'TEXTAREA', 'DATE', 'BOOL', 'SELECT', 'FILE'];
const kpiNumericTypes = {'NUMBER', 'MONEY', 'PERCENT'};
const kpiAggs = ['SUM', 'AVG', 'COUNT', 'MIN', 'MAX', 'LAST'];
const kpiPeriodTypes = ['MONTHLY', 'QUARTERLY', 'YEARLY'];

num? _num(dynamic v) => v == null ? null : (v is num ? v : num.tryParse(v.toString()));

class KpiOption {
  final String label;
  final num value;
  const KpiOption({required this.label, this.value = 0});

  factory KpiOption.fromJson(Map<String, dynamic> j) => KpiOption(label: j['label'] as String? ?? '', value: _num(j['value']) ?? 0);

  Map<String, dynamic> toJson() => {'label': label, 'value': value};
}

class KpiField {
  final String code;
  final String label;
  final String type;
  final bool required;
  final List<KpiOption> options;
  final String agg;

  const KpiField({required this.code, required this.label, required this.type, this.required = false, this.options = const [], this.agg = 'SUM'});

  bool get isNumeric => kpiNumericTypes.contains(type);
  bool get hasVariable => isNumeric || type == 'BOOL' || type == 'SELECT';

  factory KpiField.fromJson(Map<String, dynamic> j) => KpiField(
        code: j['code'] as String? ?? '',
        label: j['label'] as String? ?? '',
        type: j['type'] as String? ?? 'TEXT',
        required: j['required'] as bool? ?? false,
        options: ((j['options'] as List?) ?? const []).map((e) => KpiOption.fromJson(e as Map<String, dynamic>)).toList(),
        agg: j['agg'] as String? ?? 'SUM',
      );

  Map<String, dynamic> toJson() => {
        'code': code,
        'label': label,
        'type': type,
        'required': required,
        'agg': agg,
        if (type == 'SELECT') 'options': options.map((o) => o.toJson()).toList(),
      };
}

class KpiIndicator {
  final String code;
  final String label;
  final String field;
  final String agg;
  final num weight;
  final String direction;

  const KpiIndicator({required this.code, required this.label, required this.field, this.agg = 'SUM', required this.weight, this.direction = 'HIGHER'});

  factory KpiIndicator.fromJson(Map<String, dynamic> j) => KpiIndicator(
        code: j['code'] as String? ?? '',
        label: j['label'] as String? ?? '',
        field: j['field'] as String? ?? '',
        agg: j['agg'] as String? ?? 'SUM',
        weight: _num(j['weight']) ?? 0,
        direction: j['direction'] as String? ?? 'HIGHER',
      );

  Map<String, dynamic> toJson() => {'code': code, 'label': label, 'field': field, 'agg': agg, 'weight': weight, 'direction': direction};
}

class KpiScaleStep {
  final num from;
  final num factor;
  final String label;
  const KpiScaleStep({required this.from, required this.factor, this.label = ''});

  factory KpiScaleStep.fromJson(Map<String, dynamic> j) =>
      KpiScaleStep(from: _num(j['from']) ?? 0, factor: _num(j['factor']) ?? 0, label: j['label'] as String? ?? '');

  Map<String, dynamic> toJson() => {'from': from, 'factor': factor, 'label': label};
}

class KpiSpec {
  final List<KpiField> fields;
  final List<KpiIndicator> indicators;
  final List<KpiScaleStep> scale;
  final num capPercent;

  const KpiSpec({this.fields = const [], this.indicators = const [], this.scale = const [], this.capPercent = 150});

  factory KpiSpec.fromJson(Map<String, dynamic> j) => KpiSpec(
        fields: ((j['fields'] as List?) ?? const []).map((e) => KpiField.fromJson(e as Map<String, dynamic>)).toList(),
        indicators: ((j['indicators'] as List?) ?? const []).map((e) => KpiIndicator.fromJson(e as Map<String, dynamic>)).toList(),
        scale: ((j['scale'] as List?) ?? const []).map((e) => KpiScaleStep.fromJson(e as Map<String, dynamic>)).toList(),
        capPercent: _num(j['capPercent']) ?? 150,
      );

  Map<String, dynamic> toJson() => {
        'fields': fields.map((e) => e.toJson()).toList(),
        'indicators': indicators.map((e) => e.toJson()).toList(),
        'scale': scale.map((e) => e.toJson()).toList(),
        'capPercent': capPercent,
      };
}

class KpiSet {
  final int? id;
  final String code;
  final String name;
  final String periodType;
  final List<int> calcMonths;
  final bool active;
  final bool selfEntry;
  final int version;
  final List<int> viewRoleIds;
  final List<int> writeRoleIds;
  final KpiSpec spec;
  final bool canWrite;

  const KpiSet({
    this.id,
    required this.code,
    required this.name,
    required this.periodType,
    required this.calcMonths,
    this.active = true,
    this.selfEntry = false,
    this.version = 1,
    this.viewRoleIds = const [],
    this.writeRoleIds = const [],
    required this.spec,
    this.canWrite = false,
  });

  factory KpiSet.fromJson(Map<String, dynamic> j) => KpiSet(
        id: (j['id'] as num?)?.toInt(),
        code: j['code'] as String? ?? '',
        name: j['name'] as String? ?? '',
        periodType: j['periodType'] as String? ?? 'MONTHLY',
        calcMonths: ((j['calcMonths'] as List?) ?? const []).map((e) => (e as num).toInt()).toList(),
        active: j['active'] as bool? ?? true,
        selfEntry: j['selfEntry'] as bool? ?? false,
        version: (j['version'] as num?)?.toInt() ?? 1,
        viewRoleIds: ((j['viewRoleIds'] as List?) ?? const []).map((e) => (e as num).toInt()).toList(),
        writeRoleIds: ((j['writeRoleIds'] as List?) ?? const []).map((e) => (e as num).toInt()).toList(),
        spec: KpiSpec.fromJson((j['spec'] as Map?)?.cast<String, dynamic>() ?? const {}),
        canWrite: j['canWrite'] as bool? ?? false,
      );

  Map<String, dynamic> toJson() => {
        'code': code,
        'name': name,
        'periodType': periodType,
        'calcMonths': calcMonths,
        'active': active,
        'selfEntry': selfEntry,
        'viewRoleIds': viewRoleIds,
        'writeRoleIds': writeRoleIds,
        'spec': spec.toJson(),
      };
}

class KpiFile {
  final int id;
  final String? fieldCode;
  final String fileName;
  final String contentType;
  final int size;
  const KpiFile({required this.id, this.fieldCode, required this.fileName, required this.contentType, this.size = 0});

  factory KpiFile.fromJson(Map<String, dynamic> j) => KpiFile(
        id: (j['id'] as num).toInt(),
        fieldCode: j['fieldCode'] as String?,
        fileName: j['fileName'] as String? ?? '',
        contentType: j['contentType'] as String? ?? '',
        size: (j['size'] as num?)?.toInt() ?? 0,
      );
}

class KpiEntry {
  final int id;
  final int setId;
  final int employeeId;
  final String employeeCode;
  final String employeeName;
  final DateTime entryDate;
  final Map<String, dynamic> values;
  final List<KpiFile> files;
  final bool canEdit;
  final int? createdBy;

  const KpiEntry({
    required this.id,
    required this.setId,
    required this.employeeId,
    required this.employeeCode,
    required this.employeeName,
    required this.entryDate,
    required this.values,
    this.files = const [],
    this.canEdit = false,
    this.createdBy,
  });

  factory KpiEntry.fromJson(Map<String, dynamic> j) => KpiEntry(
        id: (j['id'] as num).toInt(),
        setId: (j['setId'] as num).toInt(),
        employeeId: (j['employeeId'] as num).toInt(),
        employeeCode: j['employeeCode'] as String? ?? '',
        employeeName: j['employeeName'] as String? ?? '',
        entryDate: DateTime.parse(j['entryDate'] as String),
        values: (j['values'] as Map?)?.cast<String, dynamic>() ?? const {},
        files: ((j['files'] as List?) ?? const []).map((e) => KpiFile.fromJson(e as Map<String, dynamic>)).toList(),
        canEdit: j['canEdit'] as bool? ?? false,
        createdBy: (j['createdBy'] as num?)?.toInt(),
      );
}

class KpiAssignment {
  final int id;
  final int employeeId;
  final String employeeCode;
  final String employeeName;
  final DateTime fromDate;
  final DateTime? toDate;

  const KpiAssignment({required this.id, required this.employeeId, required this.employeeCode, required this.employeeName, required this.fromDate, this.toDate});

  factory KpiAssignment.fromJson(Map<String, dynamic> j) => KpiAssignment(
        id: (j['id'] as num).toInt(),
        employeeId: (j['employeeId'] as num).toInt(),
        employeeCode: j['employeeCode'] as String? ?? '',
        employeeName: j['employeeName'] as String? ?? '',
        fromDate: DateTime.parse(j['fromDate'] as String),
        toDate: j['toDate'] == null ? null : DateTime.parse(j['toDate'] as String),
      );
}

class KpiIndicatorResult {
  final String code;
  final String label;
  final num actual;
  final num? target;
  final num completion;
  final num weight;
  final bool missingTarget;

  const KpiIndicatorResult({
    required this.code,
    required this.label,
    required this.actual,
    this.target,
    required this.completion,
    required this.weight,
    this.missingTarget = false,
  });

  factory KpiIndicatorResult.fromJson(Map<String, dynamic> j) => KpiIndicatorResult(
        code: j['code'] as String? ?? '',
        label: j['label'] as String? ?? '',
        actual: _num(j['actual']) ?? 0,
        target: _num(j['target']),
        completion: _num(j['completion']) ?? 0,
        weight: _num(j['weight']) ?? 0,
        missingTarget: j['missingTarget'] as bool? ?? false,
      );
}

class KpiResultRow {
  final int employeeId;
  final String employeeCode;
  final String employeeName;
  final String? departmentName;
  final num score;
  final num factor;
  final String? grade;
  final List<KpiIndicatorResult> indicators;

  /// Mọi chỉ tiêu đều chưa có mục tiêu → chưa chấm được điểm.
  bool get missingTarget => indicators.isNotEmpty && indicators.every((i) => i.missingTarget);

  const KpiResultRow({
    required this.employeeId,
    required this.employeeCode,
    required this.employeeName,
    this.departmentName,
    required this.score,
    required this.factor,
    this.grade,
    required this.indicators,
  });

  factory KpiResultRow.fromJson(Map<String, dynamic> j) {
    final r = (j['result'] as Map).cast<String, dynamic>();
    return KpiResultRow(
      employeeId: (j['employeeId'] as num).toInt(),
      employeeCode: j['employeeCode'] as String? ?? '',
      employeeName: j['employeeName'] as String? ?? '',
      departmentName: j['departmentName'] as String?,
      score: _num(r['score']) ?? 0,
      factor: _num(r['factor']) ?? 0,
      grade: r['grade'] as String?,
      indicators: ((r['indicators'] as List?) ?? const []).map((e) => KpiIndicatorResult.fromJson(e as Map<String, dynamic>)).toList(),
    );
  }
}

/// Mục tiêu của một người ở một tháng tính: mã chỉ tiêu → mục tiêu.
class KpiTargetRow {
  final int employeeId;
  final Map<String, num> targets;
  const KpiTargetRow({required this.employeeId, required this.targets});

  factory KpiTargetRow.fromJson(Map<String, dynamic> j) => KpiTargetRow(
        employeeId: (j['employeeId'] as num).toInt(),
        targets: {for (final e in ((j['targets'] as Map?) ?? const {}).entries) e.key.toString(): _num(e.value) ?? 0},
      );
}

class KpiRoleOption {
  final int id;
  final String name;
  final String description;
  const KpiRoleOption({required this.id, required this.name, this.description = ''});
}

/// Kết quả của mọi người ở một tháng tính + khoảng ngày KPI (null nếu tháng đó không phải tháng tính).
class KpiResultPage {
  final DateTime? from;
  final DateTime? to;
  final List<KpiResultRow> rows;
  final int total, high, mid, low, noTarget;
  const KpiResultPage({this.from, this.to, this.rows = const [], this.total = 0, this.high = 0, this.mid = 0, this.low = 0, this.noTarget = 0});

  factory KpiResultPage.fromJson(Map<String, dynamic> j) => KpiResultPage(
        from: j['from'] == null ? null : DateTime.parse(j['from'] as String),
        to: j['to'] == null ? null : DateTime.parse(j['to'] as String),
        rows: ((j['rows'] as List?) ?? const []).map((e) => KpiResultRow.fromJson(e as Map<String, dynamic>)).toList(),
        total: (j['total'] as num?)?.toInt() ?? 0,
        high: (j['high'] as num?)?.toInt() ?? 0,
        mid: (j['mid'] as num?)?.toInt() ?? 0,
        low: (j['low'] as num?)?.toInt() ?? 0,
        noTarget: (j['noTarget'] as num?)?.toInt() ?? 0,
      );
}
