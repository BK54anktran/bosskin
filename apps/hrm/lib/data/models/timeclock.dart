/// Cách đọc dữ liệu máy chấm công loại chung / kéo (V60). [format]: JSON | CSV | QUERY.
class TimeclockMapping {
  String format;
  String? recordsPath;
  String codeField;
  String timeField;
  String? dateField;
  String? delimiter;
  bool hasHeader;
  String timeFormat;
  String timeZone;

  /// Chỉ với format TEXT: KEYVALUE (cặp khoá=giá trị) | FIXED (cột cố định a-b).
  String? textLayout;

  TimeclockMapping({
    this.format = 'JSON',
    this.recordsPath,
    this.codeField = '',
    this.timeField = '',
    this.dateField,
    this.delimiter,
    this.hasHeader = true,
    this.timeFormat = 'ISO',
    this.timeZone = 'COMPANY',
    this.textLayout,
  });

  factory TimeclockMapping.fromJson(Map<String, dynamic> m) => TimeclockMapping(
        format: m['format'] as String? ?? 'JSON',
        recordsPath: m['recordsPath'] as String?,
        codeField: m['codeField'] as String? ?? '',
        timeField: m['timeField'] as String? ?? '',
        dateField: m['dateField'] as String?,
        delimiter: m['delimiter'] as String?,
        hasHeader: m['hasHeader'] as bool? ?? true,
        timeFormat: m['timeFormat'] as String? ?? 'ISO',
        timeZone: m['timeZone'] as String? ?? 'COMPANY',
        textLayout: m['textLayout'] as String?,
      );

  static String? _blank(String? v) => v == null || v.trim().isEmpty ? null : v.trim();

  Map<String, dynamic> toJson() => {
        'format': format,
        'recordsPath': _blank(recordsPath),
        'codeField': codeField.trim(),
        'timeField': timeField.trim(),
        'dateField': _blank(dateField),
        'delimiter': format == 'CSV' ? (_blank(delimiter) ?? ',') : (format == 'TEXT' && (textLayout ?? 'KEYVALUE') == 'KEYVALUE' ? (_blank(delimiter) ?? 'WS') : null),
        'textLayout': format == 'TEXT' ? (textLayout ?? 'KEYVALUE') : null,
        'hasHeader': hasHeader,
        'timeFormat': _blank(timeFormat) ?? 'ISO',
        'timeZone': _blank(timeZone) ?? 'COMPANY',
      };
}

/// Cách server gọi vào máy (V61). [password] chỉ gửi đi, không bao giờ nhận về.
class TimeclockPull {
  String url;
  String method;
  Map<String, String> headers;
  /// Tham số URL tuỳ chỉnh (nối sau địa chỉ lúc gọi).
  Map<String, String> queryParams;
  /// Tên header / tham số đang được bảo vệ (biểu tượng khoá): máy chủ không trả giá trị, chỉ trả dấu che; null = chưa từng chọn.
  List<String>? lockedHeaders;
  List<String>? lockedParams;
  String? body;
  String authType;
  String? username;
  String? password;
  int intervalSeconds;
  int windowMinutes;
  String? loginUrl;
  String loginMethod;
  String? loginBody;
  String? tokenPath;
  String? tokenHeader;
  int? pageSize;
  int? maxPages;

  /// Hạn một yêu cầu (giây, 5–120) và số lần thử lại tức thì khi lỗi tạm thời (0–3); null = giữ giá trị đã lưu / mặc định.
  int? timeoutSeconds;
  int? maxRetries;
  String? placeholderFormat;
  String? placeholderZone;

  TimeclockPull({
    this.url = '',
    this.method = 'GET',
    Map<String, String>? headers,
    Map<String, String>? queryParams,
    this.lockedHeaders,
    this.lockedParams,
    this.body,
    this.authType = 'NONE',
    this.username,
    this.password,
    this.intervalSeconds = 300,
    this.windowMinutes = 1440,
    this.loginUrl,
    this.loginMethod = 'POST',
    this.loginBody,
    this.tokenPath,
    this.tokenHeader,
    this.pageSize,
    this.maxPages,
    this.timeoutSeconds,
    this.maxRetries,
    this.placeholderFormat,
    this.placeholderZone,
  })  : headers = headers ?? {},
        queryParams = queryParams ?? {};

  factory TimeclockPull.fromJson(Map<String, dynamic> m) => TimeclockPull(
        url: m['url'] as String? ?? '',
        method: m['method'] as String? ?? 'GET',
        headers: ((m['headers'] as Map?) ?? {}).map((k, v) => MapEntry(k as String, v as String)),
        queryParams: ((m['queryParams'] as Map?) ?? {}).map((k, v) => MapEntry(k as String, v as String)),
        lockedHeaders: (m['lockedHeaders'] as List?)?.map((e) => e as String).toList(),
        lockedParams: (m['lockedParams'] as List?)?.map((e) => e as String).toList(),
        body: m['body'] as String?,
        authType: m['authType'] as String? ?? 'NONE',
        username: m['username'] as String?,
        intervalSeconds: (m['intervalSeconds'] as num?)?.toInt() ?? 300,
        windowMinutes: (m['windowMinutes'] as num?)?.toInt() ?? 1440,
        loginUrl: m['loginUrl'] as String?,
        loginMethod: m['loginMethod'] as String? ?? 'POST',
        loginBody: m['loginBody'] as String?,
        tokenPath: m['tokenPath'] as String?,
        tokenHeader: m['tokenHeader'] as String?,
        pageSize: (m['pageSize'] as num?)?.toInt(),
        maxPages: (m['maxPages'] as num?)?.toInt(),
        timeoutSeconds: (m['timeoutSeconds'] as num?)?.toInt(),
        maxRetries: (m['maxRetries'] as num?)?.toInt(),
        placeholderFormat: m['placeholderFormat'] as String?,
        placeholderZone: m['placeholderZone'] as String?,
      );

  static String? _blank(String? v) => v == null || v.trim().isEmpty ? null : v.trim();

  Map<String, dynamic> toJson() => {
        'url': url.trim(),
        'method': method,
        'headers': headers,
        'queryParams': queryParams,
        if (lockedHeaders != null) 'lockedHeaders': lockedHeaders,
        if (lockedParams != null) 'lockedParams': lockedParams,
        'body': _blank(body),
        'authType': authType,
        'username': _blank(username),
        if (_blank(password) != null) 'password': password,
        'intervalSeconds': intervalSeconds,
        'windowMinutes': windowMinutes,
        'loginUrl': _blank(loginUrl),
        'loginMethod': loginMethod,
        'loginBody': _blank(loginBody),
        'tokenPath': _blank(loginUrl) == null ? null : _blank(tokenPath),
        'tokenHeader': _blank(loginUrl) == null ? null : _blank(tokenHeader),
        'pageSize': pageSize,
        'maxPages': pageSize == null ? null : (maxPages ?? 10),
        if (timeoutSeconds != null) 'timeoutSeconds': timeoutSeconds,
        if (maxRetries != null) 'maxRetries': maxRetries,
        'placeholderFormat': _blank(placeholderFormat),
        'placeholderZone': _blank(placeholderZone),
      };
}

/// Máy chấm công của công ty. [vendor]: ZK_ADMS (máy ZKTeco đẩy lên) | GENERIC (máy / phần mềm đẩy qua HTTP) | HTTP_PULL (server gọi vào máy).
/// [status]: DISABLED | NEVER | ONLINE | OFFLINE | ERROR.
class TimeclockDevice {
  final int id;
  final String vendor;
  final String? serialNo;
  final String name;
  final bool active;
  final DateTime acceptFrom;
  final DateTime? lastSeenAt;
  final DateTime? lastPunchAt;
  final String status;
  final TimeclockMapping? mapping;
  final TimeclockPull? pull;
  final bool hasToken;
  final bool pullHasSecret;
  final DateTime? pullLastAt;
  final String? pullLastError;
  final DateTime? lastSyncOkAt;
  final DateTime? lastErrorAt;

  /// Số lần đồng bộ lỗi liên tiếp (0 = lần gần nhất thành công).
  final int consecutiveFailures;

  /// Cấu hình riêng của ZK_TCP / WEBSOCKET / MQTT (không có bí mật) và tên các bí mật đã lưu.
  final Map<String, dynamic>? driverConfig;
  final List<String> secretsSet;

  /// Chỉ có ngay sau khi tạo máy / tạo lại mã; lần khác là null.
  final String? ingestToken;

  const TimeclockDevice({
    required this.id,
    required this.vendor,
    this.serialNo,
    required this.name,
    required this.active,
    required this.acceptFrom,
    this.lastSeenAt,
    this.lastPunchAt,
    this.status = 'NEVER',
    this.mapping,
    this.pull,
    this.hasToken = false,
    this.pullHasSecret = false,
    this.pullLastAt,
    this.pullLastError,
    this.lastSyncOkAt,
    this.lastErrorAt,
    this.consecutiveFailures = 0,
    this.driverConfig,
    this.secretsSet = const [],
    this.ingestToken,
  });

  static const driverVendors = {'ZK_TCP', 'SOCKET', 'WEBSOCKET', 'MQTT'};

  /// Loại máy dùng driver kết nối riêng (không phải HTTP / máy đẩy lên).
  bool get isDriver => driverVendors.contains(vendor);
  bool get isPull => vendor == 'HTTP_PULL';
  bool get isGeneric => vendor == 'GENERIC';

  static DateTime? _dt(dynamic v) => v == null ? null : DateTime.parse(v as String);

  factory TimeclockDevice.fromJson(Map<String, dynamic> m) => TimeclockDevice(
        id: (m['id'] as num).toInt(),
        vendor: m['vendor'] as String? ?? 'ZK_ADMS',
        serialNo: m['serialNo'] as String?,
        name: m['name'] as String,
        active: m['active'] as bool? ?? true,
        acceptFrom: DateTime.parse(m['acceptFrom'] as String),
        lastSeenAt: _dt(m['lastSeenAt']),
        lastPunchAt: _dt(m['lastPunchAt']),
        status: m['status'] as String? ?? 'NEVER',
        mapping: m['mapping'] == null ? null : TimeclockMapping.fromJson(m['mapping'] as Map<String, dynamic>),
        pull: m['pull'] == null ? null : TimeclockPull.fromJson(m['pull'] as Map<String, dynamic>),
        hasToken: m['hasToken'] as bool? ?? false,
        pullHasSecret: m['pullHasSecret'] as bool? ?? false,
        pullLastAt: _dt(m['pullLastAt']),
        pullLastError: m['pullLastError'] as String?,
        lastSyncOkAt: _dt(m['lastSyncOkAt']),
        lastErrorAt: _dt(m['lastErrorAt']),
        consecutiveFailures: (m['consecutiveFailures'] as num?)?.toInt() ?? 0,
        driverConfig: m['driverConfig'] == null ? null : Map<String, dynamic>.from(m['driverConfig'] as Map),
        secretsSet: ((m['secretsSet'] as List?) ?? const []).map((e) => e as String).toList(),
        ingestToken: m['ingestToken'] as String?,
      );
}

/// Một trường người dùng nhập cho mẫu cấu hình. [type]: TEXT | PASSWORD | SELECT.
class TimeclockTemplateField {
  final String key;
  final String type;
  final bool required;
  final String? defaultValue;
  final List<String> options;
  const TimeclockTemplateField({required this.key, required this.type, required this.required, this.defaultValue, this.options = const []});

  factory TimeclockTemplateField.fromJson(Map<String, dynamic> m) => TimeclockTemplateField(
        key: m['key'] as String,
        type: m['type'] as String,
        required: m['required'] as bool? ?? false,
        defaultValue: m['defaultValue'] as String?,
        options: ((m['options'] as List?) ?? []).cast<String>(),
      );
}

/// Mẫu cấu hình theo hãng. [mode]: PUSH (máy đẩy lên) | PULL (server gọi vào máy).
class TimeclockTemplate {
  final String id;
  final String mode;
  final String vendor;
  final List<TimeclockTemplateField> fields;
  final TimeclockMapping? mapping;
  final TimeclockPull? pull;
  const TimeclockTemplate({required this.id, required this.mode, required this.vendor, required this.fields, this.mapping, this.pull});

  factory TimeclockTemplate.fromJson(Map<String, dynamic> m) => TimeclockTemplate(
        id: m['id'] as String,
        mode: m['mode'] as String,
        vendor: m['vendor'] as String,
        fields: ((m['fields'] as List?) ?? []).map((e) => TimeclockTemplateField.fromJson(e as Map<String, dynamic>)).toList(),
        mapping: m['mapping'] == null ? null : TimeclockMapping.fromJson(m['mapping'] as Map<String, dynamic>),
        pull: m['pull'] == null ? null : TimeclockPull.fromJson(m['pull'] as Map<String, dynamic>),
      );
}

/// Một dòng của ô "Thử cấu hình". [error] là mã `error.timeclock.row_*`; null = đọc được.
class TimeclockParsedRow {
  final int line;
  final String? code;
  final DateTime? at;
  final String? error;
  const TimeclockParsedRow({required this.line, this.code, this.at, this.error});

  factory TimeclockParsedRow.fromJson(Map<String, dynamic> m) => TimeclockParsedRow(
        line: (m['line'] as num).toInt(),
        code: m['code'] as String?,
        at: m['at'] == null ? null : DateTime.parse(m['at'] as String),
        error: m['error'] as String?,
      );
}

class TimeclockMappingTest {
  final int total;
  final int valid;
  final List<TimeclockParsedRow> rows;
  const TimeclockMappingTest(this.total, this.valid, this.rows);

  factory TimeclockMappingTest.fromJson(Map<String, dynamic> m) => TimeclockMappingTest(
        (m['total'] as num).toInt(),
        (m['valid'] as num).toInt(),
        ((m['rows'] as List?) ?? []).map((e) => TimeclockParsedRow.fromJson(e as Map<String, dynamic>)).toList(),
      );
}

/// Một lượt quẹt từ máy. [status]: APPLIED | DUPLICATE | UNMAPPED | REJECTED; [reason] là mã lỗi `error.timeclock.*`.
class TimeclockPunch {
  final int id;
  final int deviceId;
  final String deviceName;
  final String code;
  final DateTime punchedAt;
  final int? employeeId;
  final String? employeeCode;
  final String? employeeName;
  final String status;
  final String? reason;

  const TimeclockPunch({
    required this.id,
    required this.deviceId,
    required this.deviceName,
    required this.code,
    required this.punchedAt,
    this.employeeId,
    this.employeeCode,
    this.employeeName,
    required this.status,
    this.reason,
  });

  static const statuses = ['APPLIED', 'DUPLICATE', 'UNMAPPED', 'REJECTED'];

  factory TimeclockPunch.fromJson(Map<String, dynamic> m) => TimeclockPunch(
        id: (m['id'] as num).toInt(),
        deviceId: (m['deviceId'] as num).toInt(),
        deviceName: m['deviceName'] as String? ?? '',
        code: m['code'] as String,
        punchedAt: DateTime.parse(m['punchedAt'] as String),
        employeeId: (m['employeeId'] as num?)?.toInt(),
        employeeCode: m['employeeCode'] as String?,
        employeeName: m['employeeName'] as String?,
        status: m['status'] as String,
        reason: m['reason'] as String?,
      );
}

class TimeclockPunchPage {
  final List<TimeclockPunch> items;
  final int total;
  const TimeclockPunchPage(this.items, this.total);
}

/// Mã trên máy chưa gán cho nhân viên nào.
class TimeclockUnmapped {
  final String code;
  final int punchCount;
  final DateTime lastPunchAt;
  const TimeclockUnmapped({required this.code, required this.punchCount, required this.lastPunchAt});

  factory TimeclockUnmapped.fromJson(Map<String, dynamic> m) => TimeclockUnmapped(
        code: m['code'] as String,
        punchCount: (m['punchCount'] as num).toInt(),
        lastPunchAt: DateTime.parse(m['lastPunchAt'] as String),
      );
}

/// Kết quả xử lý lại: số lượt theo trạng thái mới.
class TimeclockReprocessResult {
  final int applied;
  final int duplicate;
  final int unmapped;
  final int rejected;
  const TimeclockReprocessResult({this.applied = 0, this.duplicate = 0, this.unmapped = 0, this.rejected = 0});

  factory TimeclockReprocessResult.fromJson(Map<String, dynamic> m) => TimeclockReprocessResult(
        applied: (m['applied'] as num?)?.toInt() ?? 0,
        duplicate: (m['duplicate'] as num?)?.toInt() ?? 0,
        unmapped: (m['unmapped'] as num?)?.toInt() ?? 0,
        rejected: (m['rejected'] as num?)?.toInt() ?? 0,
      );
}

/// Kết quả nhận dữ liệu (gọi thử vào máy): số lượt theo trạng thái.
class TimeclockIngestResult {
  final int received;
  final int applied;
  final int duplicate;
  final int unmapped;
  final int rejected;
  final int existing;
  final int invalid;
  const TimeclockIngestResult(
      {this.received = 0, this.applied = 0, this.duplicate = 0, this.unmapped = 0, this.rejected = 0, this.existing = 0, this.invalid = 0});

  factory TimeclockIngestResult.fromJson(Map<String, dynamic> m) => TimeclockIngestResult(
        received: (m['received'] as num?)?.toInt() ?? 0,
        applied: (m['applied'] as num?)?.toInt() ?? 0,
        duplicate: (m['duplicate'] as num?)?.toInt() ?? 0,
        unmapped: (m['unmapped'] as num?)?.toInt() ?? 0,
        rejected: (m['rejected'] as num?)?.toInt() ?? 0,
        existing: (m['existing'] as num?)?.toInt() ?? 0,
        invalid: (m['invalid'] as num?)?.toInt() ?? 0,
      );
}

/// Kết quả "Thử kết nối": không ghi gì. [rows] đã che mã nhân viên.
class TimeclockConnectionTest {
  final bool ok;
  final String? error;
  final int total;
  final String? note;
  final List<TimeclockParsedRow> rows;
  const TimeclockConnectionTest({required this.ok, this.error, this.total = 0, this.note, this.rows = const []});

  factory TimeclockConnectionTest.fromJson(Map<String, dynamic> m) => TimeclockConnectionTest(
        ok: m['ok'] as bool? ?? false,
        error: m['error'] as String?,
        total: (m['total'] as num?)?.toInt() ?? 0,
        note: m['note'] as String?,
        rows: ((m['rows'] as List?) ?? const [])
            .map((e) => TimeclockParsedRow(
                  line: 0,
                  code: (e as Map)['code'] as String?,
                  at: e['at'] == null ? null : DateTime.parse(e['at'] as String),
                ))
            .toList(),
      );
}

/// Một dòng nhật ký đồng bộ của máy (V63). [kind]: POLL | STREAM; [runBy]: AUTO | MANUAL.
class TimeclockSyncLog {
  final DateTime at;
  final String kind;
  final String runBy;
  final bool ok;
  final String? errorCode;
  final String? note;
  final int received;
  final int applied;
  final int duplicate;
  final int unmapped;
  final int rejected;
  final int existing;
  final int invalid;
  final int durationMs;
  const TimeclockSyncLog({
    required this.at,
    required this.kind,
    required this.runBy,
    required this.ok,
    this.errorCode,
    this.note,
    this.received = 0,
    this.applied = 0,
    this.duplicate = 0,
    this.unmapped = 0,
    this.rejected = 0,
    this.existing = 0,
    this.invalid = 0,
    this.durationMs = 0,
  });

  static int _i(dynamic v) => (v as num?)?.toInt() ?? 0;

  factory TimeclockSyncLog.fromJson(Map<String, dynamic> m) => TimeclockSyncLog(
        at: DateTime.parse(m['at'] as String),
        kind: m['kind'] as String? ?? 'POLL',
        runBy: m['runBy'] as String? ?? 'AUTO',
        ok: m['ok'] as bool? ?? false,
        errorCode: m['errorCode'] as String?,
        note: m['note'] as String?,
        received: _i(m['received']),
        applied: _i(m['applied']),
        duplicate: _i(m['duplicate']),
        unmapped: _i(m['unmapped']),
        rejected: _i(m['rejected']),
        existing: _i(m['existing']),
        invalid: _i(m['invalid']),
        durationMs: _i(m['durationMs']),
      );
}

class TimeclockSyncLogPage {
  final List<TimeclockSyncLog> items;
  final int total;
  const TimeclockSyncLogPage(this.items, this.total);
}
