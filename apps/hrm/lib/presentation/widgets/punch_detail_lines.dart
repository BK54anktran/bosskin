import 'package:flutter/material.dart';
import 'package:bosskin/l10n/app_localizations.dart';

import 'package:bosskin_core/core/utils/locale_utils.dart';
import '../../core/utils/status_label_utils.dart';
import '../../data/models/attendance.dart';

/// Các dòng thông tin trong popup chi tiết một lượt chấm (ô giờ vào / ra của bảng công và chấm công theo ngày).
List<(String, String)> punchDetailLines(
  BuildContext context, {
  String? employee,
  String? department,
  required DateTime date,
  String? shiftName,
  String? shiftStart,
  String? shiftEnd,
  String? workLocation,
  String? savedLocation,
  String? faceResult,
  String? ip,
  String? ipResult,
  required bool isIn,
  String? shown,
  int shownOffset = 0,
  bool rounded = false,
  String? raw,
  String? override,
  int overrideOffset = 0,
  String? overrideNote,
  AttendanceStatus? status,
  bool approved = false,
  String? approvedBy,
}) {
  final s = AppLocalizations.of(context);
  String t(String v, int off) => off > 0 ? '$v (+$off)' : v;
  bool has(String? v) => v != null && v.trim().isNotEmpty;
  final out = <(String, String)>[];
  if (has(employee)) out.add((s.employee, employee!));
  if (has(department)) out.add((s.department, department!));
  out.add((s.date, fullDayLabel(context, date)));
  if (has(shiftName)) {
    final range = has(shiftStart) && has(shiftEnd) ? ' ($shiftStart – $shiftEnd)' : '';
    out.add((s.shift, '$shiftName$range'));
  }
  if (has(workLocation)) out.add((s.workLocationLabel, workLocation!));
  if (has(savedLocation)) out.add((s.punchDetailSavedLocation, savedLocation!));
  if (has(faceResult)) out.add((s.faceResultLabel, switch (faceResult) {
    'MATCH' => s.faceResultMatch,
    'MISMATCH' => s.faceResultMismatch,
    _ => s.faceResultNoTemplate,
  }));
  if (has(ip)) out.add((s.punchDetailIp, ipResult == 'MISMATCH' ? '$ip · ${s.punchDetailIpOutside}' : ipResult == 'MATCH' ? '$ip · ${s.punchDetailIpInside}' : ip!));
  if (has(shown)) out.add((isIn ? s.checkInTime : s.checkOutTime, t(shown!, shownOffset)));
  if (rounded && has(raw)) out.add((s.punchDetailRaw, raw!));
  if (has(override)) out.add((s.punchDetailManual, t(override!, overrideOffset)));
  if (has(overrideNote)) out.add((s.punchDetailManualNote, overrideNote!));
  if (status != null) out.add((s.status, attendanceStatusLabel(s, status)));
  if (approved) out.add((s.approved, has(approvedBy) ? approvedBy! : s.approved));
  return out;
}
