# Bảng dữ liệu tuỳ biến (mini database) — thiết kế dự thảo (27/11/2026, nhánh `dev`)

Trạng thái: **dự thảo, chờ chủ dự án duyệt** — chưa có dòng code nào. Ảnh gốc của nhu cầu: bảng công kỹ thuật viên (mỗi dòng một lượt việc: ngày, giờ, tăng ca di chuyển / ráp máy, km, phụ cấp ăn sau 19h, máy, địa điểm, diễn giải).

## 1. Yêu cầu của chủ dự án (27/11/2026)

- Công ty tự tạo **bảng riêng** (mini database), **nhiều hơn một bảng**.
- Mỗi bảng tự khai **các cột**; khi tạo bảng chọn **liên kết tới nhân viên và / hoặc phòng ban**.
- Đặt ở **Cài đặt** (khu quản lý bảng) và mỗi bảng có thể **gắn nút vào menu điều hướng** để nhập / xem nhanh.
- Bảng công kỹ thuật viên chỉ là **một mẫu** dùng tính năng này, không viết riêng.

## 2. Khái niệm

| Thuật ngữ | Ý nghĩa |
|---|---|
| Bảng (`custom_tables`) | Một mini table của công ty: mã (không đổi), tên, biểu tượng, liên kết, hiện ở menu, ai được dùng |
| Cột (`custom_table_columns`) | Khoá cột không đổi (`c1`, `c2`…), nhãn, kiểu, bắt buộc, lựa chọn, thứ tự, ẩn |
| Dòng (`custom_table_records`) | Một bản ghi: nhân viên (tuỳ chọn), phòng ban (tuỳ chọn), ngày (tuỳ chọn), `data` JSON theo khoá cột |

### 2.1. Liên kết khi tạo bảng
- **Nhân viên:** `KHÔNG` | `TUỲ CHỌN` | `BẮT BUỘC`. Có liên kết thì mỗi dòng có `employee_id`, lọc / xuất theo nhân viên, và nhân viên có quyền `CUSTOM_TABLE_SELF` tự nhập dòng của mình.
- **Phòng ban:** `KHÔNG` | `TUỲ CHỌN` | `BẮT BUỘC`. Dòng có `department_id`. Nếu bảng gắn nhân viên mà không gắn phòng ban riêng thì **phòng ban của dòng lấy theo phòng ban của nhân viên lúc tạo dòng** (chụp lại, dùng cho phạm vi xem).
- **Ngày:** `KHÔNG` | `BẮT BUỘC` (`record_date`) — để lọc theo khoảng ngày, bảng tháng, cộng dồn.
- Đổi liên kết sau khi đã có dòng: chỉ cho **nới** (BẮT BUỘC → TUỲ CHỌN → KHÔNG không được nếu đã có dữ liệu ở trường đó).

### 2.2. Kiểu cột (đợt 1)
`TEXT`, `TEXTAREA`, `NUMBER` (số thực, số lẻ cấu hình 0–4), `MONEY` (theo tiền tệ công ty), `DATE`, `TIME` (HH:mm, chuẩn hoá bằng `TimeText.normalize`), `BOOL`, `SELECT` (tự nhập lựa chọn, hoặc nguồn có sẵn `DEPARTMENT` / `POSITION` / `WORK_LOCATION` / `WORK_SHIFT` — dùng lại `WorkflowSourceService`), `EMPLOYEE`, `DEPARTMENT`. `FILE` để đợt sau.
Dùng lại trình dựng ô của "Quy trình tự tạo" (`workflow template` fields, `searchable_select_field.dart`).

## 3. Dữ liệu (migration mới, số `V{n}` chọn lúc làm — kiểm trùng với nhánh `warehouse-dev`)

```
custom_tables         id, company_id, code UNIQUE(company,code), name, icon, link_employee, link_department,
                      has_date, show_in_menu, menu_order, view_roles JSON?, edit_roles JSON?, active, deleted_at, timestamps
custom_table_columns  id, table_id, col_key (không đổi), label, type, required, options JSON, decimals,
                      show_in_list, sort_order, archived
custom_table_records  id, company_id, table_id, employee_id?, department_id?, record_date?, data JSON,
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
| GET | `/{code}/records` | lọc `from, to, employeeId, departmentId, keyword`, phân trang, kèm **tổng các cột số** của bộ lọc | VIEW / SELF |
| POST / PUT / DELETE | `/{code}/records[/{id}]` | thêm, sửa, xoá mềm dòng | EDIT / SELF |

Mã lỗi `error.customtable.*` (vi + en ở `error_utils` / `hrm_error_messages.dart`). Nhật ký `CUSTOM_TABLE_*`, `CUSTOM_RECORD_*`. Thao tác ghi dòng đi qua `PeriodLockService` nếu bảng có ngày và công ty đã khoá kỳ (theo quyết định ở mục 8).

## 6. Giao diện (Flutter, chỉ web — quy tắc 9)

- **Cài đặt:** mục menu "Bảng dữ liệu" (nhóm Hệ thống, cạnh "Mẫu đơn & quy trình"): danh sách bảng + hộp tạo / sửa bảng (tên, mã, biểu tượng, liên kết nhân viên / phòng ban / ngày, hiện ở menu, danh sách cột có thêm / xoá / đổi thứ tự bằng nút lên-xuống, kiểu, bắt buộc, lựa chọn).
- **Menu động:** nhóm "Dữ liệu" gồm mỗi bảng `show_in_menu` mà người dùng được thấy, route `/tables/:code`. Menu hiện dựng tĩnh (`nav_menu.dart`), nên thêm một dịch vụ nạp `GET /custom-tables/menu` sau đăng nhập (mẫu `CompanyFeatureService`) và nối nhóm này vào `navGroups`; `nav_access.dart` cho phép route `/tables/*` theo kết quả API.
- **Màn bảng:** danh sách phân trang (cột theo thứ tự), lọc khoảng ngày / nhân viên / phòng ban / từ khoá, **dòng tổng** cho cột số, nút Thêm (form dựng từ cột), sửa / xoá từng dòng; điện thoại: danh sách thẻ + form một cột.
- Dùng lại widget có sẵn (`AppDropdown`, `SearchTextField`, `PaginationBar`, `EmptyState`, `FormColumn`, `SpacedCard`, `PermissionGuard`); chuỗi giao diện chung qua l10n vi + en; **tên bảng / cột do công ty nhập, không dịch**.

## 7. Giới hạn và kiểm soát

≤ 20 bảng / công ty, ≤ 30 cột / bảng, trang 50 dòng (tối đa 200), mềm ≤ 50.000 dòng / bảng. Khoá cột và mã bảng không đổi (`[A-Z][A-Z0-9_]{0,19}` cho bảng, `c{n}` cho cột). Không nối bảng với bảng, không báo cáo chéo bảng. Xoá cột = ẩn. MCP dùng được ngay vì đi qua REST. Excel: xem mục 8.

## 8. Việc chưa chốt (cần chủ dự án / khảo sát)

1. **Quyền theo từng bảng:** làm ngay đợt 1 (danh sách vai trò xem / nhập trong định nghĩa bảng) hay đợt sau? Đề xuất: đợt 1, vì có bảng chỉ dành cho một nhóm.
2. **Excel:** khung xuất / nhập chung (`UniversalExcelService`) có danh sách loại **cố định** do module khai báo (`excelTypes()`). Bảng tuỳ biến cần loại **động theo công ty**: phải thêm điểm mở rộng (loại Excel động) hoặc làm một loại chung `custom_table` chọn bảng khi xuất. Đề xuất: đợt 1b, sau khi nhập / xem chạy ổn.
3. **Khoá kỳ lương:** bảng có ngày có bị khoá sau khi chốt công không? Đề xuất: không (bảng tuỳ biến chưa vào lương ở đợt 1).
4. **Đặt trong `hrm`** (liên kết nhân viên / phòng ban, quyền, khung Excel đều ở đây) thay vì lõi, để không phá `check_core_purity`; tách ra sau nếu module khác cần.
5. **Số migration:** nhánh `dev` / `main` đang ở V109; `warehouse-dev` giữ V107, V109–V111. Chọn số lúc làm và chạy `tools/ci/check_migrations.py`.

## 9. Chia đợt

- **Đợt 1:** định nghĩa bảng + cột, liên kết, nhập / sửa / xoá dòng, danh sách + lọc + dòng tổng, menu động, quyền (kể cả theo bảng nếu chốt), nhật ký, trợ giúp, mẫu "Bảng công kỹ thuật" (nút tạo từ mẫu), test tích hợp, ảnh minh hoạ duyệt trước khi commit giao diện.
- **Đợt 1b:** Excel xuất / nhập theo bảng (xem trước trước khi nhập).
- **Đợt 2:** cột tính bằng công thức (`FormulaEngine`: giờ = kết thúc − bắt đầu; ăn sau 19h), bước duyệt (dùng lại chuỗi duyệt), tổng thành **biến lương** (tiền tố `TBL_<MÃ>_<CỘT>_SUM`, đăng ký trong `SYSTEM_VARS` + `var.desc.*`, tên biến Global không trùng).
- **Đợt 3:** bố cục xuất riêng (tiêu đề, thứ tự cột như mẫu của công ty), liên kết giữa các bảng, cột tệp.

## 10. Kế hoạch kiểm thử

Tích hợp (`it/customtable/`): tạo bảng / cột, kiểm dữ liệu từng kiểu, liên kết BẮT BUỘC / TUỲ CHỌN, phạm vi phòng ban, `SELF` chỉ thấy / sửa dòng của mình, bảng tắt tính năng 403, xoá bảng có dòng chỉ ẩn, không đổi kiểu cột khi có dữ liệu, giới hạn số bảng / cột / dòng, công ty A không thấy bảng công ty B (IDOR), dọn dữ liệu khi xoá công ty. Giao diện: ảnh desktop 1280×800 + điện thoại 390×844 (quy tắc 7).
