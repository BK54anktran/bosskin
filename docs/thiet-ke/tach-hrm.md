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
- **P1 làm dở**: đã chuyển nhắc ca / nhắc check-in + `FcmNotificationLog` + repo sang hrm (`ShiftPushService`; `FcmService` ở lõi còn gửi tin chung + `dropIfDead` public) → baseline 62 file / 1.774 dòng. **Còn lại của P1:** chuỗi `/iclock` (`SecurityConfig` → bean `SecurityFilterChain` trong hrm), `CompanyIdentity.requireEmployeeCode` → hrm, `RoleController.ensurePermission SHIFT_*` → hrm (kiểm migration đã cấp quyền chưa), mã lỗi Excel → `FeatureModule` (`UniversalExcelService` ~dòng 407, 461-468), truy vấn HRM trong `UserRepository` (~dòng 45, 53) → hrm, bộ `messages-core`, `RetentionService` + `CompanyPurgeService` xuống core + hook xoá tệp.
- Chưa bắt đầu: F1, F2, P2, F3, P3, P4.
- Quy ước đã thêm: dòng có chú thích `// purity-ok: <lý do>` được `check_core_purity.py` bỏ qua (chỉ dùng khi bắt buộc, vd. tên kênh Android đã đăng ký ở app).
- Cách làm mỗi giai đoạn: sửa trên `dev` → kiểm (unit test không Docker, chạy backend local so JSON trước/sau, `check_*.py`) → commit → khi xong CẢ KHỐI giai đoạn mới đưa `release` / `main`, triển khai buổi tối.
