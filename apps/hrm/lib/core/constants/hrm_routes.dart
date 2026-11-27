/// Đường dẫn màn hình của nhân sự (tách từ AppRoutes của lõi — lõi chỉ giữ đăng nhập, đổi mật khẩu, hồ sơ, thông báo…).
class HrmRoutes {
  static const String employees = '/employees';
  static const String attendance = '/attendance';
  static const String checkInOut = '/check-in-out';
  static const String attendanceRequests = '/attendance-requests';
  static const String payroll = '/payroll';
  static const String selfPayroll = '/payroll/self';
  static const String shifts = '/shifts';
  static const String workLocations = '/work-locations';
  static const String shiftSwaps = '/shift-swaps';
  static const String shiftRegistration = '/shift-registration';
  static const String leaves = '/leaves';
  static const String editRequests = '/profile/edit-requests';
  static const String orgChart = '/org-chart';
  static const String teamApprovals = '/team-approvals';
  static const String workflows = '/workflows';
  static const String workflowTemplates = '/workflow-templates';
  static const String customTables = '/custom-tables';

  /// Màn một bảng dữ liệu tuỳ biến: `/tables/<mã bảng>` (mục trong nhóm menu "Dữ liệu").
  static const String tablesPrefix = '/tables/';
  static String tablePath(String code) => '$tablesPrefix$code';
  static const String contracts = '/contracts';
  static const String documents = '/documents';
  static const String storageFiles = '/storage-files';
  static const String timeclock = '/timeclock';
  static const String kpi = '/kpi';
  static const String piece = '/piece';
}
