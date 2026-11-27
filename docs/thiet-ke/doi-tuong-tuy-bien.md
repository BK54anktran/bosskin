# Bảng dữ liệu tuỳ biến (mini database) — thiết kế dự thảo (27/11/2026, nhánh `dev`)

Trạng thái: **dự thảo, chờ chủ dự án duyệt** — chưa có dòng code nào. Ảnh gốc của nhu cầu: bảng công kỹ thuật viên (mỗi dòng một lượt việc: ngày, giờ, tăng ca di chuyển / ráp máy, km, phụ cấp ăn sau 19h, máy, địa điểm, diễn giải).

## 1. Yêu cầu của chủ dự án (27/11/2026)

- Công ty tự tạo **bảng riêng** (mini database), **nhiều hơn một bảng**.
- Mỗi bảng tự khai **các cột**; liên kết tới nhân viên / phòng ban **chỉ là kiểu của một cột** (kiểu `Nhân viên`, `Phòng ban`), không có thiết lập liên kết riêng ở bảng.
- Đặt ở **Cài đặt** (khu quản lý bảng) và mỗi bảng có thể **gắn nút vào menu điều hướng** để nhập / xem nhanh.
- Bảng công kỹ thuật viên chỉ là **một mẫu** dùng tính năng này, không viết riêng.

## 2. Khái niệm

| Thuật ngữ | Ý nghĩa |
|---|---|
| Bảng (`custom_tables`) | Một mini table của công ty: mã (không đổi), tên, biểu tượng, liên kết, hiện ở menu, ai được dùng |
| Cột (`custom_table_columns`) | Khoá cột không đổi (`c1`, `c2`…), nhãn, kiểu, bắt buộc, lựa chọn, thứ tự, ẩn |
| Dòng (`custom_table_records`) | Một bản ghi: nhân viên (tuỳ chọn), phòng ban (tuỳ chọn), ngày (tuỳ chọn), `data` JSON theo khoá cột |

### 2.1. Liên kết nhân viên / phòng ban / ngày là KIỂU CỘT (chủ dự án chốt 27/11/2026)
Không có ô "liên kết" riêng ở định nghĩa bảng. Công ty thêm cột như mọi cột khác và chọn kiểu `Nhân viên`, `Phòng ban` hoặc `Ngày`; "bắt buộc / tuỳ chọn" là cờ Bắt buộc của cột.
- Server **suy ra** ba trường chỉ mục của dòng từ các cột này: cột `Nhân viên` **đầu tiên** → `employee_id` (chủ dòng: lọc, cộng dồn theo người, quyền `CUSTOM_TABLE_SELF`), cột `Phòng ban` **đầu tiên** → `department_id` (phạm vi xem), cột `Ngày` **đầu tiên** → `record_date` (lọc khoảng ngày, bảng tháng). Không có cột nào thì trường tương ứng để trống.
- Bảng có cột `Nhân viên` nhưng không có cột `Phòng ban`: `department_id` lấy theo phòng ban của nhân viên lúc ghi (chỉ để hiển thị / lọc; phạm vi xem theo nhân viên, xem mục 4).
- Bộ lọc nhân viên / phòng ban / ngày trên màn bảng chỉ hiện khi bảng có cột kiểu tương ứng.
- Chặn: không xoá / ẩn / đổi kiểu cột `Nhân viên`, `Phòng ban`, `Ngày` đầu tiên khi bảng đã có dòng (sẽ mất chủ dòng / phạm vi). Cho đổi nhãn, thứ tự và cờ Bắt buộc theo mục 8.9.

### 2.2. Kiểu cột (đợt 1)
`TEXT`, `TEXTAREA`, `NUMBER` (số thực, số lẻ cấu hình 0–4), `MONEY` (theo tiền tệ công ty), `DATE`, `TIME` (HH:mm, chuẩn hoá bằng `TimeText.normalize`), `BOOL`, `SELECT` (tự nhập lựa chọn; nguồn có sẵn `POSITION` / `WORK_LOCATION` / `WORK_SHIFT` để đợt sau), `EMPLOYEE` (ô chọn nhân viên có tìm kiếm + phân trang, mục 6), `DEPARTMENT` (nhập một lần chọn phòng ban, dùng lại `DepartmentPickerField`). `FILE` để đợt sau.
Dùng lại trình dựng ô của "Quy trình tự tạo" (`workflow template` fields, `searchable_select_field.dart`).

## 3. Dữ liệu (migration mới, số `V{n}` chọn lúc làm — kiểm trùng với nhánh `warehouse-dev`)

```
custom_tables         id, company_id, code UNIQUE(company,code), name, icon, show_in_menu, menu_order, view_roles JSON?, edit_roles JSON?, active, deleted_at, timestamps
custom_table_columns  id, table_id, col_key (không đổi), label, type, required, options JSON, decimals,
                      show_in_list, sort_order, archived
custom_table_records  id, company_id, table_id, employee_id?, department_id?, record_date?, data JSON, search_text,
                      created_by, updated_by, deleted_at (xoá mềm), timestamps
```
- Chỉ khoá ngoại tới bảng lõi / nhân sự đã có (`companies`, `employees`, `departments`); `company_id` có mặt ở cả ba bảng nên `CompanyPurgeService` tự dọn.
- Chỉ mục: `(table_id, record_date)`, `(table_id, employee_id, record_date)`, `(table_id, department_id)`; cột nào cần cộng / sắp xếp nhiều thì thêm **cột sinh** từ JSON (giới hạn 3 cột / bảng, đợt 2).
- Server **kiểm dữ liệu từng dòng theo định nghĩa cột** (kiểu, bắt buộc, lựa chọn hợp lệ, độ dài); khoá lạ bị từ chối. `data` ≤ 16 KB / dòng.

## 4. Quyền

Mã quyền **cố định** (danh mục quyền và `quyen.md` tự sinh đòi mã tĩnh — không sinh mã theo từng bảng), nhóm `CUSTOM_TABLE`:
- `CUSTOM_TABLE_VIEW` — xem dòng, có **phạm vi phòng ban** như các `*_VIEW` khác (theo `department_id` của dòng).
- `CUSTOM_TABLE_EDIT` — thêm / sửa / xoá dòng (cần VIEW).
- `CUSTOM_TABLE_SELF` — nhân viên nhập / sửa / xoá dòng **của chính mình** ở bảng gắn nhân viên (miễn "phải có VIEW", như `PIECE_SELF`).
- `CUSTOM_TABLE_MANAGE` — tạo / sửa / xoá bảng và cột (cần VIEW).
- **Giới hạn theo bảng (quyết định cần chốt, mục 8):** mỗi bảng có thể khai "chỉ các vai trò này được xem / nhập"; để trống = ai có mã quyền đều dùng. Quyền theo bảng đọc từ định nghĩa bảng, không thêm mã quyền động.
- Tính năng công ty `CUSTOM_TABLE` (system admin bật, nhóm HR) + dòng `routes()` `/api/v1/custom-tables/**` ở `HrmFeatureModule`. Tắt = tắt hẳn (menu và API 403).

## 5. API (`/api/v1/custom-tables`)

| Phương thức | Đường dẫn | Việc | Quyền |
|---|---|---|---|
| GET | `/` | danh sách bảng (kèm cột) | VIEW / SELF |
| POST / PUT / DELETE | `/`, `/{code}` | tạo, sửa định nghĩa, xoá (có dòng → ẩn) | MANAGE |
| PUT | `/{code}/columns` | lưu danh sách cột (thêm, đổi nhãn, đổi thứ tự, ẩn; **không đổi kiểu / khoá khi đã có dữ liệu**) | MANAGE |
| GET | `/menu` | các bảng người dùng được thấy, `show_in_menu`, thứ tự | VIEW / SELF |
| GET | `/{code}/records` | lọc `from, to, employeeId, departmentId, keyword` + **lọc theo cột** `col.<khoá>=giá trị` (nhân viên, phòng ban, lựa chọn, đúng-sai, chữ chứa), phân trang (đã bỏ dòng tổng theo yêu cầu 27/11/2026) | VIEW / SELF |
| POST / PUT / DELETE | `/{code}/records[/{id}]` | thêm, sửa, xoá mềm dòng | EDIT / SELF |
| GET | `/options/employees` | **chọn nhân viên có phân trang + tìm kiếm**: `keyword`, `page`, `size` (mặc định 20, tối đa 50), hoặc `ids=` để lấy nhãn của giá trị đã chọn; trả `{items:[{id, code, name, department}], total}` | VIEW / EDIT / SELF |

Mã lỗi `error.customtable.*` (vi + en ở `error_utils` / `hrm_error_messages.dart`). Nhật ký `CUSTOM_TABLE_*`, `CUSTOM_RECORD_*`. Thao tác ghi dòng đi qua `PeriodLockService` nếu bảng có ngày và công ty đã khoá kỳ (theo quyết định ở mục 8).

## 6. Giao diện (Flutter, chỉ web — quy tắc 9)

- **Cài đặt:** mục menu "Bảng dữ liệu" (nhóm Hệ thống, cạnh "Mẫu đơn & quy trình"): danh sách bảng + hộp tạo / sửa bảng (tên, mã, biểu tượng, hiện ở menu, danh sách cột có thêm / xoá / đổi thứ tự bằng nút lên-xuống, kiểu gồm `Nhân viên` / `Phòng ban` / `Ngày`, bắt buộc, lựa chọn).
- **Menu động:** nhóm "Dữ liệu" gồm mỗi bảng `show_in_menu` mà người dùng được thấy, route `/tables/:code`. Menu hiện dựng tĩnh (`nav_menu.dart`), nên thêm một dịch vụ nạp `GET /custom-tables/menu` sau đăng nhập (mẫu `CompanyFeatureService`) và nối nhóm này vào `navGroups`; `nav_access.dart` cho phép route `/tables/*` theo kết quả API.
- **Màn bảng:** danh sách phân trang (cột theo thứ tự), ngày Từ–Đến **bắt buộc, mặc định hôm nay**, từ khoá, nút Thêm (chữ do công ty đặt, `add_label`) + menu ⋮ (Xuất / Nhập Excel, file mẫu) ở hàng trên cùng, **"Bộ lọc" tick theo cột của bảng** (ô lọc có tìm kiếm, không combobox), thanh phân trang ghim đáy, sửa / xoá từng dòng; (không có dòng tổng — đã bỏ); điện thoại: danh sách thẻ + form một cột.
- **Ô chọn nhân viên (chủ dự án chốt 27/11/2026: giữ cách chọn theo phạm vi quyền như Quy trình, nhưng có phân trang + tìm kiếm):** danh sách lấy từ `GET /custom-tables/options/employees`, **tìm phía server** (không dấu, theo tên / mã nhân viên, gõ xong chờ 300 ms mới gọi), mỗi lần 20 người, cuộn tới cuối thì tải thêm. Phạm vi người được chọn giữ như `WorkflowSourceService.employees`: nhân viên đang làm thuộc phạm vi phòng ban của `EMPLOYEE_VIEW`, cộng bản thân và cấp dưới trực tiếp. Giá trị đã chọn hiển thị nhãn bằng `ids=` (không phụ thuộc trang đang mở). Dùng cho mọi cột kiểu `Nhân viên` (kể cả cột chủ dòng) và bộ lọc nhân viên.
- **Danh sách dòng:** phân trang bằng `PaginationBar` (50 dòng / trang, tối đa 200) + ô tìm kiếm `SearchTextField` + lọc ngày / nhân viên / phòng ban dùng chung một lượt gọi. Tìm kiếm từ khoá chạy trên cột `search_text` của bảng dòng (một cột thường, KHÔNG phải cột sinh theo công ty: ghép giá trị các cột chữ, không dấu, ≤ 2 KB, cập nhật mỗi lần ghi dòng) để không phải quét JSON.
- Dùng lại widget có sẵn (`AppDropdown`, `SearchTextField`, `PaginationBar`, `EmptyState`, `FormColumn`, `SpacedCard`, `PermissionGuard`); chuỗi giao diện chung qua l10n vi + en; **tên bảng / cột do công ty nhập, không dịch**.

## 7. Giới hạn và kiểm soát

≤ 20 bảng / công ty, ≤ 30 cột / bảng, trang 50 dòng (tối đa 200), mềm ≤ 50.000 dòng / bảng. Khoá cột và mã bảng không đổi (`[A-Z][A-Z0-9_]{0,19}` cho bảng, `c{n}` cho cột). Không nối bảng với bảng, không báo cáo chéo bảng. Xoá cột = ẩn. MCP dùng được ngay vì đi qua REST. Excel: xem mục 8.

## 8. Việc chưa chốt (cần chủ dự án / khảo sát)

1. **Quyền theo từng bảng:** làm ngay đợt 1 (danh sách vai trò xem / nhập trong định nghĩa bảng) hay đợt sau? Đề xuất: đợt 1, vì có bảng chỉ dành cho một nhóm.
2. **Excel:** khung xuất / nhập chung (`UniversalExcelService`) có danh sách loại **cố định** do module khai báo (`excelTypes()`). Bảng tuỳ biến cần loại **động theo công ty**: phải thêm điểm mở rộng (loại Excel động) hoặc làm một loại chung `custom_table` chọn bảng khi xuất. **Đã làm (27/11/2026):** loại Excel ĐỘNG trong khung chung — điểm mở rộng `DynamicExcelTypes` (lõi) + `excelTypePrefixRules()`; mỗi bảng là loại `custom_table:<MÃ>` (`CustomTableExcelTypes`). Đợt đầu từng làm endpoint riêng rồi chuyển sang khung chung theo chủ dự án (để có màn Xuất / Nhập chung, lịch sử Excel, quyền thống nhất). Kèm `POST /{code}/records/bulk` (JSON, ≤ 500 dòng) cho MCP.
3. **Khoá kỳ lương:** bảng có ngày có bị khoá sau khi chốt công không? Đề xuất: không (bảng tuỳ biến chưa vào lương ở đợt 1).
4. **Đặt trong `hrm`** (liên kết nhân viên / phòng ban, quyền, khung Excel đều ở đây) thay vì lõi, để không phá `check_core_purity`; tách ra sau nếu module khác cần.
5. **Số migration:** nhánh `dev` / `main` đang ở V109; `warehouse-dev` giữ V107, V109–V111. Chọn số lúc làm và chạy `tools/ci/check_migrations.py`.

## 9. Chia đợt

- **Đợt 1:** định nghĩa bảng + cột, liên kết, nhập / sửa / xoá dòng, danh sách + lọc + dòng tổng, menu động, quyền (kể cả theo bảng nếu chốt), nhật ký, trợ giúp, mẫu "Bảng công kỹ thuật" (nút tạo từ mẫu), test tích hợp, ảnh minh hoạ duyệt trước khi commit giao diện.
- **Nhóm tiêu đề (27/11/2026, V118):** cột có `group_label`; tiêu đề 2 tầng ở màn bảng và ở Excel (xem `lich-su-tinh-nang.md`).
- **Đợt 1b (đã xong 27/11/2026):** Excel xuất / nhập / mẫu theo bảng (xem trước trước khi nhập), nhập hàng loạt JSON, lọc theo cột, nút thêm đổi tên được (V116).
- **Đợt 2:** cột tính bằng công thức (`FormulaEngine`: giờ = kết thúc − bắt đầu; ăn sau 19h), bước duyệt (dùng lại chuỗi duyệt), tổng thành **biến lương** (tiền tố `TBL_<MÃ>_<CỘT>_SUM`, đăng ký trong `SYSTEM_VARS` + `var.desc.*`, tên biến Global không trùng).
- **Đợt 3:** bố cục xuất riêng (tiêu đề, thứ tự cột như mẫu của công ty), liên kết giữa các bảng, cột tệp.

## 10. Kế hoạch kiểm thử

Tích hợp (`it/customtable/`): tạo bảng / cột, kiểm dữ liệu từng kiểu, liên kết BẮT BUỘC / TUỲ CHỌN, phạm vi phòng ban, `SELF` chỉ thấy / sửa dòng của mình, bảng tắt tính năng 403, xoá bảng có dòng chỉ ẩn, không đổi kiểu cột khi có dữ liệu, giới hạn số bảng / cột / dòng, công ty A không thấy bảng công ty B (IDOR), dọn dữ liệu khi xoá công ty. Giao diện: ảnh desktop 1280×800 + điện thoại 390×844 (quy tắc 7).

## 11. Đánh giá của advisor (Opus, 27/11/2026) — **chưa duyệt, chờ chủ dự án chốt**

Phán quyết: nên làm theo hướng này (một bảng dòng dùng chung + JSON + mã quyền cố định + đặt trong `hrm`) nhưng sửa các điểm sau trước khi code. Hai điểm đã được kiểm lại bằng code thật (đánh dấu ✔).

| # | Mức | Vấn đề | Đề xuất |
|---|---|---|---|
| 1 | Chặn | "Cột sinh từ JSON, 3 cột / bảng" không làm được: bảng dòng chung mọi công ty, thêm cột sinh = chạy DDL lúc ứng dụng chạy | Bỏ cột sinh; cộng dồn bằng `SUM(JSON_EXTRACT)` trên chỉ mục `(table_id, employee_id, record_date)`; nếu cần nhanh hơn thì bảng phụ `(record_id, col_key, num_value)` cho cột số |
| 2 ✔ | Chặn (FE) | Route `/tables/:code` mặc định mở cho mọi người: `canAccessRoute` trả `true` khi route không có trong danh sách (`nav_access.dart` 93–94), router dùng chính hàm này (`main.dart` 156) | Thêm nhánh theo tiền tố `/tables/` (tính năng + VIEW/SELF + bảng có trong menu đã nạp); backend vẫn tự chặn |
| 3 | Quan trọng | Danh sách vai trò của bảng không thu hẹp được phạm vi phòng ban (phạm vi cộng dồn theo hướng rộng nhất: `UserPermDeptScopeRepository`) | Ghi rõ danh sách vai trò chỉ là **cổng vào**; làm theo tiền lệ `WorkflowTemplateService.holdsAny` (V64) |
| 4 | Quan trọng | `CUSTOM_TABLE_SELF` áp cho mọi bảng gắn nhân viên | Cờ theo bảng "nhân viên tự nhập: KHÔNG / XEM / NHẬP" |
| 5 | Quan trọng | Phạm vi bảng gắn nhân viên nên theo nhân viên (như `PIECE`), `department_id` chụp lại chỉ để hiển thị / lọc; dòng không có nhân viên lẫn phòng ban chỉ người có phạm vi toàn công ty thấy; `GET /` lọc bỏ bảng không được dùng | Sửa mục 2.1 và 4 |
| 6 | Quan trọng | Không đăng ký biến lương vào `SYSTEM_VARS` (tĩnh, dùng chung); công thức chỉ đọc chữ hoa nên khoá cột phải là `C1` | Theo mẫu `PieceVariableService` (`names` / `info`), cắm `FormulaValidationService`, chặn tiền tố `TBL_`; chỉ sinh biến cho cột số đánh dấu "dùng cho lương"; `memo("tbl|"+nhânViên+"|"+kỳ)` |
| 7 | Quan trọng | `ExcelEntityDescriptor.columns()` không nhận công ty, tên sheet cố định; `ExcelModulePermissions` tĩnh | Endpoint riêng `/custom-tables/{code}/excel` (xuất / xem trước / xác nhận nhập) trong `hrm`, tái dùng `ExcelColumn` + `readRows`; xuất ở đợt 1, nhập ở đợt 1b |
| 8 | Quan trọng | Kiểm dữ liệu dòng | Tách `cleanValues` (`WorkflowRequestService` 495–540) thành bộ kiểm dùng chung, thêm TIME (`TimeText.normalize` rồi `LocalTime.parse`, ca qua nửa đêm); nhớ đệm nguồn SELECT khi nhập hàng loạt; giới hạn 16 KB đo bằng byte UTF-8 |
| 9 | Quan trọng | Đổi định nghĩa khi đã có dữ liệu (bỏ lựa chọn, thành bắt buộc, giảm số lẻ) làm dòng cũ không sửa được | Dòng cũ giữ nguyên giá trị nếu ô đó không bị sửa; viết lại câu "nới liên kết" ở 2.1 (đang tự mâu thuẫn) |
| 10 | Nhỏ | Xoá mềm theo cột `deleted tinyint` + `@SQLRestriction` (đa số repo); biểu tượng chọn trong danh sách cố định (release cắt font); thêm listener menu ở `app_drawer.dart` / `app_shell.dart` + tiêu đề trang; ≤ 8 bảng trên menu; đồng bộ tính năng `CUSTOM_TABLE` ở `CompanyFeatures`, `HrmFeatureModule`, `company_feature_utils.dart`, `featureOfPermission` | Làm theo |
| 11 ✔ | Quan trọng (có sẵn từ trước) | Số migration trùng giữa nhánh: `dev` V108 (nhật ký FCM) + V109 (khoá MCP), `warehouse-dev` V108 `warehouse_bom_own_stock` + V109 `warehouse_template_code` (và V107) | Giải quyết trước; bảng tuỳ biến chọn số cao (≥ V115; `out-of-order` đã bật) |

Cắt khỏi đợt 1: kiểu SELECT có nguồn, kiểu cột DEPARTMENT, nút "tạo từ mẫu" (thay bằng seed). Kéo lên đợt 1b: cột tính đơn giản (giờ = kết thúc − bắt đầu có qua đêm; cờ sau 19h). Không gộp vào Quy trình tự tạo hay Lương theo sản phẩm; chỉ tái dùng bộ kiểm trường của Quy trình và cách đặt biến lương của `PIECE`.
