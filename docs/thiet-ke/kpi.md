# KPI tuỳ biến theo công ty (thiết kế — 28/10/2026)

**Tiến độ (28/10/2026, nhánh `dev`):** đợt A (vai trò xem / gửi mẫu đơn Quy trình, V64) và backend đợt 1 (V65: bộ KPI + phiên bản, phân công, mục tiêu, bản ghi, quyền theo vai trò từng bộ, biến vào công thức lương, snapshot trên phiếu) **đã xong + có test**. Màn hình `/kpi` (3 tab) và trường FILE (V66) đã làm + đã duyệt ảnh. Chưa làm: trường FORMULA (trường tính), chốt kỳ, duyệt bản ghi, Excel, báo cáo, trang trợ giúp. Khác thiết kế: biến KPI nạp theo từng nhân viên (truy vấn có chỉ mục), không gộp một lượt cho cả công ty.

Tính năng **tuỳ chọn**: system admin bật tính năng `KPI` cho công ty, công ty có công tắc riêng ở Cài đặt công ty (mặc định tắt), tắt thì ẩn menu + chặn API, dữ liệu giữ nguyên (cùng kiểu công tắc Quy trình `workflow_enabled`).

## Quyết định của chủ dự án (28/10/2026)
1. Mỗi công ty **tự tạo bộ KPI** và **tự khai báo các trường cần lưu**, nhiều kiểu: số, tiền, ngày, văn bản, có/không, chọn một, **ảnh / tệp**…
2. Ghi số liệu **hằng ngày / mỗi lần phát sinh** hoặc **một lần cuối tháng** — làm cả hai (một cơ chế chung: *bản ghi có ngày*).
3. **Ai có quyền thì đều ghi được.** Mỗi bộ KPI chọn **vai trò** nào được **xem** và được **ghi (tạo bản ghi)**.
4. **Công thức lương** viết được bằng các giá trị KPI để tính thưởng.
5. **Bổ sung cùng cơ chế chọn vai trò (xem / gửi) cho mẫu đơn của Quy trình.**

## Quyết định bổ sung của chủ dự án (28/10/2026, lần 2) — thay thế mọi ý cũ mâu thuẫn bên dưới
1. **Kỳ KPI chọn ngay khi tạo bộ KPI** bằng "các tháng tính kết quả": theo tháng (mọi tháng, từ ngày bắt đầu đến ngày kết thúc kỳ lương), theo quý (tick các tháng 3, 6, 9, 12), theo năm (tháng 12). Không thêm gì vào hộp tạo phiếu lương (**bỏ** công tắc "Tính KPI + khoảng ngày" đã bàn trước đó).
2. **Hai phần trong mỗi bộ KPI**: **Mục tiêu** (các chỉ tiêu + trọng số + mục tiêu từng người + thang mức thưởng — dùng để tính) và **Nội dung** (các trường của màn bản ghi như đã nêu).
3. **Màn quản lý KPI – người dùng**: KPI nào áp dụng cho người nào (kèm khoảng ngày áp dụng và mục tiêu từng người trong kỳ).
4. **Tự động sinh biến cho công thức lương** từ kết quả KPI.

### Quy tắc chọn khoảng ngày khi tính lương
Gọi S = tập "các tháng tính" của bộ KPI. Khi tính phiếu lương tháng M:
- Nếu M ∈ S: khoảng KPI = từ **đầu kỳ lương của tháng sau tháng tính liền trước** đến **cuối kỳ lương tháng M** (theo `PayrollPeriod.of(năm, tháng, ngày chốt)`). Tháng: S = mọi tháng → khoảng = chính kỳ lương. Quý (3, 6, 9, 12): tháng 3 lấy từ đầu kỳ lương tháng 1. Năm (12): lấy từ đầu kỳ lương tháng 1.
- Nếu M ∉ S: mọi biến KPI của bộ đó = 0 (công thức thưởng quý chỉ ra tiền ở tháng tính).
- Phiếu lương theo khoảng ngày tuỳ chọn: coi khoảng đó là một kỳ tháng (lấy bản ghi nằm trong chính khoảng ngày), **chờ chủ dự án xác nhận**.
- Phiếu lương lưu **khoảng ngày KPI đã dùng** của từng bộ.

### Mục tiêu + thang mức thưởng
- **Chỉ tiêu** = một trường số / tiền / % của phần Nội dung + cách gộp theo kỳ (`SUM`, `COUNT`, `AVG`, `MAX`, `MIN`, `LAST`) + **trọng số** (tổng 100%) + **mục tiêu** (theo từng người, từng kỳ).
- **Tỷ lệ hoàn thành** của chỉ tiêu = thực tế ÷ mục tiêu (trần cấu hình, mặc định 150%; chiều "càng thấp càng tốt" đảo lại). **Điểm tổng** = tổng trọng số × tỷ lệ hoàn thành.
- **Thang mức thưởng** do công ty tự đặt: các bậc "từ điểm tổng ≥ x% → mức" (hệ số hoặc số tiền), tên xếp loại tuỳ ý (A/B/C…). Quản lý điều chỉnh tay được trước khi chốt.
- **Biến sinh cho công thức lương** (mỗi bộ): `KPI_<BỘ>_THUCTE_<CHỈ TIÊU>`, `KPI_<BỘ>_MUCTIEU_<CHỈ TIÊU>`, `KPI_<BỘ>_HOANTHANH_<CHỈ TIÊU>`, `KPI_<BỘ>_DIEM` (điểm tổng), `KPI_<BỘ>_HESO` (hệ số / số tiền từ thang), cộng các biến gộp theo từng trường nội dung `KPI_<BỘ>_<TRƯỜNG>`. Chống trùng tên như mục bên dưới.

### Dữ liệu thêm
`kpi_assignments` (bộ, nhân viên, từ ngày, đến ngày), `kpi_targets` (bộ, nhân viên, kỳ, chỉ tiêu, mục tiêu), thang mức thưởng và chỉ tiêu lưu JSON trong `kpi_set_versions`.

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
**Bẫy đã gặp ở Quy trình**: `PermissionConsistencyService` tự thêm quyền `*_VIEW` của nhóm khi vai trò có bất kỳ quyền nào khác trong nhóm — nếu không xử lý, cấp `KPI_SELF` cho "Nhân viên" sẽ kéo theo `KPI_VIEW` (ai cũng xem KPI của mọi người). Phải thêm `KPI_SELF` vào `noViewRequiredPermissions()` của module (cùng cách `WORKFLOW_SUBMIT`), kèm test: vai trò "Nhân viên" sinh sẵn **không** có `KPI_VIEW`. Việc **ghi** do vai trò trong từng bộ quyết định (cộng `KPI_MANAGE`). Nhật ký `KPI_SET_*`, `KPI_ENTRY_*`, `KPI_LOCK`, `KPI_UNLOCK`.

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

## Quy tắc tính và kiểm tra (bổ sung 28/10/2026 từ rà soát một đặc tả tham khảo)

### Ví dụ số (bộ "KPI Kinh doanh", kỳ quý 1, tháng tính 3)
Chỉ tiêu: Doanh số (trường `DOANHSO`, gộp `SUM`, trọng số 70%, mục tiêu của A = 300 triệu); Số hợp đồng (trường `HOPDONG`, gộp `COUNT`, trọng số 30%, mục tiêu 10).
Thực tế của A trong quý: doanh số 270 triệu, 12 hợp đồng.
- Hoàn thành: doanh số 270 ÷ 300 = **90%**; hợp đồng 12 ÷ 10 = **120%** (trần mặc định 150% nên giữ 120%).
- Điểm tổng = 70% × 90% + 30% × 120% = 63% + 36% = **99%**.
- Thang mức thưởng của công ty: ≥ 100% → hệ số 1,0 (A); ≥ 90% → 0,8 (B); ≥ 70% → 0,5 (C); còn lại 0. Điểm 99% → **B, `KPI_KINHDOANH_HESO` = 0,8**.
- Công thức lương tháng 3: `BASE_RATE * KPI_KINHDOANH_HESO` hoặc `5000000 * KPI_KINHDOANH_HESO`. Tháng 1, 2: tháng không thuộc "tháng tính" nên mọi biến bằng 0.

### Các ca biên (mọi ca phải có test)
| Ca | Quy tắc |
|---|---|
| Mục tiêu bằng 0 hoặc để trống | Chỉ tiêu không tính được: tỷ lệ hoàn thành = 0 và đánh dấu "thiếu mục tiêu" (không chia cho 0, không im lặng coi là 100%); người dùng thấy cảnh báo ở màn quản lý |
| Không có bản ghi nào trong kỳ | Thực tế = 0, tỷ lệ = 0 (không lỗi) |
| Vượt trần | Cắt ở trần cấu hình (mặc định 150%), giữ cả số thực tế chưa cắt để hiển thị |
| Chỉ tiêu "càng thấp càng tốt" | Tỷ lệ = mục tiêu ÷ thực tế (thực tế 0 thì coi đạt trần); cùng trần |
| Trọng số ≠ 100% | Từ chối lưu bộ KPI (`error.kpi.weight_total`); không tự chuẩn hoá |
| Thang mức thưởng hở hoặc chồng bậc | Từ chối lưu (`error.kpi.scale_invalid`) |
| Nhân viên chuyển phòng giữa kỳ | Việc áp dụng bộ KPI theo **người + ngày áp dụng** (không theo phòng ban tại ngày tính lương); mục tiêu lưu theo người, theo kỳ |
| Nhân viên mới vào / nghỉ giữa kỳ | Chỉ tính bản ghi trong khoảng áp dụng của người đó; không tự quy đổi mục tiêu theo tỷ lệ ngày (công ty tự chỉnh mục tiêu của người đó) |
| Một người áp dụng nhiều bộ KPI | Mỗi bộ có **biến riêng** nên không có chuyện "tự cộng dồn ngầm"; công thức lương quyết định cộng hay chọn. Cùng một bộ **không** được gán chồng ngày cho cùng một người (`error.kpi.assignment_overlap`) |
| Sửa bộ KPI khi kỳ đang chạy | Tạo phiên bản mới; bản ghi đã ghi giữ phiên bản cũ; phiếu lương đã chốt không đổi |

### Tiền, làm tròn, không trả hai lần
- Số tiền và tỷ lệ dùng `BigDecimal`; tỷ lệ giữ 4 chữ số thập phân, làm tròn `HALF_UP`; số tiền cuối làm tròn theo tiền tệ công ty như công thức lương hiện có.
- **Thưởng được tính ở MỘT nơi duy nhất là công thức lương** (nguyên tắc dự án): mô-đun KPI chỉ xuất điểm / hệ số / thực tế / mục tiêu, không có "khoản thưởng đã duyệt" thứ hai để đẩy vào lương. Vì vậy không có đường trả hai lần qua hai nơi.
- Rủi ro còn lại là **hai phiếu lương cùng phủ một khoảng ngày**: kiểm tra chồng ngày của phiếu lương hiện có (`requireNoOverlap`) đã chặn; test thêm ca "thưởng quý chỉ ra ở phiếu tháng tính, không ra ở phiếu tháng khác".
- **Phiếu lương đã chốt không đổi âm thầm**: lưu `payrolls.kpi_snapshot` (khoảng ngày đã dùng, phiên bản bộ, từng giá trị biến); tính lại phiếu **nháp** đọc dữ liệu mới, phiếu đã duyệt / trả giữ nguyên.
- Bản ghi KPI trong kỳ đã dùng cho một phiếu lương đã duyệt: mặc định **khoá sửa** (kèm chốt kỳ); sửa phải bỏ chốt và ghi nhật ký.

### An toàn và quyền
- Không chạy mã tuỳ ý: trường tính và công thức dùng `FormulaEngine` hiện có (hàm có sẵn, biến cho phép), kiểm một chỗ ở `FormulaValidationService`; chặn vòng tham chiếu.
- **Không lẫn dữ liệu giữa nhân viên**: biến KPI được nạp theo `employee_id` trong cả lượt tính lương bằng một truy vấn theo lô; test riêng với hai nhân viên cùng bộ KPI, giá trị khác nhau.
- Quyền xem / ghi theo vai trò của từng bộ + phạm vi phòng ban + chính mình (đã mô tả ở trên); tệp / ảnh dùng link ký hạn ngắn; mọi thao tác ghi / sửa / xoá / chốt / bỏ chốt có nhật ký.
- Đồng thời: ghi bản ghi và tính lương chạy cùng lúc — tính lương đọc trong một giao dịch nhất quán; khoá duy nhất (bộ, nhân viên, khoảng ngày áp dụng) chặn gán trùng khi hai người cùng thao tác.

### Kiểm thử và tiêu chí nghiệm thu
- Test đơn vị: tính tỷ lệ / điểm / thang với bảng ca biên ở trên; chọn khoảng ngày theo "tháng tính" (tháng, quý, năm, kỳ lương lệch ngày chốt, năm nhuận); chống trùng tên biến; kiểm công thức trường tính.
- Test tích hợp (Testcontainers MySQL như hiện có): dựng bộ KPI → gán → ghi bản ghi → tạo phiếu lương → kiểm biến, tiền thưởng, snapshot; quyền xem / ghi từng ô vai trò × phạm vi; công tắc bật / tắt; nhân viên chỉ thấy KPI của mình; **vai trò "Nhân viên" sinh sẵn không có `KPI_VIEW`**.
- Nghiệm thu: (1) công ty tự dựng bộ KPI có trường ảnh / tiền / số, (2) ghi bản ghi theo ngày và một bản ghi cuối tháng, (3) phiếu lương tháng 3 có biến quý đúng như ví dụ trên, tháng 1–2 bằng 0, (4) sửa bộ KPI sau đó không đổi phiếu đã duyệt, (5) `mvn verify` xanh, ảnh desktop + điện thoại đã duyệt.

### Ngoài phạm vi bản đầu (đã cân nhắc, để sau)
KPI cấp công ty với hệ số công ty × hệ số cá nhân; năm tài chính khác lịch; quy trình duyệt nhiều bước và mở lại sau duyệt; tự lấy số liệu từ chấm công / hệ thống khác; chia mục tiêu từ công ty xuống phòng ban; báo cáo tổng hợp.
