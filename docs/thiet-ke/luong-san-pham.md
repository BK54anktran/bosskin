# Lương theo sản phẩm — thiết kế đợt 1 (dự thảo 30/10/2026, nhánh `dev`)

Trạng thái: **backend đã làm xong (30/10/2026, nhánh `dev`, V68)**; màn hình Flutter chờ chủ dự án duyệt ảnh minh hoạ.

## 1. Mục tiêu và phạm vi

Công ty (xưởng, sản xuất…) trả lương theo số lượng làm ra. Lương sản phẩm = Σ (sản lượng đã duyệt × đơn giá hiệu lực tại ngày làm). Số này thành **biến** cho công thức lương công ty tự đặt (như KPI, khung giờ) — không sửa lõi tính lương.

Đợt 1 (bản tối thiểu, chủ dự án chốt 30/10/2026):
- Danh mục sản phẩm / công đoạn + đơn giá theo ngày hiệu lực.
- Ghi sản lượng theo người × ngày × sản phẩm; nhân viên tự ghi, quản lý duyệt (đổi cách bằng quyền, không có công tắc riêng).
- Biến vào công thức lương + snapshot trên phiếu lương.

Chưa làm (đợt 2, khi có khách cần): khoán tổ nhóm chia tỷ lệ, đơn giá bậc thang / thưởng vượt mức, trừ phế phẩm, nhập / xuất Excel, ghi trên điện thoại kiểu nhanh, tích hợp ca làm.

## 2. Dữ liệu (V68)

- `companies.piece_enabled tinyint(1) NOT NULL DEFAULT 0` — công tắc công ty (cần `PIECE_MANAGE`), `Company.pieceActive()`.
- `payrolls.piece_snapshot mediumtext NULL` — JSON: khoảng ngày, từng sản phẩm (số lượng, đơn giá áp, thành tiền), tổng.
- `piece_products`: `id, company_id, code (không đổi, [A-Z][A-Z0-9_]{0,19}), name, unit varchar(20), active, deleted, code_key (unique theo công ty, cột sinh như baseline), created_at, updated_at`. Đã có bản ghi → không xoá, chỉ ngừng dùng.
- `piece_prices`: `id, product_id, effective_from date, price decimal(18,2), created_by, created_at`; unique `(product_id, effective_from)`. Giá tại ngày D = dòng có `effective_from` lớn nhất ≤ D. **Giá tính lúc chạy lương** theo `work_date` của từng bản ghi (không đóng băng ở bản ghi); phiếu lương đã duyệt giữ nguyên nhờ `piece_snapshot`, phiếu nháp tính lại theo giá hiện hành. Sửa / xoá mốc giá được, ngoại lệ có chủ ý: xoá cứng (không `deleted`) vì mốc giá không có tham chiếu — mọi thay đổi ghi nhật ký `PIECE_PRICE_*`.
- `piece_entries`: `id, company_id, employee_id, work_date, product_id, quantity int > 0 (đợt 1 chỉ số nguyên), note varchar(255), status (PENDING|APPROVED|REJECTED), created_by, approved_by, approved_at, reject_reason, `deleted`, timestamps. Index `(company_id, work_date)`, `(employee_id, work_date)`. Một người có nhiều dòng cùng ngày / cùng sản phẩm được (nhiều lô); không unique.
- Lịch sử sửa: ghi nhật ký (`PIECE_ENTRY_UPDATE` kèm giá trị cũ → mới), không thêm bảng.

Không ghi `piece_entries` cho ngày tương lai; không ghi cho nhân viên đã nghỉ việc sau ngày nghỉ. **Khoá kỳ dùng lại cơ chế có sẵn:** `PeriodLockService.requireOpen` (mã `error.period.locked`) + `PayrollRepository.findOverlapping` (phiếu khác DRAFT chứa ngày đó), áp ở **mọi** thao tác đổi dữ liệu: tạo, sửa, xoá, duyệt, từ chối, duyệt hàng loạt. Không có `reopen` riêng: người có `PIECE_EDIT` sửa trực tiếp bản ghi (kể cả đã duyệt, đưa về PENDING nếu đổi số lượng) khi kỳ còn mở.

### 2b. Bậc lương loại PIECE (chủ dự án chốt 30/10/2026)

- `salary_grades.pay_type` thêm giá trị `PIECE` (V68 đổi ENUM); `salary_grades.piece_coefficient decimal(8,4) NOT NULL DEFAULT 1` (hệ số nhân đơn giá, chỉ dùng cho bậc PIECE).
- Chọn loại "Theo sản phẩm" ở hộp Bậc lương **chỉ hiện khi công ty bật công tắc `piece_enabled`** (công ty tắt → API `POST/PUT /salary-grades` từ chối `PIECE` bằng 403 `error.piece.disabled`; bậc đã là PIECE giữ nguyên khi tắt). Bậc PIECE chỉ cần nhập **hệ số** (mặc định 1) — không có lương cơ bản; `BASE_RATE` = 0.
- Tiền một bản ghi = `số lượng × đơn giá hiệu lực của sản phẩm tại work_date × piece_coefficient` của bậc lương hiệu lực của nhân viên ở **ngày cuối kỳ** (`effectiveOn(emp, period.to())`, như phần còn lại của lương). Đơn giá sản phẩm là một giá chung; thợ bậc cao / thấp khác nhau bằng hệ số.
- Chỉ nhân viên đang ở bậc PIECE mới được ghi / duyệt sản lượng (`error.piece.employee_not_piece`); bậc khác không có biến sản phẩm (= 0).
- Biến thêm: `PIECE_COEF` (hệ số của nhân viên trong kỳ). `piece_snapshot` lưu hệ số + giá đã dùng.
- Phải xử lý mọi chỗ đang switch theo `pay_type`: import Excel bậc lương (`error.grade.pay_type_invalid` chấp nhận `PIECE`, xuất / nhập hệ số), Tổng quan ước tính chi phí (đợt 1: bỏ qua bậc PIECE vì không có lương cơ bản — `baseRate` = 0 nên `DashboardService` đã loại; ước tính theo sản lượng làm sau), `WorkCalendarService` / công chuẩn, hộp Bậc lương FE, l10n nhãn loại, `docs/he-thong/csdl.md`. Test: `SalaryGradeMonthlyTest` mẫu → thêm `SalaryGradePieceTest`.

## 3. Quyền và phạm vi (module `PIECE`)

| Quyền | Việc | Ghi chú |
|---|---|---|
| `PIECE_SELF` | ghi + xem + sửa/xoá bản ghi **chưa duyệt** của chính mình | vai trò mặc định "Nhân viên"; miễn "phải có VIEW" (`noViewRequiredPermissions()`); gỡ khỏi vai trò = nhân viên không tự ghi |
| `PIECE_VIEW` | xem sản lượng của người khác | phạm vi phòng ban như `*_VIEW` |
| `PIECE_EDIT` | ghi hộ, sửa số lượng, duyệt / từ chối | kéo theo `PIECE_VIEW`; không tự duyệt bản của mình (`error.piece.cannot_review_own`) |
| `PIECE_MANAGE` | danh mục + đơn giá, bật / tắt công ty | kéo theo `PIECE_VIEW`; cấp sẵn cho vai trò Admin |

Quyền mới nằm trong migration V68: `INSERT permissions` + cấp sẵn cho vai trò Admin và "Nhân viên" của công ty đã có (như `V65__kpi.sql` dòng 109–120); thêm `PIECE_SELF` vào `FeatureModule.defaultEmployeePermissions()` và `noViewRequiredPermissions()` (hiện ở `HrmFeatureModule`).

Tính năng công ty `PIECE` (nhóm `HR` như KPI, cần `PAY_FORMULA`; nhánh `startsWith("PIECE_")` trong `CompanyFeatures`): `CompanyFeatures` + `FeatureRoutes` `/api/v1/piece/**` + `company_feature_utils.dart` + nhãn vi/en (CI `check_features.py`). Công tắc tắt → mọi API `/piece/**` 403 `error.piece.disabled`.

## 4. API `/api/v1/piece`

- `GET/POST/PUT /products`, `POST /products/{id}/prices`, `DELETE /products/{id}/prices/{priceId}` (PIECE_MANAGE; xem danh sách cần PIECE_VIEW hoặc PIECE_SELF để chọn sản phẩm khi ghi).
- `GET /entries?from&to&employeeId&productId&status&page&size` (PIECE_VIEW + phạm vi), `GET /entries/self?from&to` (PIECE_SELF).
- `POST /entries` (tự ghi: employee = mình; ghi hộ: cần PIECE_EDIT + phạm vi), `PUT /entries/{id}`, `DELETE /entries/{id}` (chỉ khi PENDING, trừ người có PIECE_EDIT).
- `POST /entries/{id}/approve|reject`, `POST /entries/approve-bulk {from,to,employeeIds?}` (lô 50 dòng, `entityManager.clear()` như duyệt công hàng loạt).
- Nhật ký: `PIECE_PRODUCT_*`, `PIECE_PRICE_*`, `PIECE_ENTRY_CREATE|UPDATE|DELETE|APPROVE|REJECT`, `PIECE_ENABLE`. Mọi lỗi dạng `error.piece.*` (thêm vi + en ở `error_utils.dart`).

## 5. Vào công thức lương

`PiecePayrollService.variables(employee, period)` gọi trong `PayrollService.computePayroll` ngay sau KPI:
- Chỉ lấy dòng **APPROVED** trong `[period.from, period.to]`, giá theo `work_date` (mục 2).
- Biến cố định: `PIECE_PAY` (tổng tiền), `PIECE_PAY_OFFDAY` (phần làm ngày nghỉ hằng tuần), `PIECE_PAY_HOLIDAY` (phần làm ngày lễ) — phân loại theo `WorkCalendarService` / ngày lễ ghép theo `work_date`, để công ty tính hệ số 150% / 200% / 300% (Bộ luật Lao động 2019 điều 98) trong công thức. Biến theo sản phẩm: `PIECE_<MÃ>_QTY`, `PIECE_<MÃ>_PAY` cho **mọi** sản phẩm của công ty (kể cả ngừng dùng; = 0 khi không có). Không có biến tổng số lượng (cộng lẫn đơn vị vô nghĩa).
- Chỉ ba biến cố định vào `ALLOWED_VARIABLES` + `SYSTEM_VARS` + `var.desc.*` vi/en (`FormulaCatalogTest`). Biến theo sản phẩm là **động**: `PieceService.variableNames(companyId)` nối vào `FormulaValidationService` và `FormulaVariableController` (như `KpiService.variableNames` / `TimeBandService.variableNames`). Kiểm tên **hai chiều**: biến Global không trùng biến `PIECE_*`, mã sản phẩm không làm trùng biến Global / hệ thống / khung giờ / KPI, và `KpiService.checkVariableNames`, `TimeBandService` cũng loại tên `PIECE_*` (`error.piece.variable_conflict|tên`).
- Phiếu lưu `piece_snapshot` (**phải chép lại ở chỗ tính lại phiếu, cạnh `kpiSnapshot` trong `PayrollService`**); phiếu đã duyệt không đổi khi giá / sản lượng sửa sau; "Tính lại" phiếu nháp tính lại theo dữ liệu hiện hành.
- Tiền công thức chọn cộng ở đâu (cùng lương cơ bản hay thay thế) — công ty tự quyết bằng công thức. Hệ thống **không** tự cộng `PIECE_PAY` vào GROSS khi công ty chưa đặt công thức.
- Lương tối thiểu vùng / BHXH: không đổi cơ chế; BHXH tính theo lương đóng BH ở hợp đồng. Công ty tự đảm bảo tối thiểu bằng công thức với biến có sẵn (`INSURANCE_FLOOR` = lương tối thiểu vùng; so với `PIECE_PAY` chỉ đúng khi làm đủ công chuẩn — dùng kèm `STANDARD_WORK_DAYS` và số công thực tế) — ghi trong trang trợ giúp.

Thông báo kết quả duyệt / từ chối cho nhân viên: `EmployeeNotifier.notify` (loại `PIECE`, thêm vào `notificationCategories()` của module + `availableNotifications` + `notification_settings_tab.dart` + l10n như các module đơn khác).

## 6. Giao diện (chờ duyệt ảnh trước khi code — quy tắc 7)

- Menu "Sản lượng" (nhóm Nhân sự, `CompanyFeatureService.piece`): tab **Bản ghi** (danh sách + lọc kỳ / phòng ban / trạng thái, duyệt từng dòng / hàng loạt, nút "Ghi sản lượng"; tổng theo người tính từ danh sách), tab **Sản phẩm & đơn giá** (chỉ PIECE_MANAGE).
- Nhân viên (`PIECE_SELF`): màn "Sản lượng của tôi" — chọn ngày, sản phẩm, số lượng, ghi chú; danh sách của tháng + tổng tạm tính + trạng thái.
- Thẻ bật / tắt ở Cài đặt công ty (như KPI). Dùng lại `AppDropdown`, `SearchableSelectField`, `DateField`, `StatusBadge`, `PaginationBar`, `PermissionGuard`; ô số lượng là số nguyên. Chuỗi qua l10n vi + en, màu theo `AppTheme`, không `helperText` thừa (quy tắc 8).
- Điện thoại 390×844 và desktop 1280×800 đều phải gọn.

## 7. Kiểm thử

- `PieceCalcTest` (không cần Docker): chọn đơn giá theo ngày hiệu lực, đổi giá giữa kỳ, tổng theo sản phẩm, làm tròn, tên biến.
- `PieceTest` (cần Docker/Testcontainers — **chạy ở CI**): công tắc, ma trận quyền (SELF / VIEW / EDIT / MANAGE, phạm vi phòng ban), không tự duyệt, khoá kỳ, duyệt hàng loạt, khoá kỳ ở mọi thao tác, giá theo ngày làm, biến vào phiếu (kể cả ngày nghỉ / lễ) + snapshot, phiếu đã duyệt không đổi.
- `FormulaCatalogTest`, `PermissionConsistencyTest` (quyền mới), `check_features.py`, `check_error_keys.py`, `gen_he_thong.py --check`.

## 8. Tài liệu đi kèm (quy tắc 2)

`docs/he-thong/{api,csdl,quyen}.md` sinh lại; `docs/he-thong/nghiep-vu.md` + mục mới trong `CLAUDE.md` (V68, "Lương theo sản phẩm"); trợ giúp `help/src/*-san-luong.md` (+ `src-en`) kèm ảnh chụp lại; `docs/hinh-anh/<ngày>-san-luong/`; seed `dev/seed-th.ps1` thêm 3 sản phẩm + giá + vài bản ghi cho công nhân Xưởng; `docs/review-2026-10/ke-hoach.html`.

## 9. Thứ tự làm

1. Migration V68 + entity + repo + `PieceCalc` (thuần) + test thuần.
2. Service + controller + quyền + tính năng + nhật ký + test tích hợp.
3. Biến vào lương + snapshot + validation tên biến.
4. **Ảnh minh hoạ giao diện → chủ dự án duyệt** → màn hình Flutter + l10n + chụp ảnh thật (390 và 1280).
5. Tài liệu / trợ giúp / seed → dev → release (chọn đúng các commit) → main theo quy tắc 1c.

## 10. Rủi ro / điểm cần chốt

- Chốt: người duyệt = người có `PIECE_EDIT` trong phạm vi phòng ban (không bắt buộc quản lý trực tiếp); sau duyệt nhân viên không sửa.
- Số lượng chỉ số nguyên ở đợt 1; cần thập phân (mét, kg) thì đợt 2 đổi kiểu cột.
- Kỳ lương dùng `PayrollPeriod` (cutoff công ty) như các module khác; phiếu khoảng ngày tuỳ chọn dùng đúng khoảng đó.
- Nhiều đơn vị tính khác nhau → công thức dùng `PIECE_<MÃ>_*`.
- Đã qua advisor review (30/10/2026): đã sửa khoá kỳ, biến động hai chiều, giá tính lúc chạy lương, quyền trong migration, snapshot khi tính lại, hệ số ngày nghỉ / lễ; đã cắt `PIECE_QTY`, `/summary`, `reopen`, số thập phân.
