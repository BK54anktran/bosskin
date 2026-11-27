import 'package:bosskin/core/constants/hrm_routes.dart';
import 'package:bosskin_core/data/services/auth_service.dart';
import 'package:bosskin/data/services/company_feature_service.dart';
import '../../data/services/custom_table_menu_service.dart';
import '../../data/services/team_approval_service.dart';
import 'package:bosskin_core/core/constants/app_constants.dart';

/// F8 — Một nơi duy nhất quyết định ai được vào màn nào.
/// Router (chặn URL), menu bên trái, drawer và thanh dưới đều gọi [canAccessRoute];
/// thêm màn mới chỉ cần khai báo ở đây. Quyền phải khớp với kiểm tra ở backend.

/// Mỗi route: danh sách quyền, có MỘT trong số đó là vào được.
/// Route không có trong bảng (vd. /profile) → mọi tài khoản công ty đã đăng nhập.
const Map<String, List<String>> routeAnyOf = {
  AppRoutes.dashboard: ['DASHBOARD_VIEW'],
  HrmRoutes.employees: ['EMPLOYEE_VIEW'],
  HrmRoutes.orgChart: ['EMPLOYEE_VIEW'],
  HrmRoutes.contracts: ['CONTRACT_VIEW'],
  HrmRoutes.documents: ['EMPLOYEE_DOCUMENT_VIEW'],
  HrmRoutes.storageFiles: ['STORAGE_VIEW', 'COMPANY_SETTING_MANAGE', 'EMPLOYEE_DOCUMENT_VIEW', 'KPI_VIEW', 'WORKFLOW_VIEW'],
  AppRoutes.departments: ['DEPARTMENT_VIEW'],
  HrmRoutes.shifts: ['SHIFT_VIEW', 'SHIFT_MANAGE'],
  HrmRoutes.workLocations: ['WORK_LOCATION_VIEW'],
  HrmRoutes.shiftSwaps: ['ATTENDANCE_SELF', 'SHIFT_SWAP_APPROVE'],
  HrmRoutes.shiftRegistration: ['SHIFT_REGISTRATION_SELF'],
  HrmRoutes.attendance: ['ATTENDANCE_VIEW'],
  HrmRoutes.timeclock: ['TIMECLOCK_VIEW'],
  HrmRoutes.checkInOut: ['ATTENDANCE_SELF'],
  HrmRoutes.attendanceRequests: [
    'ATTENDANCE_SELF',
    'ATTENDANCE_MANAGE',
    'ATTENDANCE_REQUEST_APPROVE',
  ],
  HrmRoutes.payroll: ['PAYROLL_VIEW'],
  HrmRoutes.selfPayroll: ['ATTENDANCE_SELF'],
  AppRoutes.roles: ['ROLE_VIEW'],
  HrmRoutes.leaves: ['LEAVE_VIEW'],
  AppRoutes.companySettings: ['COMPANY_SETTING_VIEW', 'CALENDAR_VIEW'],
  // Backend lọc từng sheet theo quyền module; vào màn chỉ cần một trong hai quyền Excel.
  AppRoutes.excelImportExport: ['EXCEL_EXPORT', 'EXCEL_IMPORT'],
  // Thiết lập nhanh nhập dữ liệu qua đường nhập Excel chung → cần quyền nhập; backend lọc tiếp theo quyền từng module
  AppRoutes.quickSetup: ['EXCEL_IMPORT'],
  AppRoutes.reports: ['REPORT_VIEW'],
  AppRoutes.auditLogs: ['AUDIT_VIEW'],
  // Duyệt yêu cầu sửa hồ sơ — backend yêu cầu EMPLOYEE_UPDATE.
  HrmRoutes.editRequests: ['EMPLOYEE_UPDATE'],
  HrmRoutes.workflows: ['WORKFLOW_SUBMIT', 'WORKFLOW_VIEW', 'WORKFLOW_MANAGE'],
  HrmRoutes.customTables: ['CUSTOM_TABLE_MANAGE'],
  HrmRoutes.workflowTemplates: ['WORKFLOW_MANAGE'],
  HrmRoutes.kpi: ['KPI_SELF', 'KPI_VIEW', 'KPI_MANAGE'],
  HrmRoutes.piece: ['PIECE_SELF', 'PIECE_VIEW', 'PIECE_MANAGE'],
};

/// V26: màn thuộc tính năng của công ty (khớp backend core/FeatureRoutes) → ẩn khi công ty tắt tính năng đó.
/// Cần cả khi quyền đã bị gỡ theo tính năng: nhiều màn dùng quyền chung / quyền lõi (vd. ATTENDANCE_SELF, EMPLOYEE_VIEW).
const Map<String, String> routeFeature = {
  HrmRoutes.attendance: 'ATT_SHEET',
  HrmRoutes.timeclock: 'TIMECLOCK',
  HrmRoutes.checkInOut: 'ATT_SELF',
  HrmRoutes.attendanceRequests: 'ATT_REQUEST',
  HrmRoutes.shifts: 'SHIFT_BASIC',
  HrmRoutes.workLocations: 'WORK_LOCATION',
  HrmRoutes.shiftSwaps: 'SHIFT_SWAP',
  HrmRoutes.shiftRegistration: 'SHIFT_REGISTRATION',
  HrmRoutes.leaves: 'LEAVE_BASIC',
  HrmRoutes.payroll: 'PAY_BASIC',
  HrmRoutes.selfPayroll: 'PAY_BASIC',
  HrmRoutes.contracts: 'HR_CONTRACT',
  HrmRoutes.documents: 'HR_DOCUMENT',
  HrmRoutes.storageFiles: 'FILE_STORAGE',
  HrmRoutes.orgChart: 'HR_ORGCHART',
  HrmRoutes.teamApprovals: 'HR_MANAGER_APPROVAL',
  HrmRoutes.workflows: 'WORKFLOW',
  HrmRoutes.workflowTemplates: 'WORKFLOW',
  HrmRoutes.customTables: 'CUSTOM_TABLE',
  HrmRoutes.kpi: 'KPI',
  HrmRoutes.piece: 'PIECE',
  AppRoutes.reports: 'RPT_OVERVIEW',
  AppRoutes.excelImportExport: 'DATA_EXCEL',
  AppRoutes.quickSetup: 'DATA_EXCEL',
};

/// Màn chỉ dành cho bản thân nhân viên — ẩn khi system admin đang impersonate.
const Set<String> selfOnlyRoutes = {
  HrmRoutes.checkInOut,
  HrmRoutes.selfPayroll,
  AppRoutes.profile,
  HrmRoutes.shiftRegistration,
};

bool canAccessRoute(AuthUser? user, String route) {
  if (user == null) return false;
  if (user.isSystemAdmin) return true;
  // /tables/<mã>: cần tính năng + một trong các quyền bảng; quyền theo từng bảng do backend kiểm (không có thì 404)
  if (route.startsWith(HrmRoutes.tablesPrefix)) {
    return user.hasFeature('CUSTOM_TABLE') &&
        const ['CUSTOM_TABLE_VIEW', 'CUSTOM_TABLE_EDIT', 'CUSTOM_TABLE_SELF', 'CUSTOM_TABLE_MANAGE'].any(user.can);
  }
  final feature = routeFeature[route];
  if (feature != null && !user.hasFeature(feature)) return false;
  final anyOf = routeAnyOf[route];
  if (anyOf == null) return true;
  return anyOf.any(user.can);
}

/// Hiển thị trên menu: như [canAccessRoute], thêm ẩn màn cá nhân khi impersonate.
bool showInMenu(AuthUser? user, String route) {
  if (AuthService.instance.isImpersonating && selfOnlyRoutes.contains(route)) return false;
  // V23: chỉ hiện khi công ty bật đăng ký lịch làm việc
  if (route == HrmRoutes.shiftRegistration && !CompanyFeatureService.instance.shiftRegistration) return false;
  // V55: công ty tắt quy trình tự tạo → ẩn cả hai menu
  if ((route == HrmRoutes.workflows || route == HrmRoutes.workflowTemplates) && !CompanyFeatureService.instance.workflow) return false;
  // Bảng dữ liệu tuỳ biến: chỉ hiện các bảng backend trả về cho người dùng này
  if (route.startsWith(HrmRoutes.tablesPrefix)) {
    return canAccessRoute(user, route) && CustomTableMenuService.instance.items.any((m) => HrmRoutes.tablePath(m.code) == route);
  }
  // V35: công ty tắt chức năng địa điểm làm việc → ẩn menu
  if (route == HrmRoutes.workLocations && !CompanyFeatureService.instance.workLocations) return false;
  // V65: công ty tắt KPI → ẩn menu
  if (route == HrmRoutes.kpi && !CompanyFeatureService.instance.kpi) return false;
  // V68: công ty tắt lương theo sản phẩm → ẩn menu
  if (route == HrmRoutes.piece && !CompanyFeatureService.instance.piece) return false;
  // Bước K: quyền đến từ quan hệ quản lý trực tiếp (backend kiểm), menu chỉ hiện khi có cấp dưới + chế độ bật
  if (route == HrmRoutes.teamApprovals) {
    return user != null && !user.isSystemAdmin && TeamApprovalService.instance.visible;
  }
  return canAccessRoute(user, route);
}
