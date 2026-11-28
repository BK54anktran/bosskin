import 'dart:typed_data';

import 'package:dio/dio.dart';

import '../models/attendance.dart';
import '../models/employee_document.dart' show DocumentLink;
import '../models/punch_note.dart';
import '../models/employee.dart';
import '../models/attendance_period.dart';
export '../models/attendance_period.dart';
export '../models/attendance.dart' show DayViewRow, TimesheetRow;
import 'package:bosskin_core/data/services/api_service.dart';

class AttendanceRepository {
  final _api = ApiService.instance;

  Future<List<Attendance>> getByMonth({
    required int year,
    required int month,
    int? employeeId,
    int? departmentId,
  }) async {
    return _api.get(
      '/attendances',
      (data) => (data['content'] as List)
          .map((e) => Attendance.fromJson(e as Map<String, dynamic>))
          .toList(),
      queryParams: {
        'year': year,
        'month': month,
        if (employeeId != null) 'employeeId': employeeId,
        if (departmentId != null) 'departmentId': departmentId,
      },
    );
  }

  Future<AttendanceSummary> getSummary({
    required int employeeId,
    required int year,
    required int month,
  }) async {
    return _api.get(
      '/attendances/summary',
      (data) => AttendanceSummary.fromJson(data as Map<String, dynamic>),
      queryParams: {'employeeId': employeeId, 'year': year, 'month': month},
    );
  }

  Future<Attendance> checkIn(int employeeId) async {
    return _api.post(
      '/attendances/check-in',
      (data) => Attendance.fromJson(data as Map<String, dynamic>),
      {'employeeId': employeeId},
    );
  }

  Future<List<TimesheetRow>> getTimesheet({
    required int employeeId,
    required int year,
    required int month,
  }) async {
    return _api.get(
      '/attendances/timesheet',
      (data) => (data as List)
          .map((e) => TimesheetRow.fromJson(e as Map<String, dynamic>))
          .toList(),
      queryParams: {'employeeId': employeeId, 'year': year, 'month': month},
    );
  }

  Future<List<TimesheetRow>> getTimesheetRange({
    required int employeeId,
    required String from,
    required String to,
  }) async {
    return _api.get(
      '/attendances/timesheet-range',
      (data) => (data as List)
          .map((e) => TimesheetRow.fromJson(e as Map<String, dynamic>))
          .toList(),
      queryParams: {'employeeId': employeeId, 'from': from, 'to': to},
    );
  }

  /// Danh sách ghi chú lúc chấm (tab "Ghi chú"): lọc khoảng ngày + tên / mã nhân viên, phân trang theo dòng công.
  Future<({List<PunchNote> rows, int total})> getPunchNotes({
    required DateTime from,
    required DateTime to,
    String? keyword,
    String? status,
    int page = 0,
    int size = 50,
  }) async {
    return _api.get(
      '/attendances/notes',
      (data) => (
        rows: (data['content'] as List).map((e) => PunchNote.fromJson(e as Map<String, dynamic>)).toList(),
        total: (data['totalElements'] as num).toInt(),
      ),
      queryParams: {
        'from': from.toIso8601String().split('T').first,
        'to': to.toIso8601String().split('T').first,
        if (keyword != null && keyword.trim().isNotEmpty) 'keyword': keyword.trim(),
        if (status != null && status != 'ALL') 'status': status,
        'page': page,
        'size': size,
      },
    );
  }

  /// V101: đánh dấu một ghi chú chấm công là đã xử lý (kèm ghi chú xử lý, có thể để trống).
  Future<void> handleNote(int attendanceId, {required bool isCheckIn, String? note}) => _api.post(
        '/attendances/$attendanceId/notes/${isCheckIn ? 'CHECK_IN' : 'CHECK_OUT'}/handle',
        (_) {},
        {if (note != null && note.trim().isNotEmpty) 'note': note.trim()},
      );

  /// V101: bỏ đánh dấu đã xử lý.
  Future<void> unhandleNote(int attendanceId, {required bool isCheckIn}) =>
      _api.delete('/attendances/$attendanceId/notes/${isCheckIn ? 'CHECK_IN' : 'CHECK_OUT'}/handle');

  Future<List<DayViewRow>> getDayView({
    required DateTime date,
    int? departmentId,
  }) async {
    return _api.get(
      '/attendances/day-view',
      (data) => (data as List)
          .map((e) => DayViewRow.fromJson(e as Map<String, dynamic>))
          .toList(),
      queryParams: {
        'date': date.toIso8601String().split('T').first,
        if (departmentId != null) 'departmentId': departmentId,
      },
    );
  }

  Future<Attendance> checkOut(int employeeId) async {
    return _api.post(
      '/attendances/check-out',
      (data) => Attendance.fromJson(data as Map<String, dynamic>),
      {'employeeId': employeeId},
    );
  }

  /// Nhân viên để chọn ở bảng công — theo phạm vi quyền xem chấm công, không cần quyền xem nhân viên.
  Future<List<Employee>> getPickerEmployees() async {
    return _api.get(
      '/attendances/employees',
      (data) => (data as List).map((e) => Employee.fromJson(e as Map<String, dynamic>)).toList(),
    );
  }

  Future<SelfTodayAttendance> getSelfToday({DateTime? date}) async {
    return _api.get(
      '/attendances/self/today',
      (data) => SelfTodayAttendance.fromJson(data as Map<String, dynamic>),
      queryParams: {
        if (date != null) 'date': date.toIso8601String().split('T').first,
      },
    );
  }

  /// Tên địa điểm đã lưu mà vị trí này nằm trong bán kính (null = không rơi vào địa điểm nào).
  Future<String?> getSelfPlaceName(double latitude, double longitude) async {
    return _api.get(
      '/attendances/self/place',
      (data) => (data as Map<String, dynamic>)['name'] as String?,
      queryParams: {'latitude': latitude, 'longitude': longitude},
    );
  }

  /// IP mạng của máy đang dùng (điền nhanh danh sách IP được phép).
  Future<String?> getMyIp() async {
    return _api.get(
      '/attendances/my-ip',
      (data) => (data as Map<String, dynamic>)['ip'] as String?,
    );
  }

  Future<List<Attendance>> getSelfHistory({
    required int year,
    required int month,
  }) async {
    return _api.get(
      '/attendances/self/history',
      (data) => (data as List)
          .map((e) => Attendance.fromJson(e as Map<String, dynamic>))
          .toList(),
      queryParams: {'year': year, 'month': month},
    );
  }

  Future<SelfTodayAttendance> selfCheckIn({double? lat, double? lng, bool? isMocked, double? accuracy, String? note, List<double>? faceEmbedding, String? faceModelVersion, String? facePhoto}) async {
    return _api.post(
      '/attendances/self/check-in',
      (data) => SelfTodayAttendance.fromJson(data as Map<String, dynamic>),
      {
        if (lat != null) 'latitude': lat,
        if (lng != null) 'longitude': lng,
        if (isMocked != null) 'isMocked': isMocked,
        if (accuracy != null) 'accuracy': accuracy,
        if (note != null && note.trim().isNotEmpty) 'note': note.trim(),
        if (faceEmbedding != null) 'faceEmbedding': faceEmbedding,
        if (faceModelVersion != null) 'faceModelVersion': faceModelVersion,
        if (facePhoto != null) 'facePhoto': facePhoto,
      },
    );
  }

  Future<SelfTodayAttendance> selfCheckOut({double? lat, double? lng, bool? isMocked, double? accuracy, String? note, List<double>? faceEmbedding, String? faceModelVersion, String? facePhoto}) async {
    return _api.post(
      '/attendances/self/check-out',
      (data) => SelfTodayAttendance.fromJson(data as Map<String, dynamic>),
      {
        if (lat != null) 'latitude': lat,
        if (lng != null) 'longitude': lng,
        if (isMocked != null) 'isMocked': isMocked,
        if (accuracy != null) 'accuracy': accuracy,
        if (note != null && note.trim().isNotEmpty) 'note': note.trim(),
        if (faceEmbedding != null) 'faceEmbedding': faceEmbedding,
        if (faceModelVersion != null) 'faceModelVersion': faceModelVersion,
        if (facePhoto != null) 'facePhoto': facePhoto,
      },
    );
  }

  Future<SelfTodayAttendance> updateSelfAttendanceSetting(bool enabled) async {
    return _api.patch(
      '/attendances/self/setting',
      (data) => SelfTodayAttendance.fromJson(data as Map<String, dynamic>),
      {'enabled': enabled},
    );
  }

  /// Đơn chấm công phân trang phía server (F9). status: 'PENDING' | 'RESOLVED' | null.
  Future<({List<AttendanceChangeRequest> items, int total})> searchRequests({
    String? status,
    String? type,
    int? departmentId,
    DateTime? from,
    DateTime? to,
    String? q,
    int page = 0,
    int size = 20,
  }) {
    String d(DateTime x) =>
        '${x.year.toString().padLeft(4, '0')}-${x.month.toString().padLeft(2, '0')}-${x.day.toString().padLeft(2, '0')}';
    return _api.get(
      '/attendance-requests/page',
      (data) => (
        items: (data['content'] as List)
            .map((e) => AttendanceChangeRequest.fromJson(e as Map<String, dynamic>))
            .toList(),
        total: (data['totalElements'] as num?)?.toInt() ?? 0,
      ),
      queryParams: {
        'page': page,
        'size': size,
        if (status != null) 'status': status,
        if (type != null) 'type': type,
        if (departmentId != null) 'departmentId': departmentId,
        if (from != null) 'from': d(from),
        if (to != null) 'to': d(to),
        if (q != null && q.isNotEmpty) 'q': q,
      },
    );
  }

  Future<List<AttendanceChangeRequest>> getRequests({
    String? status,
    String? type,
    int? departmentId,
  }) async {
    return _api.get(
      '/attendance-requests',
      (data) => (data as List)
          .map((e) =>
              AttendanceChangeRequest.fromJson(e as Map<String, dynamic>))
          .toList(),
      queryParams: {
        if (status != null) 'status': status,
        if (type != null) 'type': type,
        if (departmentId != null) 'departmentId': departmentId,
      },
    );
  }

  Future<List<AttendanceChangeRequest>> createRequest({
    required DateTime date,
    required String type,
    int? shiftAssignmentId,
    String? requestedCheckIn,
    String? requestedCheckOut,
    int? requestedOvertimeMinutes,
    String? requestedOvertimeScope,
    String? requestedOvertimePeriod,
    String? requestedOvertimeFrom,
    String? requestedOvertimeTo,
    String? note,
  }) async {
    return _api.post(
      '/attendance-requests',
      (data) => (data as List)
          .map((e) => AttendanceChangeRequest.fromJson(e as Map<String, dynamic>))
          .toList(),
      {
        'requestDate': date.toIso8601String().split('T').first,
        if (type != 'CHECK_IN_OUT') 'requestType': type,
        if (shiftAssignmentId != null) 'shiftAssignmentId': shiftAssignmentId,
        if (requestedCheckIn != null) 'requestedCheckIn': requestedCheckIn,
        if (requestedCheckOut != null) 'requestedCheckOut': requestedCheckOut,
        if (requestedOvertimeMinutes != null)
          'requestedOvertimeMinutes': requestedOvertimeMinutes,
        if (requestedOvertimeScope != null)
          'requestedOvertimeScope': requestedOvertimeScope,
        if (requestedOvertimePeriod != null)
          'requestedOvertimePeriod': requestedOvertimePeriod,
        if (requestedOvertimeFrom != null) 'requestedOvertimeFrom': requestedOvertimeFrom,
        if (requestedOvertimeTo != null) 'requestedOvertimeTo': requestedOvertimeTo,
        if (note != null && note.isNotEmpty) 'note': note,
      },
    );
  }

  Future<void> approveAttendance(
    int? attendanceId, {
    int? employeeId,
    DateTime? date,
    int? shiftAssignmentId,
  }) async {
    await _api.dio.post(
      '/attendances/approve',
      data: {
        if (attendanceId != null) 'attendanceId': attendanceId,
        if (employeeId != null) 'employeeId': employeeId,
        if (date != null) 'date': '${date.year}-${date.month.toString().padLeft(2, '0')}-${date.day.toString().padLeft(2, '0')}',
        if (shiftAssignmentId != null) 'shiftAssignmentId': shiftAssignmentId,
      },
    );
  }

  /// Duyệt hàng loạt cả phòng (null = mọi phòng trong phạm vi) cho khoảng ngày; trả số liệu + lỗi từng dòng.
  Future<Map<String, dynamic>> approveBulk({required DateTime from, required DateTime to, int? departmentId}) async {
    String d(DateTime x) => '${x.year}-${x.month.toString().padLeft(2, '0')}-${x.day.toString().padLeft(2, '0')}';
    final res = await _api.dio.post('/attendances/approve-bulk', data: {
      'from': d(from),
      'to': d(to),
      if (departmentId != null) 'departmentId': departmentId,
    });
    return Map<String, dynamic>.from(res.data as Map);
  }

  Future<void> unapproveAttendance(int attendanceId) async {
    await _api.dio.post(
      '/attendances/unapprove',
      data: {'attendanceId': attendanceId},
    );
  }

  Future<void> deleteAttendance(int attendanceId) async {
    await _api.dio.delete('/attendances/$attendanceId');
  }

  Future<AttendanceChangeRequest> approveRequest(int id,
      {String? adminNote}) async {
    return _api.put(
      '/attendance-requests/$id/approve',
      (data) => AttendanceChangeRequest.fromJson(data as Map<String, dynamic>),
      {'adminNote': adminNote},
    );
  }

  Future<AttendanceChangeRequest> rejectRequest(int id,
      {String? adminNote}) async {
    return _api.put(
      '/attendance-requests/$id/reject',
      (data) => AttendanceChangeRequest.fromJson(data as Map<String, dynamic>),
      {'adminNote': adminNote},
    );
  }

  Future<AttendanceChangeRequest> cancelRequest(int id) async {
    return _api.put(
      '/attendance-requests/$id/cancel',
      (data) => AttendanceChangeRequest.fromJson(data as Map<String, dynamic>),
      {},
    );
  }

  Future<AttendanceChangeRequest> setRequestApplied(int id, bool applied) async {
    return _api.put(
      '/attendance-requests/$id/applied',
      (data) => AttendanceChangeRequest.fromJson(data as Map<String, dynamic>),
      {'applied': applied},
    );
  }

  /// V120: đánh dấu có mặt (không ca, không giờ); cần công tắc công ty.
  Future<void> markPresent(int employeeId, DateTime date) async {
    await _api.dio.post('/attendances/mark-present', data: {
      'employeeId': employeeId,
      'date': '${date.year}-${date.month.toString().padLeft(2, '0')}-${date.day.toString().padLeft(2, '0')}',
    });
  }

  Future<int> ensureAttendance(int employeeId, DateTime date) async {
    final res = await _api.dio.post('/attendances/override', data: {
      'employeeId': employeeId,
      'date': '${date.year}-${date.month.toString().padLeft(2, '0')}-${date.day.toString().padLeft(2, '0')}',
    });
    return (res.data['attendanceId'] as num).toInt();
  }

  Future<void> saveOverride(int attendanceId, {
    String? checkIn,
    String? checkOut,
    int? breakMinutes,
    int? otDayMinutes,
    int? otNightMinutes,
    String? note,
  }) async {
    await _api.dio.patch('/attendances/$attendanceId/override', data: {
      'overrideCheckIn': checkIn,
      'overrideCheckOut': checkOut,
      'overrideBreakMinutes': breakMinutes,
      'overrideOtDayMinutes': otDayMinutes,
      'overrideOtNightMinutes': otNightMinutes,
      'overrideNote': note,
    });
  }

  Future<({Uint8List bytes, String filename})> exportTimesheetExcel({
    required int employeeId,
    required String from,
    required String to,
  }) async {
    final res = await _api.dio.get<List<int>>(
      '/attendances/export-timesheet',
      queryParameters: {'employeeId': employeeId, 'from': from, 'to': to},
      options: Options(responseType: ResponseType.bytes),
    );
    final disposition = res.headers.value('content-disposition') ?? '';
    final match = RegExp(r'filename="([^"]+)"').firstMatch(disposition);
    final filename = match?.group(1) ?? 'cham_cong_$from-$to.xlsx';
    return (bytes: Uint8List.fromList(res.data ?? const <int>[]), filename: filename);
  }

  /// Link tải bảng công PDF của một nhân viên trong khoảng ngày (PDF được đệm ở kho tệp).
  Future<DocumentLink> timesheetPdfLink({required int employeeId, required String from, required String to}) async {
    final r = await _api.dio.get('/attendances/timesheet-pdf-link', queryParameters: {'employeeId': employeeId, 'from': from, 'to': to});
    return DocumentLink.fromJson(Map<String, dynamic>.from(r.data as Map));
  }

  Future<({Uint8List bytes, String filename})> exportDayView({
    required String date,
    int? departmentId,
  }) async {
    final res = await _api.dio.get<List<int>>(
      '/attendances/export-day-view',
      queryParameters: {
        'date': date,
        if (departmentId != null) 'departmentId': departmentId,
      },
      options: Options(responseType: ResponseType.bytes),
    );
    final disposition = res.headers.value('content-disposition') ?? '';
    final match = RegExp(r'filename="([^"]+)"').firstMatch(disposition);
    final filename = match?.group(1) ?? 'cham_cong_ngay_$date.xlsx';
    return (bytes: Uint8List.fromList(res.data ?? const <int>[]), filename: filename);
  }

  Future<List<Map<String, dynamic>>> previewImportTimesheet(
      Uint8List bytes, String filename) async {
    final form = FormData.fromMap({
      'file': MultipartFile.fromBytes(bytes, filename: filename),
    });
    final res = await _api.dio.post('/attendances/preview-import-timesheet', data: form);
    return (res.data as List).cast<Map<String, dynamic>>();
  }

  Future<Map<String, dynamic>> importTimesheet(
      Uint8List bytes, String filename) async {
    final form = FormData.fromMap({
      'file': MultipartFile.fromBytes(bytes, filename: filename),
    });
    final res = await _api.dio.post('/attendances/import-timesheet', data: form);
    return res.data as Map<String, dynamic>;
  }

  // ── Khoá kỳ công ─────────────────────────────────────────────────────────

  Future<List<AttendancePeriod>> getPeriods(int year) => _api.get(
        '/attendance-periods',
        (data) => (data as List)
            .map((e) => AttendancePeriod.fromJson(e as Map<String, dynamic>))
            .toList(),
        queryParams: {'year': year},
      );

  Future<AttendancePeriod> lockPeriod(int year, int month) => _api.post(
        '/attendance-periods/$year/$month/lock',
        (data) => AttendancePeriod.fromJson(data as Map<String, dynamic>),
        const {},
      );

  Future<AttendancePeriod> unlockPeriod(int year, int month, String reason) => _api.post(
        '/attendance-periods/$year/$month/unlock',
        (data) => AttendancePeriod.fromJson(data as Map<String, dynamic>),
        {'reason': reason},
      );
}
