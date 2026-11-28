<!-- Tự sinh bởi tools/docs/gen_he_thong.py — không sửa tay; sửa code rồi chạy lại. -->

# Danh mục quyền

75 mã quyền (bảng `permissions`, thêm bằng migration). Vai trò của công ty gom một tập quyền + phạm vi phòng ban; cách kiểm tra quyền và phạm vi ở [phân quyền](phan-quyen.md). **Cần** = quyền phải có kèm (`required_rule`), màn Phân quyền tự tích theo. Cột **Endpoint** đếm số API kiểm mã này trực tiếp ở controller.


## ATTENDANCE

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `ATTENDANCE_VIEW` | Xem dữ liệu chấm công |  | 18 | attendance_day_tab, attendance_requests_screen, attendance_screen, attendance_ti |
| `ATTENDANCE_MANAGE` | Chỉnh sửa chấm công | `ATTENDANCE_VIEW` | 14 | attendance_screen, attendance_shared, nav_access, permission_labels |
| `ATTENDANCE_SELF` | Tự check-in/check-out |  | 20 | app_shell, nav_access, permission_labels, shift_swap_screen |
| `ATTENDANCE_REQUEST_APPROVE` | Duyệt yêu cầu chấm công | `ATTENDANCE_VIEW` | 8 | attendance_requests_screen, audit_log_screen, nav_access, permission_labels |
| `ATTENDANCE_APPROVE` | Duyệt / bỏ duyệt bảng công | `ATTENDANCE_VIEW` | 5 | attendance_screen, attendance_shared, audit_log_screen, permission_labels |
| `ATTENDANCE_PERIOD_LOCK` | Khoá / mở lại kỳ công | `ATTENDANCE_VIEW` | 2 | attendance_screen, permission_labels |
| `ATTENDANCE_NOTE_HANDLE` | Xử lý ghi chú chấm công | `ATTENDANCE_VIEW` | 2 | attendance_notes_tab, permission_labels |

## AUDIT

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `AUDIT_VIEW` | Xem nhật ký thao tác |  | 2 | nav_access, permission_labels |

## CALENDAR

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `CALENDAR_VIEW` | Xem ngày lễ và lịch làm việc |  | 15 | company_settings_screen, nav_access, permission_labels, work_calendar_tab |
| `CALENDAR_MANAGE` | Sửa ngày lễ và lịch làm việc | `CALENDAR_VIEW` | 10 | permission_labels, work_calendar_tab |

## COMPANY

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `COMPANY_MANAGE` | Toàn quyền quản trị công ty |  |  | permission_labels |

## COMPANY_SETTING

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `COMPANY_SETTING_VIEW` | Xem cài đặt chung công ty |  |  | company_settings_screen, nav_access, permission_labels |
| `COMPANY_SETTING_MANAGE` | Quản lý cài đặt chung công ty |  | 11 | company_settings_screen, nav_access, permission_labels |

## CONTRACT

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `CONTRACT_VIEW` | Xem hợp đồng lao động |  | 17 | contract_dialogs, contracts_screen, employee_documents_dialog, nav_access, permi |
| `CONTRACT_EDIT` | Tạo / sửa hợp đồng lao động và phụ lục | `CONTRACT_VIEW` | 10 | contract_dialogs, contracts_screen, permission_labels |
| `CONTRACT_DELETE` | Xoá hợp đồng lao động | `CONTRACT_VIEW` | 1 | audit_log_screen, contract_dialogs, permission_labels |

## CUSTOM_TABLE

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `CUSTOM_TABLE_VIEW` | Xem dữ liệu các bảng tuỳ biến (theo phạm vi phòng ban) |  |  | nav_access, permission_labels, roles_screen |
| `CUSTOM_TABLE_EDIT` | Thêm, sửa, xoá dòng của bảng tuỳ biến | `CUSTOM_TABLE_VIEW` |  | custom_record_dialog, nav_access, permission_labels |
| `CUSTOM_TABLE_SELF` | Nhập / xem dòng của chính mình ở bảng tuỳ biến cho phép |  |  | nav_access, permission_labels |
| `CUSTOM_TABLE_MANAGE` | Tạo và sửa bảng tuỳ biến (cột, menu, quyền theo bảng) | `CUSTOM_TABLE_VIEW` |  | nav_access, permission_labels |

## DASHBOARD

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `DASHBOARD_VIEW` | Hiển thị mục Tổng quan trên menu |  | 6 | app_shell, nav_access, permission_labels |

## DEPARTMENT

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `DEPARTMENT_VIEW` | Xem cơ cấu phòng ban |  | 9 | department_service, nav_access, permission_labels, roles_screen |
| `DEPARTMENT_MANAGE` | Tạo/sửa/xóa phòng ban | `DEPARTMENT_VIEW` | 5 | department_screen, department_screen_tile, permission_labels |
| `POSITION_MANAGE` | Tạo/sửa/xóa chức vụ | `DEPARTMENT_VIEW` | 3 | department_screen, permission_labels |

## EMPLOYEE

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `EMPLOYEE_VIEW` | Xem danh sách nhân viên |  | 20 | employee_screen, nav_access, permission_labels, report_screen, roles_screen |
| `EMPLOYEE_CREATE` | Thêm nhân viên mới | `EMPLOYEE_VIEW` | 1 | employee_screen, permission_labels |
| `EMPLOYEE_UPDATE` | Cập nhật thông tin nhân viên | `EMPLOYEE_VIEW` | 11 | auth_service, dependents_dialog, edit_requests_screen, employee_screen_cards, jo |
| `EMPLOYEE_DELETE` | Xóa/vô hiệu hóa nhân viên | `EMPLOYEE_VIEW` | 3 | employee_screen_cards, permission_labels |
| `EMPLOYEE_SENSITIVE_VIEW` | Xem dữ liệu nhạy cảm của nhân viên (CCCD, tài khoản NH, MST, sổ BHXH) | `EMPLOYEE_VIEW` |  | permission_labels |
| `EMPLOYEE_DOCUMENT_VIEW` | Xem tài liệu nhân sự của nhân viên | `EMPLOYEE_VIEW` | 13 | employee_screen_cards, nav_access, permission_labels |
| `EMPLOYEE_DOCUMENT_EDIT` | Tải lên / sửa / xoá / duyệt tài liệu nhân sự, cấu hình loại tài liệu | `EMPLOYEE_DOCUMENT_VIEW` | 8 | documents_screen, employee_documents_dialog, permission_labels |

## EXCEL

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `EXCEL_EXPORT` | Xuất Excel tổng hợp (theo quyền từng module) |  | 6 | nav_access, permission_labels |
| `EXCEL_IMPORT` | Nhập Excel tổng hợp (theo quyền từng module) |  | 16 | excel_import_export_cards, nav_access, permission_labels |

## FACE

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `FACE_SELF` | Đăng ký và xoá mẫu khuôn mặt của chính mình để chấm công | `ATTENDANCE_SELF` | 3 | check_in_out_screen, face_card |
| `FACE_MANAGE` | Xoá mẫu khuôn mặt của nhân viên khác và xem kết quả so khớp |  | 1 |  |

## KPI

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `KPI_SELF` | Xem KPI của chính mình |  |  | nav_access, permission_labels |
| `KPI_VIEW` | Xem KPI của nhân viên (theo phạm vi phòng ban) |  |  | kpi_entries_tab, nav_access, permission_labels, roles_screen |
| `KPI_MANAGE` | Dựng bộ KPI, gán KPI cho nhân viên, đặt mục tiêu, bật / tắt KPI | `KPI_VIEW` | 1 | company_settings_screen, kpi_assign_tab, kpi_entries_tab, kpi_screen, nav_access |

## LEAVE

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `LEAVE_VIEW` | Xem đơn nghỉ và số phép |  | 10 | app_shell, leaves_screen, nav_access, permission_labels, report_screen, roles_sc |
| `LEAVE_REQUEST_CREATE` | Tạo đơn nghỉ | `LEAVE_VIEW` | 1 | leaves_screen, permission_labels |
| `LEAVE_REQUEST_APPROVE` | Duyệt/Từ chối đơn nghỉ | `LEAVE_VIEW` | 3 | leaves_screen, permission_labels |
| `LEAVE_TYPE_MANAGE` | Quản lý loại nghỉ | `LEAVE_TYPE_VIEW` | 3 | leaves_screen, permission_labels |
| `LEAVE_GRANT_MANUAL` | Cấp phép thủ công | `LEAVE_VIEW` | 1 | leaves_screen, permission_labels |
| `LEAVE_ACCRUAL_MANAGE` | Quản lý rule cộng phép tự động | `LEAVE_ACCRUAL_VIEW` | 5 | leaves_screen, permission_labels |
| `LEAVE_TYPE_VIEW` | Xem danh sách loại nghỉ | `LEAVE_VIEW` |  | leaves_screen, permission_labels |
| `LEAVE_ACCRUAL_VIEW` | Xem cài đặt rule cộng phép | `LEAVE_VIEW` |  | leaves_screen, permission_labels |
| `LEAVE_REQUEST_CREATE_FOR_OTHERS` | Tạo đơn nghỉ phép hộ nhân viên khác | `LEAVE_REQUEST_CREATE` |  | leaves_screen, permission_labels |

## PAYROLL

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `PAYROLL_VIEW` | Xem bảng lương |  | 32 | employee_form_screen, employee_screen, nav_access, payroll_screen, payroll_scree |
| `PAYROLL_CREATE` | Tạo bảng lương | `PAYROLL_VIEW` | 20 | employee_screen_cards, payroll_screen, permission_labels, salary_formula_tab, sa |
| `PAYROLL_APPROVE` | Phê duyệt bảng lương | `PAYROLL_VIEW` | 1 | audit_log_screen, payroll_screen, permission_labels |
| `PAYROLL_PAY` | Đánh dấu đã thanh toán lương | `PAYROLL_VIEW` | 1 | audit_log_screen, payroll_screen, permission_labels |

## PIECE

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `PIECE_SELF` | Ghi và xem sản lượng của chính mình |  |  | nav_access, permission_labels, piece_entries_tab |
| `PIECE_VIEW` | Xem sản lượng của nhân viên (theo phạm vi phòng ban) |  |  | nav_access, permission_labels, piece_entries_tab, roles_screen |
| `PIECE_EDIT` | Ghi hộ, sửa và duyệt sản lượng | `PIECE_VIEW` |  | permission_labels, piece_entries_tab |
| `PIECE_MANAGE` | Quản lý sản phẩm, đơn giá và bật / tắt lương theo sản phẩm | `PIECE_VIEW` | 1 | company_settings_screen, nav_access, permission_labels, piece_screen |

## REPORT

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `REPORT_VIEW` | Xem và xuất báo cáo nhân sự |  | 12 | nav_access, permission_labels |

## ROLE

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `ROLE_VIEW` | Xem danh sách vai trò |  | 1 | nav_access, permission_labels, roles_screen |
| `ROLE_MANAGE` | Tạo/sửa/xóa vai trò | `ROLE_VIEW` | 7 | department_screen, permission_labels, roles_screen_roles_tab, roles_screen_users |

## SHIFT

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `SHIFT_VIEW` | Xem ca làm |  | 26 | nav_access, permission_labels, report_screen, roles_screen, shift_rotation_tab,  |
| `SHIFT_MANAGE` | Quản lý ca làm | `SHIFT_VIEW` | 23 | nav_access, permission_labels, shift_assign_tab, shift_screen |
| `SHIFT_SWAP_APPROVE` | Duyệt yêu cầu đổi ca / nhường ca | `SHIFT_VIEW` | 1 | nav_access, permission_labels, shift_swap_screen |
| `SHIFT_REGISTRATION_SELF` | Tự đăng ký lịch làm việc (khi công ty bật) |  | 3 | nav_access, permission_labels |
| `SHIFT_REGISTRATION_MANAGE` | Tạo / mở / đóng đợt đăng ký lịch, duyệt đăng ký thành phân ca | `SHIFT_VIEW` | 10 | permission_labels, shift_screen |
| `WORK_LOCATION_VIEW` | Xem danh mục địa điểm làm việc | `SHIFT_VIEW` | 6 | nav_access, permission_labels, report_screen, shift_screen |
| `WORK_LOCATION_MANAGE` | Tạo / sửa / xoá địa điểm làm việc | `WORK_LOCATION_VIEW` | 4 | permission_labels, work_location_form_dialog, work_location_tab |
| `WORK_LOCATION_ASSIGN` | Gán địa điểm làm việc khi xếp ca | `SHIFT_VIEW` | 6 | permission_labels, report_screen, shift_screen |

## STORAGE

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `STORAGE_VIEW` | Xem và tải file trong mục File của công ty |  |  | nav_access, permission_labels, storage_files_screen |
| `STORAGE_UPLOAD` | Tạo thư mục và tải file lên mục File của công ty | `STORAGE_VIEW` |  | permission_labels, storage_files_screen |
| `STORAGE_MANAGE` | Đổi tên và xoá file, thư mục trong mục File của công ty | `STORAGE_VIEW` |  | permission_labels, storage_files_screen |

## TIMECLOCK

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `TIMECLOCK_VIEW` | Xem máy chấm công và lượt quẹt (theo phạm vi phòng ban) |  | 17 | nav_access, permission_labels, roles_screen |
| `TIMECLOCK_MANAGE` | Thêm / sửa máy chấm công, gán mã chưa ánh xạ, xử lý lại lượt quẹt | `TIMECLOCK_VIEW` | 15 | permission_labels, timeclock_devices_tab, timeclock_punches_tab, timeclock_scree |

## USER

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `USER_MANAGE` | Quản lý tài khoản người dùng |  | 11 | employee_screen_cards, permission_labels, roles_screen, roles_screen_users_tab |

## WORKFLOW

| Mã | Mô tả | Cần | Endpoint | Dùng ở FE |
|---|---|---|---|---|
| `WORKFLOW_SUBMIT` | Gửi đơn theo quy trình tự tạo của công ty |  | 8 | audit_log_screen, nav_access, permission_labels, workflow_requests_screen |
| `WORKFLOW_MANAGE` | Tạo / sửa quy trình và mẫu đơn | `WORKFLOW_VIEW` | 9 | nav_access, permission_labels |
| `WORKFLOW_VIEW` | Xem mọi đơn quy trình của công ty (theo phạm vi phòng ban) |  | 1 | nav_access, permission_labels, roles_screen, workflow_requests_screen |

## Kiểm tra đồng bộ

- Mã quyền dùng trong code nhưng DB không có: không có ✔
- Mã quyền có trong DB nhưng không code nào dùng: không có ✔
