import 'package:intl/intl.dart';

import '../models/timeclock.dart';
import 'package:bosskin_core/data/services/api_service.dart';

/// Máy chấm công (V59): máy, lượt quẹt, mã chưa gán.
class TimeclockRepository {
  final _api = ApiService.instance;

  static String _day(DateTime d) => DateFormat('yyyy-MM-dd').format(d);

  Future<List<TimeclockDevice>> getDevices() => _api.get(
        '/timeclock/devices',
        (d) => (d as List).map((e) => TimeclockDevice.fromJson(e as Map<String, dynamic>)).toList(),
      );

  /// [body]: {name, acceptFrom, active, vendor?, template?, templateValues?, serialNo?, mapping?, pull?} — xem TimeclockDeviceDialog.
  Future<TimeclockDevice> createDevice(Map<String, dynamic> body) =>
      _api.post('/timeclock/devices', (d) => TimeclockDevice.fromJson(d as Map<String, dynamic>), body);

  Future<TimeclockDevice> updateDevice(int id, Map<String, dynamic> body) =>
      _api.put('/timeclock/devices/$id', (d) => TimeclockDevice.fromJson(d as Map<String, dynamic>), body);

  /// Tạo lại mã bí mật nhận dữ liệu (máy loại chung): mã mới chỉ trả một lần.
  Future<TimeclockDevice> regenerateToken(int id) =>
      _api.post('/timeclock/devices/$id/regenerate-token', (d) => TimeclockDevice.fromJson(d as Map<String, dynamic>), {});

  /// Gọi ngay vào máy loại "server gọi vào máy".
  Future<TimeclockIngestResult> poll(int id) =>
      _api.post('/timeclock/devices/$id/poll', (d) => TimeclockIngestResult.fromJson(d as Map<String, dynamic>), {});

  Future<List<TimeclockTemplate>> getTemplates() => _api.get(
        '/timeclock/templates',
        (d) => (d as List).map((e) => TimeclockTemplate.fromJson(e as Map<String, dynamic>)).toList(),
      );

  /// Thử cấu hình đọc dữ liệu trên dữ liệu mẫu: chỉ đọc, không ghi gì.
  Future<TimeclockMappingTest> testMapping(TimeclockMapping mapping, String sample) => _api.post(
        '/timeclock/mapping/test',
        (d) => TimeclockMappingTest.fromJson(d as Map<String, dynamic>),
        {'mapping': mapping.toJson(), 'sample': sample},
      );

  /// Thử kết nối với cấu hình đang soạn (chưa lưu): không ghi gì, mã nhân viên trong xem trước đã che.
  Future<TimeclockConnectionTest> testConnection(Map<String, dynamic> body) => _api.post(
        '/timeclock/devices/test-connection',
        (d) => TimeclockConnectionTest.fromJson(d as Map<String, dynamic>),
        body,
      );

  /// Nhật ký đồng bộ của một máy (mới nhất trước).
  Future<TimeclockSyncLogPage> getSyncLogs(int deviceId, {int page = 0, int size = 20}) => _api.get(
        '/timeclock/devices/$deviceId/logs',
        (d) {
          final m = d as Map<String, dynamic>;
          return TimeclockSyncLogPage(
            (m['content'] as List).map((e) => TimeclockSyncLog.fromJson(e as Map<String, dynamic>)).toList(),
            (m['totalElements'] as num).toInt(),
          );
        },
        queryParams: {'page': page, 'size': size},
      );

  Future<void> deleteDevice(int id) => _api.delete('/timeclock/devices/$id');

  Future<TimeclockPunchPage> getPunches({
    required DateTime from,
    required DateTime to,
    String? status,
    int? deviceId,
    int page = 0,
    int size = 20,
  }) =>
      _api.get(
        '/timeclock/punches',
        (d) {
          final m = d as Map<String, dynamic>;
          return TimeclockPunchPage(
            (m['content'] as List).map((e) => TimeclockPunch.fromJson(e as Map<String, dynamic>)).toList(),
            (m['totalElements'] as num).toInt(),
          );
        },
        queryParams: {
          'from': _day(from),
          'to': _day(to),
          if (status != null) 'status': status,
          if (deviceId != null) 'deviceId': deviceId,
          'page': page,
          'size': size,
        },
      );

  Future<List<TimeclockUnmapped>> getUnmapped() => _api.get(
        '/timeclock/unmapped',
        (d) => (d as List).map((e) => TimeclockUnmapped.fromJson(e as Map<String, dynamic>)).toList(),
      );

  /// Gán mã cho nhân viên rồi xử lý lại mọi lượt của mã đó.
  Future<TimeclockReprocessResult> assign(String code, int employeeId) => _api.post(
        '/timeclock/unmapped/${Uri.encodeComponent(code)}/assign',
        (d) => TimeclockReprocessResult.fromJson(d as Map<String, dynamic>),
        {'employeeId': employeeId},
      );

  Future<TimeclockReprocessResult> reprocess(DateTime from, DateTime to) => _api.post(
        '/timeclock/punches/reprocess',
        (d) => TimeclockReprocessResult.fromJson(d as Map<String, dynamic>),
        {'from': _day(from), 'to': _day(to)},
      );
}
