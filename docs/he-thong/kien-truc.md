# Kiến trúc

## Thành phần

```mermaid
flowchart LR
  subgraph Người dùng
    W[Web Flutter<br/>app.&lt;tên-miền&gt;] 
    A[App Android Flutter]
    L[Trang giới thiệu<br/>bosskin.io.vn]
  end
  W & A -->|HTTPS JSON, JWT| B[Spring Boot 4.1<br/>Elastic Beanstalk]
  L -->|form dùng thử| S[(Supabase<br/>trial_requests)]
  B --> D[(MySQL 8<br/>RDS)]
  B --> F[(S3<br/>ảnh, Excel, tài liệu)]
  B --> P[FCM<br/>thông báo đẩy]
  B --> O[OSM tile<br/>qua proxy + cache]
  B <-->|đọc / ghi| S
```

| Thành phần | Công nghệ | Thư mục |
|---|---|---|
| Backend | Java 17, Spring Boot 4.1, Spring Security, JPA/Hibernate, Flyway, Apache POI, Lombok | `backend/` |
| Frontend | Flutter 3 (web CanvasKit + Android), Riverpod, go_router, Dio, fl_chart, flutter_map, geolocator, firebase_messaging | `apps/hrm/` |
| CSDL | MySQL 8, utf8mb4, giờ `Asia/Ho_Chi_Minh` | migration `backend/hrm/src/main/resources/db/migration` |
| Lưu file | S3 (prod) hoặc thư mục local (dev) | `S3Service`, `DocumentStorageService` |
| Hạ tầng | CloudFormation: EB + RDS + S3 + Secrets Manager + SNS | `infra/aws/` |
| Trang giới thiệu | HTML tĩnh + Supabase | `landing/hrm/` |
| Trang trợ giúp | HTML tĩnh sinh từ Markdown | `help/` |

## Đường đi của một request

1. `RequestIdFilter` nhận hoặc sinh mã request (header `X-Request-ID`), đưa vào MDC `rid` để mọi dòng log của request có cùng mã, trả lại trong header và trong thân lỗi.
2. Spring Security có hai chuỗi lọc: `/admin/**` chỉ nhận token quản trị hệ thống (`ROLE_SYSTEM_ADMIN`); phần còn lại nhận token người dùng công ty.
   `JwtAuthFilter` đọc `Authorization: Bearer`, nạp `User` (kèm vai trò, quyền) làm principal.
3. Controller lấy `@AuthenticationPrincipal User user`, kiểm mã quyền (`requirePermission(user, "…")` hoặc hàm phụ cùng nghĩa),
   gọi service với `user.getCompanyId()`.
4. Service kiểm phạm vi phòng ban (`DeptScopeService.resolvedScopes`), quy tắc nghiệp vụ, ghi DB trong `@Transactional`, ghi nhật ký
   (`AuditService.log(...)`).
5. Lỗi nghiệp vụ ném `ResponseStatusException` với **mã lỗi i18n** (`error.x.y` hoặc `error.x.y|tham số`); `ApiExceptionHandler` trả
   `{ timestamp, status, error, message: "<mã>", path, requestId }` (lỗi ràng buộc DB → 409 `error.data.conflict`, lỗi lạ → 500
   `error.internal`, không lộ SQL / stacktrace); FE dịch mã sang tiếng Việt / Anh. CI `tools/ci/check_error_keys.py` bảo đảm mọi mã
   có bản dịch.

## Đa công ty

Một DB phục vụ nhiều công ty khách hàng. Gần như mọi bảng nghiệp vụ có `company_id`; service luôn lọc theo
`user.getCompanyId()` và kiểm đối tượng lấy theo id có cùng công ty (không tin id client gửi). Bảng dùng chung mọi công ty: `permissions`,
`tax_policies`, `system_admins`, `trial_requests`, và ngày lễ mẫu (`holidays` có `company_id` trống).

Quản trị hệ thống (nhà cung cấp) có thể **đăng nhập thay** một công ty để hỗ trợ: token mang cờ impersonate (`SysAdminImpersonateUser`),
FE hiện dải cảnh báo, mọi thao tác ghi nhật ký kèm danh tính quản trị viên.

## Cấu trúc backend (`com.bosskin`)

Backend là Maven nhiều module (08/11/2026): `backend/core` (dùng chung: tài khoản, công ty, phòng ban, phân quyền, công tắc module, khung Excel, thông báo, tải tệp, dùng thử / tự xoá dữ liệu), `backend/hrm` (nhân sự: nhân viên, chấm công, lương…; chứa main class, cấu hình, migration), `backend/warehouse` (khung module Kho), `backend/app` (chỉ lắp ráp thành một jar). Mọi module dùng chung gói `com.bosskin`; `core` không được phụ thuộc `hrm` (trình biên dịch Maven chặn). Core gọi sang module chỉ qua điểm mở rộng (interface trong `core/`, module cài là bean). Chi tiết: CLAUDE.md và `docs/thiet-ke/tach-hrm.md`. Bảng dưới liệt kê theo gói, không theo module.

| Gói | Vai trò |
|---|---|
| `controller` | REST, kiểm quyền, map DTO. 39 controller + `audit/AuditLogController` — danh sách ở [api.md](api.md) |
| `service` | Nghiệp vụ. Lớn nhất: `AttendanceCalculationService` / `AttendanceCalculator` (tính công), `PayrollService` + `FormulaEngine` (lương), `LeaveService` (phép + sổ trừ/hoàn), `EmployeeService`, `ContractService`, `DocumentService` |
| `service/descriptor`, `util/Excel*` | Khung Excel chung: mô tả cột (`ExcelColumn`, `ExcelEntityDescriptor`), xuất / xem trước / nhập theo lệnh `CREATE/UPDATE/MERGE/DELETE`, lịch sử file |
| `entity`, `repository` | JPA. `ddl-auto: validate` — entity phải khớp migration |
| `dto` | Request/response theo module (`LeaveDTO.LeaveTypeResponse`…) |
| `core` | Logic thuần, dễ test: `WorkFlagCalculator`, `PayrollPeriod`, `PasswordPolicy`, `Totp`, `SensitiveData` |
| `security` | JWT, nạp user, chống dò mật khẩu |
| `config` | Security, S3, FCM, đồng hồ (`Clock` để test giờ), bootstrap system admin |
| `audit` | Nhật ký thao tác |
| `i18n` | Thông điệp, tên cột Excel (`excel_vi/en.properties`) |
| `print` | Khung in dùng chung (lõi): `PrintPage` dựng phiếu A4 HTML, `PrintResponse`, `PrintFormat`, `PrintAssets` (logo), `VnMoneyWords` (số tiền bằng chữ) — xem CLAUDE.md mục "Khung in dùng chung" |

Múi giờ: JVM đặt `Asia/Ho_Chi_Minh` lúc khởi động; dùng `Clock` tiêm vào để test.

## Cấu trúc frontend (`apps/hrm/lib`)

| Thư mục | Vai trò |
|---|---|
| `core/config` | `ServerConfig` (API_HOST lúc build), hằng số |
| `core/navigation` | `nav_menu.dart` (menu nhóm theo mục), `nav_access.dart` (mục nào cần quyền nào), go_router |
| `core/theme`, `core/localization`, `l10n/` | Giao diện sáng/tối, chuỗi `app_vi.arb` / `app_en.arb` (CI chặn chuỗi Việt viết cứng: `tools/ci/check_vi_literals.py`) |
| `data/models`, `data/repositories`, `data/services` | Model JSON, gọi API bằng Dio (tự refresh token), FCM, vị trí |
| `presentation/screens/<module>` | Màn hình theo module (attendance, shift, leaves, payroll, employee, contracts, documents, roles, admin…) |
| `presentation/widgets` | Widget dùng chung (bảng, bộ lọc, hộp thoại xem trước import…) |

Menu và route ẩn theo quyền của người dùng (lấy từ `/auth/login` và `/profile`); backend vẫn kiểm lại mọi request.

## Việc chạy nền

| Lịch (giờ VN) | Lớp | Việc | Khi chạy nhiều bản API |
|---|---|---|---|
| mỗi phút | `ShiftReminderScheduler` | Nhắc ca sắp bắt đầu (theo phút nhắc người dùng chọn) | Chiếm lượt: `UPDATE shift_assignments SET reminder_sent_at … WHERE id = ? AND reminder_sent_at IS NULL`, chỉ bản được 1 dòng mới gửi |
| mỗi phút | `CheckInOutReminderScheduler` | Nhắc check-in / check-out | Chiếm lượt như trên, cột `check_in_notif_sent_at` / `check_out_notif_sent_at` (hai loại độc lập) |
| mỗi 5 phút | `ManagerAttendanceAlertScheduler` | Báo quản lý khi nhân viên vắng / quên check-out | Chiếm lượt `absent_alert_sent_at` / `missed_checkout_alert_sent_at` |
| mỗi 5 phút | `ShiftRegistrationService.autoClose` | Tự đóng đợt đăng ký lịch quá hạn chót | Idempotent (đặt `CLOSED`) |
| mỗi 30 giây | `ConnectorScheduler` (`pollDue`, `streamTick`) | Gọi vào / giữ kết nối máy chấm công | Chiếm lượt trong CSDL (`claimPull`, `stream_owner` + `stream_lease_until`) |
| mỗi 60 giây | `OpsWatchdog` | Sức khoẻ của chính bản đó; máy chấm công mất / có lại kết nối | Sức khoẻ: theo từng bản (cố ý). Máy chấm công: chiếm lượt `job_run_claims` theo (máy, lần đồng bộ cuối) → báo một lần |
| mỗi 30 phút | `LogArchiveService` | Đưa log đã xoay vòng lên S3 | Mỗi bản có log riêng → khoá S3 thêm `APP_INSTANCE_ID` khi đặt (không thì ghi đè nhau) |
| 00:05 hằng ngày | `JobHistoryService.applyDue` | Áp các mốc quá trình công tác đến ngày hiệu lực | Idempotent (đồng bộ trạng thái, cờ `applied`) — cố ý không chiếm lượt để một bản chết không làm mất cả ngày |
| 00:15 hằng ngày | `LeaveAccrualScheduler` | Cộng phép tự động theo quy tắc | `LeaveService.runAccrualForCompany` khoá dòng công ty (`CompanyRepository.lockById`) rồi mới kiểm quỹ đã cộng → không cộng đôi, kể cả với nút "Chạy" thủ công |
| 03:20 hằng ngày | `PushService.purgeOld`, `ConnectorScheduler.purgeSyncLogs` | Dọn thông báo / nhật ký đồng bộ cũ | Idempotent (DELETE theo thời gian) |
| 03:40 hằng ngày | `RetentionService` | Xoá dữ liệu theo thời hạn lưu (mặc định TẮT) | Chiếm lượt `job_run_claims` (`retention`, ngày) → một bản chạy lượt của ngày |
| 03:50 hằng ngày | `JobClaimService.purgeOld` | Dọn dòng chiếm lượt quá 60 ngày | Idempotent |
| 07:30 hằng ngày | `ContractService.dailyJob` | Đồng bộ lương HĐ + báo hợp đồng còn 0 / 7 / N ngày hết hạn | Đồng bộ lương: idempotent. Báo: chiếm lượt `job_run_claims` (`contract-expiring`, công ty:ngày) |
| 07:35 hằng ngày | `DocumentService.dailyJob` | Báo tài liệu nhân sự sắp hết hạn | Chiếm lượt `job_run_claims` (`document-expiring`, công ty:ngày) |
| 10:00 hằng ngày | `TrialReminderService` | Nhắc lịch dùng thử | Chiếm lượt `trial_reminders` (`INSERT IGNORE`) |
| 10:05 hằng ngày | `ActiveReminderService` | Nhắc công ty đang sử dụng còn 3 ngày (`active_until`) | Chiếm lượt `trial_reminders` với milestone 1000 + số ngày (`INSERT IGNORE`) |
| mỗi giờ 10h–20h | `BillingReminderService` | Nhắc thu tiền: đề nghị thanh toán đã gửi còn 3 ngày / đúng hạn / quá hạn 1, 7, 14 ngày; gói công ty còn 7 ngày / hết kỳ (báo đội BossKin, không báo khách) | Chiếm lượt `job_run_claims` (`billing-due` / `billing-plan-end`, phiếu hoặc gói : mốc : hạn) |

Chạy trong chính tiến trình app. **Nhiều bản API (cân bằng tải) đã an toàn** theo cột cuối — chiếm lượt trong CSDL, không cần ShedLock (không thêm phụ thuộc). Điều kiện triển khai (cùng `JWT_SECRET`, tài liệu ở S3, số kết nối MySQL, header `X-Forwarded-For`) và bộ đếm chống lạm dụng cũng dùng chung qua CSDL (V77), phần còn theo từng bản (ô bản đồ, `AlertThrottle`) ở `docs/runbook.md` mục "Chạy nhiều bản API". Việc nền mới có thể chạy hai lần mà sai → chiếm lượt bằng `JobClaimService.tryClaim(việc, khoá)` hoặc `UPDATE … WHERE cột IS NULL`.

## Thông báo, file, bản đồ

- **Thông báo — phân vai lõi / nhân sự (23/11/2026):** lõi chỉ VẬN CHUYỂN: `PushService.send` là cửa duy nhất (ghi hộp thư rồi đẩy tới thiết bị, không tách được — `record` / `tokensOf` là private; module cần tin FCM riêng cho từng thiết bị truyền `DeviceSender`), `notifyUser` = `send` có kiểm công tắc theo loại, `sendTest` gửi thử mọi thiết bị. Nội dung (tiêu đề, chữ, người nhận, ngày nhắc) và **hành động khi bấm** do module dựng: mỗi thông báo mang khoá `route` (đường dẫn trong app) trong dữ liệu kèm — nhân sự đặt ở `hrm/NotificationRoutes` (mỗi loại một màn; chấm công của nhân viên: `/attendance?date=&employeeId=&kind=in|out` mở thẳng chi tiết lượt chấm). App (hộp thư, chuông, đẩy mobile, đẩy web) chỉ mở `route` hợp lệ (đường dẫn tương đối, không địa chỉ ngoài); quyền xem màn do bộ định tuyến kiểm. Nhắc dùng thử / đến hạn: lõi (`TrialReminderService`, `ActiveReminderService`) chỉ lập lịch, chiếm lượt, chọn người nhận và gửi; chữ + màn hình do bean `CompanyNoticeContent` (nhân sự: `HrmCompanyNoticeContent`) dựng. - **Thông báo** (V33): `PushService.notifyUser` ghi MỘT bản vào hộp thư `user_notifications` (`/api/v1/notifications`, đăng nhập máy nào cũng đọc cùng danh sách, dọn sau 90 ngày) rồi đẩy FCM (`FcmService`) tới thiết bị nhận thông báo của tài khoản (`fcm_tokens`: mỗi tài khoản nhiều thiết bị, tối đa 5 (V106) — đăng xuất gỡ đúng máy đó; một token chỉ thuộc một tài khoản). Nhắc ca / check-in / check-out do scheduler gọi `PushService.record` + gửi từng thiết bị. Quản lý trực tiếp bật `users.notif_late_alert` / `notif_early_leave_alert` để nhận báo nhân viên check-in trễ / check-out sớm (`AttendanceAlertService`) `users.notif_check_in_alert` / `notif_check_out_alert` (V105) để nhận báo mỗi lần nhân viên check-in / check-out, và `users.notif_absent_alert` / `notif_absent_minutes` (V41) để nhận báo nhân viên vắng (quá giờ vào ca N phút mà chưa check-in), và `notif_missed_checkout_alert` / `notif_missed_checkout_minutes` (V42) để nhận báo nhân viên quên check-out (đã check-in nhưng quá giờ ra ca N phút chưa check-out) — cả hai do `ManagerAttendanceAlertScheduler` gửi, quét mỗi 5 phút, mỗi phân ca mỗi loại báo một lần nhờ `shift_assignments.absent_alert_sent_at` / `missed_checkout_alert_sent_at`. Thiếu `FIREBASE_SERVICE_ACCOUNT_JSON` thì tắt push, hộp thư vẫn ghi, app vẫn chạy. Mọi lượt gửi lên FCM (nhắc ca, check-in/out, thông báo chung, thông báo thử) đều đi qua `FcmGateway` (lõi, cửa duy nhất gọi FCM) và được cổng tự ghi vào `fcm_notification_logs` (V108: `type`, `status` SUCCESS / FAILED / SKIPPED, `error_code`, `message_id`, `token_dropped`…; chức năng gọi không phải ghi gì, CI `check_fcm_gateway.py` chặn gọi thẳng `FirebaseMessaging`).
- **Ảnh** (avatar, ảnh công ty): S3 `company-*/avatars|images/*`, đọc công khai. **Excel lịch sử**: `excel-history/`, tự xoá sau 1 năm.
  **Tài liệu nhân sự**: `documents/`, riêng tư, chỉ cấp link ký tạm (mặc định 300 giây), mỗi lần lấy link ghi nhật ký.
- **Bản đồ** (chọn vị trí chấm công): FE không gọi thẳng OpenStreetMap mà qua `/api/v1/map-tiles/{z}/{x}/{y}.png` — cache đĩa, giới hạn
  vùng Việt Nam, giới hạn tốc độ theo người dùng.

## Kiểm thử

- Backend: JUnit + Testcontainers MySQL (`./mvnw test`), chạy ở CI `test.yml` khi push `main` + PR.
- Frontend: `flutter test` (`apps/hrm/test`), build web ở CI `frontend-build.yml`.
- Hạ tầng: `cfn-lint` ở `infra-lint.yml`. Tài liệu tự sinh: `python3 tools/docs/gen_he_thong.py --check`.
