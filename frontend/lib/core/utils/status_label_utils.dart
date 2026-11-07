import 'package:bosskin_core/l10n/app_localizations.dart';

import '../../data/models/attendance.dart';
import '../../data/models/payroll.dart';

// Nhãn trạng thái công / lương (của app Nhân sự, không thuộc phần dùng chung)
String attendanceStatusLabel(AppLocalizations s, AttendanceStatus st) => switch (st) {
      AttendanceStatus.present => s.present,
      AttendanceStatus.absent => s.absent,
      AttendanceStatus.late => s.late,
      AttendanceStatus.leave => s.leave,
      AttendanceStatus.halfDay => s.xlFilterHalfDay,
    };

String payrollStatusLabel(AppLocalizations s, PayrollStatus st) => switch (st) {
      PayrollStatus.draft => s.payrollStatusDraft,
      PayrollStatus.approved => s.approved,
      PayrollStatus.paid => s.payrollStatusPaid,
    };
