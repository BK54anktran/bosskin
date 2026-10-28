# KPI tuỳ biến theo công ty (thiết kế — 28/10/2026, chưa làm)

Tính năng **tuỳ chọn**: system admin bật tính năng `KPI` cho công ty, công ty có công tắc riêng ở Cài đặt công ty (mặc định tắt), tắt thì ẩn menu + chặn API, dữ liệu giữ nguyên (cùng kiểu công tắc Quy trình `workflow_enabled`).

## Quyết định của chủ dự án (28/10/2026)
1. Mỗi công ty **tự tạo bộ KPI** và **tự khai báo các trường cần lưu**, nhiều kiểu: số, tiền, ngày, văn bản, có/không, chọn một, **ảnh / tệp**…
2. Ghi số liệu **hằng ngày / mỗi lần phát sinh** hoặc **một lần cuối tháng** — làm cả hai (một cơ chế chung: *bản ghi có ngày*).
3. **Ai có quyền thì đều ghi được.** Mỗi bộ KPI chọn **vai trò** nào được **xem** và được **ghi (tạo bản ghi)**.
4. **Công thức lương** viết được bằng các giá trị KPI để tính thưởng.
5. **Bổ sung cùng cơ chế chọn vai trò (xem / gửi) cho mẫu đơn của Quy trình.**

## Khái niệm
- **Bộ KPI** (`kpi_sets`): mẫu do công ty dựng — mã, tên, danh sách trường, áp dụng cho ai, vai trò xem / ghi, tuỳ chọn. Sửa bộ KPI tăng `version`.
- **Trường** (lưu JSON trong bộ, như `fields_json` của mẫu đơn): `code` (dùng làm tên biến, không đổi), nhãn, loại, bắt buộc, đơn vị, và với trường số: **cách gộp theo kỳ**.
- **Bản ghi KPI** (`kpi_entries`): một lần ghi của một nhân viên — `employee_id`, `entry_date`, `values_json`, người ghi, `set_version`, tệp đính kèm. Không có "phiếu" phải tạo trước: ghi hằng ngày thì mỗi ngày một bản ghi, chấm cuối tháng thì đúng một bản ghi.
- **Phiên bản theo bộ, không chép theo bản ghi**: bảng `kpi_set_versions` (mỗi lần sửa bộ một dòng chứa danh sách trường), bản ghi chỉ lưu `set_version`. Trường `FORMULA` được **tính lúc lưu bản ghi và lưu kết quả** vào `values_json` (sửa công thức sau này không viết lại lịch sử; lương đọc số đã lưu). Lúc lưu bộ: kiểm công thức (chỉ dùng mã trường của chính bộ đó), chặn vòng tham chiếu.

### Loại trường
`TEXT`, `TEXTAREA`, `NUMBER`, `MONEY`, `PERCENT`, `DATE`, `BOOL`, `SELECT` (mỗi lựa chọn có thể gắn **giá trị số** dùng trong công thức), `FILE` (ảnh / PDF / Word ≤ 10 MB, kho riêng `DocumentStorageService` như tệp quy trình), `FORMULA` (**trường tính** từ các trường khác trong cùng bản ghi — dùng `FormulaEngine`, ví dụ điểm = doanh số ÷ mục tiêu × 100).

### Gộp theo kỳ (cho trường số / tiền / %, có-không, chọn một có giá trị số, trường tính)
`SUM`, `AVG`, `COUNT` (số bản ghi), `MIN`, `MAX`, `LAST` (bản ghi mới nhất trong kỳ). Chọn ở từng trường khi dựng bộ.

## Ai xem, ai ghi (theo vai trò, theo từng bộ)
- Bộ KPI có hai danh sách vai trò: **xem** và **ghi**. Người dùng có nhiều vai trò (`user_roles`): chỉ cần **một** vai trò nằm trong danh sách.
- Danh sách rỗng = chỉ người có `KPI_MANAGE` (an toàn mặc định, không tự mở cho mọi người).
- Phạm vi dữ liệu: người xem / ghi chỉ thấy / ghi cho nhân viên trong **phạm vi phòng ban** của quyền `KPI_VIEW`; nhân viên luôn xem được bản ghi của **chính mình**; bộ có cờ `selfEntry` thì nhân viên được tự ghi cho mình (nếu vai trò nằm trong danh sách ghi).
- **Áp dụng cho ai**: theo phòng ban, vị trí hoặc từng người (`applies_to` JSON). Người ngoài diện áp dụng không có bản ghi.

## Nối công thức lương
- Mỗi trường gộp được của mỗi bộ sinh một **biến**: `KPI_<MÃ BỘ>_<MÃ TRƯỜNG>` (tên theo cùng chuẩn `[A-Z][A-Z0-9_]*` như khung giờ). Cơ chế giống `TimeBandService.variableNames(companyId)` + `PayrollService.putBandVars`: `FormulaValidationService` nhận thêm tên biến KPI của công ty (một chỗ kiểm duy nhất), tab Biến số hiện danh sách.
- **Chống trùng tên**: mã có dấu gạch dưới có thể sinh cùng tên (bộ `A_B` + trường `C` và bộ `A` + trường `B_C` đều ra `KPI_A_B_C`). Lúc lưu bộ KPI phải kiểm các tên sinh ra không trùng biến KPI khác của công ty, biến hệ thống, biến Global, mã khung giờ; trùng thì từ chối (`error.kpi.variable_conflict|tên`). Mã bộ và mã trường **không đổi** một khi đã có bản ghi.
- Khi tính phiếu lương (tháng hoặc khoảng ngày), lấy các bản ghi có `entry_date` nằm trong kỳ lương của nhân viên, gộp theo cách đã chọn. Không có bản ghi = 0. Bộ KPI có tuỳ chọn **chỉ tính khi đã chốt kỳ**.
- **Gộp bằng Java, một lần cho cả lượt tính lương**: nạp các bản ghi của công ty trong khoảng ngày bằng một truy vấn rồi gộp trong bộ nhớ (không truy vấn theo từng nhân viên / từng bộ, không dùng hàm JSON của MySQL — `LAST` / `AVG` trên JSON mong manh).
- Biến KPI chỉ có trong công thức khi **cả hai** tính năng `KPI` và `PAY_FORMULA` của công ty đang bật; `KPI` không bắt buộc kèm `PAY_FORMULA` (công ty có thể chỉ dùng KPI để theo dõi).
- Phiếu lương lưu **snapshot các giá trị KPI đã dùng** (`payrolls.kpi_snapshot`, JSON) để đối chiếu.
- Ví dụ công thức: `IF(KPI_KINHDOANH_DIEM >= 100, BASE_RATE * 0.2, IF(KPI_KINHDOANH_DIEM >= 80, BASE_RATE * 0.1, 0))`.
- **Chốt kỳ** (`kpi_locks`: công ty, bộ, từ ngày, đến ngày): bản ghi trong khoảng đã chốt không sửa / xoá được; bỏ chốt cần quyền quản lý và ghi nhật ký.

## Dữ liệu (migration)
- **V64**: Quy trình — `workflow_templates.view_role_ids` / `submit_role_ids` (xem bên dưới).
- **V65+**: `kpi_sets`, `kpi_set_versions`, `kpi_entries`, `kpi_files`, `kpi_locks`, `companies.kpi_enabled`, `payrolls.kpi_snapshot`. Xoá mềm cho bộ KPI và bản ghi; mã bộ / mã trường không đổi sau khi đã có bản ghi (như `time_bands.code`).

## Quyền hệ thống
`KPI_SELF` (xem bản ghi của mình; cấp cho vai trò mặc định "Nhân viên"), `KPI_VIEW` (xem theo phạm vi phòng ban), `KPI_MANAGE` (dựng bộ KPI, chốt kỳ, đặt vai trò; chỉ Admin theo mặc định), tính năng `KPI` (nhóm HR; không bắt buộc `PAY_FORMULA`).
**Bẫy đã gặp ở Quy trình**: `PermissionConsistencyService` tự thêm quyền `*_VIEW` của nhóm khi vai trò có bất kỳ quyền nào khác trong nhóm — nếu không xử lý, cấp `KPI_SELF` cho "Nhân viên" sẽ kéo theo `KPI_VIEW` (ai cũng xem KPI của mọi người). Phải thêm `KPI_SELF` vào `NO_VIEW_REQUIRED` (cùng cách `WORKFLOW_SUBMIT`), kèm test: vai trò "Nhân viên" sinh sẵn **không** có `KPI_VIEW`. Việc **ghi** do vai trò trong từng bộ quyết định (cộng `KPI_MANAGE`). Nhật ký `KPI_SET_*`, `KPI_ENTRY_*`, `KPI_LOCK`, `KPI_UNLOCK`.

## Quy trình tự tạo: chọn vai trò xem / gửi
- Hiện tại mọi người có `WORKFLOW_SUBMIT` thấy mọi mẫu đang bật và gửi được. Thêm cho từng mẫu hai danh sách vai trò, **cả hai đều chỉ HẠN CHẾ thêm, không bao giờ cấp thêm quyền**:
  - **Được gửi đơn**: người dùng phải có `WORKFLOW_SUBMIT` **và** có ít nhất một vai trò trong danh sách. API gửi / gửi lại đơn kiểm lại (không chỉ ẩn trên hộp chọn).
  - **Được xem đơn của mẫu này**: trong số người đã được xem đơn theo quyền hiện có (`WORKFLOW_VIEW` + phạm vi phòng ban), chỉ giữ người có vai trò trong danh sách. **Luôn** xem được: người gửi đơn đó, người được chỉ định duyệt, người có `WORKFLOW_MANAGE`.
- Danh sách rỗng = hành vi hiện tại (mẫu cũ không đổi gì). Test cho từng ô: có / không `WORKFLOW_SUBMIT` × trong / ngoài vai trò × người gửi / người duyệt / người xem.

## Màn hình (cần chủ dự án duyệt ảnh trước khi làm)
1. **Bộ KPI** (người quản lý): danh sách + trình dựng trường (dùng lại cách dựng ô của trình dựng mẫu đơn), chọn vai trò xem / ghi, áp dụng cho ai, cách gộp từng trường.
2. **Nhập KPI**: chọn bộ + kỳ → lưới (hàng = bản ghi, có cột ngày, nhân viên, các trường) và nút Thêm bản ghi; ảnh / tệp mở trong hộp chi tiết; nhập Excel có xem trước.
3. **KPI của tôi**: bản ghi của mình + tổng hợp trong kỳ.
4. **Chốt kỳ** và báo cáo tổng hợp theo phòng ban (đợt sau).

## Đợt làm
- **A (nhỏ, độc lập, V64)**: chọn vai trò xem / gửi cho mẫu đơn Quy trình.
- **1 (V65)**: bộ KPI + trường + vai trò + bản ghi + lưới nhập + tệp + quyền + công tắc + Excel **+ biến vào công thức lương + snapshot** (yêu cầu cốt lõi của chủ dự án).
- **2**: chốt kỳ, tuỳ chọn "chỉ tính khi đã chốt".
- **3**: quy trình duyệt bản ghi, trường tự lấy từ chấm công, báo cáo.

## Việc phải nhớ theo quy tắc dự án
`FeatureRoutes` `/api/v1/kpi/**` + `CATALOG` + `company_feature_utils.dart` + nhãn vi / en (`check_features`); mã lỗi có bản dịch vi / en; nhãn nhật ký ở `audit_log_screen.dart`; thêm bảng mới có `company_id` / `employee_id` vào `tools/demo/clear_test_company.sql`; Excel xuất / nhập có `/preview-import` + ca `ExcelRoundTripTest` (cột theo bộ KPI, trường tệp chỉ đọc); sinh lại `docs/he-thong`; cập nhật danh sách migration ở CLAUDE.md; trang trợ giúp khi màn hình xong.

## Rủi ro đã thấy trước
- Nhiều bản ghi mỗi người mỗi kỳ → bảng `kpi_entries` lớn: index `(company_id, set_id, entry_date)` và `(employee_id, entry_date)`, phân trang, gộp bằng SQL không nạp hết.
- Công thức lương phụ thuộc dữ liệu có thể sửa: phải có chốt kỳ + snapshot, ghi nhật ký mọi sửa sau khi chốt.
- Quyền chồng nhau (vai trò xem / ghi + phạm vi phòng ban + tự ghi): viết bảng quyết định + test từng ô.
- Tệp ảnh chứa dữ liệu nhạy cảm: dùng kho riêng có link ký hạn ngắn, không URL công khai.
- Tuỳ biến sâu → khó hỗ trợ khách: bộ KPI sao chép được, có mẫu gợi ý (không bắt buộc).

## Mặc định đề xuất, chờ chủ dự án xác nhận
1. Danh sách vai trò **rỗng = chỉ người quản lý KPI** xem / ghi được (an toàn; muốn mở cho ai thì chọn vai trò đó).
2. **Trước khi chốt kỳ**, người đã ghi bản ghi và người quản lý KPI được sửa / xoá bản ghi đó; sau khi chốt thì không ai sửa được (muốn sửa phải bỏ chốt, có ghi nhật ký).
