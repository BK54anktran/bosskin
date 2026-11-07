import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:bosskin_core/l10n/app_localizations.dart';

import '../../data/models/workflow.dart';
import 'package:bosskin_core/core/theme/app_theme.dart';
import 'package:bosskin_core/core/utils/text_utils.dart';

/// Nhãn / màu dùng chung cho quy trình tự tạo (V52).
String workflowStatusLabel(AppLocalizations s, String status) => switch (status) {
      'PENDING' => s.wfStatusPending,
      'NEEDS_INFO' => s.wfStatusNeedsInfo,
      'APPROVED' => s.wfStatusApproved,
      'REJECTED' => s.wfStatusRejected,
      'CANCELLED' => s.wfStatusCancelled,
      'ACTION_FAILED' => s.wfStatusActionFailed,
      _ => status,
    };

Color workflowStatusColor(String status) => switch (status) {
      'APPROVED' => AppTheme.secondary,
      'REJECTED' => AppTheme.error,
      'NEEDS_INFO' => AppTheme.warning,
      'ACTION_FAILED' => AppTheme.error,
      'CANCELLED' => AppTheme.textMuted,
      _ => AppTheme.primary,
    };

String workflowFieldTypeLabel(AppLocalizations s, String type) => switch (type) {
      'TEXT' => s.wfTypeText,
      'TEXTAREA' => s.wfTypeTextarea,
      'NUMBER' => s.wfTypeNumber,
      'MONEY' => s.wfTypeMoney,
      'DATE' => s.wfTypeDate,
      'SELECT' => s.wfTypeSelect,
      'BOOL' => s.wfTypeBool,
      'FILE' => s.wfTypeFile,
      'EMPLOYEE' => s.wfTypeEmployee,
      _ => type,
    };

String workflowSourceLabel(AppLocalizations s, String source) => switch (source) {
      'CUSTOM' => s.wfSourceCustom,
      'DEPARTMENT' => s.wfSourceDepartment,
      'POSITION' => s.wfSourcePosition,
      'SALARY_GRADE' => s.wfSourceSalaryGrade,
      'LEAVE_TYPE' => s.wfSourceLeaveType,
      'WORK_SHIFT' => s.wfSourceWorkShift,
      'WORK_LOCATION' => s.wfSourceWorkLocation,
      _ => source,
    };

String workflowActionKindLabel(AppLocalizations s, String? action) => switch (action) {
      'SET_SALARY_GRADE' => s.wfActKindSalaryGrade,
      'SET_POSITION' => s.wfActKindPosition,
      'TRANSFER_DEPARTMENT' => s.wfActKindTransfer,
      _ => action ?? '',
    };

String workflowStepKindLabel(AppLocalizations s, String kind) => switch (kind) {
      'DIRECT_MANAGER' => s.wfKindDirectManager,
      'MANAGER_LEVEL' => s.wfKindManagerLevel,
      'ROLE' => s.wfKindRole,
      'USER' => s.wfKindUser,
      _ => kind,
    };

String workflowActionLabel(AppLocalizations s, String action) => switch (action) {
      'SUBMIT' => s.wfActionSubmit,
      'APPROVE' => s.wfActionApprove,
      'REJECT' => s.wfActionReject,
      'REQUEST_INFO' => s.wfActionRequestInfo,
      'RESUBMIT' => s.wfActionResubmit,
      'CANCEL' => s.wfActionCancel,
      'ACTION_DONE' => s.wfActionDone,
      'ACTION_FAILED' => s.wfActionFailed,
      _ => action,
    };

String workflowDateTime(DateTime? d) => d == null ? '' : DateFormat('dd/MM/yyyy HH:mm').format(d.toLocal());

/// Giá trị một ô để hiện ở chi tiết đơn (tệp hiện riêng).
String workflowValueText(AppLocalizations s, WorkflowField f, Map<String, dynamic> values, Map<String, String> labels) {
  final v = values[f.key];
  if (v == null) return f.type == 'BOOL' ? s.wfNo : '—';
  switch (f.type) {
    case 'BOOL':
      return v == true ? s.wfYes : s.wfNo;
    case 'MONEY':
    case 'NUMBER':
      return formatMoney(v is num ? v : num.tryParse(v.toString()));
    case 'DATE':
      final d = DateTime.tryParse(v.toString());
      return d == null ? v.toString() : DateFormat('dd/MM/yyyy').format(d);
    case 'EMPLOYEE':
      return labels[f.key] ?? v.toString();
    case 'SELECT':
      return f.fromSource ? (labels[f.key] ?? v.toString()) : v.toString();
    default:
      return v.toString();
  }
}
