# Bảo mật

## Xác thực

| Hạng mục | Cách làm | Ở đâu |
|---|---|---|
| Mật khẩu | BCrypt; tối thiểu 8 ký tự, có chữ và số. Mật khẩu do người khác đặt (tạo NV, đặt lại, nhập Excel) → `must_change_password`, bắt đổi ở lần đăng nhập đầu | `PasswordPolicy`, `AuthService` |
| Chống dò mật khẩu / mã 2FA | Sai quá số lần cho phép trong 15 phút → khoá đăng nhập tài khoản đó 15 phút (`app.security.login.*`: `max-failures` mặc định 5 trong code, **prod đặt 10** qua biến `APP_SECURITY_LOGIN_MAX_FAILURES`; `window-minutes` 15; `lock-minutes` 15). Bộ đếm dùng chung cho mật khẩu và mã 2FA; tài khoản có 2FA **không** xoá bộ đếm khi đúng mật khẩu, chỉ xoá khi nhập đúng mã (nếu không, đăng nhập lại sẽ reset và dò mã không giới hạn) | `LoginAttemptService`, `AuthService` |
| Trạng thái khoá đăng nhập | Khoá **chỉ nằm trong bộ nhớ** của API (không có bảng); khởi động lại API hoặc quản trị **đặt lại mật khẩu** (nút 🔑, xuất mật khẩu tạm, system admin) là gỡ khoá (`LoginAttemptService.unlock`). Dấu vết nằm ở `login_events` (xem mục Nhật ký). Màn đăng nhập hiện câu "Tài khoản tạm khoá do nhập sai nhiều lần…" (`loginTooManyAttempts`) khi API trả 429, tách khỏi "Email hoặc mật khẩu không đúng" | `LoginAttemptService`, `login_screen.dart` |
| Access token | JWT ký HS (`JWT_SECRET` ≥ 32 byte, không có mặc định — thiếu thì app không chạy), sống 30 phút | `JwtUtil` |
| Hết phiên → 401 | Yêu cầu không có token / token hết hạn hoặc sai trả **401** `error.auth.unauthorized` (`RestAuthenticationEntryPoint`, áp cho `/api/v1/**` và `/admin/**`); **403** chỉ dành cho đã đăng nhập nhưng thiếu quyền. App chỉ tự refresh khi gặp 401 — trước đây Spring trả 403 cho token hết hạn nên để app lâu là mọi API báo 403 cho tới khi đăng nhập lại | `SecurityConfig`, `UnauthorizedStatusTest` |
| Refresh token | 7 ngày (V80: công ty bật `companies.remember_login_enabled` thì từng tài khoản tự chọn 30 / 90 ngày / vĩnh viễn ở Hồ sơ — `users.remember_login_days`, phải nhập lại mật khẩu khi đổi; tính trượt theo mỗi lần làm mới; công ty tắt hoặc người dùng tắt thì phiên cũ hết hạn theo mức hiện tại ở lần làm mới kế tiếp; đổi mật khẩu thu hồi mọi phiên, access token đã cấp còn dùng tối đa 30 phút), mỗi phiên một dòng `user_sessions` (jti, thiết bị) — đăng xuất / khoá tài khoản / đặt lại mật khẩu thu hồi được | `AuthService`, `RememberLoginService` |
| 2FA (TOTP) | Tuỳ chọn cho người dùng công ty; quản trị hệ thống **bắt buộc**; quản trị hệ thống có thể bắt buộc cho quản trị của một công ty (`companies.require_admin_2fa`). Đăng nhập trả `challengeToken` 5 phút thay cho token thật; 8 mã dự phòng băm BCrypt, dùng một lần | `Totp`, `TwoFactorService` |
| Token quản trị hệ thống | Chuỗi lọc riêng `/admin/**`, vai trò `SYSTEM_ADMIN`; token công ty không vào được và ngược lại | `SecurityConfig` |
| Kết nối của app Android | Bản **release** không còn cho phép kết nối `http://` (bỏ `android:usesCleartextTraffic` ở `AndroidManifest.xml` chính, 03/11/2026): chỉ gọi `API_HOST` qua https (CI build APK truyền `vars.API_HOST`). Bản **debug / profile** vẫn cho phép http (manifest riêng ở `src/debug`, `src/profile`) để thử qua IP LAN / localhost; ô "đổi server" chỉ có ở hai bản đó | `apps/hrm/android/app/src/*/AndroidManifest.xml`, `ServerConfig` |
| Lưu phiên ở app | Phiên system admin (`admin_access_token`, `current_admin_user`) và phiên công ty (`access_token`, `refresh_token`, `current_user`) lưu ở **hai nhóm khoá riêng**: đăng nhập / đăng xuất bên này không đụng bên kia nên một máy đăng nhập đồng thời được cả hai (web: hai tab; tab mở ở `/admin…` dùng phiên system admin, tab khác dùng phiên công ty). Phiên impersonate chỉ giữ trong bộ nhớ của tab, tải lại trang là thoát | `AuthService` |

## Chấm công

- **Vị trí**: backend tự tính khoảng cách (haversine) tới toạ độ nhân viên / phòng / công ty, không tin cờ "trong vùng" từ client; chặn vị trí giả lập (`error.attendance.mock_location`).
- **Gắn thiết bị** (bật trong cài đặt công ty): lần chấm đầu gắn mã thiết bị vào nhân viên; máy khác bị chặn đến khi nhân sự gỡ.
- **Khung giờ**: chỉ chấm trong khoảng cho phép quanh giờ ca.

- **Máy chấm công (V59)**: cổng `/iclock/**` công khai, không phiên — máy họ ZKTeco (ADMS) chỉ gửi số serial nên đó là "mật khẩu" yếu duy nhất: máy phải được công ty khai báo trước, máy lạ / bị tắt / công ty tắt tính năng bị bỏ qua. Giới hạn thân 1 MB / 2000 dòng. Chưa có giới hạn tần suất theo IP và danh sách IP cho phép từng máy; biết số serial của một máy là gửi được lượt quẹt giả cho công ty đó (chỉ ghi được vào ca của nhân viên đã có mã, trong khung chấm công, kỳ chưa khoá và dòng công chưa duyệt). Mọi lượt quẹt thô được giữ để đối chiếu. V60 / V61: máy loại chung đẩy qua `/api/v1/public/timeclock/push` bằng mã bí mật 256 bit (chỉ lưu băm SHA-256, tạo lại được, chưa có giới hạn tần suất theo IP); máy loại `HTTP_PULL` làm server gọi ra ngoài theo địa chỉ admin công ty nhập nên có chống SSRF (http / https, không theo chuyển hướng, chặn link-local / metadata / multicast, mạng riêng chỉ khi `TIMECLOCK_PULL_ALLOW_PRIVATE=true`, thân ≤ 1 MB, chờ 20 giây; còn khe hở DNS rebinding) và mật khẩu gọi vào máy mã hoá AES-GCM bằng khoá từ `JWT_SECRET` (đổi `JWT_SECRET` thì phải nhập lại mật khẩu của các máy này).

## Dữ liệu

- **Tách công ty**: mọi truy vấn lọc theo `company_id` của người gọi; đối tượng lấy theo id luôn kiểm cùng công ty.
- **Phạm vi phòng ban**: cấu hình lỗi thu về "chỉ bản thân", không mở toàn công ty ([phân quyền](phan-quyen.md#phạm-vi-phòng-ban)).
- **Dữ liệu nhạy cảm** (CCCD, tài khoản NH, MST, sổ BHXH): che `****1234` nếu thiếu `EMPLOYEE_SENSITIVE_VIEW`; xuất Excel cũng che.
- **Tài liệu nhân sự**: lưu riêng tư (S3 `documents/` không công khai); chỉ cấp link ký tạm 300 giây, mỗi lần cấp ghi nhật ký.
- **Lỗi**: không trả stacktrace / SQL / thông điệp nội bộ — chỉ mã lỗi + mã request.
- **Không tự duyệt**: phiếu lương, đơn của chính mình; không tự sửa quyền của mình (`GrantGuard`).
- **Xoá**: phần lớn là xoá mềm (`deleted`); dữ liệu đã chốt (kỳ công khoá, phiếu lương đã duyệt) không sửa được.

## Nhật ký

`login_events` (V58, chỉ ghi thêm) ghi riêng mọi sự kiện đăng nhập & mật khẩu: `LOGIN_SUCCESS`, `LOGIN_FAILED` (kèm số lần `n/5`, lý do `bad_credentials` | `2fa_invalid_code`), `ACCOUNT_LOCKED`, `LOGIN_BLOCKED` (đang khoá; tối đa 1 dòng / phút / tài khoản), `LOGIN_REJECTED` (đúng mật khẩu nhưng tài khoản / công ty bị khoá hoặc dùng thử hết hạn), `LOCK_CLEARED`, `PASSWORD_RESET` (kèm người đặt lại), `PASSWORD_CHANGED`. Mỗi dòng có email, tài khoản + công ty (tra từ email), IP, trình duyệt, mã request. Đăng nhập sai / bị chặn ghi bằng giao dịch riêng (yêu cầu bị từ chối vẫn có dòng). Xem: `GET /api/v1/login-events` (quyền `AUDIT_VIEW`, chỉ công ty mình), `GET /admin/login-events` (system admin, thấy cả email không tồn tại). Chưa có màn hình và chưa tự xoá dòng cũ.

`audit_logs` chỉ ghi thêm, gồm: thao tác công / kỳ công, lương, vai trò / quyền / phạm vi, tài khoản (khoá, đặt lại mật khẩu, xuất mật khẩu tạm,
2FA, thiết bị), hợp đồng, người phụ thuộc, tài liệu (kể cả xem), hồ sơ, quá trình công tác, lịch, ngày lễ, thông số thuế, quản trị hệ thống
và đăng nhập thay. Mỗi dòng có người làm, thời điểm, đối tượng, giá trị trước → sau.

## Mạng và bí mật

- CORS chỉ cho origin trong `CORS_ALLOWED_ORIGINS`.
- Form dùng thử công khai giới hạn theo IP (`TRIAL_MAX_PER_IP_HOUR`); proxy bản đồ giới hạn số ô / phút / người dùng.
- Bí mật (DB, JWT, khoá Firebase, Supabase) chỉ ở biến môi trường / Secrets Manager, không có trong git. Prod: RDS không mở Internet,
  bắt buộc TLS, mã hoá; S3 mã hoá, chặn công khai trừ ảnh đại diện / ảnh công ty.
- Chỉ `/actuator/health` công khai.
- Quy trình khi lộ bí mật, đổi JWT, khoá tài khoản: [runbook](../runbook.md) mục 7 và 11.

## Dữ liệu sinh trắc học (khuôn mặt, V89)
- Mẫu khuôn mặt (vector 128 chiều tính ngay trên trình duyệt) lưu ở `employee_face_templates`, mã hoá AES-256-GCM bằng khoá riêng `FACE_SECRET` (nhãn `face`), kèm `key_id` để xoay khoá. Không bao giờ trả ra API, không ghi nhật ký / log, không vào Excel hay gói AI. Chỉ lưu khi nhân viên đồng ý (`consent_at`, `consent_version`); xoá khi nhân viên tự xoá, quản lý xoá, nghỉ việc hoặc công ty bị xoá.
- Ảnh khuôn mặt không rời trình duyệt và không được lưu. So khớp cần giải mã tạm trong bộ nhớ máy chủ. Vì vector do trình duyệt tự báo nên người có kỹ thuật có thể gửi vector giả: giảm rủi ro bằng gắn thiết bị, kiểm tra vị trí và gắn cờ lượt không khớp; chưa có chống ảnh / video phát lại (liveness).
- Nhật ký: `FACE_ENROLL`, `FACE_DELETE`, `FACE_MISMATCH` (không chứa vector). Giới hạn đăng ký 10 lần / giờ / nhân viên.

## Rà soát bảo mật 18/10/2026

Rà toàn bộ repo; các lỗi đã sửa (kèm quy tắc để code mới giữ đúng):

| Lỗi | Cách sửa | Ở đâu |
|---|---|---|
| Tải lại tệp Excel đã xuất của người khác (lương...) qua lịch sử | Lịch sử và tải xuống chỉ của chính người xuất / nhập | `UniversalExcelController`, `ExcelHistoryRepository` |
| `USER_MANAGE` đặt lại mật khẩu / gỡ 2FA / khoá tài khoản của người nhiều quyền hơn (chiếm Admin khác) | Quyền của đích (trừ quyền tự phục vụ + bộ quyền mặc định của nhân viên) phải nằm trong quyền người gọi; gỡ 2FA thêm kiểm phạm vi phòng ban | `AccountGuard.requireNotHigherPrivileged` / `requireInUserManageScope` |
| Đăng nhập lại reset bộ đếm sai mã 2FA | Xem bảng Xác thực | `AuthService.login`, `systemLogin` |
| Thiếu kiểm phạm vi phòng ban: lịch sử lương, ghi phân ca + sinh xoay ca, gỡ thiết bị, địa điểm chấm công, chuyển phòng ban, sửa chức vụ, Dashboard | Dùng `EmployeeScopeGuard` (phạm vi lấy theo quyền xem của module); Dashboard dùng phạm vi `DASHBOARD_VIEW` (`DashboardService.scopedDepartment`), lương chỉ hiện khi trong phạm vi `PAYROLL_VIEW` | `EmployeeScopeGuard`, `SalaryHistoryController`, `WorkShiftController`, `ShiftPlanController`, `EmployeeService`, `EmployeeLocationController`, `PositionController`, `DashboardController` |
| Nhập Excel nhân viên / chấm công bỏ qua phạm vi, quyền sửa / xoá, chấm công của chính mình, xoá dòng đã duyệt | Cùng kiểm tra như API thường (`EMPLOYEE_UPDATE` / `EMPLOYEE_DELETE`, phạm vi `EMPLOYEE_VIEW` / `ATTENDANCE_VIEW`, `error.attendance.already_approved`) | `EmployeeImportService.writeDenied`, `AttendanceExcelService.requireImportAccess` |

Quy tắc: API ghi / xoá trên **một nhân viên cụ thể** phải gọi `EmployeeScopeGuard.require(user, nhânViên, "<MODULE>_VIEW")` (quyền sửa kế thừa phạm vi của quyền xem). Test: `SecurityHardeningTest`.
Bổ sung cùng ngày: nhập Excel số dư phép kiểm phạm vi `LEAVE_VIEW` (`LeaveGrantDescriptor`); người dùng công ty không sửa / xoá chính vai trò mình đang giữ (`GrantGuard.requireNotOwnRole`, `RoleController`), tránh tự nới phạm vi.
