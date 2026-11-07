# Tách HRM thành module độc lập, core độc lập dùng chung (kế hoạch)

Mục tiêu của chủ dự án (07/11/2026): `backend/core` và `packages/bosskin_core` **không còn biết khái niệm nhân sự** (nhân viên, lương, chấm công, nghỉ phép, ca, hợp đồng, KPI, sản phẩm, quy trình, máy chấm công…); HRM là module / app độc lập chỉ phụ thuộc core. App HRM đang chạy production nên **không đổi hành vi, không đổi lược đồ CSDL**.

Nguồn: kiểm kê + kế hoạch của advisor (Opus) trên `dev`@00d00773, đã đối chiếu code. Thước đo máy kiểm được: `tools/ci/check_core_purity.py` (baseline `tools/ci/core_purity_baseline.json`, hiện 63 file / 1.799 dòng; backend 49 file / 585 dòng, giao diện 14 file / 1.214 dòng).

## Quyết định đã chốt (mặc định theo đề xuất advisor; chủ dự án có thể đổi)
1. **Không di chuyển cột vật lý, không migration.** Bảng dùng chung (`companies`, `departments`, `users`) có thêm entity thứ hai ở hrm map vào CÙNG bảng, chỉ chứa cột HRM (không giao với cột của core, không kế thừa `BaseEntity`). Core bỏ hẳn trường HRM khỏi entity của mình. **Bỏ** phương án chuyển cột sang bảng riêng (phá cột, chỉ có ích khi tách hẳn CSDL).
2. **"Tài khoản ↔ người"** qua điểm mở rộng `AccountDirectory` (interface ở core, hrm cài). `users.employee_id` ở core chỉ là một `Long` tham chiếu. Không thêm cột `users.department_id` (trùng dữ liệu, dễ lệch phạm vi phân quyền).
3. `Department`, `Role` ở core; `Position` (chức vụ) giữ ở core tạm thời, quyết lại sau P2.
4. Phản hồi đăng nhập giữ nguyên các trường `fullName` / `avatar` / `employeeId` (do hrm điền qua điểm mở rộng) để không đổi API.
5. Đưa lên `release` / `main` **theo khối giai đoạn** (refactor cắt ngang nhiều file, chọn từng commit rất dễ vỡ); triển khai buổi tối (quy tắc 2c).
6. Bật lại test tích hợp trên CI (`test.yml`) suốt đợt tách — việc của chủ dự án trên GitHub (86 test tích hợp chưa chạy ở đâu cả).

## Giai đoạn (rủi ro tăng dần)
| GĐ | Nội dung | Kiểm chứng | Công sức |
|---|---|---|---|
| P0 | `check_core_purity.py` + baseline + CI (api-jar, frontend-build) | chạy trên CI | S |
| F1 | Bảng mã lỗi đăng ký theo app (`error_utils` còn ~80% là mã lỗi HRM) | flutter test + analyze + ảnh | S |
| P1 | Việc dễ: nội dung push ca / check-in + `FcmNotificationLog`, chuỗi `/iclock`, `CompanyIdentity.requireEmployeeCode`, `ensurePermission SHIFT_*`, mã lỗi Excel → `FeatureModule`, truy vấn HRM của `UserRepository`, bộ `messages-core`, Retention / Purge xuống core + hook | unit test; backend local so JSON trước/sau | S–M |
| F2 | `company_feature_utils`, `permission_labels`, getter KPI/sản phẩm, phần HRM của `profile_service` / `notification_service` → apps/hrm | analyze + test + ảnh menu, Phân quyền, Cài đặt | S–M |
| P2 | `AccountDirectory` + `DepartmentMembers`: thay mọi chỗ ĐỌC `Employee` trong core | như P1 + đếm số truy vấn SQL danh sách người dùng | M |
| F3 | Tách l10n: core sinh `CoreLocalizations`; hrm sinh lớp `AppLocalizations` từ arb gộp (core + hrm) để 126 file hrm chỉ đổi import | gen-l10n hai nơi, analyze, test, build web, ảnh 390 + 1280 | M |
| P3 | `Employee`, `SalaryGrade`, `EmployeeRepository` → hrm; `User.employee` → `Long employeeId`; `Department.manager` → `Long managerId` | toàn bộ test tích hợp + thử tay trên DB local | M–L |
| P4 | `HrmCompanySettings` / `HrmDepartmentSettings` / `HrmUserPrefs` map cùng bảng; core bỏ 43 + 9 + 8 trường; sửa ~449 chỗ gọi; hằng tính năng HRM → hrm | script dò mặc định DB ↔ Java mọi cột; test chụp JSON; tạo công ty mới đọc lại đủ cột | L |

Thứ tự: P0 → (F1, P1, F2) → P2 → F3 → P3 → P4. P3 chỉ sau P2.

## Định nghĩa "xong"
1. `check_core_purity.py` ra 0 (ngoại lệ có lý do, vd. cột `employee_id` dạng số).
2. `unzip -l backend/core/target/bosskin-core-*.jar | grep -Ei 'Employee|SalaryGrade|Payroll'` rỗng.
3. `mvn -pl core test` xanh, test riêng của core, không Docker, không phụ thuộc hrm.
4. `flutter analyze packages/bosskin_core` sạch; arb core chỉ chứa khoá chung.
5. JSON của đăng nhập, `/companies/{id}`, `/departments`, `/users`, `/company-settings`, `/roles/permissions` giống hệt trước khi tách.
6. Test tích hợp xanh trên CI ở commit cuối mỗi giai đoạn.

## Giới hạn đã biết
"Core độc lập" ở mức **mã nguồn / thư viện**, không phải mức CSDL: `V1__baseline.sql` trộn bảng core + HRM, khoá ngoại `users.employee_id → employees` và `departments.manager_id → employees` còn đó, main class + `application.yml` + migration nằm ở hrm. Chấp nhận được; tách hẳn CSDL là việc khác (P5, đã bỏ).

## Tiến độ (cập nhật khi dừng phiên, 07/11/2026)
- **P0 xong** (script + baseline + CI): baseline đầu 63 file / 1.799 dòng.
- **P1 xong phần chính (07/11/2026)**: nhắc ca / check-in + `FcmNotificationLog` (`ShiftPushService`); chuỗi `/iclock` → `hrm/TimeclockSecurityConfig`; `CompanyIdentity.requireEmployeeCode` → `hrm/core/EmployeeCodes`; bỏ `ensurePermission SHIFT_*` ở `RoleController` (V1 đã cấp); bảng "mã tham chiếu sheet cùng file" của Excel → `FeatureModule.excelPendingRefs()` (+ `ImportContext` chung theo khoá sheet); truy vấn thông báo theo ca / chấm công của `UserRepository` → `hrm/repository/UserHrmRepository`; bộ chuỗi `messages-core` (chỉ khoá lõi thật sự dùng, 22 khoá). **Chưa làm / hoãn:** `RetentionService` + `CompanyPurgeService` xuống lõi (Retention phụ thuộc thực thể dùng thử đang ở hrm — không giảm số dòng nhân sự, để sau P3), 9 khoá chuỗi còn dính nhân sự (`default.role.employee.*`, `alert.timeclock.*`, `import.field.checkIn…`) đang ở bộ `messages` của hrm vì mã lõi dùng chúng còn dính nhân sự (gỡ ở P2/P4).
- **F1 xong**: `error_utils.dart` của lõi chỉ giữ mã lỗi dùng chung + `registerErrorMessages(vi:, en:)`; mã lỗi nhân sự (483 khoá vi + en) ở `apps/hrm/lib/core/utils/hrm_error_messages.dart`, đăng ký ở `main.dart`; `tools/ci/check_error_keys.py` đọc cả hai nơi (mọi `apps/*/lib/**/*_error_messages.dart`), `check_vi_literals.py` bỏ qua file đó. Baseline purity: 58 file / 948 dòng.
- Kiểm chứng: 212 unit test không Docker xanh; backend local (MySQL 8 + dữ liệu An Phát): JSON 33 điểm cuối (đăng nhập admin / nhân viên / system admin, đăng nhập thay, users, roles, permissions, company-settings, departments, positions, excel meta, ai-pack…) bản trước và sau giống hệt sau khi chuẩn hoá thứ tự tập hợp. Môi trường cloud KHÔNG có Docker nên 86 test tích hợp phải chạy ở CI.
- **F2 làm gần xong**: danh mục tính năng công ty + nhãn + `toggleCompanyFeature` → `apps/hrm/lib/core/utils/company_feature_utils.dart` (lõi chỉ còn `app_module_utils.dart: appModuleLabel`); `permission_labels.dart` → `apps/hrm/lib/core/utils/`; `CompanyFeatureService` (getter KPI / sản phẩm / ca / khung giờ…) → `apps/hrm/lib/data/services/`; `ProfileService` tách: lõi giữ đổi mật khẩu + cài đặt thông báo, hồ sơ nhân viên + yêu cầu sửa hồ sơ → `HrmProfileService` (`apps/hrm/lib/data/services/hrm_profile_service.dart`); `AuthService.syncCurrentUserProfile({fullName, avatar})` không còn nhận `ProfileData`. **Hoãn có lý do:** `notification_service.dart` (kênh Android `shift_reminders`, nút check-in / check-out trong thông báo, handler nền top-level — cần điểm mở rộng "loại thông báo → hành động" và chỉ kiểm chứng được trên thiết bị thật, mà APK đang để sau theo quy tắc 9), `app_constants.dart` (route nhân sự dùng chung với `notification_service`), `NotificationSettings` (trường nhắc ca) — làm cùng đợt với notification_service. Baseline purity: 55 file / 731 dòng.
- **P2 + P3 xong (07/11/2026, làm gộp vì P2 trả lời bằng id nên không phải làm lại ở P3)**: điểm mở rộng `core/AccountDirectory` (`personOf`, `personsOf` theo lô, `findPerson`, `departmentIdOfUser`, `displayNamesOf`) và `core/DepartmentMembers` (đếm thành viên theo phòng / chức vụ / công ty, `existsPerson`, `nameOf`), hrm cài `HrmAccountDirectory` + `HrmDepartmentMembers`. `Employee`, `SalaryGrade`, `EmployeeRepository` chuyển sang `backend/hrm` (giữ nguyên tên gói `com.bosskin.entity|repository` nên không đổi import); `User.employee` → `Long employeeId` (cột ghi được), `Department.manager` → `Long managerId`, bỏ `Department.employees`; lõi không còn `UserRepository.findForListing` nạp nhân viên (UserController / AuthService / AccountGuard / DeptScopeService / DepartmentService / PositionController / CompanyService / UniversalExcelService đều đi qua hai điểm mở rộng); hrm tra nhân viên của tài khoản bằng `core/UserEmployees` (tĩnh, qua bộ nhớ đệm phiên JPA). JPQL của hrm bỏ `JOIN FETCH <người duyệt>.employee`. `unzip -l core.jar | grep -Ei 'Employee|SalaryGrade|Payroll'` chỉ còn `UserDTO$SyncEmployees*` (nút "Đồng bộ từ nhân viên", chuyển ở P4). Baseline purity: 49 file / 601 dòng.
  Kiểm chứng: 215 unit test không Docker xanh; backend thật (MySQL 8 + dữ liệu An Phát), JSON 33 điểm đọc của bản trước (`3025dde`) và sau giống hệt; 19 luồng ghi (sửa phòng ban + quản lý, quản lý không tồn tại → 404, tạo tài khoản gắn nhân viên / không gắn / nhân viên không tồn tại, đặt lại mật khẩu theo nhân viên, đồng bộ từ nhân viên, xuất mật khẩu tạm, tạo nhân viên) cùng DB, hai bản trả giống hệt (chỉ khác dấu thời gian). **Chưa chạy được 86 test tích hợp (cloud không có Docker) — bắt buộc xanh trên CI trước khi đưa `release`/`main`.**
- Chưa bắt đầu: F3, P4.
- Quy ước đã thêm: dòng có chú thích `// purity-ok: <lý do>` được `check_core_purity.py` bỏ qua (chỉ dùng khi bắt buộc, vd. tên kênh Android đã đăng ký ở app).
- Cách làm mỗi giai đoạn: sửa trên `dev` → kiểm (unit test không Docker, chạy backend local so JSON trước/sau, `check_*.py`) → commit → khi xong CẢ KHỐI giai đoạn mới đưa `release` / `main`, triển khai buổi tối.
