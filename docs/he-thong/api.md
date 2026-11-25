<!-- Tự sinh bởi tools/docs/gen_he_thong.py — không sửa tay; sửa code rồi chạy lại. -->

# Danh sách API

70 controller, 560 endpoint. Cột **Quyền** là mã quyền kiểm ở controller (`requirePermission`); "—" nghĩa là chỉ cần đăng nhập, phần kiểm tra (chính chủ, phạm vi phòng ban, vai trò) nằm ở service. `/api/v1/public/**`, `/api/v1/auth/login|refresh|logout|2fa/**`, `/admin/auth/**`, `/actuator/health` không cần đăng nhập; `/admin/**` chỉ nhận token quản trị hệ thống (xem [bảo mật](bao-mat.md)).

| Controller | Gốc | Số endpoint |
|---|---|---|
| [AuditLogController](#auditlogcontroller) | `/` | 2 |
| [LoginEventController](#logineventcontroller) | `/` | 2 |
| [AdminBillingController](#adminbillingcontroller) | `/admin/billing` | 20 |
| [AccountController](#accountcontroller) | `/api/v1/profile` | 3 |
| [AuthController](#authcontroller) | `/` | 10 |
| [LoginPolicyController](#loginpolicycontroller) | `/api/v1/company/login-policy` | 2 |
| [TwoFactorController](#twofactorcontroller) | `/` | 6 |
| [UserController](#usercontroller) | `/api/v1/users` | 10 |
| [AdminRetentionController](#adminretentioncontroller) | `/admin/retention` | 2 |
| [CompanyController](#companycontroller) | `/admin/companies` | 6 |
| [DepartmentController](#departmentcontroller) | `/api/v1/departments` | 5 |
| [PositionController](#positioncontroller) | `/api/v1/positions` | 4 |
| [RegionalSettingController](#regionalsettingcontroller) | `/api/v1/company/regional` | 2 |
| [AdminDemoDataController](#admindemodatacontroller) | `/admin/companies/{companyId}/demo-data` | 4 |
| [DemoDataController](#demodatacontroller) | `/api/v1/demo-data` | 4 |
| [UniversalExcelController](#universalexcelcontroller) | `/api/v1/excel` | 11 |
| [NotificationController](#notificationcontroller) | `/api/v1/notifications` | 6 |
| [RoleController](#rolecontroller) | `/api/v1/roles` | 7 |
| [PublicDocumentFileController](#publicdocumentfilecontroller) | `/` | 1 |
| [StorageController](#storagecontroller) | `/` | 14 |
| [UploadController](#uploadcontroller) | `/api/v1/upload` | 2 |
| [SystemAdminController](#systemadmincontroller) | `/admin/system-admins` | 5 |
| [TrialRequestController](#trialrequestcontroller) | `/` | 5 |
| [TrialSignupController](#trialsignupcontroller) | `/api/v1/public/trial-signups` | 3 |
| [TeamApprovalController](#teamapprovalcontroller) | `/api/v1/team-approvals` | 4 |
| [AttendanceController](#attendancecontroller) | `/api/v1/attendances` | 32 |
| [AttendancePeriodController](#attendanceperiodcontroller) | `/api/v1/attendance-periods` | 3 |
| [AttendanceRequestController](#attendancerequestcontroller) | `/api/v1/attendance-requests` | 8 |
| [FaceController](#facecontroller) | `/api/v1/face` | 5 |
| [HolidayTemplateController](#holidaytemplatecontroller) | `/admin/holidays` | 5 |
| [WorkCalendarController](#workcalendarcontroller) | `/` | 15 |
| [ContractController](#contractcontroller) | `/api/v1/contracts` | 17 |
| [DashboardController](#dashboardcontroller) | `/api/v1/dashboard` | 5 |
| [DocumentController](#documentcontroller) | `/` | 18 |
| [DependentController](#dependentcontroller) | `/api/v1/dependents` | 5 |
| [EmployeeController](#employeecontroller) | `/api/v1/employees` | 8 |
| [JobHistoryController](#jobhistorycontroller) | `/` | 4 |
| [ProfileController](#profilecontroller) | `/api/v1/profile` | 11 |
| [KpiController](#kpicontroller) | `/api/v1/kpi` | 19 |
| [LeaveController](#leavecontroller) | `/api/v1/leaves` | 21 |
| [EmployeeLocationController](#employeelocationcontroller) | `/api/v1/employees/{employeeId}/locations` | 4 |
| [GeoController](#geocontroller) | `/api/v1/geo` | 1 |
| [MapTileController](#maptilecontroller) | `/api/v1/map-tiles` | 1 |
| [WorkLocationController](#worklocationcontroller) | `/api/v1/work-locations` | 5 |
| [AdminLogController](#adminlogcontroller) | `/admin/logs` | 3 |
| [AdminStatsController](#adminstatscontroller) | `/admin/stats` | 1 |
| [AiPackController](#aipackcontroller) | `/api/v1/ai-pack` | 4 |
| [SetupController](#setupcontroller) | `/api/v1/setup` | 2 |
| [FormulaVariableController](#formulavariablecontroller) | `/api/v1/formula-variables` | 9 |
| [PayrollController](#payrollcontroller) | `/api/v1/payrolls , /api/v1/payroll` | 18 |
| [PieceController](#piececontroller) | `/api/v1/piece` | 14 |
| [SalaryFormulaController](#salaryformulacontroller) | `/api/v1/salary-formulas` | 5 |
| [SalaryGradeBandController](#salarygradebandcontroller) | `/` | 2 |
| [SalaryGradeController](#salarygradecontroller) | `/api/v1/salary-grades` | 4 |
| [SalaryHistoryController](#salaryhistorycontroller) | `/api/v1/salary-histories` | 4 |
| [TaxPolicyController](#taxpolicycontroller) | `/admin/tax-policies` | 4 |
| [ReportController](#reportcontroller) | `/api/v1/reports` | 12 |
| [CompanySettingController](#companysettingcontroller) | `/api/v1/company-settings` | 2 |
| [ShiftPlanController](#shiftplancontroller) | `/` | 12 |
| [ShiftRegistrationController](#shiftregistrationcontroller) | `/` | 13 |
| [WorkShiftController](#workshiftcontroller) | `/api/v1/shifts` | 18 |
| [IclockController](#iclockcontroller) | `/iclock` | 6 |
| [TimeclockController](#timeclockcontroller) | `/api/v1/timeclock` | 17 |
| [TimeclockPushController](#timeclockpushcontroller) | `/api/v1/public/timeclock/push` | 1 |
| [WorkflowController](#workflowcontroller) | `/api/v1/workflows` | 19 |
| [ItemController](#itemcontroller) | `/api/v1/warehouse/items` | 12 |
| [StockController](#stockcontroller) | `/api/v1/warehouse` | 7 |
| [VoucherController](#vouchercontroller) | `/api/v1/warehouse/documents` | 19 |
| [VoucherTemplateController](#vouchertemplatecontroller) | `/api/v1/warehouse/voucher-templates` | 11 |
| [WarehouseController](#warehousecontroller) | `/api/v1/warehouse` | 14 |

## AuditLogController

`backend/core/src/main/java/com/bosskin/audit/AuditLogController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/audit-logs` | AUDIT_VIEW | `companyLogs` |
| GET | `/admin/audit-logs` | SYSTEM_ADMIN | `systemLogs` |

## LoginEventController

`backend/core/src/main/java/com/bosskin/audit/LoginEventController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/login-events` | AUDIT_VIEW | `companyEvents` |
| GET | `/admin/login-events` | SYSTEM_ADMIN | `systemEvents` |

## AdminBillingController

`backend/core/src/main/java/com/bosskin/billing/AdminBillingController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/billing/items` | SYSTEM_ADMIN | `items` |
| POST | `/admin/billing/items` | SYSTEM_ADMIN | `createItem` |
| PUT | `/admin/billing/items/{id}` | SYSTEM_ADMIN | `updateItem` |
| GET | `/admin/billing/subscriptions` | SYSTEM_ADMIN | `subscriptions` |
| GET | `/admin/billing/subscriptions/{companyId}` | SYSTEM_ADMIN | `subscription` |
| PUT | `/admin/billing/subscriptions/{companyId}` | SYSTEM_ADMIN | `putSubscription` |
| GET | `/admin/billing/summary` | SYSTEM_ADMIN | `summary` |
| GET | `/admin/billing/requests` | SYSTEM_ADMIN | `requests` |
| GET | `/admin/billing/requests/{id}` | SYSTEM_ADMIN | `request` |
| POST | `/admin/billing/requests` | SYSTEM_ADMIN | `create` |
| POST | `/admin/billing/requests/from-subscription/{companyId}` | SYSTEM_ADMIN | `fromSubscription` |
| PUT | `/admin/billing/requests/{id}` | SYSTEM_ADMIN | `update` |
| DELETE | `/admin/billing/requests/{id}` | SYSTEM_ADMIN | `delete` |
| POST | `/admin/billing/requests/{id}/send` | SYSTEM_ADMIN | `send` |
| POST | `/admin/billing/requests/{id}/pay` | SYSTEM_ADMIN | `pay` |
| POST | `/admin/billing/requests/{id}/cancel` | SYSTEM_ADMIN | `cancel` |
| PATCH | `/admin/billing/requests/{id}/note` | SYSTEM_ADMIN | `note` |
| GET | `/admin/billing/requests/{id}/print` | SYSTEM_ADMIN | `print` |
| GET | `/admin/billing/requests/{id}/pdf` | SYSTEM_ADMIN | `pdf` |
| GET | `/admin/billing/requests/{id}/pdf-link` | SYSTEM_ADMIN | `pdfLink` |

## AccountController

`backend/core/src/main/java/com/bosskin/controller/account/AccountController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/profile/remember-login` | — | `getRememberLogin` |
| PUT | `/api/v1/profile/remember-login` | — | `setRememberLogin` |
| PATCH | `/api/v1/profile/password` | — | `changePassword` |

## AuthController

`backend/core/src/main/java/com/bosskin/controller/account/AuthController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| POST | `/api/v1/auth/login` | — | `login` |
| POST | `/api/v1/auth/refresh` | — | `refresh` |
| POST | `/api/v1/auth/logout` | — | `logout` |
| POST | `/admin/auth/login` | — | `systemLogin` |
| POST | `/api/v1/auth/2fa/verify` | — | `verify2fa` |
| POST | `/api/v1/auth/2fa/setup` | — | `setup2fa` |
| POST | `/api/v1/auth/2fa/enable` | — | `enable2fa` |
| POST | `/admin/auth/2fa/verify` | — | `verifySystem2fa` |
| POST | `/admin/auth/2fa/setup` | — | `setupSystem2fa` |
| POST | `/admin/auth/2fa/enable` | — | `enableSystem2fa` |

## LoginPolicyController

`backend/core/src/main/java/com/bosskin/controller/account/LoginPolicyController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/company/login-policy` | COMPANY_SETTING_MANAGE | `get` |
| PUT | `/api/v1/company/login-policy` | COMPANY_SETTING_MANAGE | `update` |

## TwoFactorController

`backend/core/src/main/java/com/bosskin/controller/account/TwoFactorController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/profile/2fa` | ROLE_MANAGE | `status` |
| POST | `/api/v1/profile/2fa/setup` | — | `setup` |
| POST | `/api/v1/profile/2fa/enable` | — | `enable` |
| POST | `/api/v1/profile/2fa/disable` | ROLE_MANAGE | `disable` |
| DELETE | `/api/v1/users/{id}/2fa` | USER_MANAGE | `reset` |
| PUT | `/admin/companies/{id}/require-admin-2fa` | SYSTEM_ADMIN | `requireAdmin2fa` |

## UserController

`backend/core/src/main/java/com/bosskin/controller/account/UserController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/users` | USER_MANAGE | `listUsers` |
| POST | `/api/v1/users/{id}/reset-password` | USER_MANAGE | `resetPassword` |
| POST | `/api/v1/users/by-employee/{employeeId}/reset-password` | USER_MANAGE | `resetPasswordByEmployee` |
| POST | `/api/v1/users/initial-passwords` | USER_MANAGE | `issueInitialPasswords` |
| POST | `/api/v1/users` | USER_MANAGE | `createUser` |
| PUT | `/api/v1/users/{id}/roles` | USER_MANAGE | `updateRoles` |
| PUT | `/api/v1/users/{id}/permissions` | USER_MANAGE | `updateDirectPermissions` |
| GET | `/api/v1/users/{id}/dept-scopes` | USER_MANAGE | `getDeptScopes` |
| PUT | `/api/v1/users/{id}/dept-scopes` | USER_MANAGE | `updateDeptScopes` |
| PATCH | `/api/v1/users/{id}/enabled` | USER_MANAGE | `setEnabled` |

## AdminRetentionController

`backend/core/src/main/java/com/bosskin/controller/company/AdminRetentionController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/retention/preview` | SYSTEM_ADMIN | `preview` |
| POST | `/admin/retention/run` | SYSTEM_ADMIN | `run` |

## CompanyController

`backend/core/src/main/java/com/bosskin/controller/company/CompanyController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/companies` | SYSTEM_ADMIN | `getAll` |
| GET | `/admin/companies/{id}` | SYSTEM_ADMIN | `getById` |
| POST | `/admin/companies` | SYSTEM_ADMIN | `create` |
| PUT | `/admin/companies/{id}` | SYSTEM_ADMIN | `update` |
| PATCH | `/admin/companies/{id}/toggle-active` | SYSTEM_ADMIN | `toggleActive` |
| POST | `/admin/companies/{id}/impersonate` | SYSTEM_ADMIN | `impersonate` |

## DepartmentController

`backend/core/src/main/java/com/bosskin/controller/company/DepartmentController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/departments` | DEPARTMENT_VIEW | `getTree` |
| GET | `/api/v1/departments/flat` | DEPARTMENT_VIEW | `getFlat` |
| POST | `/api/v1/departments` | DEPARTMENT_MANAGE, DEPARTMENT_VIEW | `create` |
| PUT | `/api/v1/departments/{id}` | DEPARTMENT_MANAGE, DEPARTMENT_VIEW | `update` |
| DELETE | `/api/v1/departments/{id}` | DEPARTMENT_MANAGE, DEPARTMENT_VIEW | `delete` |

## PositionController

`backend/core/src/main/java/com/bosskin/controller/company/PositionController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/positions` | DEPARTMENT_VIEW | `getAll` |
| POST | `/api/v1/positions` | POSITION_MANAGE, DEPARTMENT_VIEW | `create` |
| PUT | `/api/v1/positions/{id}` | POSITION_MANAGE, DEPARTMENT_VIEW | `update` |
| DELETE | `/api/v1/positions/{id}` | POSITION_MANAGE, DEPARTMENT_VIEW | `delete` |

## RegionalSettingController

`backend/core/src/main/java/com/bosskin/controller/company/RegionalSettingController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/company/regional` | — | `get` |
| PUT | `/api/v1/company/regional` | COMPANY_SETTING_MANAGE | `update` |

## AdminDemoDataController

`backend/core/src/main/java/com/bosskin/controller/demo/AdminDemoDataController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/companies/{companyId}/demo-data` | SYSTEM_ADMIN | `status` |
| POST | `/admin/companies/{companyId}/demo-data` | SYSTEM_ADMIN | `seed` |
| GET | `/admin/companies/{companyId}/demo-data/clear-preview` | SYSTEM_ADMIN | `preview` |
| DELETE | `/admin/companies/{companyId}/demo-data` | SYSTEM_ADMIN | `clear` |

## DemoDataController

`backend/core/src/main/java/com/bosskin/controller/demo/DemoDataController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/demo-data` | COMPANY_SETTING_MANAGE | `status` |
| POST | `/api/v1/demo-data` | COMPANY_SETTING_MANAGE | `seed` |
| GET | `/api/v1/demo-data/clear-preview` | COMPANY_SETTING_MANAGE | `clearPreview` |
| DELETE | `/api/v1/demo-data` | COMPANY_SETTING_MANAGE | `clear` |

## UniversalExcelController

`backend/core/src/main/java/com/bosskin/controller/excel/UniversalExcelController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/excel/search` | EXCEL_EXPORT, EXCEL_IMPORT | `search` |
| GET | `/api/v1/excel/meta` | EXCEL_EXPORT, EXCEL_IMPORT | `meta` |
| POST | `/api/v1/excel/export` | EXCEL_EXPORT | `export` |
| GET | `/api/v1/excel/template` | EXCEL_IMPORT | `template` |
| POST | `/api/v1/excel/preview-import` | EXCEL_IMPORT | `previewImport` |
| POST | `/api/v1/excel/import` | EXCEL_IMPORT | `importAll` |
| POST | `/api/v1/excel/rows/preview` | EXCEL_IMPORT | `previewRows` |
| POST | `/api/v1/excel/rows/import` | EXCEL_IMPORT | `importRows` |
| GET | `/api/v1/excel/history/{id}/link` | EXCEL_EXPORT, EXCEL_IMPORT | `historyLink` |
| GET | `/api/v1/excel/history/{id}/download` | EXCEL_EXPORT, EXCEL_IMPORT | `downloadHistory` |
| GET | `/api/v1/excel/history` | EXCEL_EXPORT, EXCEL_IMPORT | `history` |

## NotificationController

`backend/core/src/main/java/com/bosskin/controller/notification/NotificationController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/notifications` | — | `list` |
| GET | `/api/v1/notifications/unread-count` | — | `unread` |
| POST | `/api/v1/notifications/read-all` | — | `readAll` |
| POST | `/api/v1/notifications/{id}/read` | — | `read` |
| DELETE | `/api/v1/notifications/{id}` | — | `delete` |
| DELETE | `/api/v1/notifications` | — | `clear` |

## RoleController

`backend/core/src/main/java/com/bosskin/controller/role/RoleController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/roles` | ROLE_VIEW | `getAll` |
| GET | `/api/v1/roles/permissions` | DASHBOARD_VIEW | `getAllPermissions` |
| GET | `/api/v1/roles/{id}/dept-scopes` | ROLE_MANAGE | `getDeptScopes` |
| POST | `/api/v1/roles` | ROLE_MANAGE | `create` |
| PUT | `/api/v1/roles/{id}` | ROLE_MANAGE | `update` |
| PUT | `/api/v1/roles/{id}/permissions` | ROLE_MANAGE | `updatePermissions` |
| DELETE | `/api/v1/roles/{id}` | ROLE_MANAGE | `delete` |

## PublicDocumentFileController

`backend/core/src/main/java/com/bosskin/controller/storage/PublicDocumentFileController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/public/document-files` | — | `file` |

## StorageController

`backend/core/src/main/java/com/bosskin/controller/storage/StorageController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/storage/summary` | SYSTEM_ADMIN | `adminSummary` |
| POST | `/admin/storage/scan` | SYSTEM_ADMIN | `adminScan` |
| GET | `/admin/storage/scan` | SYSTEM_ADMIN | `adminScanStatus` |
| GET | `/api/v1/storage/tree` | — | `tree` |
| GET | `/api/v1/storage/files` | — | `files` |
| GET | `/api/v1/storage/folders` | — | `folders` |
| POST | `/api/v1/storage/folders` | — | `createFolder` |
| PATCH | `/api/v1/storage/folders/{id}` | — | `renameFolder` |
| DELETE | `/api/v1/storage/folders/{id}` | — | `deleteFolder` |
| POST | `/api/v1/storage/folders/{id}/upload` | — | `upload` |
| POST | `/api/v1/storage/files/zip` | — | `zip` |
| POST | `/api/v1/storage/files/delete` | — | `deleteFiles` |
| PATCH | `/api/v1/storage/files/{id}` | — | `renameFile` |
| GET | `/api/v1/storage/files/{id}/link` | — | `link` |

## UploadController

`backend/core/src/main/java/com/bosskin/controller/storage/UploadController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| POST | `/api/v1/upload/image` | — | `uploadImage` |
| POST | `/api/v1/upload/document` | — | `uploadDocument` |

## SystemAdminController

`backend/core/src/main/java/com/bosskin/controller/sysadmin/SystemAdminController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/system-admins` | SYSTEM_ADMIN | `list` |
| POST | `/admin/system-admins` | SYSTEM_ADMIN | `create` |
| PATCH | `/admin/system-admins/{id}/enabled` | SYSTEM_ADMIN | `enabled` |
| POST | `/admin/system-admins/{id}/reset-password` | SYSTEM_ADMIN | `resetPassword` |
| POST | `/admin/system-admins/{id}/reset-2fa` | SYSTEM_ADMIN | `reset2fa` |

## TrialRequestController

`backend/core/src/main/java/com/bosskin/controller/trial/TrialRequestController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| POST | `/api/v1/public/trial-requests` | — | `submit` |
| GET | `/admin/trial-requests` | SYSTEM_ADMIN | `list` |
| GET | `/admin/trial-requests/count-new` | SYSTEM_ADMIN | `countNew` |
| PATCH | `/admin/trial-requests/{id}` | SYSTEM_ADMIN | `update` |
| GET | `/admin/trial-requests/export` | SYSTEM_ADMIN | `export` |

## TrialSignupController

`backend/core/src/main/java/com/bosskin/controller/trial/TrialSignupController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/public/trial-signups/preview` | — | `preview` |
| GET | `/api/v1/public/trial-signups/domain-check` | — | `domainCheck` |
| POST | `/api/v1/public/trial-signups/activate` | — | `activate` |

## TeamApprovalController

`backend/hrm/src/main/java/com/bosskin/controller/approval/TeamApprovalController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/team-approvals` | — | `list` |
| GET | `/api/v1/team-approvals/count` | — | `count` |
| POST | `/api/v1/team-approvals/{kind}/{id}/approve` | — | `approve` |
| POST | `/api/v1/team-approvals/{kind}/{id}/reject` | — | `reject` |

## AttendanceController

`backend/hrm/src/main/java/com/bosskin/controller/attendance/AttendanceController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/attendances` | ATTENDANCE_VIEW | `getByMonth` |
| GET | `/api/v1/attendances/timesheet` | ATTENDANCE_VIEW | `getTimesheet` |
| GET | `/api/v1/attendances/timesheet-range` | ATTENDANCE_VIEW | `getTimesheetRange` |
| GET | `/api/v1/attendances/notes` | ATTENDANCE_VIEW | `getPunchNotes` |
| POST | `/api/v1/attendances/{id}/notes/{kind}/handle` | ATTENDANCE_VIEW, ATTENDANCE_NOTE_HANDLE | `handleNote` |
| DELETE | `/api/v1/attendances/{id}/notes/{kind}/handle` | ATTENDANCE_VIEW, ATTENDANCE_NOTE_HANDLE | `unhandleNote` |
| GET | `/api/v1/attendances/employees` | ATTENDANCE_VIEW | `getPickerEmployees` |
| GET | `/api/v1/attendances/day-view` | ATTENDANCE_VIEW | `getDayView` |
| POST | `/api/v1/attendances/approve` | ATTENDANCE_APPROVE | `approve` |
| POST | `/api/v1/attendances/approve-bulk` | ATTENDANCE_APPROVE | `approveBulk` |
| POST | `/api/v1/attendances/backfill-hour-minutes` | ATTENDANCE_APPROVE | `backfillHourMinutes` |
| PATCH | `/api/v1/attendances/{attendanceId}/override` | ATTENDANCE_MANAGE | `override` |
| POST | `/api/v1/attendances/override` | ATTENDANCE_MANAGE | `createOverride` |
| POST | `/api/v1/attendances/unapprove` | ATTENDANCE_APPROVE | `unapprove` |
| DELETE | `/api/v1/attendances/{id}` | ATTENDANCE_MANAGE | `delete` |
| POST | `/api/v1/attendances/check-in` | ATTENDANCE_MANAGE | `checkIn` |
| GET | `/api/v1/attendances/self/today` | ATTENDANCE_SELF | `getSelfToday` |
| GET | `/api/v1/attendances/my-ip` | COMPANY_SETTING_MANAGE, DEPARTMENT_MANAGE | `myIp` |
| GET | `/api/v1/attendances/self/place` | ATTENDANCE_SELF | `selfPlace` |
| GET | `/api/v1/attendances/self/history` | ATTENDANCE_SELF | `getSelfHistory` |
| PATCH | `/api/v1/attendances/self/setting` | ATTENDANCE_MANAGE | `updateSelfAttendanceSetting` |
| POST | `/api/v1/attendances/self/check-in` | ATTENDANCE_SELF | `selfCheckIn` |
| POST | `/api/v1/attendances/self/check-out` | ATTENDANCE_SELF | `selfCheckOut` |
| POST | `/api/v1/attendances/check-out` | ATTENDANCE_MANAGE | `checkOut` |
| GET | `/api/v1/attendances/export-timesheet` | ATTENDANCE_VIEW | `exportTimesheetExcel` |
| GET | `/api/v1/attendances/timesheet-pdf` | ATTENDANCE_VIEW | `timesheetPdf` |
| GET | `/api/v1/attendances/self/timesheet-pdf` | ATTENDANCE_SELF | `selfTimesheetPdf` |
| GET | `/api/v1/attendances/timesheet-pdf-link` | ATTENDANCE_VIEW | `timesheetPdfLink` |
| GET | `/api/v1/attendances/self/timesheet-pdf-link` | ATTENDANCE_SELF | `selfTimesheetPdfLink` |
| GET | `/api/v1/attendances/export-day-view` | ATTENDANCE_VIEW | `exportDayView` |
| POST | `/api/v1/attendances/preview-import-timesheet` | ATTENDANCE_VIEW | `previewImportTimesheet` |
| POST | `/api/v1/attendances/import-timesheet` | ATTENDANCE_MANAGE, ATTENDANCE_APPROVE | `importTimesheet` |

## AttendancePeriodController

`backend/hrm/src/main/java/com/bosskin/controller/attendance/AttendancePeriodController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/attendance-periods` | ATTENDANCE_VIEW | `list` |
| POST | `/api/v1/attendance-periods/{year}/{month}/lock` | ATTENDANCE_PERIOD_LOCK | `lock` |
| POST | `/api/v1/attendance-periods/{year}/{month}/unlock` | ATTENDANCE_PERIOD_LOCK | `unlock` |

## AttendanceRequestController

`backend/hrm/src/main/java/com/bosskin/controller/attendance/AttendanceRequestController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/attendance-requests` | ATTENDANCE_SELF hoặc ATTENDANCE_MANAGE hoặc ATTENDANCE_REQUEST_APPROVE | `getRequests` |
| GET | `/api/v1/attendance-requests/page` | ATTENDANCE_SELF hoặc ATTENDANCE_MANAGE hoặc ATTENDANCE_REQUEST_APPROVE | `searchRequests` |
| GET | `/api/v1/attendance-requests/pending-count` | ATTENDANCE_SELF hoặc ATTENDANCE_MANAGE hoặc ATTENDANCE_REQUEST_APPROVE | `pendingCount` |
| POST | `/api/v1/attendance-requests` | ATTENDANCE_SELF hoặc ATTENDANCE_MANAGE hoặc ATTENDANCE_REQUEST_APPROVE | `create` |
| PUT | `/api/v1/attendance-requests/{id}/approve` | ATTENDANCE_REQUEST_APPROVE | `approve` |
| PUT | `/api/v1/attendance-requests/{id}/reject` | ATTENDANCE_REQUEST_APPROVE | `reject` |
| PUT | `/api/v1/attendance-requests/{id}/cancel` | ATTENDANCE_SELF hoặc ATTENDANCE_MANAGE hoặc ATTENDANCE_REQUEST_APPROVE | `cancel` |
| PUT | `/api/v1/attendance-requests/{id}/applied` | ATTENDANCE_MANAGE hoặc ATTENDANCE_REQUEST_APPROVE | `toggleApplied` |

## FaceController

`backend/hrm/src/main/java/com/bosskin/controller/attendance/FaceController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/face/me` | FACE_SELF | `status` |
| PUT | `/api/v1/face/me` | FACE_SELF | `enroll` |
| DELETE | `/api/v1/face/me` | FACE_SELF | `deleteMine` |
| DELETE | `/api/v1/face/{employeeId}` | FACE_MANAGE, ATTENDANCE_VIEW | `deleteOf` |
| GET | `/api/v1/face/photos/{attendanceId}` | — | `photo` |

## HolidayTemplateController

`backend/hrm/src/main/java/com/bosskin/controller/calendar/HolidayTemplateController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/holidays` | SYSTEM_ADMIN | `list` |
| GET | `/admin/holidays/years` | SYSTEM_ADMIN | `years` |
| POST | `/admin/holidays` | SYSTEM_ADMIN | `create` |
| PUT | `/admin/holidays/{id}` | SYSTEM_ADMIN | `update` |
| DELETE | `/admin/holidays/{id}` | SYSTEM_ADMIN | `delete` |

## WorkCalendarController

`backend/hrm/src/main/java/com/bosskin/controller/calendar/WorkCalendarController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/holidays` | CALENDAR_VIEW | `holidays` |
| POST | `/api/v1/holidays` | CALENDAR_VIEW, CALENDAR_MANAGE | `createHoliday` |
| PUT | `/api/v1/holidays/{id}` | CALENDAR_VIEW, CALENDAR_MANAGE | `updateHoliday` |
| DELETE | `/api/v1/holidays/{id}` | CALENDAR_VIEW, CALENDAR_MANAGE | `deleteHoliday` |
| GET | `/api/v1/holidays/export` | CALENDAR_VIEW | `exportHolidays` |
| GET | `/api/v1/holidays/template` | CALENDAR_VIEW, CALENDAR_MANAGE | `holidayTemplate` |
| POST | `/api/v1/holidays/preview-import` | CALENDAR_VIEW, CALENDAR_MANAGE | `previewImport` |
| POST | `/api/v1/holidays/import` | CALENDAR_VIEW, CALENDAR_MANAGE | `importHolidays` |
| GET | `/api/v1/work-calendars` | CALENDAR_VIEW | `calendars` |
| PUT | `/api/v1/work-calendars/default` | CALENDAR_VIEW, CALENDAR_MANAGE | `saveDefault` |
| POST | `/api/v1/work-calendars` | CALENDAR_VIEW, CALENDAR_MANAGE | `createCalendar` |
| PUT | `/api/v1/work-calendars/{id}` | CALENDAR_VIEW, CALENDAR_MANAGE | `updateCalendar` |
| DELETE | `/api/v1/work-calendars/{id}` | CALENDAR_VIEW, CALENDAR_MANAGE | `deleteCalendar` |
| GET | `/api/v1/work-calendars/departments` | CALENDAR_VIEW | `calendarDepartments` |
| GET | `/api/v1/work-calendars/view` | CALENDAR_VIEW, SHIFT_VIEW, ATTENDANCE_VIEW, ATTENDANCE_SELF | `view` |

## ContractController

`backend/hrm/src/main/java/com/bosskin/controller/contract/ContractController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/contracts` | CONTRACT_VIEW | `list` |
| GET | `/api/v1/contracts/expiring` | CONTRACT_VIEW | `expiring` |
| GET | `/api/v1/contracts/export` | CONTRACT_VIEW | `export` |
| GET | `/api/v1/contracts/template` | CONTRACT_VIEW, CONTRACT_EDIT | `template` |
| POST | `/api/v1/contracts/preview-import` | CONTRACT_VIEW, CONTRACT_EDIT | `previewImport` |
| POST | `/api/v1/contracts/import` | CONTRACT_VIEW, CONTRACT_EDIT | `importExcel` |
| GET | `/api/v1/contracts/{id}` | CONTRACT_VIEW | `get` |
| GET | `/api/v1/contracts/{id}/pdf` | CONTRACT_VIEW | `pdf` |
| GET | `/api/v1/contracts/{id}/pdf-link` | CONTRACT_VIEW | `pdfLink` |
| POST | `/api/v1/contracts` | CONTRACT_VIEW, CONTRACT_EDIT | `create` |
| PUT | `/api/v1/contracts/{id}` | CONTRACT_VIEW, CONTRACT_EDIT | `update` |
| POST | `/api/v1/contracts/{id}/activate` | CONTRACT_VIEW, CONTRACT_EDIT | `activate` |
| POST | `/api/v1/contracts/{id}/terminate` | CONTRACT_VIEW, CONTRACT_EDIT | `terminate` |
| DELETE | `/api/v1/contracts/{id}` | CONTRACT_VIEW, CONTRACT_DELETE | `delete` |
| POST | `/api/v1/contracts/{id}/appendices` | CONTRACT_VIEW, CONTRACT_EDIT | `addAppendix` |
| PUT | `/api/v1/contracts/appendices/{appendixId}` | CONTRACT_VIEW, CONTRACT_EDIT | `updateAppendix` |
| DELETE | `/api/v1/contracts/appendices/{appendixId}` | CONTRACT_VIEW, CONTRACT_EDIT | `deleteAppendix` |

## DashboardController

`backend/hrm/src/main/java/com/bosskin/controller/dashboard/DashboardController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/dashboard` | DASHBOARD_VIEW | `getDashboard` |
| GET | `/api/v1/dashboard/analytics` | DASHBOARD_VIEW | `getAnalytics` |
| GET | `/api/v1/dashboard/kpi` | DASHBOARD_VIEW | `getKpi` |
| GET | `/api/v1/dashboard/risks` | DASHBOARD_VIEW | `getRisks` |
| GET | `/api/v1/dashboard/range` | DASHBOARD_VIEW | `getRangeDashboard` |

## DocumentController

`backend/hrm/src/main/java/com/bosskin/controller/document/DocumentController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/document-types` | — | `types` |
| POST | `/api/v1/document-types` | EMPLOYEE_DOCUMENT_VIEW, EMPLOYEE_DOCUMENT_EDIT | `createType` |
| PUT | `/api/v1/document-types/{id}` | EMPLOYEE_DOCUMENT_VIEW, EMPLOYEE_DOCUMENT_EDIT | `updateType` |
| DELETE | `/api/v1/document-types/{id}` | EMPLOYEE_DOCUMENT_VIEW, EMPLOYEE_DOCUMENT_EDIT | `deleteType` |
| GET | `/api/v1/employee-documents` | EMPLOYEE_DOCUMENT_VIEW | `list` |
| POST | `/api/v1/employee-documents` | EMPLOYEE_DOCUMENT_VIEW, EMPLOYEE_DOCUMENT_EDIT | `upload` |
| PUT | `/api/v1/employee-documents/{id}` | EMPLOYEE_DOCUMENT_VIEW, EMPLOYEE_DOCUMENT_EDIT | `update` |
| DELETE | `/api/v1/employee-documents/{id}` | EMPLOYEE_DOCUMENT_VIEW, EMPLOYEE_DOCUMENT_EDIT | `delete` |
| POST | `/api/v1/employee-documents/{id}/approve` | EMPLOYEE_DOCUMENT_VIEW, EMPLOYEE_DOCUMENT_EDIT | `approve` |
| POST | `/api/v1/employee-documents/{id}/reject` | EMPLOYEE_DOCUMENT_VIEW, EMPLOYEE_DOCUMENT_EDIT | `reject` |
| GET | `/api/v1/employee-documents/{id}/link` | EMPLOYEE_DOCUMENT_VIEW | `link` |
| GET | `/api/v1/employee-documents/pending` | EMPLOYEE_DOCUMENT_VIEW | `pending` |
| GET | `/api/v1/employee-documents/expiring` | EMPLOYEE_DOCUMENT_VIEW | `expiring` |
| GET | `/api/v1/employee-documents/missing` | EMPLOYEE_DOCUMENT_VIEW | `missing` |
| GET | `/api/v1/employee-documents/self` | — | `self` |
| POST | `/api/v1/employee-documents/self` | — | `uploadSelf` |
| GET | `/api/v1/employee-documents/self/{id}/link` | — | `selfLink` |
| DELETE | `/api/v1/employee-documents/self/{id}` | — | `deleteSelf` |

## DependentController

`backend/hrm/src/main/java/com/bosskin/controller/employee/DependentController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/dependents` | EMPLOYEE_VIEW | `list` |
| GET | `/api/v1/dependents/self` | — | `self` |
| POST | `/api/v1/dependents` | EMPLOYEE_VIEW, EMPLOYEE_UPDATE | `create` |
| PUT | `/api/v1/dependents/{id}` | EMPLOYEE_VIEW, EMPLOYEE_UPDATE | `update` |
| DELETE | `/api/v1/dependents/{id}` | EMPLOYEE_VIEW, EMPLOYEE_UPDATE | `delete` |

## EmployeeController

`backend/hrm/src/main/java/com/bosskin/controller/employee/EmployeeController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/employees` | EMPLOYEE_VIEW | `getAll` |
| GET | `/api/v1/employees/{id}` | EMPLOYEE_VIEW | `getById` |
| POST | `/api/v1/employees` | EMPLOYEE_CREATE | `create` |
| PUT | `/api/v1/employees/{id}` | EMPLOYEE_UPDATE | `update` |
| DELETE | `/api/v1/employees/{id}/device` | EMPLOYEE_UPDATE | `unbindDevice` |
| POST | `/api/v1/employees/{id}/resign` | EMPLOYEE_DELETE | `resign` |
| POST | `/api/v1/employees/{id}/reinstate` | EMPLOYEE_DELETE | `reinstate` |
| DELETE | `/api/v1/employees/{id}` | EMPLOYEE_DELETE | `delete` |

## JobHistoryController

`backend/hrm/src/main/java/com/bosskin/controller/employee/JobHistoryController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/employees/{id}/job-histories` | EMPLOYEE_VIEW | `list` |
| POST | `/api/v1/employees/{id}/job-histories` | EMPLOYEE_VIEW, EMPLOYEE_UPDATE | `create` |
| DELETE | `/api/v1/employees/job-histories/{historyId}` | EMPLOYEE_VIEW, EMPLOYEE_UPDATE | `delete` |
| GET | `/api/v1/org-chart` | EMPLOYEE_VIEW | `orgChart` |

## ProfileController

`backend/hrm/src/main/java/com/bosskin/controller/employee/ProfileController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/profile` | — | `getMyProfile` |
| PUT | `/api/v1/profile` | — | `adminUpdate` |
| PATCH | `/api/v1/profile/avatar` | — | `updateAvatar` |
| POST | `/api/v1/profile/edit-requests` | — | `submitEditRequest` |
| GET | `/api/v1/profile/edit-requests` | — | `getEditRequests` |
| GET | `/api/v1/profile/edit-requests/pending-count` | — | `getPendingCount` |
| PUT | `/api/v1/profile/edit-requests/{id}/approve` | — | `approveRequest` |
| PUT | `/api/v1/profile/edit-requests/{id}/reject` | — | `rejectRequest` |
| GET | `/api/v1/profile/notification-settings` | — | `getNotificationSettings` |
| PATCH | `/api/v1/profile/notification-settings` | — | `updateNotificationSettings` |
| POST | `/api/v1/profile/notification-settings/test` | — | `sendTestNotification` |

## KpiController

`backend/hrm/src/main/java/com/bosskin/controller/kpi/KpiController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/kpi/sets` | — | `sets` |
| GET | `/api/v1/kpi/sets/{id}` | — | `set` |
| POST | `/api/v1/kpi/sets` | — | `create` |
| PUT | `/api/v1/kpi/sets/{id}` | — | `update` |
| DELETE | `/api/v1/kpi/sets/{id}` | — | `delete` |
| GET | `/api/v1/kpi/role-options` | — | `roleOptions` |
| GET | `/api/v1/kpi/sets/{id}/assignments` | — | `assignments` |
| POST | `/api/v1/kpi/sets/{id}/assignments` | — | `assign` |
| POST | `/api/v1/kpi/sets/{id}/assignments/bulk` | — | `assignBulk` |
| DELETE | `/api/v1/kpi/assignments/{id}` | — | `unassign` |
| GET | `/api/v1/kpi/sets/{id}/targets` | — | `targets` |
| PUT | `/api/v1/kpi/sets/{id}/targets` | — | `setTargets` |
| GET | `/api/v1/kpi/sets/{id}/results` | — | `results` |
| GET | `/api/v1/kpi/sets/{id}/entries` | — | `entries` |
| POST | `/api/v1/kpi/sets/{id}/entries` | — | `createEntry` |
| POST | `/api/v1/kpi/sets/{id}/files` | — | `upload` |
| GET | `/api/v1/kpi/files/{id}/link` | — | `fileLink` |
| PUT | `/api/v1/kpi/entries/{id}` | — | `updateEntry` |
| DELETE | `/api/v1/kpi/entries/{id}` | — | `deleteEntry` |

## LeaveController

`backend/hrm/src/main/java/com/bosskin/controller/leave/LeaveController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/leaves/types` | LEAVE_VIEW | `getTypes` |
| POST | `/api/v1/leaves/types` | LEAVE_TYPE_MANAGE | `createType` |
| PUT | `/api/v1/leaves/types/{id}` | LEAVE_TYPE_MANAGE | `updateType` |
| DELETE | `/api/v1/leaves/types/{id}` | LEAVE_TYPE_MANAGE | `deleteType` |
| GET | `/api/v1/leaves/requests` | LEAVE_VIEW | `getRequests` |
| GET | `/api/v1/leaves/requests/page` | LEAVE_VIEW | `searchRequests` |
| POST | `/api/v1/leaves/requests` | LEAVE_REQUEST_CREATE | `createRequest` |
| PUT | `/api/v1/leaves/requests/{id}/approve` | LEAVE_REQUEST_APPROVE | `approve` |
| PUT | `/api/v1/leaves/requests/{id}/reject` | LEAVE_REQUEST_APPROVE | `reject` |
| POST | `/api/v1/leaves/requests/{id}/cancel` | LEAVE_VIEW | `cancel` |
| PUT | `/api/v1/leaves/requests/{id}/applied` | LEAVE_REQUEST_APPROVE | `updateApplied` |
| GET | `/api/v1/leaves/ledger` | — | `getLedger` |
| GET | `/api/v1/leaves/grants` | LEAVE_VIEW | `getGrants` |
| POST | `/api/v1/leaves/grants/manual` | LEAVE_GRANT_MANUAL | `manualGrant` |
| GET | `/api/v1/leaves/accrual-rules` | LEAVE_VIEW | `getAccrualRules` |
| POST | `/api/v1/leaves/accrual-rules` | LEAVE_ACCRUAL_MANAGE | `createAccrualRule` |
| PUT | `/api/v1/leaves/accrual-rules/{id}` | LEAVE_ACCRUAL_MANAGE | `updateAccrualRule` |
| DELETE | `/api/v1/leaves/accrual-rules/{id}` | LEAVE_ACCRUAL_MANAGE | `deleteAccrualRule` |
| POST | `/api/v1/leaves/accrual-rules/run` | LEAVE_ACCRUAL_MANAGE | `runAccrual` |
| GET | `/api/v1/leaves/settings` | LEAVE_VIEW | `getSetting` |
| PUT | `/api/v1/leaves/settings` | LEAVE_ACCRUAL_MANAGE | `updateSetting` |

## EmployeeLocationController

`backend/hrm/src/main/java/com/bosskin/controller/location/EmployeeLocationController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/employees/{employeeId}/locations` | EMPLOYEE_VIEW | `list` |
| POST | `/api/v1/employees/{employeeId}/locations` | EMPLOYEE_UPDATE, EMPLOYEE_VIEW | `create` |
| PUT | `/api/v1/employees/{employeeId}/locations/{locationId}` | EMPLOYEE_UPDATE, EMPLOYEE_VIEW | `update` |
| DELETE | `/api/v1/employees/{employeeId}/locations/{locationId}` | EMPLOYEE_UPDATE, EMPLOYEE_VIEW | `delete` |

## GeoController

`backend/hrm/src/main/java/com/bosskin/controller/location/GeoController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| POST | `/api/v1/geo/resolve-maps-link` | COMPANY_SETTING_MANAGE hoặc DEPARTMENT_MANAGE hoặc EMPLOYEE_UPDATE | `resolveMapsLink` |

## MapTileController

`backend/hrm/src/main/java/com/bosskin/controller/location/MapTileController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/map-tiles/{z}/{x}/{y}.png` | — | `tile` |

## WorkLocationController

`backend/hrm/src/main/java/com/bosskin/controller/location/WorkLocationController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/work-locations` | WORK_LOCATION_VIEW | `list` |
| POST | `/api/v1/work-locations` | WORK_LOCATION_VIEW, WORK_LOCATION_MANAGE | `create` |
| PUT | `/api/v1/work-locations/{id}` | WORK_LOCATION_VIEW, WORK_LOCATION_MANAGE | `update` |
| DELETE | `/api/v1/work-locations/{id}` | WORK_LOCATION_VIEW, WORK_LOCATION_MANAGE | `delete` |
| POST | `/api/v1/work-locations/backfill` | WORK_LOCATION_VIEW, WORK_LOCATION_MANAGE | `backfill` |

## AdminLogController

`backend/hrm/src/main/java/com/bosskin/controller/ops/AdminLogController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/logs` | SYSTEM_ADMIN | `tail` |
| GET | `/admin/logs/files` | SYSTEM_ADMIN | `files` |
| GET | `/admin/logs/download` | SYSTEM_ADMIN | `download` |

## AdminStatsController

`backend/hrm/src/main/java/com/bosskin/controller/ops/AdminStatsController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/stats` | SYSTEM_ADMIN | `getStats` |

## AiPackController

`backend/hrm/src/main/java/com/bosskin/controller/ops/AiPackController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/ai-pack/sections` | EXCEL_IMPORT | `sections` |
| POST | `/api/v1/ai-pack/build` | EXCEL_IMPORT | `build` |
| POST | `/api/v1/ai-pack/preview` | EXCEL_IMPORT | `preview` |
| POST | `/api/v1/ai-pack/apply` | EXCEL_IMPORT | `apply` |

## SetupController

`backend/hrm/src/main/java/com/bosskin/controller/ops/SetupController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/setup/progress` | EXCEL_IMPORT | `progress` |
| GET | `/api/v1/setup/columns` | EXCEL_IMPORT | `columns` |

## FormulaVariableController

`backend/hrm/src/main/java/com/bosskin/controller/payroll/FormulaVariableController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/formula-variables/categories` | PAYROLL_VIEW | `listCategories` |
| GET | `/api/v1/formula-variables` | PAYROLL_VIEW | `list` |
| GET | `/api/v1/formula-variables/all` | PAYROLL_VIEW | `listAll` |
| GET | `/api/v1/formula-variables/{id}/usages` | PAYROLL_VIEW | `usages` |
| POST | `/api/v1/formula-variables/validate` | PAYROLL_VIEW | `validate` |
| POST | `/api/v1/formula-variables` | PAYROLL_CREATE | `create` |
| PUT | `/api/v1/formula-variables/{id}` | PAYROLL_CREATE | `update` |
| PATCH | `/api/v1/formula-variables/{id}/show-in-formula` | PAYROLL_CREATE | `toggleShowInFormula` |
| DELETE | `/api/v1/formula-variables/{id}` | PAYROLL_CREATE | `delete` |

## PayrollController

`backend/hrm/src/main/java/com/bosskin/controller/payroll/PayrollController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/payrolls` | PAYROLL_VIEW | `getByMonth` |
| GET | `/api/v1/payrolls/export-payslips` | PAYROLL_VIEW | `exportPayslips` |
| GET | `/api/v1/payrolls/payslips-pdf` | PAYROLL_VIEW | `payslipsPdf` |
| GET | `/api/v1/payrolls/{id}/pdf` | PAYROLL_VIEW | `payslipPdf` |
| GET | `/api/v1/payrolls/payslips-pdf-link` | PAYROLL_VIEW | `payslipsPdfLink` |
| GET | `/api/v1/payrolls/{id}/pdf-link` | PAYROLL_VIEW | `payslipPdfLink` |
| POST | `/api/v1/payrolls/generate` | PAYROLL_CREATE, PAYROLL_VIEW | `generate` |
| PATCH | `/api/v1/payrolls/{id}` | PAYROLL_CREATE, PAYROLL_VIEW | `patchDraft` |
| POST | `/api/v1/payrolls/{id}/approve` | PAYROLL_APPROVE, PAYROLL_VIEW | `approve` |
| POST | `/api/v1/payrolls/{id}/pay` | PAYROLL_PAY, PAYROLL_VIEW | `markAsPaid` |
| DELETE | `/api/v1/payrolls/{id}` | PAYROLL_CREATE, PAYROLL_VIEW | `delete` |
| POST | `/api/v1/payrolls/{id}/manual-items` | PAYROLL_CREATE, PAYROLL_VIEW | `addManualItem` |
| DELETE | `/api/v1/payrolls/{id}/manual-items/{name}` | PAYROLL_CREATE, PAYROLL_VIEW | `removeManualItem` |
| POST | `/api/v1/payrolls/{id}/recalculate` | PAYROLL_CREATE, PAYROLL_VIEW | `recalculate` |
| GET | `/api/v1/payrolls/by-employee/{employeeId}` | PAYROLL_VIEW | `getByEmployee` |
| GET | `/api/v1/payrolls/self` | ATTENDANCE_SELF | `getSelf` |
| GET | `/api/v1/payrolls/self/{id}/pdf` | ATTENDANCE_SELF | `selfPayslipPdf` |
| GET | `/api/v1/payrolls/self/{id}/pdf-link` | ATTENDANCE_SELF | `selfPayslipPdfLink` |

## PieceController

`backend/hrm/src/main/java/com/bosskin/controller/payroll/PieceController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/piece/products` | — | `products` |
| POST | `/api/v1/piece/products` | — | `createProduct` |
| PUT | `/api/v1/piece/products/{id}` | — | `updateProduct` |
| DELETE | `/api/v1/piece/products/{id}` | — | `deleteProduct` |
| POST | `/api/v1/piece/products/{id}/prices` | — | `addPrice` |
| DELETE | `/api/v1/piece/products/{id}/prices/{priceId}` | — | `deletePrice` |
| GET | `/api/v1/piece/employees` | — | `employees` |
| GET | `/api/v1/piece/entries` | — | `entries` |
| POST | `/api/v1/piece/entries` | — | `createEntry` |
| PUT | `/api/v1/piece/entries/{id}` | — | `updateEntry` |
| DELETE | `/api/v1/piece/entries/{id}` | — | `deleteEntry` |
| POST | `/api/v1/piece/entries/{id}/approve` | — | `approve` |
| POST | `/api/v1/piece/entries/{id}/reject` | — | `reject` |
| POST | `/api/v1/piece/entries/approve-bulk` | — | `approveBulk` |

## SalaryFormulaController

`backend/hrm/src/main/java/com/bosskin/controller/payroll/SalaryFormulaController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/salary-formulas` | PAYROLL_VIEW | `list` |
| POST | `/api/v1/salary-formulas/validate` | PAYROLL_VIEW | `validate` |
| POST | `/api/v1/salary-formulas` | PAYROLL_CREATE | `create` |
| PUT | `/api/v1/salary-formulas/{id}` | PAYROLL_CREATE | `update` |
| DELETE | `/api/v1/salary-formulas/{id}` | PAYROLL_CREATE | `delete` |

## SalaryGradeBandController

`backend/hrm/src/main/java/com/bosskin/controller/payroll/SalaryGradeBandController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/salary-grades/{id}/bands` | PAYROLL_VIEW | `list` |
| PUT | `/api/v1/salary-grades/{id}/bands` | PAYROLL_VIEW, PAYROLL_CREATE | `save` |

## SalaryGradeController

`backend/hrm/src/main/java/com/bosskin/controller/payroll/SalaryGradeController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/salary-grades` | PAYROLL_VIEW | `list` |
| POST | `/api/v1/salary-grades` | PAYROLL_CREATE | `create` |
| PUT | `/api/v1/salary-grades/{id}` | PAYROLL_CREATE | `update` |
| DELETE | `/api/v1/salary-grades/{id}` | PAYROLL_CREATE | `delete` |

## SalaryHistoryController

`backend/hrm/src/main/java/com/bosskin/controller/payroll/SalaryHistoryController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/salary-histories` | PAYROLL_VIEW | `getByEmployee` |
| POST | `/api/v1/salary-histories` | PAYROLL_CREATE, PAYROLL_VIEW | `create` |
| PUT | `/api/v1/salary-histories/{id}` | PAYROLL_CREATE, PAYROLL_VIEW | `update` |
| DELETE | `/api/v1/salary-histories/{id}` | PAYROLL_CREATE, PAYROLL_VIEW | `delete` |

## TaxPolicyController

`backend/hrm/src/main/java/com/bosskin/controller/payroll/TaxPolicyController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/admin/tax-policies` | SYSTEM_ADMIN | `list` |
| POST | `/admin/tax-policies` | SYSTEM_ADMIN | `create` |
| PUT | `/admin/tax-policies/{id}` | SYSTEM_ADMIN | `update` |
| DELETE | `/admin/tax-policies/{id}` | SYSTEM_ADMIN | `delete` |

## ReportController

`backend/hrm/src/main/java/com/bosskin/controller/report/ReportController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/reports/employee-headcount` | EMPLOYEE_VIEW, REPORT_VIEW | `employeeHeadcount` |
| GET | `/api/v1/reports/new-hires` | EMPLOYEE_VIEW, REPORT_VIEW | `newHires` |
| GET | `/api/v1/reports/resigned` | EMPLOYEE_VIEW, REPORT_VIEW | `resigned` |
| GET | `/api/v1/reports/attendance-summary` | ATTENDANCE_VIEW, REPORT_VIEW | `attendanceSummary` |
| GET | `/api/v1/reports/work-locations` | SHIFT_VIEW, WORK_LOCATION_VIEW, WORK_LOCATION_ASSIGN, REPORT_VIEW | `workLocations` |
| GET | `/api/v1/reports/overtime-summary` | ATTENDANCE_VIEW, REPORT_VIEW | `overtimeSummary` |
| GET | `/api/v1/reports/insured-employees` | EMPLOYEE_VIEW, REPORT_VIEW | `insuredEmployees` |
| GET | `/api/v1/reports/dependents` | EMPLOYEE_VIEW, REPORT_VIEW | `dependents` |
| GET | `/api/v1/reports/payroll-summary` | PAYROLL_VIEW, REPORT_VIEW | `payrollSummary` |
| GET | `/api/v1/reports/yearly-overview` | PAYROLL_VIEW, EMPLOYEE_VIEW, LEAVE_VIEW, REPORT_VIEW | `yearlyOverview` |
| GET | `/api/v1/reports/leave-balance` | LEAVE_VIEW, REPORT_VIEW | `leaveBalance` |
| GET | `/api/v1/reports/leave-usage` | LEAVE_VIEW, REPORT_VIEW | `leaveUsage` |

## CompanySettingController

`backend/hrm/src/main/java/com/bosskin/controller/setting/CompanySettingController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/company-settings` | PAYROLL_VIEW, COMPANY_SETTING_MANAGE | `get` |
| PUT | `/api/v1/company-settings` | COMPANY_SETTING_MANAGE, KPI_MANAGE, PIECE_MANAGE | `update` |

## ShiftPlanController

`backend/hrm/src/main/java/com/bosskin/controller/shift/ShiftPlanController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/shift-rotations` | SHIFT_VIEW, SHIFT_MANAGE | `rotations` |
| POST | `/api/v1/shift-rotations` | SHIFT_MANAGE | `createRotation` |
| PUT | `/api/v1/shift-rotations/{id}` | SHIFT_MANAGE | `updateRotation` |
| DELETE | `/api/v1/shift-rotations/{id}` | SHIFT_MANAGE | `deleteRotation` |
| POST | `/api/v1/shift-rotations/{id}/generate` | SHIFT_MANAGE, SHIFT_VIEW | `generate` |
| GET | `/api/v1/shift-swaps` | ATTENDANCE_SELF, SHIFT_SWAP_APPROVE | `swaps` |
| GET | `/api/v1/shift-swaps/my-shifts` | ATTENDANCE_SELF | `myShifts` |
| GET | `/api/v1/shift-swaps/colleagues` | ATTENDANCE_SELF | `colleagues` |
| POST | `/api/v1/shift-swaps` | ATTENDANCE_SELF | `createSwap` |
| PUT | `/api/v1/shift-swaps/{id}/approve` | — | `approveSwap` |
| PUT | `/api/v1/shift-swaps/{id}/reject` | — | `rejectSwap` |
| PUT | `/api/v1/shift-swaps/{id}/cancel` | — | `cancelSwap` |

## ShiftRegistrationController

`backend/hrm/src/main/java/com/bosskin/controller/shift/ShiftRegistrationController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/shift-registration-rounds` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `rounds` |
| POST | `/api/v1/shift-registration-rounds` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `create` |
| PUT | `/api/v1/shift-registration-rounds/{id}` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `update` |
| DELETE | `/api/v1/shift-registration-rounds/{id}` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `delete` |
| POST | `/api/v1/shift-registration-rounds/{id}/open` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `open` |
| POST | `/api/v1/shift-registration-rounds/{id}/close` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `close` |
| GET | `/api/v1/shift-registration-rounds/{id}/board` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `board` |
| POST | `/api/v1/shift-registration-rounds/{id}/days/{date}/approve` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `approveDay` |
| POST | `/api/v1/shift-registrations/{id}/approve` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `approve` |
| POST | `/api/v1/shift-registrations/{id}/reject` | SHIFT_VIEW, SHIFT_REGISTRATION_MANAGE | `reject` |
| GET | `/api/v1/shift-registrations/self/rounds` | SHIFT_REGISTRATION_SELF | `myRounds` |
| GET | `/api/v1/shift-registrations/self/rounds/{id}` | SHIFT_REGISTRATION_SELF | `myRound` |
| PUT | `/api/v1/shift-registrations/self/rounds/{id}` | SHIFT_REGISTRATION_SELF | `saveMine` |

## WorkShiftController

`backend/hrm/src/main/java/com/bosskin/controller/shift/WorkShiftController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/shifts/export` | SHIFT_VIEW, SHIFT_MANAGE | `export` |
| POST | `/api/v1/shifts/preview-import-assignments` | SHIFT_MANAGE | `previewImportAssignments` |
| POST | `/api/v1/shifts/import-assignments` | SHIFT_MANAGE | `importAssignments` |
| GET | `/api/v1/shifts` | SHIFT_VIEW, SHIFT_MANAGE | `list` |
| GET | `/api/v1/shifts/department/{deptId}` | SHIFT_VIEW, SHIFT_MANAGE | `listByDept` |
| POST | `/api/v1/shifts` | SHIFT_MANAGE | `create` |
| PUT | `/api/v1/shifts/{id}` | SHIFT_MANAGE | `update` |
| DELETE | `/api/v1/shifts/{id}` | SHIFT_MANAGE | `delete` |
| GET | `/api/v1/shifts/assignments` | SHIFT_VIEW, SHIFT_MANAGE | `assignments` |
| GET | `/api/v1/shifts/assignments/employee/{empId}` | SHIFT_VIEW, SHIFT_MANAGE | `assignmentsByEmployee` |
| GET | `/api/v1/shifts/employees` | SHIFT_VIEW, SHIFT_MANAGE | `employeesInShiftScope` |
| POST | `/api/v1/shifts/assignments` | SHIFT_VIEW, WORK_LOCATION_ASSIGN, SHIFT_MANAGE | `assign` |
| POST | `/api/v1/shifts/assignments/bulk` | SHIFT_VIEW, WORK_LOCATION_ASSIGN, SHIFT_MANAGE | `bulkAssign` |
| POST | `/api/v1/shifts/locations/direct` | WORK_LOCATION_ASSIGN, SHIFT_MANAGE | `directLocation` |
| PATCH | `/api/v1/shifts/assignments/{id}/location` | SHIFT_VIEW, WORK_LOCATION_ASSIGN, SHIFT_MANAGE | `setLocation` |
| POST | `/api/v1/shifts/assignments/location` | SHIFT_VIEW, WORK_LOCATION_ASSIGN, SHIFT_MANAGE | `bulkSetLocation` |
| DELETE | `/api/v1/shifts/assignments/{id}` | SHIFT_VIEW, SHIFT_MANAGE | `deleteAssignmentById` |
| DELETE | `/api/v1/shifts/assignments` | SHIFT_VIEW, SHIFT_MANAGE | `deleteAssignment` |

## IclockController

`backend/hrm/src/main/java/com/bosskin/controller/timeclock/IclockController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/iclock/cdata` | — | `handshake` |
| POST | `/iclock/cdata` | — | `upload` |
| GET | `/iclock/getrequest` | — | `getRequest` |
| POST | `/iclock/devicecmd` | — | `deviceCmd` |
| GET | `/iclock/ping` | — | `ping` |
| POST | `/iclock/fdata` | — | `fdata` |

## TimeclockController

`backend/hrm/src/main/java/com/bosskin/controller/timeclock/TimeclockController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/timeclock/devices` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `devices` |
| POST | `/api/v1/timeclock/devices` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `createDevice` |
| PUT | `/api/v1/timeclock/devices/{id}` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `updateDevice` |
| DELETE | `/api/v1/timeclock/devices/{id}` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `deleteDevice` |
| POST | `/api/v1/timeclock/devices/{id}/regenerate-token` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `regenerateToken` |
| POST | `/api/v1/timeclock/devices/{id}/poll` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `poll` |
| GET | `/api/v1/timeclock/devices/{id}/logs` | TIMECLOCK_VIEW | `logs` |
| POST | `/api/v1/timeclock/devices/test-connection` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `testConnection` |
| GET | `/api/v1/timeclock/templates` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `templates` |
| GET | `/api/v1/timeclock/mapping/presets` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `presets` |
| POST | `/api/v1/timeclock/mapping/test` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `testMapping` |
| POST | `/api/v1/timeclock/devices/{id}/preview-import` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `previewImport` |
| POST | `/api/v1/timeclock/devices/{id}/import` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `importFile` |
| GET | `/api/v1/timeclock/punches` | TIMECLOCK_VIEW | `punches` |
| GET | `/api/v1/timeclock/unmapped` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `unmapped` |
| POST | `/api/v1/timeclock/unmapped/{code}/assign` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `assign` |
| POST | `/api/v1/timeclock/punches/reprocess` | TIMECLOCK_VIEW, TIMECLOCK_MANAGE | `reprocess` |

## TimeclockPushController

`backend/hrm/src/main/java/com/bosskin/controller/timeclock/TimeclockPushController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| POST | `/api/v1/public/timeclock/push` | — | `push` |

## WorkflowController

`backend/hrm/src/main/java/com/bosskin/controller/workflow/WorkflowController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/workflows/templates` | WORKFLOW_SUBMIT, WORKFLOW_MANAGE | `listTemplates` |
| GET | `/api/v1/workflows/source-options` | WORKFLOW_SUBMIT, WORKFLOW_MANAGE | `sourceOptions` |
| GET | `/api/v1/workflows/approver-options` | WORKFLOW_MANAGE | `approverOptions` |
| GET | `/api/v1/workflows/templates/{id}` | WORKFLOW_SUBMIT, WORKFLOW_MANAGE | `getTemplate` |
| POST | `/api/v1/workflows/templates` | WORKFLOW_MANAGE | `createTemplate` |
| PUT | `/api/v1/workflows/templates/{id}` | WORKFLOW_MANAGE | `updateTemplate` |
| DELETE | `/api/v1/workflows/templates/{id}` | WORKFLOW_MANAGE | `deleteTemplate` |
| GET | `/api/v1/workflows/requests` | WORKFLOW_SUBMIT, WORKFLOW_VIEW, WORKFLOW_MANAGE | `listRequests` |
| GET | `/api/v1/workflows/requests/pending-count` | — | `pendingCount` |
| GET | `/api/v1/workflows/requests/{id}` | — | `getRequest` |
| POST | `/api/v1/workflows/requests` | WORKFLOW_SUBMIT | `submit` |
| PUT | `/api/v1/workflows/requests/{id}` | WORKFLOW_SUBMIT | `resubmit` |
| POST | `/api/v1/workflows/requests/{id}/cancel` | WORKFLOW_SUBMIT | `cancel` |
| POST | `/api/v1/workflows/requests/{id}/approve` | — | `approve` |
| POST | `/api/v1/workflows/requests/{id}/reject` | — | `reject` |
| POST | `/api/v1/workflows/requests/{id}/retry-action` | WORKFLOW_MANAGE | `retryAction` |
| POST | `/api/v1/workflows/requests/{id}/request-info` | — | `requestInfo` |
| POST | `/api/v1/workflows/files` | WORKFLOW_SUBMIT | `upload` |
| GET | `/api/v1/workflows/files/{id}/link` | — | `fileLink` |

## ItemController

`backend/warehouse/src/main/java/com/bosskin/controller/item/ItemController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/warehouse/items` | — | `list` |
| GET | `/api/v1/warehouse/items/groups` | — | `groups` |
| GET | `/api/v1/warehouse/items/search` | — | `search` |
| GET | `/api/v1/warehouse/items/by-code` | — | `byCode` |
| GET | `/api/v1/warehouse/items/{id}` | — | `get` |
| POST | `/api/v1/warehouse/items` | — | `create` |
| PUT | `/api/v1/warehouse/items/{id}` | — | `update` |
| PATCH | `/api/v1/warehouse/items/{id}/active` | — | `setActive` |
| GET | `/api/v1/warehouse/items/{id}/codes` | — | `codes` |
| PUT | `/api/v1/warehouse/items/{id}/codes` | — | `replaceCodes` |
| GET | `/api/v1/warehouse/items/{id}/bom` | — | `bom` |
| PUT | `/api/v1/warehouse/items/{id}/bom` | — | `replaceBom` |

## StockController

`backend/warehouse/src/main/java/com/bosskin/controller/stock/StockController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/warehouse/stock` | — | `stock` |
| GET | `/api/v1/warehouse/stock/ledger` | — | `ledger` |
| GET | `/api/v1/warehouse/stock/cost-adjustments` | — | `costAdjustments` |
| GET | `/api/v1/warehouse/stock/report` | — | `report` |
| GET | `/api/v1/warehouse/stock/usage` | — | `usage` |
| GET | `/api/v1/warehouse/stock/count-warnings` | — | `warnings` |
| GET | `/api/v1/warehouse/overview` | — | `overview` |

## VoucherController

`backend/warehouse/src/main/java/com/bosskin/controller/voucher/VoucherController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/warehouse/documents` | — | `list` |
| POST | `/api/v1/warehouse/documents` | — | `create` |
| GET | `/api/v1/warehouse/documents/{id}` | — | `get` |
| PUT | `/api/v1/warehouse/documents/{id}` | — | `update` |
| DELETE | `/api/v1/warehouse/documents/{id}` | — | `delete` |
| PUT | `/api/v1/warehouse/documents/{id}/fields` | — | `putFields` |
| POST | `/api/v1/warehouse/documents/{id}/post` | — | `post` |
| GET | `/api/v1/warehouse/documents/{id}/pdf-link` | — | `pdfLink` |
| GET | `/api/v1/warehouse/documents/{id}/adjust-preview` | — | `adjustPreview` |
| POST | `/api/v1/warehouse/documents/{id}/adjust` | — | `adjust` |
| POST | `/api/v1/warehouse/documents/{id}/cancel` | — | `cancel` |
| GET | `/api/v1/warehouse/documents/{id}/lines` | — | `lines` |
| GET | `/api/v1/warehouse/documents/{id}/lines/summary` | — | `linesSummary` |
| POST | `/api/v1/warehouse/documents/{id}/lines` | — | `addLines` |
| PATCH | `/api/v1/warehouse/documents/{id}/lines/{lineId}` | — | `patchLine` |
| DELETE | `/api/v1/warehouse/documents/{id}/lines/{lineId}` | — | `deleteLine` |
| DELETE | `/api/v1/warehouse/documents/{id}/lines` | — | `deleteLines` |
| POST | `/api/v1/warehouse/documents/{id}/lines/paste-preview` | — | `pastePreview` |
| POST | `/api/v1/warehouse/documents/{id}/lines/paste-apply` | — | `pasteApply` |

## VoucherTemplateController

`backend/warehouse/src/main/java/com/bosskin/controller/voucher/VoucherTemplateController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/warehouse/voucher-templates` | — | `list` |
| POST | `/api/v1/warehouse/voucher-templates` | — | `create` |
| GET | `/api/v1/warehouse/voucher-templates/{id}` | — | `get` |
| PUT | `/api/v1/warehouse/voucher-templates/{id}` | — | `update` |
| PATCH | `/api/v1/warehouse/voucher-templates/{id}/active` | — | `setActive` |
| POST | `/api/v1/warehouse/voucher-templates/{id}/clone` | — | `clone` |
| DELETE | `/api/v1/warehouse/voucher-templates/{id}` | — | `delete` |
| GET | `/api/v1/warehouse/voucher-templates/{id}/items` | — | `items` |
| POST | `/api/v1/warehouse/voucher-templates/{id}/items` | — | `addItems` |
| DELETE | `/api/v1/warehouse/voucher-templates/{id}/items` | — | `removeItems` |
| PUT | `/api/v1/warehouse/voucher-templates/{id}/items/order` | — | `reorder` |

## WarehouseController

`backend/warehouse/src/main/java/com/bosskin/controller/warehouse/WarehouseController.java`

| Method | Đường dẫn | Quyền | Hàm |
|---|---|---|---|
| GET | `/api/v1/warehouse/warehouses` | — | `list` |
| GET | `/api/v1/warehouse/warehouses/user-options` | — | `userOptions` |
| GET | `/api/v1/warehouse/warehouses/{id}` | — | `get` |
| POST | `/api/v1/warehouse/warehouses` | — | `create` |
| PUT | `/api/v1/warehouse/warehouses/{id}` | — | `update` |
| PATCH | `/api/v1/warehouse/warehouses/{id}/active` | — | `setActive` |
| DELETE | `/api/v1/warehouse/warehouses/{id}` | — | `delete` |
| GET | `/api/v1/warehouse/warehouses/{id}/members` | — | `members` |
| PUT | `/api/v1/warehouse/warehouses/{id}/members` | — | `replaceMembers` |
| GET | `/api/v1/warehouse/warehouse-types` | — | `types` |
| POST | `/api/v1/warehouse/warehouse-types` | — | `createType` |
| PUT | `/api/v1/warehouse/warehouse-types/{id}` | — | `updateType` |
| PATCH | `/api/v1/warehouse/warehouse-types/{id}/active` | — | `setTypeActive` |
| DELETE | `/api/v1/warehouse/warehouse-types/{id}` | — | `deleteType` |
