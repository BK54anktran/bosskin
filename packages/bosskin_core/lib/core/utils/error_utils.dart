import 'package:dio/dio.dart';
import 'package:flutter/foundation.dart';

import '../localization/language_service.dart';

const _viMessages = <String, String>{
  'error.department.parent_cycle': 'Không chọn được phòng con / cấp dưới của chính phòng này làm phòng cha',
  'error.import.department_cycle': 'Phòng ban "{0}" tạo thành vòng lặp phòng cha – phòng con',
  'error.department.tolerance_invalid': 'Dung sai phải từ 0 phút trở lên',
  'error.user.cannot_reset_self': 'Không tự đặt lại mật khẩu của mình ở đây — dùng Đổi mật khẩu trong Hồ sơ',
  'error.notification.not_configured': 'Máy chủ chưa bật thông báo đẩy — liên hệ quản trị hệ thống',
  'error.notification.no_device': 'Tài khoản chưa gắn thiết bị nhận thông báo — bật thông báo và lưu trên điện thoại trước',
  'error.notification.not_found': 'Không tìm thấy thông báo',
  'error.notification.send_failed': 'Không gửi được thông báo tới thiết bị ({0}) — mở lại app, bật thông báo rồi thử lại',
  'error.user.no_pending_accounts': 'Không có tài khoản nào đang chờ đổi mật khẩu lần đầu',
  'error.permission.denied': 'Không có quyền thực hiện thao tác này',
  'error.role.system_locked': 'Vai trò Admin mặc định bị khoá — không sửa quyền, đổi tên hay xoá được',
  'error.user.first_admin_locked': 'Tài khoản admin đầu tiên của công ty được bảo vệ — không thể đổi vai trò, quyền, mật khẩu, 2FA hay khoá',
  'error.geo.link_invalid': 'Link không hợp lệ — hãy dán link Google Maps hoặc tọa độ dạng 10.77, 106.70',
  'error.geo.link_not_resolved': 'Không lấy được tọa độ từ link này — mở link trên Google Maps, chọn Chia sẻ rồi dán lại',
  'error.geo.link_unreachable': 'Không mở được link Google Maps lúc này — thử lại sau hoặc dán link dài / nhập tọa độ',
  'error.geo.rate_limited': 'Thao tác quá nhanh — chờ một phút rồi thử lại',
  'error.department.must_be_child_in_scope': 'Chỉ được tạo phòng ban con trong phạm vi được phép',
  'error.department.parent_out_of_scope': 'Phòng ban cha không nằm trong phạm vi được phép',
  'error.excel.import_failed': 'Import file thất bại, vui lòng kiểm tra lại file',
  'error.auth.refresh_token_expired': 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại',
  'error.auth.unauthorized': 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại',
  'error.auth.invalid_refresh_token': 'Phiên đăng nhập không hợp lệ, vui lòng đăng nhập lại',
  'error.auth.account_disabled': 'Tài khoản đã bị khoá',
  'error.user.cannot_disable_self': 'Không thể tự khoá tài khoản của chính mình',
  'error.permission.cannot_change_own': 'Không thể tự thay đổi vai trò hoặc quyền của chính mình',
  'error.permission.grant_exceeds_own': 'Không thể cấp quyền mà bạn không có',
  'error.data.conflict': 'Dữ liệu bị trùng hoặc đang được sử dụng',
  'error.not_found': 'Không tìm thấy dữ liệu',
  'error.bad_request': 'Yêu cầu không hợp lệ',
  'error.internal': 'Có lỗi hệ thống, vui lòng thử lại sau',
  'error.auth.too_many_attempts': 'Sai mật khẩu quá nhiều lần, vui lòng thử lại sau 15 phút',
  'error.upload.invalid_folder': 'Thư mục tải lên không hợp lệ',
  'error.excel.module_not_permitted': 'File có sheet của chức năng bạn không có quyền nhập',
  'error.company.cutoff_day_invalid': 'Ngày chốt công phải từ 1 đến 28',
  'error.company.hours_per_day_invalid': 'Số giờ/ngày không hợp lệ',
  'error.company.inactive': 'Công ty đã ngừng hoạt động',
  'error.company.trial_expired': 'Công ty đã hết thời gian dùng thử. Vui lòng liên hệ BossKin để tiếp tục sử dụng',
  'error.trial.token_invalid': 'Liên kết không hợp lệ',
  'error.trial.email_used': 'Email này đã được dùng để dùng thử, mỗi email chỉ được tạo một công ty',
  'error.trial.token_expired': 'Liên kết đã hết hạn, vui lòng đăng ký lại',
  'error.trial.terms_required': 'Vui lòng đồng ý Điều khoản dịch vụ để kích hoạt',
  'error.retention.disabled': 'Tự xoá dữ liệu theo thời hạn đang tắt (RETENTION_ENABLED)',
  'error.billing.company_not_found': 'Không tìm thấy công ty',
  'error.billing.item_code_duplicate': 'Mã mục giá {0} đã tồn tại',
  'error.billing.item_code_invalid': 'Mã mục giá gồm 2–30 ký tự: chữ in hoa, số, gạch dưới, bắt đầu bằng chữ',
  'error.billing.item_invalid': 'Tên mục giá không được trống (tối đa 150 ký tự), đơn giá từ 0 đến 100.000.000',
  'error.billing.item_not_found': 'Không tìm thấy mục giá',
  'error.billing.line_invalid': 'Dòng dịch vụ không hợp lệ: cần tên, số người ≥ 1, số tháng ≥ 1, đơn giá ≥ 0 (tối đa 30 dòng)',
  'error.billing.paid_amount_mismatch': 'Số tiền thu phải đúng bằng tổng của phiếu (chưa hỗ trợ thu một phần)',
  'error.billing.paid_date_invalid': 'Ngày thu không được ở tương lai hoặc trước ngày lập phiếu',
  'error.billing.period_invalid': 'Ngày kết thúc / hạn thanh toán không được trước ngày bắt đầu / ngày lập',
  'error.billing.plan_item_unknown': 'Mục giá {0} không có hoặc đã ngừng dùng',
  'error.billing.plan_items_required': 'Chọn ít nhất một mục dịch vụ cho gói',
  'error.billing.request_already_final': 'Phiếu đã thu hoặc đã huỷ nên không đổi được nữa',
  'error.billing.request_empty': 'Phiếu chưa có dòng dịch vụ hoặc tổng tiền bằng 0 nên chưa gửi được',
  'error.billing.request_invalid': 'Thiếu tên khách hàng hoặc thông tin phiếu không hợp lệ',
  'error.billing.request_not_editable': 'Chỉ phiếu nháp mới sửa, xoá hoặc gửi được',
  'error.billing.request_not_found': 'Không tìm thấy phiếu',
  'error.billing.request_not_sent': 'Phiếu phải ở trạng thái đã gửi mới ghi nhận thu tiền được',
  'error.billing.subscription_invalid': 'Số người của gói phải từ 1 đến 100.000',
  'error.billing.subscription_not_found': 'Công ty chưa khai gói dịch vụ',
  'error.billing.tax_invalid': 'Thuế suất chỉ nhận 0%, 5%, 8% hoặc 10%',
  'error.company.purged': 'Dữ liệu công ty này đã bị xoá theo thời hạn lưu',
  'error.trial.code_unavailable': 'Không tạo được công ty lúc này, vui lòng thử lại sau',
  'error.trial.email_required': 'Vui lòng nhập email để nhận thông tin tài khoản dùng thử',
  'error.company.not_found': 'Không tìm thấy công ty',
  'error.demo.already_present': 'Công ty đã có dữ liệu mẫu',
  'error.demo.running': 'Dữ liệu mẫu đang được xử lý, vui lòng đợi',
  'error.demo.seed_failed': 'Không tạo được một phần dữ liệu mẫu',
  'error.demo.unavailable': 'Chưa có dữ liệu mẫu cho các tính năng đang bật',
  'error.company.tolerance_invalid': 'Cấu hình dung sai không hợp lệ',
  'error.date.invalid_format': 'Ngày không đúng định dạng',
  'error.department.not_found': 'Không tìm thấy phòng ban',
  'error.excel.export_failed': 'Xuất Excel thất bại',
  'error.excel.file_empty': 'File trống',
  'error.excel.too_many_rows': 'Tối đa {0} dòng mỗi lần nhập',
  'error.excel.history_no_file': 'Bản ghi này không còn file gốc',
  'error.excel.link_unavailable': 'Không tạo được liên kết tải file',
  'error.storage.file_not_found': 'Không tìm thấy file',
  'error.storage.folder_not_found': 'Không tìm thấy thư mục',
  'error.storage.folder_name_invalid': 'Tên thư mục không hợp lệ (1–100 ký tự, không chứa / hoặc \\)',
  'error.storage.folder_exists': 'Đã có thư mục cùng tên ở vị trí này',
  'error.storage.folder_too_deep': 'Thư mục lồng tối đa {0} cấp',
  'error.storage.folder_limit': 'Mỗi công ty tối đa {0} thư mục',
  'error.storage.folder_not_empty': 'Thư mục còn file hoặc thư mục con, hãy xoá chúng trước',
  'error.storage.file_empty': 'File rỗng: {0}',
  'error.storage.file_too_large': 'File quá lớn (tối đa 20 MB): {0}',
  'error.storage.no_files': 'Chưa chọn file nào',
  'error.storage.too_many_files': 'Chọn tối đa {0} file mỗi lần',
  'error.storage.zip_too_many': 'Tải nhiều file tối đa {0} file mỗi lần',
  'error.storage.zip_too_large': 'Tổng dung lượng vượt {0} MB, hãy chọn ít file hơn',
  'error.storage.zip_failed': 'Không tạo được file nén',
  'error.storage.cannot_delete': 'File này không được phép xoá',
  'error.storage.cannot_rename': 'File này không được phép đổi tên',
  'error.storage.file_name_invalid': 'Tên file không hợp lệ (1–255 ký tự, không chứa / hoặc \\)',
  'error.storage.rename_ext': 'Không đổi được đuôi file, giữ nguyên phần đuôi (ví dụ .pdf)',
  'error.storage.delete_failed': 'Không xoá được file khỏi kho lưu trữ',
  'error.excel.history_not_found': 'Không tìm thấy lịch sử nhập/xuất',
  'error.excel.invalid_format': 'File không đúng định dạng Excel',
  'error.permission.department_scope': 'Nhân viên nằm ngoài phạm vi phòng ban bạn được xem',
  'error.role.not_found': 'Không tìm thấy vai trò',
  'error.position.in_use': 'Chức vụ còn trong quá trình công tác của nhân viên, không xoá được',
  'error.import.position_in_use': 'Chức vụ {0} còn nhân viên hoặc quá trình công tác dùng, không xoá được',
  'error.password.weak': 'Mật khẩu phải có ít nhất 8 ký tự, gồm cả chữ và số',
  'error.import.weak_password': 'Mật khẩu ban đầu của nhân viên "{0}" chưa đủ mạnh (≥ 8 ký tự, có chữ và số)',
  'error.password.confirm_mismatch': 'Mật khẩu xác nhận không khớp',
  'error.password.current_wrong': 'Mật khẩu hiện tại không đúng',
  'error.remember_login.disabled': 'Công ty chưa bật chức năng ghi nhớ đăng nhập',
  'error.remember_login.days_invalid': 'Thời hạn ghi nhớ đăng nhập không hợp lệ',
  'error.password.same_as_current': 'Mật khẩu mới phải khác mật khẩu hiện tại',
  'error.auth.password_change_required': 'Vui lòng đổi mật khẩu trước khi tiếp tục',
  'error.user.not_found': 'Không tìm thấy tài khoản',
  'error.auth.bad_credentials': 'Email hoặc mật khẩu không đúng',
  'error.sysadmin.email_invalid': 'Email không hợp lệ',
  'error.company.approval_mode_invalid': 'Chế độ duyệt không hợp lệ',
  'error.company.employer_rate_invalid': 'Tỷ lệ bảo hiểm công ty đóng phải từ 0 đến 50%',
  'error.company.min_wage_region_invalid': 'Vùng lương tối thiểu phải từ 1 đến 4',
  'error.sysadmin.cannot_change_self': 'Không thể thao tác trên chính tài khoản của bạn',
  'error.sysadmin.last_active': 'Phải còn ít nhất một quản trị viên đang hoạt động',
  'error.mcp.name_invalid': 'Tên khoá MCP phải có từ 1 đến 100 ký tự',
  'error.mcp.companies_required': 'Chọn ít nhất một công ty cho khoá MCP',
  'error.mcp.company_not_found': 'Có công ty đã chọn không tồn tại',
  'error.mcp.permissions_required': 'Chọn ít nhất một quyền cho khoá MCP',
  'error.mcp.permission_unknown': 'Mã quyền không tồn tại: {0}',
  'error.mcp.expiry_past': 'Ngày hết hạn phải ở tương lai',
  'error.mcp.key_not_found': 'Không tìm thấy khoá MCP',
  'error.mcp.key_invalid': 'Khoá MCP không đúng, đã tắt hoặc đã hết hạn',
  'error.sysadmin.not_found': 'Không tìm thấy quản trị viên',
  'error.trial.name_required': 'Vui lòng nhập họ tên',
  'error.trial.company_required': 'Vui lòng nhập tên công ty',
  'error.trial.phone_invalid': 'Số điện thoại không hợp lệ',
  'error.trial.email_invalid': 'Email không hợp lệ',
  'error.trial.consent_required': 'Vui lòng đồng ý để được liên hệ',
  'error.trial.too_many': 'Bạn đã gửi quá nhiều lần, vui lòng thử lại sau',
  'error.trial.not_found': 'Không tìm thấy yêu cầu dùng thử',
  'error.trial.store_unavailable': 'Không kết nối được nơi lưu yêu cầu dùng thử (Supabase), thử lại sau',
  'error.2fa.already_enabled': 'Xác thực 2 lớp đã được bật',
  'error.2fa.challenge_invalid': 'Phiên xác thực đã hết hạn, vui lòng đăng nhập lại',
  'error.2fa.invalid_code': 'Mã xác thực không đúng',
  'error.2fa.required_by_company': 'Công ty bắt buộc quản trị dùng xác thực 2 lớp, không tắt được',
  'error.2fa.setup_not_started': 'Chưa bắt đầu cài đặt, vui lòng mở lại bước quét mã QR',
  'error.auth.device_mismatch': 'Phiên đăng nhập không thuộc thiết bị này, vui lòng đăng nhập lại',
  'error.auth.session_revoked': 'Phiên đăng nhập đã bị thu hồi, vui lòng đăng nhập lại',
  'error.department.has_positions': 'Phòng ban còn chức vụ, không xoá được',
  'error.department.has_children': 'Phòng ban còn phòng con, không xoá được',
  'error.department.parent_not_found': 'Phòng ban cha không tồn tại',
  'error.department.self_parent': 'Phòng ban không thể là cha của chính nó',
  'error.department.code_duplicate': 'Mã phòng ban đã tồn tại',
  'error.import.parent_department_missing': 'Mã phòng ban cha "{0}" không tồn tại (dòng: {1})',
  'error.company.module_disabled': 'Công ty chưa được bật chức năng này',
  'error.company.module_invalid': 'Gói chức năng không hợp lệ: {0}',
  'error.company.module_requires': 'Gói {0} cần bật kèm gói {1}',
  'error.company.feature_disabled': 'Công ty chưa đăng ký tính năng này',
  'error.company.feature_invalid': 'Mã tính năng không hợp lệ: {0}',
  'error.company.feature_requires': 'Tính năng {0} cần bật kèm {1}',
  'error.company.feature_requires_any': 'Tự chấm công ({0}) cần bật {1} hoặc {2}',
  'error.import.position_missing': 'Mã chức vụ "{0}" không tồn tại (nhân viên: {1})',
  'error.import.department_missing': 'Mã phòng ban "{0}" không tồn tại (nhân viên: {1})',
  'error.import.manager_not_found': 'Mã quản lý trực tiếp "{0}" không tồn tại',
  'error.import.manager_needs_code': 'Dòng chưa có mã nhân viên nên chưa gán được quản lý trực tiếp (nhân viên đã được lưu)',
  'error.import.email_in_use': 'Email "{0}" đã được sử dụng',
  'error.import.email_missing': 'Nhân viên "{0}" thiếu email',
  'error.import.join_date_missing': 'Thiếu ngày vào làm — sẽ lấy ngày nhập file',
  'error.position.not_in_department': 'Chức vụ không thuộc phòng ban đã chọn',
  'error.position.not_found': 'Chức vụ không tồn tại',
  'error.email.in_use': 'Email đã được sử dụng',
  'error.time.range_invalid': 'Khoảng giờ không hợp lệ',
  'error.date.range_invalid': 'Khoảng ngày không hợp lệ',
  'error.time.end_before_start': 'Giờ kết thúc phải sau giờ bắt đầu',
  'error.role.delete_forbidden': 'Không có quyền xoá vai trò này',
  'error.role.edit_forbidden': 'Không có quyền sửa vai trò này',
  'error.role.scope_department_invalid': 'Phòng ban phạm vi của vai trò không hợp lệ',
  'error.role.name_duplicate': 'Tên vai trò đã tồn tại trong công ty',
  'error.permission.invalid_code': 'Quyền không hợp lệ: {0}',
  'error.import.position_department_required': 'Chức vụ "{0}" thiếu mã phòng ban',
  'error.import.position_department_missing': 'Mã phòng ban "{0}" không tồn tại (chức vụ: {1})',
  'error.company.code_duplicate': 'Mã công ty đã tồn tại',
  'error.company.code_invalid': 'Mã công ty 2–12 ký tự chữ hoa / số, bắt đầu bằng chữ',
  'error.company.currency_invalid': 'Tiền tệ không được hỗ trợ: {0}',
  'error.company.timezone_invalid': 'Múi giờ không hợp lệ: {0}',
  'error.company.code_prefix_conflict': 'Mã công ty trùng phần đầu với mã công ty {0} — mã nhân viên sẽ bị lẫn, chọn mã khác',
  'error.company.code_immutable': 'Không đổi được mã công ty (là tiền tố mã nhân viên)',
  'error.company.custom_table_limit_invalid': 'Số bảng dữ liệu tối đa phải từ 0 đến 200',
  'error.company.name_required': 'Thiếu tên công ty',
  'error.company.domain_required': 'Thiếu đuôi email công ty',
  'error.company.domain_invalid': 'Đuôi email không hợp lệ (VD: th.com)',
  'error.company.domain_duplicate': 'Đuôi email @{0} đã thuộc công ty khác',
  'error.company.domain_accounts_mismatch': 'Không đổi được sang @{0}: còn {1} tài khoản dùng đuôi khác',
  'error.email.domain_mismatch': 'Email phải có dạng tên@{0} (VD: an.nguyen@{0})',
  'error.auth.invalid_session': 'Phiên đăng nhập không hợp lệ, vui lòng đăng nhập lại',
  'error.permission.self_only': 'Chỉ được xem dữ liệu của chính mình',
  'error.role.not_in_company': 'Vai trò không thuộc công ty này',
  'error.role.invalid': 'Vai trò không hợp lệ: {0}',
  'error.user.email_password_required': 'Email và mật khẩu là bắt buộc',
  'error.position.code_duplicate': 'Mã chức vụ đã tồn tại',
  // Import Excel (từng dòng) và upload
  'error.role.name_invalid': 'Tên vai trò không hợp lệ',
  'error.role.import_permissions_required': 'Vai trò mới cần có danh sách quyền',
  'error.role.import_delete_unsupported': 'Không xoá vai trò qua Excel (xoá ở màn Phân quyền)',
  'error.user.import_delete_unsupported': 'Không xoá tài khoản qua Excel',
  'error.s3.file_empty': 'File rỗng',
  'error.log.not_available': 'Máy chủ chưa ghi log ra file',
  'error.s3.file_too_large': 'File vượt quá 10 MB',
  'error.s3.invalid_type': 'Định dạng file không được hỗ trợ',
  'error.s3.invalid_url': 'Đường dẫn file không hợp lệ',
  'error.s3.upload_failed': 'Tải file lên thất bại, vui lòng thử lại',
};

const _enMessages = <String, String>{
  'error.department.parent_cycle': 'A sub-department of this department cannot be its parent',
  'error.import.department_cycle': 'Department "{0}" creates a parent–child loop',
  'error.department.tolerance_invalid': 'Tolerance must be 0 minutes or more',
  'error.user.cannot_reset_self': 'You cannot reset your own password here — use Change password in Profile',
  'error.notification.not_configured': 'Push notifications are not enabled on the server — contact the system administrator',
  'error.notification.no_device': 'No device is linked to this account — turn notifications on and save on your phone first',
  'error.notification.not_found': 'Notification not found',
  'error.notification.send_failed': 'Could not deliver the notification to the device ({0}) — reopen the app, turn notifications on and try again',
  'error.user.no_pending_accounts': 'No accounts are waiting for a first password change',
  'error.permission.denied': 'You do not have permission to perform this action',
  'error.role.system_locked': 'The default Admin role is locked — its permissions, name and deletion cannot be changed',
  'error.user.first_admin_locked': 'The company\'s first admin account is protected — its roles, permissions, password, 2FA and status cannot be changed',
  'error.geo.link_invalid': 'Invalid link — paste a Google Maps link or coordinates like 10.77, 106.70',
  'error.geo.link_not_resolved': 'Could not get coordinates from this link — open it in Google Maps, tap Share and paste again',
  'error.geo.link_unreachable': 'Could not open the Google Maps link right now — try again later or paste the long link / type the coordinates',
  'error.geo.rate_limited': 'Too many requests — wait a minute and try again',
  'error.department.must_be_child_in_scope': 'You can only create sub-departments within your permitted scope',
  'error.department.parent_out_of_scope': 'The parent department is outside your permitted scope',
  'error.excel.import_failed': 'Import failed, please check the file and try again',
  'error.auth.refresh_token_expired': 'Session expired, please sign in again',
  'error.auth.unauthorized': 'Session expired, please sign in again',
  'error.auth.invalid_refresh_token': 'Invalid session, please sign in again',
  'error.auth.account_disabled': 'The account has been locked',
  'error.user.cannot_disable_self': 'You cannot lock your own account',
  'error.permission.cannot_change_own': 'You cannot change your own roles or permissions',
  'error.permission.grant_exceeds_own': 'You cannot grant permissions you do not have',
  'error.data.conflict': 'The data is duplicated or still in use',
  'error.not_found': 'Not found',
  'error.bad_request': 'Invalid request',
  'error.internal': 'A system error occurred, please try again later',
  'error.auth.too_many_attempts': 'Too many failed attempts, please try again in 15 minutes',
  'error.upload.invalid_folder': 'Invalid upload folder',
  'error.excel.module_not_permitted': 'The file contains a sheet you are not allowed to import',
  'error.company.cutoff_day_invalid': 'Cutoff day must be between 1 and 28',
  'error.company.hours_per_day_invalid': 'Invalid hours per day',
  'error.company.inactive': 'This company is inactive',
  'error.company.trial_expired': 'This company\'s trial has ended. Please contact BossKin to keep using it',
  'error.trial.token_invalid': 'Invalid link',
  'error.trial.email_used': 'This email has already been used for a trial; each email can create only one company',
  'error.trial.token_expired': 'This link has expired, please sign up again',
  'error.trial.terms_required': 'Please accept the Terms of Service to activate',
  'error.retention.disabled': 'Automatic retention deletion is turned off (RETENTION_ENABLED)',
  'error.billing.company_not_found': 'Company not found',
  'error.billing.item_code_duplicate': 'Price item code {0} already exists',
  'error.billing.item_code_invalid': 'Price item code must be 2–30 characters: capital letters, digits, underscore, starting with a letter',
  'error.billing.item_invalid': 'Price item name is required (max 150 characters) and the unit price must be between 0 and 100,000,000',
  'error.billing.item_not_found': 'Price item not found',
  'error.billing.line_invalid': 'Invalid service line: name required, people ≥ 1, months ≥ 1, unit price ≥ 0 (max 30 lines)',
  'error.billing.paid_amount_mismatch': 'The amount received must equal the request total (partial payments are not supported)',
  'error.billing.paid_date_invalid': 'The payment date cannot be in the future or before the issue date',
  'error.billing.period_invalid': 'End date / due date cannot be before the start date / issue date',
  'error.billing.plan_item_unknown': 'Price item {0} does not exist or is inactive',
  'error.billing.plan_items_required': 'Select at least one service item for the plan',
  'error.billing.request_already_final': 'The request is already paid or cancelled and cannot be changed',
  'error.billing.request_empty': 'The request has no service lines or the total is 0, so it cannot be sent yet',
  'error.billing.request_invalid': 'Customer name is missing or the request data is invalid',
  'error.billing.request_not_editable': 'Only draft requests can be edited, deleted or sent',
  'error.billing.request_not_found': 'Payment request not found',
  'error.billing.request_not_sent': 'The request must be in the sent state before a payment can be recorded',
  'error.billing.subscription_invalid': 'Plan people count must be between 1 and 100,000',
  'error.billing.subscription_not_found': 'This company has no plan configured yet',
  'error.billing.tax_invalid': 'Tax rate must be 0%, 5%, 8% or 10%',
  'error.company.purged': 'This company\'s data was deleted under the retention period',
  'error.trial.code_unavailable': 'Could not create the company right now, please try again later',
  'error.trial.email_required': 'Please enter your email to receive the trial account details',
  'error.company.not_found': 'Company not found',
  'error.demo.already_present': 'This company already has sample data',
  'error.demo.running': 'Sample data is being processed, please wait',
  'error.demo.seed_failed': 'Part of the sample data could not be created',
  'error.demo.unavailable': 'No sample data is available for the enabled features',
  'error.company.tolerance_invalid': 'Invalid tolerance setting',
  'error.date.invalid_format': 'Invalid date format',
  'error.department.not_found': 'Department not found',
  'error.excel.too_many_rows': 'At most {0} rows per import',
  'error.excel.export_failed': 'Excel export failed',
  'error.excel.file_empty': 'The file is empty',
  'error.excel.history_no_file': 'This history entry has no file',
  'error.excel.link_unavailable': 'Could not create a download link',
  'error.storage.file_not_found': 'File not found',
  'error.storage.folder_not_found': 'Folder not found',
  'error.storage.folder_name_invalid': 'Invalid folder name (1–100 characters, no / or \\)',
  'error.storage.folder_exists': 'A folder with this name already exists here',
  'error.storage.folder_too_deep': 'Folders can be nested at most {0} levels',
  'error.storage.folder_limit': 'Each company can have at most {0} folders',
  'error.storage.folder_not_empty': 'The folder still has files or subfolders, delete them first',
  'error.storage.file_empty': 'Empty file: {0}',
  'error.storage.file_too_large': 'File too large (max 20 MB): {0}',
  'error.storage.no_files': 'No file selected',
  'error.storage.too_many_files': 'Select at most {0} files at a time',
  'error.storage.zip_too_many': 'You can download at most {0} files at a time',
  'error.storage.zip_too_large': 'Total size exceeds {0} MB, select fewer files',
  'error.storage.zip_failed': 'Could not create the archive',
  'error.storage.cannot_delete': 'This file cannot be deleted',
  'error.storage.cannot_rename': 'This file cannot be renamed',
  'error.storage.file_name_invalid': 'Invalid file name (1–255 characters, no / or \\)',
  'error.storage.rename_ext': 'The file extension cannot be changed (e.g. keep .pdf)',
  'error.storage.delete_failed': 'Could not delete the file from storage',
  'error.excel.history_not_found': 'Import/export history not found',
  'error.excel.invalid_format': 'The file is not a valid Excel file',
  'error.permission.department_scope': 'The employee is outside your department scope',
  'error.role.not_found': 'Role not found',
  'error.position.in_use': 'This position is still in employees\' job history and cannot be deleted',
  'error.import.position_in_use': 'Position {0} is still used by employees or job history and cannot be deleted',
  'error.user.not_found': 'User not found',
  'error.password.weak': 'Password must be at least 8 characters with both letters and digits',
  'error.import.weak_password': 'Initial password for "{0}" is too weak (≥ 8 characters, letters and digits)',
  'error.password.confirm_mismatch': 'Password confirmation does not match',
  'error.password.current_wrong': 'Current password is incorrect',
  'error.remember_login.disabled': 'Your company has not turned on remembered sign-in',
  'error.remember_login.days_invalid': 'Invalid remember-sign-in period',
  'error.password.same_as_current': 'New password must differ from the current one',
  'error.auth.password_change_required': 'Please change your password before continuing',
  'error.auth.bad_credentials': 'Incorrect email or password',
  'error.sysadmin.email_invalid': 'Invalid email',
  'error.company.approval_mode_invalid': 'Invalid approval mode',
  'error.company.employer_rate_invalid': 'Employer insurance rate must be between 0 and 50%',
  'error.company.min_wage_region_invalid': 'Minimum wage region must be 1 to 4',
  'error.sysadmin.cannot_change_self': 'You cannot do this on your own account',
  'error.sysadmin.last_active': 'At least one active administrator is required',
  'error.mcp.name_invalid': 'MCP key name must be 1 to 100 characters',
  'error.mcp.companies_required': 'Select at least one company for the MCP key',
  'error.mcp.company_not_found': 'A selected company does not exist',
  'error.mcp.permissions_required': 'Select at least one permission for the MCP key',
  'error.mcp.permission_unknown': 'Unknown permission code: {0}',
  'error.mcp.expiry_past': 'The expiry date must be in the future',
  'error.mcp.key_not_found': 'MCP key not found',
  'error.mcp.key_invalid': 'The MCP key is wrong, disabled or expired',
  'error.sysadmin.not_found': 'Administrator not found',
  'error.trial.name_required': 'Please enter your name',
  'error.trial.company_required': 'Please enter the company name',
  'error.trial.phone_invalid': 'Invalid phone number',
  'error.trial.email_invalid': 'Invalid email',
  'error.trial.consent_required': 'Please agree to be contacted',
  'error.trial.too_many': 'Too many submissions, please try again later',
  'error.trial.not_found': 'Trial request not found',
  'error.trial.store_unavailable': 'Cannot reach the trial request store (Supabase), please try again',
  'error.2fa.already_enabled': 'Two-factor authentication is already on',
  'error.2fa.challenge_invalid': 'Verification session expired, please sign in again',
  'error.2fa.invalid_code': 'Incorrect verification code',
  'error.2fa.required_by_company': 'Your company requires two-factor authentication for administrators; it cannot be turned off',
  'error.2fa.setup_not_started': 'Setup not started, please reopen the QR code step',
  'error.auth.device_mismatch': 'This session belongs to another device, please sign in again',
  'error.auth.session_revoked': 'Your session was revoked, please sign in again',
  'error.department.has_positions': 'The department still has positions',
  'error.department.has_children': 'The department still has sub-departments',
  'error.department.parent_not_found': 'Parent department not found',
  'error.department.self_parent': 'A department cannot be its own parent',
  'error.department.code_duplicate': 'Department code already exists',
  'error.import.parent_department_missing': 'Parent department code "{0}" does not exist (row: {1})',
  'error.company.module_disabled': 'This feature is not enabled for your company',
  'error.company.module_invalid': 'Invalid feature module: {0}',
  'error.company.module_requires': 'Module {0} requires module {1}',
  'error.company.feature_disabled': 'This feature is not enabled for your company',
  'error.company.feature_invalid': 'Invalid feature code: {0}',
  'error.company.feature_requires': 'Feature {0} requires {1} to be enabled',
  'error.company.feature_requires_any': 'Self check-in ({0}) requires {1} or {2}',
  'error.import.position_missing': 'Position code "{0}" does not exist (employee: {1})',
  'error.import.department_missing': 'Department code "{0}" does not exist (employee: {1})',
  'error.import.manager_not_found': 'Direct manager code "{0}" does not exist',
  'error.import.manager_needs_code': 'The row has no employee code, so the direct manager was not assigned (the employee was saved)',
  'error.import.email_in_use': 'Email "{0}" is already in use',
  'error.import.email_missing': 'Employee "{0}" has no email',
  'error.import.join_date_missing': 'No join date — the import date will be used',
  'error.position.not_in_department': 'The position does not belong to the selected department',
  'error.position.not_found': 'Position not found',
  'error.email.in_use': 'Email is already in use',
  'error.time.range_invalid': 'Invalid time range',
  'error.date.range_invalid': 'Invalid date range',
  'error.time.end_before_start': 'End time must be after start time',
  'error.role.delete_forbidden': 'You cannot delete this role',
  'error.role.edit_forbidden': 'You cannot edit this role',
  'error.role.scope_department_invalid': 'Invalid department for the role scope',
  'error.role.name_duplicate': 'A role with this name already exists',
  'error.permission.invalid_code': 'Invalid permission: {0}',
  'error.import.position_department_required': 'Position "{0}" has no department code',
  'error.import.position_department_missing': 'Department code "{0}" does not exist (position: {1})',
  'error.company.code_duplicate': 'Company code already exists',
  'error.company.code_invalid': 'Company code must be 2–12 uppercase letters / digits, starting with a letter',
  'error.company.currency_invalid': 'Unsupported currency: {0}',
  'error.company.timezone_invalid': 'Invalid time zone: {0}',
  'error.company.code_prefix_conflict': 'Company code overlaps the start of company code {0} — employee codes would clash, choose another',
  'error.company.code_immutable': 'The company code cannot be changed (it is the employee code prefix)',
  'error.company.custom_table_limit_invalid': 'The maximum number of data tables must be between 0 and 200',
  'error.company.name_required': 'Company name is required',
  'error.company.domain_required': 'Company email domain is required',
  'error.company.domain_invalid': 'Invalid email domain (e.g. th.com)',
  'error.company.domain_duplicate': 'Email domain @{0} already belongs to another company',
  'error.company.domain_accounts_mismatch': 'Cannot change to @{0}: {1} account(s) still use another domain',
  'error.email.domain_mismatch': 'Email must look like name@{0} (e.g. an.nguyen@{0})',
  'error.auth.invalid_session': 'Invalid session, please sign in again',
  'error.permission.self_only': 'You can only view your own data',
  'error.role.not_in_company': 'The role does not belong to this company',
  'error.role.invalid': 'Invalid role: {0}',
  'error.user.email_password_required': 'Email and password are required',
  'error.position.code_duplicate': 'Position code already exists',
  // Excel import (per row) and upload
  'error.role.name_invalid': 'Invalid role name',
  'error.role.import_permissions_required': 'A new role needs a permission list',
  'error.role.import_delete_unsupported': 'Roles cannot be deleted via Excel (delete them on the Permissions screen)',
  'error.user.import_delete_unsupported': 'Accounts cannot be deleted via Excel',
  'error.s3.file_empty': 'The file is empty',
  'error.log.not_available': 'The server is not writing logs to a file',
  'error.s3.file_too_large': 'The file is larger than 10 MB',
  'error.s3.invalid_type': 'File type not supported',
  'error.s3.invalid_url': 'Invalid file URL',
  'error.s3.upload_failed': 'Upload failed, please try again',
};

/// Tra bản dịch; key dạng "error.x.y.<chi tiết>" thử lại với phần đầu "error.x.y".
/// Key có tham số: "error.x.y|a|b" → thay {0}, {1} trong bản dịch.
String? _translateKey(String raw, bool en) {
  final parts = raw.split('|');
  final base = _lookupKey(parts.first, en);
  if (base == null) return null;
  var out = base;
  for (var i = 1; i < parts.length; i++) {
    // Tham số là một mã lỗi khác (vd. "error.contract.import_row|HD-1|error.contract.overlap|HD-0") → dịch phần còn lại
    if (parts[i].startsWith('error.')) {
      final rest = parts.sublist(i).join('|');
      out = out.replaceAll('{${i - 1}}', _translateKey(rest, en) ?? rest);
      break;
    }
    out = out.replaceAll('{${i - 1}}', parts[i]);
  }
  // Thiếu tham số (BE cũ không gửi chi tiết) → bỏ chỗ trống và dấu nối trước nó
  return out
      .replaceAll(RegExp(r'\s*(?:[:—-]\s*)?(?:của\s+|for\s+)?\{\d+\}'), '')
      .trim();
}

/// Bản dịch mã lỗi do app đăng ký thêm (mã lỗi riêng của nhân sự, kho…); lõi chỉ giữ mã lỗi dùng chung.
final Map<String, String> _extraVi = {};
final Map<String, String> _extraEn = {};

/// App gọi một lần lúc khởi động để thêm bản dịch mã lỗi của module mình. Khoá trùng: bản đăng ký sau không đè khoá của lõi.
void registerErrorMessages({required Map<String, String> vi, required Map<String, String> en}) {
  _extraVi.addAll(vi);
  _extraEn.addAll(en);
}

String? _lookupKey(String key, bool en) {
  final map = en ? _enMessages : _viMessages;
  final extra = en ? _extraEn : _extraVi;
  var k = key;
  while (true) {
    final hit = map[k] ?? extra[k];
    if (hit != null) return hit;
    final dot = k.lastIndexOf('.');
    if (dot <= 'error.'.length) return null;
    k = k.substring(0, dot);
  }
}

/// Chỉ cho test: tra bản dịch đúng như khi hiển thị (kể cả lùi về tiền tố ngắn hơn).
@visibleForTesting
String? debugLookupServerKey(String key, {required bool english}) => _lookupKey(key, english);

/// Dịch một mã lỗi backend đơn lẻ (vd. lý do trong danh sách xung đột); không có bản dịch thì trả nguyên.
String serverKeyMsg(String key) => _translateKey(key, LanguageService.instance.isEnglish) ?? key;

String serverMsg(dynamic e) {
  final en = LanguageService.instance.isEnglish;

  if (e is DioException && e.response == null) {
    return en
        ? 'Unable to connect to server, please check your network'
        : 'Không thể kết nối server, kiểm tra kết nối mạng';
  }

  if (e is DioException) {
    final status = e.response?.statusCode;
    final code = status ?? 0;
    final data = e.response?.data;

    String? msg;
    if (data is Map) {
      msg = (data['message'] as String?)?.trim();
      if (msg == null || msg.isEmpty) {
        msg = (data['error'] as String?)?.trim();
      }
    } else if (data is String && data.trim().isNotEmpty) {
      msg = data.trim();
    }

    if (msg != null && msg.isNotEmpty) {
      final translated = _translateKey(msg, en);
      if (translated != null) return translated;
      // Key lỗi chưa có bản dịch → không hiện "error.xxx" thô cho người dùng (F6)
      if (!msg.startsWith('error.') && !msg.startsWith('warning.')) return msg;
    }

    return switch (code) {
      400 => en ? 'Invalid data' : 'Dữ liệu không hợp lệ',
      401 => en
          ? 'Session expired, please sign in again'
          : 'Phiên đăng nhập hết hạn, vui lòng đăng nhập lại',
      403 => en
          ? 'You do not have permission to perform this action'
          : 'Không có quyền thực hiện thao tác này',
      404 => en ? 'Data not found' : 'Không tìm thấy dữ liệu',
      409 => en
          ? 'Data conflict, please check again'
          : 'Xung đột dữ liệu, vui lòng kiểm tra lại',
      500 => en ? 'Server error, please try again later' : 'Lỗi server, vui lòng thử lại sau',
      _ => en ? 'Unknown error (code $code)' : 'Lỗi không xác định (mã $code)',
    };
  }

  // Lỗi trong app (dữ liệu không đúng dạng…), không phải lỗi mạng — trước đây báo nhầm "không kết nối được"
  debugPrint('serverMsg: lỗi không phải từ server: $e');
  return en
      ? 'Something went wrong, please try again'
      : 'Có lỗi xảy ra, vui lòng thử lại';
}
