import 'package:bosskin/core/constants/hrm_routes.dart';

/// Đường dẫn mở thẳng chi tiết lượt chấm từ thông báo chấm công của nhân viên (đi trễ / về sớm / check-in / check-out):
/// `/attendance?date=yyyy-MM-dd&employeeId=…&kind=in|out`. Thiếu dữ liệu hoặc loại khác → null.
String? attendanceAlertRoute(String? type, Map<String, dynamic> data) {
  const types = {'ATTENDANCE_LATE', 'ATTENDANCE_EARLY', 'ATTENDANCE_CHECK_IN', 'ATTENDANCE_CHECK_OUT'};
  if (type == null || !types.contains(type)) return null;
  final date = data['date']?.toString();
  final emp = data['employeeId']?.toString();
  final kind = data['kind']?.toString();
  if (date == null || emp == null || (kind != 'in' && kind != 'out')) return null;
  return Uri(path: HrmRoutes.attendance, queryParameters: {'date': date, 'employeeId': emp, 'kind': kind}).toString();
}
