# Module Kho (WAREHOUSE) — thiết kế đợt 1 (dự thảo 07/11/2026, nhánh `dev`)

Trạng thái: **dự thảo, chờ chủ dự án chốt các câu hỏi ở mục 9**. Đã làm (07/11/2026, theo yêu cầu thử triển khai): bước 0 (`backend/app` lắp ráp jar), module `backend/warehouse` BẢN KHUNG (chỉ `WarehouseFeatureModule`: module `WAREHOUSE`, mặc định tắt, chưa có bảng / API / quyền) và app `apps/warehouse` BẢN KHUNG (đăng nhập dùng chung `LoginScreen` ở `bosskin_core` + một màn hình xác nhận đã đăng nhập, công ty chưa bật Kho → `ModuleNotActivated`). Nghiệp vụ kho (mục 2–5) chưa làm. Nằm trong hệ sinh thái nhiều app dùng chung tài khoản
(`docs/thiet-ke/he-sinh-thai.md`): module thứ hai sau Nhân sự, làm trước Bán hàng và Kế toán vì danh mục hàng + số tồn là nền chung.

## 1. Mục tiêu và phạm vi đợt 1

Công ty (xưởng, cửa hàng nhỏ) quản lý **vật tư / hàng hoá / thành phẩm** theo nhiều kho: biết mỗi kho đang còn bao nhiêu, nhập xuất lúc nào, ai làm.

Đợt 1 (bản tối thiểu để chạy hết chuỗi đăng nhập → quyền → API → màn hình):
- Danh mục hàng (mã, tên, đơn vị, nhóm, mức tồn tối thiểu).
- Danh mục kho (nhiều kho / công ty).
- Phiếu **nhập**, **xuất**, **chuyển kho**, **điều chỉnh tồn** (nháp → ghi sổ; ghi sổ rồi không sửa, chỉ huỷ bằng phiếu đảo).
- Tồn kho theo kho × hàng, sổ kho (thẻ kho) theo hàng, cảnh báo dưới mức tối thiểu.
- Giá vốn **bình quân gia quyền di động** (để Kế toán dùng sau).
- App web riêng `apps/warehouse`, bật / tắt theo công ty bằng công tắc module `WAREHOUSE` (mặc định tắt).

Chưa làm (đợt 2+): lô / hạn dùng / số seri, quy đổi nhiều đơn vị tính, vị trí kệ / ô, kiểm kê có phiếu kiểm, giá vốn FIFO, đặt hàng nhà cung cấp, phạm vi dữ liệu theo kho, liên kết sang Bán hàng / Sản xuất / Kế toán (chỉ để sẵn điểm nối, mục 7), Excel đầy đủ (đợt 1 chỉ danh mục hàng + kho), trợ giúp, APK (quy tắc 9: chỉ web).

## 2. Dữ liệu (migration `V75+`, do module `warehouse` mang theo — xem mục 6)

Mọi bảng có `company_id`, xoá mềm (`deleted`), mã duy nhất theo công ty dùng cột sinh `code_key` như baseline.

- `wh_items`: `id, company_id, code (không đổi, [A-Z0-9][A-Z0-9_.-]{0,29}), name, unit varchar(20), item_group varchar(60) NULL, kind GOODS | MATERIAL | FINISHED, min_stock decimal(18,3) NULL, active, created_at, updated_at`. Đã có phát sinh kho → không xoá, chỉ ngừng dùng.
- `wh_warehouses`: `id, company_id, code, name, address NULL, allow_negative tinyint DEFAULT 0, active`. Đã có phát sinh → không xoá.
- `wh_documents`: `id, company_id, doc_type RECEIPT | ISSUE | TRANSFER | ADJUST, doc_no (tự đánh số theo công ty × loại × năm: PN-2026-0001, PX-…, PC-…, DC-…), doc_date, warehouse_id, to_warehouse_id NULL (chuyển kho), status DRAFT | POSTED | CANCELLED, counterparty varchar(120) NULL (nhà cung cấp / người nhận — chữ tự do ở đợt 1, chưa có danh mục đối tác), reason varchar(255) NULL, reverses_id NULL (phiếu đảo trỏ về phiếu gốc), created_by, posted_by NULL, posted_at NULL`. Unique `(company_id, doc_no)`.
- `wh_document_lines`: `id, document_id, item_id, quantity decimal(18,3) > 0, unit_cost decimal(18,2) NULL (bắt buộc ở phiếu nhập, bỏ qua ở phiếu khác: giá vốn lấy từ tồn), note varchar(255) NULL`. Điều chỉnh tồn: `quantity` là **số đếm thực tế**, hệ thống tự tính chênh lệch lúc ghi sổ.
- `wh_stock_balances`: `company_id, warehouse_id, item_id, quantity decimal(18,3), avg_cost decimal(18,4), updated_at`; khoá chính `(warehouse_id, item_id)`. Chỉ là bộ nhớ đệm của sổ, dựng lại được từ `wh_stock_movements`.
- `wh_stock_movements` (sổ kho, **chỉ thêm, không sửa / xoá**): `id, company_id, warehouse_id, item_id, document_id, line_id, quantity_delta decimal(18,3), unit_cost decimal(18,4), balance_after decimal(18,3), moved_at, created_by`. Đây là nguồn sự thật; mọi báo cáo và phiếu đảo dựa vào đây.

**Ghi sổ** (`POST /documents/{id}/post`) chạy trong MỘT giao dịch: khoá dòng `wh_stock_balances` theo thứ tự `(kho, hàng)` tăng dần (tránh khoá chéo), kiểm tồn đủ (trừ khi kho cho `allow_negative`, lỗi `error.warehouse.insufficient_stock|mã hàng|còn|cần`), ghi `wh_stock_movements`, cập nhật tồn + giá vốn, đổi trạng thái → POSTED. Hai người ghi sổ cùng lúc không làm tồn âm nhờ khoá dòng. Phiếu đã POSTED / CANCELLED không sửa được; **huỷ = tạo phiếu đảo** (loại giống phiếu gốc, số lượng ngược, `reverses_id`), phiếu gốc chuyển CANCELLED. Phiếu đảo cũng bị kiểm tồn như phiếu thường.

**Giá vốn bình quân di động:** nhập `q` với giá `c` vào tồn `Q` giá vốn `A` → `A' = (Q·A + q·c) / (Q + q)` (làm tròn 4 số lẻ). Xuất lấy `A` hiện tại (không đổi `A`). Chuyển kho: xuất ở kho đi theo `A` kho đi, nhập ở kho đến theo cùng giá đó. Điều chỉnh thừa: nhập với giá = `A` hiện tại (tồn 0 thì giá lấy từ dòng phiếu). Số tiền hiển thị (đơn vị tiền theo công ty, `company_currency_utils`).

## 3. Quyền (nhóm `WAREHOUSE`)

| Mã | Việc | Cần |
|---|---|---|
| `WAREHOUSE_VIEW` | xem hàng, kho, phiếu, tồn, sổ kho | — |
| `WAREHOUSE_EDIT` | lập / sửa / xoá phiếu **nháp** | `WAREHOUSE_VIEW` |
| `WAREHOUSE_POST` | ghi sổ, huỷ phiếu (phiếu đảo) | `WAREHOUSE_VIEW` |
| `WAREHOUSE_MANAGE` | danh mục hàng + kho, cài đặt (cho phép tồn âm) | `WAREHOUSE_VIEW` |

Mặc định cấp cho vai trò Admin (migration chèn quyền như V68). Không cấp cho vai trò "Nhân viên". Người lập phiếu **được** tự ghi sổ ở đợt 1 (công ty nhỏ); tách người lập / người duyệt là cài đặt đợt 2. Phạm vi dữ liệu: đợt 1 theo cả công ty (chưa có phạm vi theo kho — xem câu hỏi 1).

Tính năng công ty (`FeatureModule` id `WAREHOUSE`, `defaultEnabled=false`): `WH_ITEMS`, `WH_STOCK` (cần `WH_ITEMS`; phiếu + tồn + sổ). Đường dẫn `/api/v1/warehouse/**` thuộc các tính năng này nên tắt module / tính năng → 403 `error.company.feature_disabled`. Không cần cột công tắc riêng trong `companies` (công tắc module V74 đã thay vai trò đó).

## 4. API (`/api/v1/warehouse`)

- `GET|POST /items`, `GET|PUT /items/{id}`, `PATCH /items/{id}/active` — danh mục hàng (`?keyword&group&active&page&size`).
- `GET|POST /warehouses`, `PUT /warehouses/{id}`, `PATCH /warehouses/{id}/active`.
- `GET /documents?type&status&warehouseId&from&to&keyword&page&size`, `POST /documents` (nháp), `GET|PUT|DELETE /documents/{id}` (chỉ nháp), `POST /documents/{id}/post`, `POST /documents/{id}/cancel`.
- `GET /stock?warehouseId&itemId&keyword&belowMin=true&page&size` — tồn hiện tại + giá vốn + trị giá.
- `GET /stock/ledger?itemId&warehouseId&from&to` — thẻ kho (đầu kỳ, từng phát sinh, cuối kỳ).
- `GET /items/export`, `POST /items/preview-import`, `/items/import` (luồng xem trước bắt buộc, như mọi Excel khác).

Lỗi dạng khoá `error.warehouse.*` (có bản dịch vi + en ở `error_utils.dart`): `item_code_exists|mã`, `item_in_use`, `doc_not_draft`, `doc_empty`, `insufficient_stock|…`, `same_warehouse`, `warehouse_in_use`, `cost_required|mã hàng`. Nhật ký: `WH_ITEM_*`, `WH_WAREHOUSE_*`, `WH_DOC_CREATE|UPDATE|DELETE|POST|CANCEL` (kèm nhãn ở màn nhật ký + l10n).

## 5. Giao diện (app web `apps/warehouse`)

Đăng nhập riêng nhưng cùng tài khoản / công ty (đã chốt 07/11/2026); công ty chưa bật module → màn `ModuleNotActivated` (đã có ở `bosskin_core`). Menu hiện theo tính năng + quyền như app Nhân sự. Màn hình đợt 1:
1. **Tổng quan**: số mặt hàng, số kho, phiếu nháp chờ ghi sổ, danh sách hàng dưới mức tối thiểu.
2. **Hàng hoá**: bảng + tìm kiếm + hộp thêm / sửa, ngừng dùng.
3. **Kho**: danh sách + hộp thêm / sửa.
4. **Phiếu**: bảng lọc theo loại / trạng thái / kho / ngày; hộp lập phiếu theo loại (nhập / xuất / chuyển / điều chỉnh) với bảng dòng hàng; nút Ghi sổ, Huỷ.
5. **Tồn kho**: kho × hàng, lọc dưới mức tối thiểu, bấm vào mở **thẻ kho**.
Dùng lại widget của lõi (`AppDropdown`, `SearchTextField`, `PaginationBar`, `StatusBadge`, `EmptyState`, `EditableRowsGrid`…), l10n trong gói lõi (chuỗi kho thêm vào đó hoặc `.arb` riêng của app — chốt lúc làm). Ảnh minh hoạ gửi chủ dự án duyệt TRƯỚC khi commit (quy tắc 7), cả 1280×800 và 390×844.

## 6. Cấu trúc code

- **Module Maven mới `backend/warehouse`** (phụ thuộc `bosskin-core`, gói `com.bosskin.warehouse.*`: entity / repository / dto / service / controller), `WarehouseFeatureModule` (id `WAREHOUSE`, tính năng + đường dẫn + quyền), đăng ký ở `META-INF/services/com.bosskin.core.FeatureModule`. Không import `hrm`, `hrm` không import `warehouse`.
- **Cần làm trước (bước 0):** hiện `hrm` là module chạy được (`BosskinApplication`, `application.yml`, jar `bosskin-1.0.0.jar`). Thêm module thứ hai thì tách phần lắp ráp thành **`backend/app`** (main class, cấu hình, đóng gói jar; phụ thuộc `core` + `hrm` + `warehouse`). Giữ nguyên tên jar để CI / Vibe Host / Docker không đổi; chuyển `application*.yml`, `static`, `messages_*` / `excel_*` dùng chung. Test tích hợp hiện ở `hrm` cần `support/IntegrationTest` + `Fixture` → tách thành test-jar dùng chung để `warehouse` cũng dùng.
- **Migration:** Flyway quét `classpath:db/migration` trên mọi jar nên `warehouse` mang `V75__warehouse_*.sql` của riêng nó; số phiên bản vẫn là MỘT dãy chung (không trùng, không chèn giữa). Hệ quả: triển khai thiếu jar `warehouse` sau khi DB đã chạy V75 sẽ lỗi "migration đã áp dụng nhưng không tìm thấy" → luôn triển khai mọi module cùng một jar. Sửa `tools/docs/gen_he_thong.py` quét thêm thư mục migration / controller của module mới, `check_features.py` đọc `WarehouseFeatureModule`.
- **Frontend:** `apps/warehouse` (pubspec riêng, path dependency `../../packages/bosskin_core`), workflow CI riêng lọc `paths`, gói web + project Vibe Host + subdomain (đề xuất `warehouse.bosskin.io.vn`) tách ở giai đoạn 5.

## 7. Điểm nối với module khác (chưa làm đợt 1, chỉ chừa chỗ)

- **Bán hàng:** tạo phiếu xuất từ đơn bán, kiểm tồn khả dụng khi lên đơn. Qua interface lõi `StockGateway` (`reserve / issue / availability`) do `warehouse` cài — Bán hàng chỉ biết interface, không phụ thuộc jar kho.
- **Kế toán:** đọc giá trị tồn / giá vốn xuất qua `StockValuationProvider` (hoặc bút toán tự sinh từ sự kiện ghi sổ) — thiết kế khi làm Kế toán.
- **Lương theo sản phẩm (nhân sự):** `piece_products` hiện là danh mục riêng; sau này có thể gắn tuỳ chọn `piece_products.item_id → wh_items` để sản lượng thành phẩm sinh phiếu nhập kho. Đợt 1 không đụng.
- **Danh mục dùng chung:** đợt 1 để `wh_items` trong module kho. Khi Bán hàng cần dùng chung hàng hoá thì chuyển bảng lên lõi (`items`) bằng một migration đổi tên, không đổi API.

## 8. Kiểm thử và nghiệm thu

- Test thuần (không Docker): `StockMath` (bình quân di động, chuyển kho, điều chỉnh), quy tắc phiếu (nháp / ghi sổ / đảo).
- Test tích hợp (CI): ghi sổ đồng thời hai phiếu xuất cùng hàng không làm tồn âm; ghi sổ lỗi giữa chừng không để lại một nửa; phiếu đảo trả đúng tồn + giá vốn; quyền (`VIEW` không lập được, `EDIT` không ghi sổ được); module tắt → 403; công ty khác không thấy dữ liệu.
- Chạy thật trên `tools/mobile-audit` (công ty mẫu): bật module, nhập tồn đầu bằng phiếu nhập, xuất, chuyển, điều chỉnh, huỷ; ảnh app thật desktop + điện thoại.

## 9. Câu hỏi cần chủ dự án chốt

1. **Phạm vi dữ liệu theo kho:** đợt 1 mọi người có quyền xem thấy mọi kho — đủ chưa, hay cần ngay "thủ kho chỉ thấy kho của mình" (làm thêm bảng gán người ↔ kho)? Đề xuất: để đợt 2.
2. **Tồn âm:** mặc định không cho (kho nào cho thì bật `allow_negative`). Đồng ý?
3. **Giá vốn:** bình quân gia quyền di động ở đợt 1, FIFO để sau. Đồng ý?
4. **Số lượng thập phân** (3 số lẻ: kg, mét…) — đề xuất có; đơn vị tính là chữ tự do, chưa quy đổi.
5. **Lô / hạn dùng / số seri:** để đợt 2. Khách nào cần ngay (thực phẩm, dược…)?
6. **Đối tác:** đợt 1 ghi chữ tự do ở phiếu; danh mục nhà cung cấp / khách hàng làm cùng Bán hàng.
7. **Tên và địa chỉ:** module `WAREHOUSE`, nhãn "Kho", subdomain `warehouse.bosskin.io.vn`.
8. **Người lập có được tự ghi sổ không:** đợt 1 cho phép; muốn bắt buộc tách người ngay thì thêm cài đặt.

## 10. Các bước làm (mỗi bước build + test xanh, vào `dev`, giao diện duyệt ảnh trước khi commit)

0. Tách `backend/app` + test-jar dùng chung (không đổi hành vi, kiểm bằng chạy thật như bước 1–2 của hệ sinh thái).
1. Module `warehouse`: migration V75, entity / repository, `StockMath` + test thuần.
2. Dịch vụ + API (hàng, kho, phiếu, ghi sổ, tồn, sổ kho) + `WarehouseFeatureModule` + quyền + nhật ký + test; chạy thật bằng API.
3. Ảnh minh hoạ giao diện → chủ dự án duyệt → `apps/warehouse` + l10n + trợ giúp + ảnh tư liệu.
4. Excel danh mục hàng / kho, tài liệu hệ thống sinh lại, CI workflow riêng cho app kho.
