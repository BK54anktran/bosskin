/// Một ghi chú lúc chấm vào / ra (V37) — dòng của tab "Ghi chú" ở Chấm công.
class PunchNote {
  final int attendanceId;
  final int employeeId;
  final String employeeCode;
  final String employeeFullName;
  final String departmentName;
  final DateTime date;
  final bool isCheckIn;
  final DateTime? time;
  final String note;

  const PunchNote({
    required this.attendanceId,
    required this.employeeId,
    required this.employeeCode,
    required this.employeeFullName,
    required this.departmentName,
    required this.date,
    required this.isCheckIn,
    required this.time,
    required this.note,
  });

  factory PunchNote.fromJson(Map<String, dynamic> j) => PunchNote(
        attendanceId: (j['attendanceId'] as num).toInt(),
        employeeId: (j['employeeId'] as num).toInt(),
        employeeCode: j['employeeCode'] as String? ?? '',
        employeeFullName: j['employeeFullName'] as String? ?? '',
        departmentName: j['departmentName'] as String? ?? '',
        date: DateTime.parse(j['date'] as String),
        isCheckIn: j['kind'] == 'CHECK_IN',
        time: j['time'] == null ? null : DateTime.parse(j['time'] as String),
        note: j['note'] as String? ?? '',
      );
}
