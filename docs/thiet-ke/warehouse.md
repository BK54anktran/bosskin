# Module Kho (WAREHOUSE) — thiết kế đợt 1 (dự thảo 07/11/2026, chốt 23/11/2026, nhánh `warehouse-dev`)

Trạng thái: **đã chốt các câu hỏi ở mục 9 (chủ dự án, 23/11/2026), chưa làm nghiệp vụ**; bản này thêm so với dự thảo đầu: hai loại hàng (sản phẩm / vật tư), BOM một cấp (xuất sản phẩm = trừ vật tư theo công thức), phiếu tồn, phạm vi dữ liệu theo kho; **bỏ** phiếu sản xuất và phiếu điều chỉnh. Đã làm (07/11/2026, theo yêu cầu thử triển khai): bước 0 (`backend/app` lắp ráp jar), module `backend/warehouse` BẢN KHUNG (chỉ `WarehouseFeatureModule`: module `WAREHOUSE`, mặc định tắt, chưa có bảng / API / quyền) và app `apps/warehouse` BẢN KHUNG (đăng nhập dùng chung `LoginScreen` ở `bosskin_core` + một màn hình xác nhận đã đăng nhập, công ty chưa bật Kho → `ModuleNotActivated`). Nghiệp vụ kho (mục 2–5) chưa làm. Nằm trong hệ sinh thái nhiều app dùng chung tài khoản
(`docs/thiet-ke/he-sinh-thai.md`): module thứ hai sau Nhân sự, làm trước Bán hàng và Kế toán vì danh mục hàng + số tồn là nền chung.

## 1. Mục tiêu và phạm vi đợt 1

Công ty (xưởng, cửa hàng nhỏ) quản lý **vật tư / hàng hoá / thành phẩm** theo nhiều kho: biết mỗi kho đang còn bao nhiêu, nhập xuất lúc nào, ai làm.

Đợt 1 (bản tối thiểu để chạy hết chuỗi đăng nhập → quyền → API → màn hình):
- Danh mục hàng gồm **hai loại** (cột `kind`): **PRODUCT** (sản phẩm / thành phẩm / hàng bán) và **ITEM** (vật tư / nguyên liệu). Mã, tên, đơn vị, nhóm, mức tồn tối thiểu.
- **Định mức vật tư (BOM) một cấp**: sản phẩm = danh sách vật tư + số lượng cho 1 đơn vị sản phẩm.
- **Xuất sản phẩm có BOM = trừ vật tư theo công thức**: phiếu xuất sản phẩm A thì hệ thống tra BOM và trừ b, c, d; sản phẩm có BOM không có tồn riêng. Không có phiếu sản xuất riêng.
- Danh mục kho (nhiều kho / công ty).
- Phiếu **nhập**, **xuất**, **chuyển kho** (nháp → ghi sổ; ghi sổ rồi không sửa, chỉ huỷ bằng phiếu đảo) và phiếu **tồn** (đếm tồn thực tế, độc lập, không đổi sổ). Không có phiếu điều chỉnh; cách xử lý chênh lệch tồn để sau.
- Tồn kho theo kho × hàng (xem gộp theo hàng), thẻ kho theo hàng, cảnh báo dưới mức tối thiểu và đang âm; xuất vượt tồn được phép (tồn âm).
- Báo cáo **mức dùng thực tế** theo ngày / tháng / quý / năm từ các phiếu tồn, kèm cảnh báo.
- Giá vốn **bình quân gia quyền di động** (để Kế toán dùng sau).
- **Phạm vi dữ liệu theo kho**: mỗi người chỉ thấy / thao tác kho được gán (mục 3).
- App web riêng `apps/warehouse`, bật / tắt theo công ty bằng công tắc module `WAREHOUSE` (mặc định tắt).

Chưa làm (đợt 2+): lô / hạn dùng / số seri, quy đổi nhiều đơn vị tính, vị trí kệ / ô, xử lý chênh lệch tồn (điều chỉnh sổ theo số đếm), báo cáo Nhập – Xuất – Tồn theo sổ sách, đính kèm tệp vào phiếu, phân loại lý do phiếu, tách người lập / người ghi sổ bằng cài đặt, giá vốn FIFO, đặt hàng nhà cung cấp, BOM nhiều cấp (bán thành phẩm), liên kết sang Bán hàng / Sản xuất / Kế toán (chỉ để sẵn điểm nối, mục 7), Excel đầy đủ (đợt 1 chỉ danh mục hàng + kho), trợ giúp, APK (quy tắc 9: chỉ web).

## 2. Dữ liệu (migration `V107+`, do module `warehouse` mang theo — xem mục 6)

Migration đầu tiên của module là **V107** (số kế tiếp V106 của hệ thống).

Mọi bảng có `company_id` (để `CompanyPurgeService` xoá dữ liệu công ty được). Danh mục (hàng, kho, loại kho) và phiếu xoá mềm (`deleted`), mã duy nhất theo công ty dùng cột sinh `code_key` như baseline. Bảng con thay cả danh sách (mã phụ, BOM, gán kho) xoá cứng; sổ kho và bản chụp vật tư chỉ thêm. Mọi bảng có tiền tố `wh_` và chỉ khoá ngoại tới bảng lõi (`companies`, `users`) hoặc bảng `wh_`.

- `wh_items`: `id, company_id, code (không đổi, [A-Z0-9][A-Z0-9_.-]{0,29}), name, unit varchar(20) (chữ tự do, chưa quy đổi đơn vị), item_group varchar(60) NULL, kind PRODUCT | ITEM, min_stock decimal(18,3) NULL, purchase_price decimal(18,2) NULL (giá nhập mặc định, chỉ điền sẵn khi lập phiếu nhập, KHÔNG phải giá vốn), description varchar(255) NULL (mô tả ngắn), image_url varchar(255) NULL (ảnh qua `UploadController`, ghi sổ tệp), active, created_at, updated_at`. **Mọi trường dùng chung cho cả hai loại** (sản phẩm và vật tư ngang vai trò); chỉ khác ở chỗ sản phẩm có BOM. `code` là **mã nội bộ** của công ty; mã khác (nhà cung cấp, mã vạch) nằm ở `wh_item_codes`. Giá vốn không lưu ở đây mà ở `wh_stock_balances.avg_cost`. Kho không lưu giá bán: giá bán và bảng giá thuộc module Bán hàng. Excel danh mục hàng xuất đủ mọi cột này. Đã có phát sinh kho → không xoá, chỉ ngừng dùng; **đã có phát sinh hoặc BOM thì không đổi `kind`** (`error.warehouse.item_kind_locked`). `min_stock` không có nghĩa với sản phẩm có BOM (không có tồn riêng) nên bị bỏ qua.
- `wh_warehouse_types` (loại kho, **do công ty tự tạo**): `id, company_id, code (duy nhất theo công ty, cột sinh `code_key`), name, active`. Chỉ để phân nhóm hiển thị và lọc, **không đổi nghiệp vụ** (không quy tắc nào chạy theo loại). Không tạo sẵn loại nào khi lập công ty (không seed). Loại đã gán cho kho → không xoá, chỉ ngừng dùng.
- `wh_warehouses`: `id, company_id, code (duy nhất theo công ty, không đổi), name, address NULL, type_id NULL (→ wh_warehouse_types), note varchar(255) NULL (ghi chú), active`. Đã có phát sinh → không xoá.
- `wh_item_codes` (mã phụ, **một hàng nhiều mã**): `id, company_id, item_id, code_type SUPPLIER | BARCODE, code varchar(64), supplier varchar(120) NULL (tên nhà cung cấp, chữ tự do, chỉ với SUPPLIER; đợt 1 chưa có danh mục đối tác), note varchar(255) NULL`. Một mã chỉ trỏ tới MỘT hàng: unique `(company_id, code_type, supplier, code)` qua cột sinh (BARCODE bỏ qua `supplier`, nên mã vạch duy nhất cả công ty; mã nhà cung cấp trùng được giữa hai nhà cung cấp khác nhau). Không trùng với `code` nội bộ của hàng khác khi tìm (tra mã đi theo thứ tự: mã nội bộ → mã vạch → mã nhà cung cấp, nhiều kết quả thì hiện danh sách chọn). Áp cho cả PRODUCT lẫn ITEM. Xoá dòng là xoá cứng (danh sách con, thay cả danh sách như BOM).
- `wh_bom_lines` (BOM một cấp): `id, company_id, product_id (kind = PRODUCT), item_id (kind = ITEM), quantity decimal(18,3) > 0 (cho 1 đơn vị sản phẩm), note NULL`. Unique `(product_id, item_id)`. Một vật tư không xuất hiện hai lần trong BOM của cùng sản phẩm; thành phần chỉ là ITEM (không lồng sản phẩm vào sản phẩm). **Sản phẩm có BOM không có tồn riêng**: không nhập, không chuyển kho, không đếm tồn (lỗi `error.warehouse.bom_product_no_stock|mã`); muốn thêm BOM cho sản phẩm đang có tồn khác 0 thì bị chặn (`bom_has_stock|mã`). Sản phẩm không có BOM xuất như hàng thường (trừ chính nó). Sửa BOM không ảnh hưởng phiếu xuất đã ghi sổ (phiếu chụp lại dòng vật tư lúc ghi sổ, xem `wh_document_line_parts`).
- `wh_document_line_parts` (vật tư đã trừ của dòng xuất sản phẩm có BOM, **chụp lúc ghi sổ**): `id, document_id, line_id, item_id (vật tư), quantity decimal(18,3) (= BOM × số lượng dòng), unit_cost decimal(18,4)`. Mỗi dòng phiếu xuất sản phẩm có BOM sinh các dòng này và dòng `wh_stock_movements` tương ứng (sổ kho ghi theo vật tư, `line_id` trỏ về dòng phiếu). Phiếu đảo dùng đúng bản chụp này, không đọc lại BOM hiện tại.
- `wh_user_warehouses` (phạm vi theo kho): `company_id, user_id, warehouse_id`, khoá chính `(user_id, warehouse_id)`; chỉ khoá ngoại tới `users` và `wh_warehouses`.
- `wh_documents`: `id, company_id, doc_type RECEIPT | ISSUE | TRANSFER | COUNT, doc_no (tự đánh số theo công ty × loại × năm: PN-2026-0001, PX-…, PC-…, TK-… cho phiếu tồn), doc_date, warehouse_id, to_warehouse_id NULL (chỉ phiếu chuyển kho), status DRAFT | POSTED | CANCELLED, counterparty varchar(120) NULL (nhà cung cấp / người nhận — chữ tự do ở đợt 1, chưa có danh mục đối tác), reason varchar(255) NULL, reverses_id NULL (phiếu đảo trỏ về phiếu gốc), source_type varchar(30) NULL + source_id bigint NULL (phiếu sinh tự động từ module khác, mục 7; unique `(company_id, source_type, source_id)`), deleted, created_by, posted_by NULL, posted_at NULL`. Unique `(company_id, doc_no)`.
- `wh_document_lines`: `id, document_id, item_id, quantity decimal(18,3) > 0 (phiếu tồn COUNT: số đếm thực tế, cho phép 0; NULL = chưa nhập, chỉ khi còn nháp, mục 4b), sort_order int, book_quantity decimal(18,3) NULL (chỉ COUNT: tồn sổ sách chụp lúc chốt phiếu, chỉ để đối chiếu), unit_cost decimal(18,2) NULL (bắt buộc ở phiếu nhập, bỏ qua ở phiếu khác: giá vốn lấy từ tồn), note varchar(255) NULL`. Phiếu xuất: dòng có thể là sản phẩm có BOM; lúc ghi sổ hệ thống tách thành vật tư theo BOM × số lượng (xem `wh_document_line_parts`) và trừ kho cho TỪNG vật tư (vật tư nào thiếu thì tồn của vật tư đó thành số âm).
- `wh_stock_balances`: `company_id, warehouse_id, item_id, quantity decimal(18,3) (có thể âm), avg_cost decimal(18,4), cost_known tinyint (0 = chưa có giá vốn, xem mục giá vốn), updated_at`; khoá chính `(warehouse_id, item_id)`. Chỉ là bộ nhớ đệm của sổ, dựng lại được từ `wh_stock_movements`.
- `wh_stock_movements` (sổ kho, **chỉ thêm, không sửa / xoá**): `id, company_id, warehouse_id, item_id, document_id, line_id, part_id NULL (dòng chụp vật tư khi xuất sản phẩm có BOM), quantity_delta decimal(18,3), unit_cost decimal(18,4), balance_after decimal(18,3), moved_at, created_by`. Đây là nguồn sự thật; mọi báo cáo và phiếu đảo dựa vào đây.

**Nguyên tắc (chủ dự án, 23/11/2026): chỉ phiếu nhập / xuất / chuyển làm đổi số lượng thực tế trong sổ. Phiếu tồn là việc đếm, độc lập, không bao giờ làm đổi tồn.**

**Phiếu tồn `COUNT` (chốt 23/11/2026):** đếm tồn thực tế hằng ngày vì không phải lúc nào cũng có phiếu xuất. Phiếu chọn một kho + ngày + các hàng đã đếm (hàng không đếm thì bỏ qua). Chốt phiếu **KHÔNG tạo dòng sổ kho, KHÔNG đổi tồn sổ sách hay giá vốn**: chỉ lưu số đếm và `book_quantity` (tồn sổ sách lúc chốt). Cách sửa sổ theo số đếm để sau (chưa thiết kế). Mỗi (kho, ngày) chỉ có **một phiếu tồn còn hiệu lực** (`error.warehouse.count_exists|ngày`); đếm lại thì huỷ phiếu cũ rồi lập phiếu mới. Phiếu tồn đã chốt huỷ trực tiếp (CANCELLED), **không cần phiếu đảo** vì không có dòng sổ.

**Mức dùng thực tế và cảnh báo (tính từ các phiếu tồn):** với một hàng và hai lần đếm liên tiếp `C1` (ngày d1) và `C2` (ngày d2):
- `nhập thêm` = nhập kho + chuyển đến − chuyển đi (theo ngày phiếu, trong (d1, d2]);
- `dùng thực tế` = `C1 + nhập thêm − C2`;
- `đã ghi nhận` = tổng phiếu xuất trong khoảng đó (tính theo vật tư đã trừ, kể cả khi xuất sản phẩm có BOM);
- `chưa ghi nhận` = `dùng thực tế − đã ghi nhận`.
**Cảnh báo:** `dùng thực tế < 0` (tồn đếm tăng mà không có phiếu nhập), hoặc `chưa ghi nhận` vượt ngưỡng. Mức dùng theo ngày / tháng / quý / năm lấy lần đếm cuối cùng không muộn hơn đầu kỳ làm `C1` và lần đếm cuối cùng trong kỳ làm `C2`; kỳ chưa có số đếm hiển thị "chưa có số đếm", không đoán.

**Ngày phiếu (chốt 23/11/2026):** `doc_date` chọn được, mặc định hôm nay theo múi giờ công ty (`CompanyZone`), **không được là ngày tương lai** (`error.warehouse.doc_date_future`). Cho lùi ngày để nhập bù chứng từ giấy. Tồn và giá vốn luôn tính theo **thứ tự ghi sổ**, không tính lại quá khứ; `wh_stock_movements.moved_at` là thời điểm ghi sổ, `doc_date` chỉ là ngày chứng từ dùng để lọc / báo cáo. `reason` là **chữ tự do** ở mọi loại phiếu (chưa phân loại lý do). Đợt 1 **chưa đính kèm tệp** vào phiếu.

**Ghi sổ** (`POST /documents/{id}/post`) chạy trong MỘT giao dịch: khoá dòng `wh_stock_balances` theo thứ tự `(kho, hàng)` tăng dần (tránh khoá chéo), **không chặn khi thiếu tồn**: xuất vượt tồn vẫn ghi sổ bình thường và tồn thành **số âm** (chốt 23/11/2026; không có công tắc theo kho), ghi `wh_stock_movements`, cập nhật tồn + giá vốn, đổi trạng thái → POSTED. Hai người ghi sổ cùng lúc cho kết quả đúng như ghi lần lượt nhờ khoá dòng. Phiếu đã POSTED / CANCELLED không sửa được; **huỷ = tạo phiếu đảo** (loại giống phiếu gốc, số lượng ngược, `reverses_id`), phiếu gốc chuyển CANCELLED. Phiếu đảo được tạo và ghi sổ ngay trong cùng giao dịch, đánh số như phiếu thường, cũng không bị chặn vì thiếu tồn. Phiếu đảo của phiếu chuyển kho chuyển ngược chiều; phiếu đảo của phiếu nhập trừ tồn theo giá vốn bình quân **hiện tại** (không hoàn nguyên giá vốn quá khứ, nên trị giá có thể lệch nhẹ với giá nhập gốc).

**Giá vốn bình quân di động:** nhập `q` với giá `c` vào tồn `Q` giá vốn `A` → `A' = (Q·A + q·c) / (Q + q)` (làm tròn 4 số lẻ). Xuất lấy `A` hiện tại (không đổi `A`), kể cả khi tồn không đủ và thành số âm; hàng chưa từng nhập (chưa có `A`) lấy `purchase_price` của hàng, không có thì 0 và đánh dấu "chưa có giá vốn". **Nhập khi tồn đang ≤ 0** thì không bình quân với số âm: `A' = c` (giá nhập mới), phần tồn âm được bù bằng lượng nhập. Chuyển kho: xuất ở kho đi theo `A` kho đi, nhập ở kho đến theo cùng giá đó. Xuất sản phẩm có BOM: mỗi vật tư trừ theo `A` của chính nó, trị giá dòng xuất sản phẩm = tổng trị giá các vật tư đã trừ (chưa tính nhân công / chi phí chung). Số tiền hiển thị (đơn vị tiền theo công ty, `company_currency_utils`).

## 3. Quyền (nhóm `WAREHOUSE`)

| Mã | Việc | Cần |
|---|---|---|
| `WAREHOUSE_VIEW` | xem hàng, kho, phiếu, tồn, sổ kho | — |
| `WAREHOUSE_EDIT` | lập / sửa / xoá phiếu **nháp** | `WAREHOUSE_VIEW` |
| `WAREHOUSE_POST` | ghi sổ, huỷ phiếu (phiếu đảo) | `WAREHOUSE_VIEW` |
| `WAREHOUSE_MANAGE` | danh mục hàng + BOM + kho, gán người ↔ kho | `WAREHOUSE_VIEW` |
| `WAREHOUSE_COST_VIEW` | xem giá vốn và trị giá (tồn, sổ kho, phiếu) | `WAREHOUSE_VIEW` |
| `WAREHOUSE_ALL_WAREHOUSES` | thấy và thao tác mọi kho (không cần gán) | `WAREHOUSE_VIEW` |

Mặc định cấp cho vai trò Admin (migration V107 chèn quyền như V68; nhóm `WAREHOUSE` thêm nhãn ở `permissionModuleLabel`; `*_VIEW` tự thêm khi có quyền khác trong nhóm). Không cấp cho vai trò "Nhân viên". Người lập phiếu **được** tự ghi sổ nếu có cả `EDIT` và `POST` (muốn tách người thì không cấp `POST` cho người lập); cài đặt bắt buộc người khác ghi sổ là đợt 2.

**Phạm vi theo kho (làm ngay đợt 1):** người dùng chỉ thấy / lập phiếu / ghi sổ ở các kho có dòng trong `wh_user_warehouses`, trừ khi vai trò có `WAREHOUSE_ALL_WAREHOUSES` (mặc định chỉ Admin). **Mặc định từ chối**: chưa được gán kho nào = không thấy kho nào. Lọc ở service cho mọi truy vấn kho, tồn, sổ kho, phiếu; phiếu chuyển kho cần quyền ở cả hai kho. Tổng quan chỉ đếm trong phạm vi. Danh mục hàng và BOM dùng chung cả công ty (không theo kho).

Tính năng công ty (`FeatureModule` id `WAREHOUSE`, `defaultEnabled=false`): `WH_ITEMS` (hàng + BOM), `WH_STOCK` (cần `WH_ITEMS`; phiếu, tồn, sổ). Đường dẫn `/api/v1/warehouse/**` thuộc các tính năng này nên tắt module / tính năng → 403 `error.company.feature_disabled`. Bảng đường dẫn → tính năng: `/items/**` → `WH_ITEMS`; `/warehouses/**`, `/warehouse-types/**`, `/documents/**`, `/stock/**`, `/overview` → `WH_STOCK`; `apiPrefixes()` = `/api/v1/warehouse/**`, `permissionPrefixes()` = `WAREHOUSE_`. Không cần cột công tắc riêng trong `companies` (công tắc module V74 đã thay vai trò đó).

## 4. API (`/api/v1/warehouse`)

- `GET|POST /items`, `GET|PUT /items/{id}`, `PATCH /items/{id}/active` — danh mục hàng (đổi `kind` bị khoá khi đã có phát sinh) (`?kind=PRODUCT|ITEM&keyword&group&active&page&size`).
- `GET|PUT /items/{id}/codes` — mã phụ của hàng (PUT thay cả danh sách); `GET /items?keyword=` tìm cả mã nội bộ, tên và mã phụ; `GET /items/by-code?code=` tra một mã (dùng cho quét mã vạch / nhập theo mã nhà cung cấp).
- `GET|PUT /items/{id}/bom` — BOM của sản phẩm (chỉ `kind = PRODUCT`, ITEM gọi thì lỗi `bom_not_product`; PUT thay cả danh sách, danh sách rỗng = bỏ BOM).
- `GET /overview` — số liệu màn Tổng quan (số hàng, số kho, phiếu nháp, hàng dưới mức tối thiểu, hàng đang âm) trong phạm vi kho của người gọi.
- `GET|PUT /warehouses/{id}/members` — người được gán vào kho (cần `WAREHOUSE_MANAGE`).
- `GET|POST /warehouses` (`?typeId&keyword&active`), `PUT /warehouses/{id}`, `PATCH /warehouses/{id}/active`.
- `GET|POST /warehouse-types`, `PUT /warehouse-types/{id}`, `PATCH /warehouse-types/{id}/active` (cần `WAREHOUSE_MANAGE`).
- **Dòng hàng của phiếu (quy mô lớn, mục 6d):** `GET /documents/{id}/lines?page&size&keyword` (phân trang + tìm trong phiếu), `POST /documents/{id}/lines` (thêm một **lô** dòng, cộng dồn nếu hàng đã có), `PATCH /documents/{id}/lines/{lineId}`, `DELETE /documents/{id}/lines/{lineId}`, `DELETE /documents/{id}/lines` (xoá cả lô đã chọn, gửi danh sách id). Mỗi hàng chỉ một dòng trong một phiếu.
- **Tìm hàng:** `GET /items/search?q&kind&warehouseId&limit=20` — gợi ý theo mã nội bộ, mã vạch, mã nhà cung cấp, tên (không phân biệt hoa thường và dấu); có `warehouseId` thì kèm tồn hiện tại của kho đó. Quét mã vạch dùng `GET /items/by-code?code=`. Bảng chọn có bộ lọc dùng `GET /items` (nhóm, loại, ngừng dùng, `page`, `size`).
- `GET /documents?type=RECEIPT|ISSUE|TRANSFER|COUNT&status&warehouseId&from&to&keyword&page&size`, `POST /documents` (nháp), `GET|PUT|DELETE /documents/{id}` (phần đầu phiếu, chỉ nháp; **không** mang theo dòng hàng), `GET /documents/{id}/pdf-link` (chỉ phiếu đã ghi sổ), `POST /documents/{id}/post`, `POST /documents/{id}/cancel`.
- `GET /stock?warehouseId&itemId&keyword&kind&group&belowMin=true&negative=true&groupBy=warehouse|item&page&size` — tồn hiện tại. Mỗi dòng luôn có mã, tên, đơn vị, kho, số lượng; các trường mở rộng (`avgCost`, `value`, `minStock`, `status` = OK | BELOW_MIN | NEGATIVE, `group`, `kind`) trả về đủ nhưng **`avgCost` / `value` chỉ có khi người gọi có `WAREHOUSE_COST_VIEW`** (không có thì bỏ trường, không trả 0). `groupBy=item` gộp tồn mọi kho trong phạm vi người xem (số lượng cộng, trị giá cộng, giá vốn = trị giá ÷ số lượng).
- `GET /stock/ledger?itemId&warehouseId&from&to&page&size` — **thẻ kho** của MỘT hàng (`itemId` bắt buộc); `warehouseId` bỏ trống = mọi kho trong phạm vi người xem. Trả `opening` (tồn đầu kỳ = tồn sau phát sinh cuối cùng trước `from`), danh sách phát sinh theo thứ tự ghi sổ, `closing`. Mỗi dòng: ngày phiếu, số phiếu (kèm `documentId` để mở phiếu), loại phiếu, diễn giải (đối tác / lý do), kho, **nhập**, **xuất**, **tồn sau** (`balance_after`), người lập, người ghi sổ, giờ ghi sổ; đơn giá + trị giá chỉ có khi người gọi có `WAREHOUSE_COST_VIEW`. Chuyển kho hiện **hai dòng** khi xem tất cả kho (xuất ở kho đi, nhập ở kho đến) và một dòng khi lọc một kho. Xuất sản phẩm có BOM hiện ở thẻ của từng **vật tư** (thẻ của sản phẩm có BOM trống vì không có tồn riêng; dòng ghi rõ "xuất cho sản phẩm …"). **Thẻ kho chỉ có nhập / xuất / chuyển**: phiếu tồn (`COUNT`) không hiện vì không có dòng sổ. Chỉ đọc từ `wh_stock_movements`; sắp theo thời điểm ghi sổ, không theo ngày phiếu (nên phiếu lùi ngày nằm đúng chỗ đã ghi sổ).
- `GET /stock/usage?warehouseId&itemId&from&to&groupBy=day|month|quarter|year` — mức dùng thực tế theo kỳ (số đếm đầu / cuối, nhập thêm, dùng thực tế, đã ghi nhận, chưa ghi nhận); `GET /stock/count-warnings?warehouseId&from&to` — danh sách cảnh báo.
- **Excel đi qua khung chung `/api/v1/excel/**`** (các endpoint Excel riêng từng màn đã gỡ): module khai báo loại dữ liệu `wh_item` (kèm mã phụ + BOM) và `wh_warehouse` (kèm loại kho) bằng descriptor + `excelTypes()` của `WarehouseFeatureModule` (quyền xuất `WAREHOUSE_VIEW`, quyền nhập `WAREHOUSE_MANAGE`, `@Order` theo phụ thuộc: loại kho → kho → hàng → BOM), chuỗi `excel.*` trong bộ chuỗi riêng của module, thêm vào `_typeGroup` của màn Xuất / Nhập Excel và test vòng xuất → sửa → nhập; luồng xem trước bắt buộc. Cách nhập mã phụ (một cột hay một sheet riêng) chốt khi làm Excel.

Lỗi dạng khoá `error.warehouse.*` (có bản dịch vi + en ở `error_utils.dart`): `item_code_exists|mã`, `item_in_use`, `item_kind_locked`, `doc_not_draft`, `doc_empty`, `doc_date_future`, `count_exists|ngày`, `bom_product_no_stock|mã`, `bom_has_stock|mã`, `doc_not_posted`, `code_alias_exists|mã`, `supplier_required|mã`, `bom_not_product`, `bom_component_not_item`, `bom_duplicate|mã vật tư`, `warehouse_forbidden|mã kho`, `warehouse_code_exists|mã`, `warehouse_type_code_exists|mã`, `warehouse_type_in_use`, `same_warehouse`, `warehouse_in_use`, `cost_required|mã hàng`. Nhật ký: `WH_ITEM_*`, `WH_BOM_UPDATE`, `WH_CODES_UPDATE`, `WH_WAREHOUSE_*`, `WH_WAREHOUSE_TYPE_*`, `WH_MEMBER_UPDATE`, `WH_DOC_CREATE|UPDATE|DELETE|POST|CANCEL|PRINT` (kèm nhãn ở màn nhật ký + l10n).

## 4b. Mẫu phiếu (template) — tuỳ biến theo mô hình (chủ dự án chốt 23/11/2026)

Mỗi công ty tự tạo **mẫu phiếu** cho từng loại phiếu: danh sách hàng có sẵn và các trường riêng của mô hình kinh doanh (xưởng, cửa hàng, nhà thuốc…). Dùng nhiều nhất cho **phiếu tồn (đếm hằng ngày)**: mẫu "Đếm cuối ngày kho vật tư" có sẵn 40 mã theo đúng thứ tự trên kệ, người đếm chỉ nhập số lượng.

**Thành phần của mẫu** (đã chốt): (1) danh sách hàng có sẵn; (2) trường tuỳ chọn ở **đầu phiếu**; (3) trường tuỳ chọn trên **dòng hàng**. Mẫu **không** có giá trị mặc định cho đầu phiếu (kho, đối tác, lý do vẫn nhập tay). Áp cho **cả 4 loại phiếu** (nhập, xuất, chuyển, tồn); mỗi mẫu thuộc đúng một loại phiếu. Mẫu không bắt buộc: vẫn lập được phiếu trống như cũ.

**Dữ liệu** (trong migration V107, tiền tố `wh_`):
- `wh_voucher_templates`: `id, company_id, name, doc_type RECEIPT | ISSUE | TRANSFER | COUNT, description varchar(255) NULL, sort_order, active, deleted`.
- `wh_template_items` (hàng có sẵn): `template_id, item_id, sort_order`; duy nhất `(template_id, item_id)`; tối đa 5.000 hàng / mẫu. Không có số lượng mặc định (người dùng nhập).
- `wh_template_fields` (trường tuỳ chọn): `id, template_id, scope HEADER | LINE, code ([a-z0-9_]{1,30}, duy nhất trong mẫu), label varchar(60), label_en varchar(60) NULL (bỏ trống thì dùng `label`), field_type TEXT | NUMBER | DATE | SELECT | BOOLEAN, required, options (JSON, chỉ SELECT: danh sách giá trị + nhãn vi / en), min_value / max_value decimal NULL (chỉ NUMBER), show_in_print tinyint DEFAULT 1, filter_enabled tinyint DEFAULT 0 (chỉ trường đầu phiếu), sort_order`. Tối đa 20 trường đầu phiếu và 6 trường dòng / mẫu (để phiếu in vẫn vừa khổ giấy).
- **Phiếu chụp lại mẫu lúc lập:** `wh_documents` thêm `template_id NULL` (chỉ để tham chiếu) và `template_name varchar(120) NULL`; `wh_document_fields` (bản chụp định nghĩa trường: các cột như `wh_template_fields` + `document_id`); `wh_document_field_values`: `id, document_id, line_id NULL (trường đầu phiếu thì NULL), field_id (→ wh_document_fields), value_text varchar(255) NULL, value_number decimal(18,4) NULL, value_date date NULL, value_bool tinyint NULL` (SELECT lưu giá trị chọn ở `value_text`); duy nhất `(field_id, line_id)`; chỉ mục `(document_id, field_id)` và `(field_id, value_text)` để lọc.
- `wh_document_lines` thêm `sort_order int` (giữ thứ tự mẫu) và cho phép `quantity` **NULL = chưa nhập** (chỉ khi phiếu còn nháp).

**Quy tắc**
- **Sửa mẫu không đổi phiếu đã lập** (chốt): lập phiếu từ mẫu thì sao chép danh sách hàng thành dòng nháp (`quantity` để trống) và sao chép cấu trúc trường vào phiếu; sửa mẫu về sau chỉ ảnh hưởng phiếu mới; phiếu cũ xem / in / xuất đúng như lúc lập. Xoá mẫu là xoá mềm; mẫu `active = false` ẩn khỏi danh sách chọn.
- Dòng còn `quantity` trống khi **ghi sổ / chốt** bị **bỏ khỏi phiếu** (không coi là 0; báo số dòng bị bỏ). Với phiếu tồn, hàng chưa nhập thì coi là chưa đếm, khác với đếm bằng 0.
- Trường bắt buộc phải có giá trị mới ghi sổ (`error.warehouse.field_required|nhãn`); NUMBER trong min / max, SELECT thuộc `options`, DATE hợp lệ (`field_invalid|nhãn`). Trường tuỳ chọn **chỉ ghi nhận thông tin**, không ảnh hưởng tồn, giá vốn hay cảnh báo.
- Người lập thêm / bớt dòng ngoài danh sách mẫu được như phiếu thường (các cách nhập ở mục 6d vẫn dùng); trường dòng áp cho cả dòng thêm tay.
- **Hiển thị:** màn lập / xem phiếu; **phiếu in / PDF** (trường có `show_in_print`: đầu phiếu thành khối dưới tiêu đề, trường dòng thành cột thêm); **Excel xuất / nhập dòng** (trường dòng là cột thêm, đầu cột theo nhãn, đọc khớp mọi bản dịch; trường đầu phiếu xuất lặp từng dòng để tham khảo, khi nhập bỏ qua); **lọc danh sách phiếu** theo trường đầu phiếu có `filter_enabled` (cần chọn mẫu để lọc). Phiếu tồn có thêm chế độ **đếm nhanh**: dòng theo thứ tự mẫu, Enter nhảy sang dòng kế, bộ đếm "đã đếm 12 / 40", lọc "chưa đếm".
- **Quyền:** tạo / sửa / xoá / nhân bản mẫu cần `WAREHOUSE_MANAGE` (không thêm quyền mới); lập phiếu từ mẫu cần `WAREHOUSE_EDIT` như phiếu thường. Mẫu dùng chung cả công ty (hàng không theo kho); phạm vi kho vẫn áp khi lập phiếu.
- Không tạo sẵn mẫu nào khi lập công ty (không seed). Ví dụ minh hoạ: mẫu tồn "Đếm cuối ngày kho vật tư": đầu phiếu `ca_dem` (SELECT sáng / chiều / tối, bắt buộc), `nguoi_giam_sat` (TEXT); dòng `tinh_trang` (SELECT tốt / hư / hết hạn), `vi_tri_ke` (TEXT). Mẫu xuất "Xuất xưởng": đầu phiếu `bien_so_xe` (TEXT).

**API** (`/api/v1/warehouse`, thuộc tính năng `WH_STOCK`): `GET|POST /voucher-templates` (`?docType&active&keyword`), `GET|PUT /voucher-templates/{id}` (thông tin + danh sách trường), `PATCH /voucher-templates/{id}/active`, `POST /voucher-templates/{id}/clone`, `DELETE /voucher-templates/{id}`; hàng của mẫu: `GET /voucher-templates/{id}/items?page&size`, `POST` (thêm theo lô), `DELETE` (theo danh sách id), `PUT /voucher-templates/{id}/items/order` (sắp lại thứ tự); lập phiếu từ mẫu: `POST /documents` kèm `templateId`; giá trị trường: `PUT /documents/{id}/fields` (đầu phiếu) và `PATCH /documents/{id}/lines/{lineId}` kèm `fields`; lọc phiếu: `GET /documents?templateId&fieldCode&fieldValue` (khoảng `fieldFrom` / `fieldTo` cho số, ngày). Excel: loại `wh_template_item` (tên mẫu, mã hàng, thứ tự) qua khung chung để nạp hàng nghìn mã vào mẫu. Khoá lỗi mới: `template_not_found`, `template_doc_type_mismatch`, `template_field_code_exists|mã`, `template_too_many_fields`, `field_required|nhãn`, `field_invalid|nhãn`. Nhật ký: `WH_TEMPLATE_CREATE|UPDATE|DELETE|CLONE`.

**Giao diện:** mục **Mẫu phiếu** trong menu Kho (danh sách mẫu; màn sửa mẫu có ba tab: Thông tin, Hàng (dùng ô tìm hàng + bảng chọn của mục 6d, sắp xếp được), Trường (khai báo trường đầu phiếu và trường dòng)); ở màn lập phiếu có ô **Chọn mẫu** theo loại phiếu.

## 5. Giao diện (app web `apps/warehouse`)

Đăng nhập riêng nhưng cùng tài khoản / công ty (đã chốt 07/11/2026); công ty chưa bật module → màn `ModuleNotActivated` (đã có ở `bosskin_core`). Menu hiện theo tính năng + quyền như app Nhân sự.

**Màu chủ đạo của app Kho là xanh lá** (chủ dự án chốt 23/11/2026; app Nhân sự giữ xanh dương): nút chính, tab và mục menu đang chọn, ô tìm đang focus, avatar dùng `#059669`, chữ / viền nhấn `#047857`, nền mục menu đang chọn `#E7F6EF`. Màu trạng thái giữ nguyên ý nghĩa (xanh nhạt = đã ghi sổ / bình thường, vàng = dưới mức / cần chú ý, đỏ = âm / lỗi, xám = nháp). Hiện `AppTheme.primary` ở gói lõi là hằng số xanh dương dùng chung, nên bước làm giao diện phải cho **mỗi app đặt màu chính của mình** (tham số của `AppTheme` / `AppTheme.compact()`, app Nhân sự giữ mặc định) mà không đổi code nhân sự; màn hình không viết cứng màu (quy tắc `AppTheme.*`). Ảnh phác giao diện đã duyệt (desktop + điện thoại) lưu ở `docs/hinh-anh/2026-11-23-warehouse-phac-thao-ui/` (13 màn × 2 cỡ, ảnh minh hoạ HTML chưa phải app thật). Màn hình đợt 1:
1. **Tổng quan**: số mặt hàng, số kho, phiếu nháp chờ ghi sổ, danh sách hàng dưới mức tối thiểu và danh sách hàng **đang âm** (trong phạm vi kho của người xem).
2. **Hàng hoá**: hai tab Sản phẩm / Vật tư (cùng bảng, lọc `kind`), bảng + tìm kiếm + hộp thêm / sửa, ngừng dùng; hộp hàng có phần **Mã khác** (bảng dòng: loại, mã, nhà cung cấp, ghi chú); hộp sản phẩm có phần **Định mức vật tư** (bảng dòng vật tư + số lượng).
3. **Kho**: danh sách (cột loại, lọc theo loại) + hộp thêm / sửa (mã, tên, địa chỉ, loại, ghi chú) + chọn người được gán kho; mục quản lý **Loại kho** (thêm / sửa / ngừng dùng) mở từ chính màn này.
4. **Phiếu** (**màn hình đầy đủ, không phải hộp thoại**, chốt 23/11/2026 vì một phiếu có thể hàng trăm đến hàng nghìn dòng: phần đầu phiếu (loại, kho, ngày, đối tác, lý do) cố định phía trên; dưới là **bảng dòng hàng cuộn ảo** có phân trang ở server, tổng số dòng / tổng số lượng ở chân bảng; thanh công cụ nhập dòng gồm 4 cách: ô **tìm hàng** (gõ mã hoặc tên, chọn từ gợi ý, Tab sang số lượng, Enter thêm dòng và quay lại ô tìm), ô **quét mã vạch** (máy quét giả lập bàn phím hoặc camera điện thoại, mỗi lần quét thêm / cộng một dòng), nút **Chọn từ danh sách** (bảng chọn có tìm kiếm + lọc nhóm / loại, tick nhiều hàng, phân trang ở server) và nút **Dán / Nhập Excel** (dán nhiều dòng từ bảng tính hoặc nhập file, luôn qua bước xem trước báo mã không thấy, mã trùng nghĩa, số lượng sai); mọi thay đổi dòng lưu ngay vào phiếu nháp theo lô nên đóng trình duyệt không mất việc; có nút **In phiếu** khi đã ghi sổ — dựng bằng khung `PrintPage`, giấy công ty không logo BossKin, chân trang `print.poweredBy`, không chứa ngày giờ in, PDF qua `.../pdf-link` + `PrintCacheService`, kiểm quyền và phạm vi kho TRƯỚC khi xin link): bảng lọc theo loại / trạng thái / kho / ngày; màn lập phiếu theo loại (nhập / xuất / chuyển / tồn; ở phiếu xuất, dòng sản phẩm có BOM mở rộng được để xem vật tư sẽ bị trừ; hàng sẽ âm tồn được đánh dấu ngay trên dòng); nút Ghi sổ, Huỷ.
5. **Tồn kho** (chốt 23/11/2026): mặc định 5 cột **mã, tên, đơn vị, kho, số lượng**, mỗi dòng kho × hàng, có nút chuyển sang xem **gộp theo hàng** (dòng tổng mọi kho trong phạm vi người xem). Cột thêm bật bằng **bộ chọn cột** (giá vốn, trị giá, mức tối thiểu + tình trạng, nhóm hàng, loại hàng; lựa chọn lưu theo từng máy, không lưu ở backend) hoặc xem trong **chi tiết** khi bấm vào dòng (chi tiết cũng mở **thẻ kho**). Giá vốn và trị giá chỉ hiện cho người có `WAREHOUSE_COST_VIEW`. Lọc: dưới mức tối thiểu, đang âm, loại, nhóm; số âm tô màu cảnh báo.
5b. **Thẻ kho** (mở từ chi tiết của dòng tồn): chọn hàng (bắt buộc), kho hoặc tất cả kho, khoảng ngày; bảng các cột ngày phiếu, số phiếu (bấm mở phiếu), loại, diễn giải, nhập, xuất, tồn sau, đơn giá + trị giá (chỉ người có `WAREHOUSE_COST_VIEW`), người lập / ghi sổ, giờ ghi sổ; đầu bảng dòng tồn đầu kỳ, cuối bảng dòng tồn cuối kỳ.
6. **Mức dùng thực tế** (trong màn Tồn kho hoặc tab riêng): chọn kho + khoảng ngày + nhóm theo ngày / tháng / quý / năm; bảng số đếm đầu, nhập thêm, dùng thực tế, đã ghi nhận, chưa ghi nhận; dòng cảnh báo tô trạng thái bằng `StatusBadge`. Hộp lập phiếu loại "Phiếu tồn" chỉ có cột hàng + số đếm (hiện sẵn tồn sổ sách để đối chiếu).
Dùng lại widget của lõi (`AppDropdown`, `SearchTextField`, `PaginationBar`, `StatusBadge`, `EmptyState`, `EditableRowsGrid`…), l10n: chuỗi riêng của Kho trong `.arb` của chính app (`apps/warehouse/l10n.yaml`, `lib/l10n/app_vi|en.arb`), chuỗi dùng chung ở gói lõi; mã lỗi `error.warehouse.*` đăng ký bảng dịch vi / en vào `error_utils` của gói lõi (`check_error_keys.py`). Ảnh minh hoạ gửi chủ dự án duyệt TRƯỚC khi commit (quy tắc 7), cả 1280×800 và 390×844.

## 6. Cấu trúc code

- **Module Maven `backend/warehouse`** (phụ thuộc `bosskin-core`; `WarehouseFeatureModule` đã có, id `WAREHOUSE`, tính năng + đường dẫn + quyền; đăng ký ở `META-INF/services/com.bosskin.core.FeatureModule`). Không import `hrm`, `hrm` không import `warehouse`. **Tổ chức mã theo mẫu `backend/hrm`: xem mục 6b.**
- **Bước 0 đã xong (07/11/2026):** `backend/app` chỉ lắp ráp, hiện đóng gói MỘT jar `bosskin-1.0.0.jar` (phụ thuộc `core` + `hrm` + `warehouse`; **sẽ bỏ `warehouse` khỏi jar này khi Kho thành backend riêng, mục 6c**); `hrm` phát hành test-jar (`IntegrationTest`, `Fixture`, `Api`) để `warehouse` viết integration test (mẫu: `backend/warehouse/pom.xml`, `WarehouseModuleGateTest`). Module `warehouse` hiện chỉ có `WarehouseFeatureModule` (bản khung). Module khai báo `apiPrefixes()` / `permissionPrefixes()` để bị chặn khi công ty chưa bật; chuỗi riêng qua `messageBundles()` (`messages-warehouse`) và `excelBundles()`, khoá có tiền tố `warehouse.*`.
- **Migration:** Flyway quét `classpath:db/migration` trên mọi jar nên `warehouse` mang `V107__warehouse_*.sql` của riêng nó; số phiên bản vẫn là MỘT dãy chung (kiểm bằng `tools/ci/check_migrations.py`; V107 là số kế tiếp trên cả `dev`, `release`, `main`). Migration nằm ở `backend/warehouse/src/main/resources/db/migration/`; `out-of-order` bật nên chọn từng commit giữa các nhánh vẫn khởi động được nếu migration chỉ THÊM. Hệ quả: triển khai thiếu jar `warehouse` sau khi DB đã chạy V107 sẽ lỗi "migration đã áp dụng nhưng không tìm thấy" → luôn triển khai mọi module cùng một jar. Sửa `tools/docs/gen_he_thong.py` quét thêm thư mục migration / controller của module mới, `check_features.py` đọc `WarehouseFeatureModule`.
- **Frontend:** `apps/warehouse` (pubspec riêng, path dependency `../../packages/bosskin_core`), workflow CI riêng lọc `paths`, gói web + project Vibe Host + subdomain (đề xuất `warehouse.bosskin.io.vn`) tách ở giai đoạn 5.

## 6b. Mẫu tổ chức source và quy tắc áp dụng (lấy `hrm` làm mẫu, 23/11/2026)

Kho đi theo đúng khuôn của `hrm`. Vì Kho chạy thành backend **riêng, jar riêng (`core` + `warehouse`, không có `hrm`)** nên không phải tránh trùng tên với `hrm` (xem mục 6c); chỉ cần không trùng tên lớp của `core` (kiểm bằng `git grep` lúc đặt tên lớp mới).

**Backend `backend/warehouse/src/main/java/com/bosskin/`** (tầng trước, nhóm sau, như `hrm`):
```
warehouse/WarehouseFeatureModule.java      # (đã có) khai báo module, như hrm/HrmFeatureModule
warehouse/WarehouseXxx....java             # điểm mở rộng của lõi nếu cần (mục 7), như hrm/Hrm*Directory
core/                                      # hàm thuần dùng nội bộ module, test không cần Spring (StockMath, BomExpander…)
controller/<nhóm>/  entity/<nhóm>/  dto/<nhóm>/  repository/<nhóm>/  service/<nhóm>/
service/descriptor/                        # descriptor Excel chung, như hrm
```
Nhóm của Kho: `item` (hàng, mã phụ, BOM), `warehouse` (kho, loại kho, gán người ↔ kho), `voucher` (phiếu + dòng + bản chụp vật tư), `stock` (tồn, sổ kho, thẻ kho, mức dùng thực tế, tổng quan). Lớp mới đặt đúng nhóm ở **mọi tầng**; thực thể dùng chung nhiều nhóm nằm ở nhóm sở hữu nó; member dùng giữa package phải `public`.

**Quy ước tên gốc (chủ dự án, 23/11/2026): trong source, mọi tên đều dùng `warehouse`** (thư mục, tệp, package, lớp, bảng `wh_`, khoá `warehouse.*` / `error.warehouse.*`, mã `WAREHOUSE_*`, biến, workflow, tên database `bosskin_warehouse`, slug thư mục ảnh tư liệu). Chữ "Kho" chỉ dùng cho **chữ hiển thị với người dùng** (nhãn menu, màn hình, trợ giúp, tên app trong manifest) và lời văn trong tài liệu.

**Đặt tên (đúng quy tắc đặt tên Backend của dự án, như `hrm`, **không** tiền tố `Wh` ở lớp Java; tiền tố `wh_` chỉ ở tên bảng):**
| Loại | Tên | Ví dụ |
|---|---|---|
| Entity | PascalCase, bảng `wh_*` | `Item` → `wh_items`, `StockMovement` → `wh_stock_movements` |
| DTO | `…DTO`, lớp trong: `Response` / `Upsert` / `PatchRequest` | `ItemDTO.Upsert` |
| Service / Controller / Repository | `…Service` / `…Controller` / `…Repository` | `VoucherPostingService` |
| Descriptor Excel | `…Descriptor` (`@Order` theo phụ thuộc) | `ItemDescriptor` |
Tên lớp không được trùng lớp của `core` (đã có `Company`, `Department`, `Role`, `User`…): trùng thì đổi tên. Constant `UPPER_SNAKE_CASE`, cột `lower_snake_case`, khoá lỗi `error.warehouse.<lý do>`, nhật ký `WH_*`, quyền `WAREHOUSE_*`, tính năng `WH_*`, chuỗi `warehouse.*`.

**Endpoint:** REST chuẩn của dự án (`GET list`, `GET {id}`, `POST`, `PUT`, `PATCH`, `DELETE`, hành động `POST {id}/post|cancel`), tất cả dưới `/api/v1/warehouse/**`. Controller chỉ kiểm quyền chức năng rồi gọi service; **lọc theo phạm vi kho và quyền nằm trong service**, không ở controller. Service quá ~900 dòng thì tách theo trách nhiệm (ghi sổ / đọc / Excel / in), lớp con gọi lớp gốc chứ không ngược lại; không tách phần nhập Excel bắt lỗi từng dòng sang bean khác nếu gọi hàm `@Transactional` của bean gốc.

**Tài nguyên và test:** migration `backend/warehouse/src/main/resources/db/migration/V{n}__warehouse_*.sql` (chỉ thêm, không sửa file cũ); chuỗi `messages-warehouse_vi|en.properties`, `excel-warehouse…`; test thuần cùng package với lớp được test (`core/` + `service/<nhóm>`), test tích hợp trong `src/test/java/com/bosskin/it/<nhóm>/` kế thừa `support/IntegrationTest` + `Fixture` của test-jar `hrm`, mỗi test tự tạo công ty riêng.

**Frontend `apps/warehouse/lib/`** (như `apps/hrm/lib`): `core/` (hàm riêng của kho), `data/{models,repositories,services}`, `l10n/` (`app_vi|en.arb` của app, `l10n.yaml`), `presentation/{screens,widgets}`, `main.dart`. Màn hình theo thư mục: `screens/dashboard`, `screens/items`, `screens/warehouses`, `screens/vouchers`, `screens/stock`. Tên file `snake_case` đủ hậu tố (`*_screen.dart`, `*_dialog.dart`, `*_tab.dart`, `*_repository.dart`), widget private `_PascalCase`, repository có `getAll / getById / create / update / delete`, controller nhập `_xCtrl`. Màn quá ~1.000 dòng thì tách `part` file `<màn>_<chủ đề>.dart`. Widget dùng chung nhiều app → `packages/bosskin_core`; gói lõi không import ngược `apps/`.

**Quy tắc bắt buộc mang sang từ `hrm` (không đặc thù nhân sự):**
- Mọi API kiểm quyền (`VIEW` là tiền đề của mọi quyền khác); backend chỉ trả **khoá lỗi**, FE dịch vi + en; không chuỗi tiếng Việt cứng trong `.dart`, mọi chuỗi qua l10n cả hai file `.arb`.
- Đổi schema ⇒ migration mới + entity + DTO + tài liệu; sinh lại `docs/he-thong/{api,csdl,quyen}.md` bằng `tools/docs/gen_he_thong.py`; đổi giao diện / luồng ⇒ cập nhật trợ giúp `help/src` (vi + en) và chụp lại ảnh; tài liệu, design, code, database đi cùng một đợt (quy tắc 2).
- Bảng clean schema (đổi tên cột phải bỏ cột cũ), soft delete có `AND deleted = false`, không `LocalDate.now()` trần (dùng `CompanyZone` / bean `Clock`), việc nền an toàn khi chạy nhiều bản API, file ghi sổ qua `DocumentStorageService` / `UploadController`, thông báo người dùng qua `PushService.notifyUser`.
- Excel: xuất đủ để nhập lại, xem trước bắt buộc, đọc theo tên cột header khớp mọi bản dịch, nhập lại file vừa xuất là "không đổi" (test `ExcelRoundTripTest`-kiểu cho loại mới).
- Phiếu in dựng bằng `PrintPage`, PDF qua `pdf-link`, không có thông tin đổi theo lần in.
- Giao diện: dùng lại widget chung (`AppDropdown`, `SearchTextField`, `PaginationBar`, `StatusBadge`, `EmptyState`, `FormColumn`, `SpacedCard`…), khoảng cách form ≥ 12 / thẻ 16, nút và cỡ chữ do theme quyết định, không màu cứng (`AppTheme.*`), cuộn / responsive ở 390 px và desktop; ảnh chụp 1280×800 + 390×844 gửi duyệt TRƯỚC khi commit; `Navigator.pop(ctx, …)` trong dialog.
- CI chặn: `check_core_purity.py` (lõi không nhắc kho / nhân sự), `check_form_spacing.py`, `check_card_spacing.py`, `check_ui_rules.py`, `check_vi_literals.py`, `check_error_keys.py`, `check_features.py`, `check_migrations.py`, `check_db_defaults.py`.
- Làm trên `warehouse-dev`; lên `dev` → `release` → `main` chọn từng commit (quy tắc 1b, 1c); chỉ web, không APK (quy tắc 9).

## 6c. Triển khai: backend riêng, database chung (chủ dự án chốt 23/11/2026)

Kho chạy thành **backend riêng trên server riêng** (project Vibe Host riêng), nhưng **cùng trỏ vào MỘT database** của hệ thống. Code lõi dùng lại như thư viện (không copy). Đây thay quyết định "một jar" của 07/11 cho riêng Kho; app Nhân sự giữ nguyên.

**Mô hình (chủ dự án chốt 23/11/2026): `hrm` và `warehouse` là hai module độc lập, phần chung là `core`.**
```
        core   (tài khoản, công ty, vai trò, quyền, phiên, Excel chung, tệp, thông báo, in phiếu…)
       ↗    ↖
    hrm      warehouse        (mỗi module một backend, một jar, một app web; không biết nhau)
```
Phụ thuộc chỉ đi một chiều: `hrm → core`, `warehouse → core`; **không** `hrm ↔ warehouse`. Hai chỗ repo hôm nay CHƯA đạt mô hình này, ghi ở việc 1 và 2 bên dưới.

- **Jar:** `backend/warehouse` **tự chạy được như `backend/hrm`** (chủ dự án chốt 23/11/2026): có `WarehouseApplication` (main class, quét `com.bosskin.*`), `application.yml` / `application-prod.yml`, migration, chuỗi và tài nguyên riêng ngay trong module, và đóng gói (`spring-boot-maven-plugin` repackage) thành `bosskin-warehouse.jar` phụ thuộc `core`. Không thêm module lắp ráp riêng. `backend/app` bỏ phụ thuộc `warehouse` (jar nhân sự không còn mã Kho). Nâng bản lõi thì dựng lại cả hai jar.
- **Chung giữa các backend:** bảng `users`, `companies`, vai trò, quyền, phiên (tài khoản / công ty / phân quyền dùng chung); khoá ký JWT (token đăng nhập ở backend nào cũng dùng được ở backend kia), thông tin DB, S3, mail. Quyền `WAREHOUSE_*` nằm trong bảng `permissions` chung.
- **Riêng:** bảng `wh_*` và migration của chúng; chuỗi, Excel, in phiếu của Kho; việc nền của Kho.

**Việc phải làm trước khi viết nghiệp vụ Kho (bước 0b):**
1. **Lõi chạy được khi không có `hrm`:** hiện `AccountDirectory`, `DepartmentMembers`, `DepartmentExtension` (và các điểm mở rộng khác) là bean bắt buộc do `hrm` cài. Thêm bản mặc định rỗng trong lõi (`@ConditionalOnMissingBean`), `hrm` ghi đè như cũ. Kiểm bằng khởi động `backend/warehouse` thật.
2. **Flyway:** migration lõi và nhân sự nằm trong jar `hrm` (một chuỗi `flyway_schema_history`), nên backend Kho **không được** chạy chuỗi đó. Kho dùng **bảng lịch sử riêng** (`flyway_schema_history_warehouse`, chỉ chạy migration `wh_*`), `baseline-on-migrate` cho DB đã có dữ liệu; backend `hrm` vẫn chạy chuỗi cũ và không thấy migration của Kho (không có trong jar của nó) nên không báo lỗi thiếu. Số `V{n}` của Kho vẫn lấy từ dãy chung (V107…) để `check_migrations.py` không đổi. **Thứ tự triển khai:** migration lõi / nhân sự chạy trước (backend `hrm` lên trước), sau đó mới tới backend Kho; migration lõi chỉ THÊM để backend Kho bản cũ không vỡ. `ddl-auto: validate` của Kho chỉ kiểm bảng nó map, không đụng bảng nhân sự.
3. **Bật / tắt module cho công ty (chốt 23/11/2026): mỗi backend tự đăng ký module của mình vào DB.** Màn công ty và màn system admin nằm ở backend `hrm` và `hrm` không biết `warehouse`, nên danh mục module không đọc từ jar nữa mà từ **bảng chung của `core`** (`registered_modules`: mã module, nhãn vi / en, danh sách tính năng, tiền tố quyền, tiền tố API; do migration của `core`/lõi tạo, nằm cạnh chuỗi lõi). Khi khởi động, mỗi backend ghi / cập nhật dòng của module nó mang (`FeatureModule` đã có sẵn dữ liệu này) bằng thao tác idempotent. Màn công ty liệt kê module từ bảng đó; công tắc bật / tắt theo công ty vẫn là cột / bảng hiện có (công tắc module V74). Backend nào nhận request thì tự chặn module chưa bật bằng `FeatureRouteInterceptor` từ `FeatureModule` của chính nó. Khoá hợp đồng: id module và mã quyền là chuỗi, không nhập jar của nhau. Cần sửa `core` (đọc danh mục từ DB thay vì ServiceLoader cho màn quản trị) — làm ở bước 0b, kèm test.
4. **Việc nền / dọn dữ liệu:** các `@Scheduled` của lõi chạy ở cả hai backend; đã an toàn nhờ chiếm lượt (`JobClaimService`, `UPDATE … WHERE … IS NULL`). **Xoá dữ liệu công ty** (`CompanyPurgeService`) đọc đồ thị khoá ngoại của DB nên phải dọn được bảng `wh_*` kể cả khi chạy ở backend `hrm` (có `company_id` hoặc khoá ngoại tới bảng thuộc công ty): kiểm bằng test.
5. **CI / triển khai:** workflow dựng jar Kho, Dockerfile + project Vibe Host + biến môi trường cho backend Kho, `apps/warehouse` trỏ `API_HOST` về backend Kho; sinh lại tài liệu hệ thống quét thêm `backend/warehouse` (đã có).

**Nhánh và database khi làm / chạy thử (chủ dự án chốt 23/11/2026):**
- Toàn bộ việc Kho (thiết kế, code, migration, tài liệu, CI) làm và đẩy **chỉ trên nhánh `warehouse-dev`**. Không gộp vào `dev` / `release` / `main`, không cherry-pick, không triển khai, cho tới khi chủ dự án nói rõ (khi đó theo quy tắc 1b, 1c).
- Chạy local dùng **database mới tên `bosskin_warehouse`** (utf8mb4), **không** đụng database đang dùng (`bosskin`). Backend nào cũng đặt `DB_URL=jdbc:mysql://localhost:3306/bosskin_warehouse?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true` (cùng `DB_USERNAME` / `DB_PASSWORD` của máy). DB mới trống nên chạy theo thứ tự: backend `hrm` một lần (Flyway tạo bảng lõi + nhân sự, tạo system admin từ `BOOTSTRAP_SYSADMIN_*`), sau đó backend Kho (chỉ chạy migration `wh_*`). Tạo công ty mẫu và tài khoản như `tools/mobile-audit`. Không `reset-db`, không DROP / TRUNCATE trên DB nào; dọn `bosskin_warehouse` cũng phải hỏi chủ dự án (quy tắc 3).
- Phiên cloud: `tools/mobile-audit/run.sh` dựng MySQL riêng nên không chạm DB nào của chủ dự án; vẫn đặt tên DB riêng cho Kho để tách dữ liệu thử.

**Hệ quả với module khác:** Bán hàng / Kế toán gọi Kho **qua HTTP** (backend Kho) hoặc đọc dữ liệu qua giao diện đã thoả thuận, không gọi trong cùng tiến trình nữa; xem mục 7.

## 6d. Quy mô lớn: hàng nghìn mã, phiếu nhiều dòng (chốt 23/11/2026)

Quy mô tuỳ từng công ty, nên thiết kế cho **hàng nghìn mã hàng và phiếu hàng nghìn dòng**; không có bước nào được tải cả danh mục hoặc cả phiếu về máy.

- **Mọi danh sách phân trang ở server** (hàng, tồn, phiếu, dòng của phiếu, thẻ kho, mức dùng, cảnh báo); bảng dòng hàng của phiếu cuộn ảo; tìm kiếm có `debounce` và huỷ yêu cầu cũ; không `GET` trả quá `size` tối đa (mặc định 50, tối đa 200).
- **Tìm hàng nhanh, không phân biệt dấu:** thêm cột chuẩn hoá `search_text` (chữ thường, bỏ dấu, ghép mã + tên) vào `wh_items` và `wh_item_codes`, có chỉ mục; tìm theo tiền tố mã đi bằng chỉ mục `(company_id, code)`. Gợi ý chỉ trả tối đa 20 dòng.
- **Chỉ mục bắt buộc** (migration V107): `wh_items (company_id, code_key)`, `wh_item_codes (company_id, code_type, code)`, `wh_stock_balances (company_id, item_id)` ngoài khoá chính `(warehouse_id, item_id)`, `wh_document_lines (document_id, item_id)` duy nhất, `wh_documents (company_id, doc_type, doc_date)` và `(company_id, status)`, `wh_stock_movements (company_id, item_id, warehouse_id, id)` và `(document_id)`.
- **Phiếu nhiều dòng:** tối đa **5.000 dòng / phiếu** (hằng cấu hình `warehouse.voucher.max-lines`, vượt thì báo `error.warehouse.doc_too_many_lines|n` và gợi ý tách phiếu); dòng lưu theo lô (tối đa 500 dòng / lần gọi); mỗi hàng một dòng, thêm lại thì cộng dồn.
- **Ghi sổ phiếu lớn trong MỘT giao dịch:** sắp dòng theo `(kho, hàng)`, khoá dòng tồn bằng `SELECT … FOR UPDATE` theo từng nhóm 500 hàng, ghi sổ kho bằng chèn hàng loạt (JDBC batch), tách BOM trước khi khoá. Mục tiêu phiếu 5.000 dòng ghi sổ trong vài giây trên MySQL thường; đo bằng test dữ liệu lớn (mục 8).
- **Excel và dán:** nhập dòng hàng (loại `wh_voucher_line`: số phiếu nháp, mã hàng, số lượng, giá nhập, ghi chú) qua khung Excel chung, xem trước phân trang, báo từng dòng lỗi; dán là cách nhập nhanh vào chính bước xem trước đó. Nhập danh mục hàng hàng chục nghìn dòng đã có luồng xem trước + nhập của khung chung.
- **Chọn hàng nhiều nơi dùng một widget** (ô tìm hàng + bảng chọn có lọc) đặt ở `apps/warehouse/lib/presentation/widgets`, dùng cho phiếu, BOM, thẻ kho, mã phụ.

## 7. Điểm nối với module khác (chưa làm đợt 1, chỉ chừa chỗ)

- **Bán hàng / báo cáo bán hàng (chốt hướng 23/11/2026):** số bán không tự trừ kho; mỗi báo cáo bán hàng (theo ngày hoặc theo đơn) **sinh một phiếu xuất** (`ISSUE`) cho kho để trừ tồn. Phiếu xuất từ bán hàng mang `source_type` + `source_id` (cột `wh_documents.source_type varchar(30) NULL, source_id bigint NULL`, unique `(company_id, source_type, source_id)` để sinh lại không tạo trùng; phiếu tay để trống). Chi tiết (nháp hay ghi sổ luôn) chốt khi làm Bán hàng. Vì Kho là backend riêng, Bán hàng gọi qua **HTTP** tới API Kho (`/api/v1/warehouse/**`, token của người dùng hoặc khoá dịch vụ), bọc sau interface `StockGateway` (`issue`, `availability`; giữ chỗ `reserve` chưa có) để đổi cách gọi sau này không đụng nghiệp vụ bán hàng; không phụ thuộc jar kho.
- **Kế toán:** đọc giá trị tồn / giá vốn xuất qua `StockValuationProvider` (hoặc bút toán tự sinh từ sự kiện ghi sổ) — thiết kế khi làm Kế toán.
- **Lương theo sản phẩm (nhân sự):** `piece_products` hiện là danh mục riêng; sau này có thể gắn tuỳ chọn `piece_products.item_id → wh_items` để liên kết sản lượng với hàng trong kho. Đợt 1 không đụng.
- **Danh mục dùng chung:** đợt 1 để `wh_items` (cả sản phẩm lẫn vật tư) trong module kho. Khi Bán hàng cần dùng chung hàng hoá thì chuyển bảng lên lõi (`items`) bằng một migration đổi tên, không đổi API — **còn mở**, chốt khi bắt đầu Bán hàng (đề xuất cân nhắc đặt ở lõi từ đầu).

## 8. Kiểm thử và nghiệm thu

- Test thuần (không Docker): `StockMath` (bình quân di động, chuyển kho), tách dòng xuất sản phẩm thành vật tư theo BOM, quy tắc phiếu (nháp / ghi sổ / đảo).
- Test tích hợp (CI): ghi sổ đồng thời hai phiếu xuất cùng hàng cho tồn đúng như ghi lần lượt (kể cả khi thành số âm); ghi sổ lỗi giữa chừng không để lại một nửa; phiếu đảo trả đúng tồn + giá vốn; quyền (`VIEW` không lập được, `EDIT` không ghi sổ được); phạm vi kho (người chưa được gán không thấy kho / tồn / phiếu; chuyển kho thiếu quyền một kho bị chặn); xuất sản phẩm có BOM trừ đúng từng vật tư, vật tư thiếu thì tồn thành số âm, phiếu vẫn ghi sổ; phiếu đảo trả đúng bản chụp dù BOM đã đổi; nhập / chuyển / đếm sản phẩm có BOM bị chặn; module tắt → 403; công ty khác không thấy dữ liệu.
- Test tích hợp cần Docker (Testcontainers) nên chạy ở CI, và workflow Backend tests chỉ chạy khi commit `main` có chữ `[test]` hoặc chạy tay (hạn mức Actions): gom nhiều thay đổi kho vào một lần đẩy; ở máy chạy `mvn test` trước khi đẩy `main`.
- Test dữ liệu lớn (CI): 5.000 mặt hàng + phiếu 5.000 dòng — tìm gợi ý < 300 ms, lưu lô 500 dòng, ghi sổ phiếu 5.000 dòng trong ngưỡng thời gian đặt trước, hai phiếu lớn ghi sổ đồng thời không khoá chết; phiếu 5.001 dòng bị từ chối.
- Chạy thật trên `tools/mobile-audit` (công ty mẫu): bật module, nhập tồn đầu bằng phiếu nhập, xuất (kể cả sản phẩm có BOM), chuyển, phiếu tồn, huỷ; ảnh app thật desktop + điện thoại.

## 9. Quyết định đã chốt (chủ dự án, 23/11/2026)

| # | Vấn đề | Chốt |
|---|---|---|
| 1 | Hai loại hàng (products / items) | Một bảng `wh_items`, cột `kind` = PRODUCT / ITEM |
| 2 | Định mức vật tư (BOM) | Có ngay đợt 1, **một cấp** |
| 3 | Xuất sản phẩm có BOM | Trừ vật tư theo công thức, sản phẩm có BOM không có tồn riêng; **bỏ phiếu sản xuất** |
| 3b | Phiếu điều chỉnh, cách xử lý chênh lệch tồn | **Bỏ**; xử lý chênh lệch để sau, chưa thiết kế |
| 4 | Tồn âm | **Cho phép xuất vượt tồn**, tồn hiển thị số âm, có cảnh báo; không có công tắc theo kho |
| 5 | Giá vốn | Bình quân gia quyền di động (FIFO để sau) |
| 6 | Số lượng, đơn vị | 3 số lẻ, đơn vị chữ tự do, chưa quy đổi |
| 7 | Người lập tự ghi sổ | Được nếu có cả `EDIT` + `POST`; tách người là việc cấp quyền |
| 8 | Phạm vi theo kho | Làm ngay đợt 1; chưa gán kho = không thấy kho nào; cờ `WAREHOUSE_ALL_WAREHOUSES` cho Admin / kế toán |
| 9 | Đối tác trên phiếu và nhà cung cấp của mã phụ | Chữ tự do |
| 9b | Mã của hàng | Một mã nội bộ `code` + nhiều mã phụ (`wh_item_codes`: mã nhà cung cấp, mã vạch) |
| 10 | Lô / hạn dùng / seri | Đợt 2 |
| 11 | Tên, địa chỉ | Module `WAREHOUSE`, nhãn "Kho", `warehouse.bosskin.io.vn` |
| 12 | Trường của hàng | Cả hai loại dùng chung: mã nội bộ, tên, đơn vị, nhóm, mức tối thiểu, giá nhập mặc định, mô tả ngắn, ảnh; **không có giá bán** (thuộc Bán hàng) |
| 13 | Kho | Mã, tên, địa chỉ, loại kho (**công ty tự tạo**), ghi chú |
| 14 | Phiếu | Nhập / xuất / chuyển / tồn; ngày phiếu chọn được, không quá hôm nay; lý do chữ tự do; huỷ bằng phiếu đảo; **có in phiếu**; đính kèm tệp để đợt 2 |
| 15 | Phiếu tồn (đếm) | Độc lập, không đổi sổ; báo cáo mức dùng thực tế + cảnh báo |
| 16 | Báo cáo bán hàng | Sinh một phiếu xuất cho kho để trừ tồn (`source_type` / `source_id`) |
| 17 | Màn Tồn kho | 5 cột mặc định, bộ chọn cột, xem gộp theo hàng; giá vốn / trị giá chỉ người có `WAREHOUSE_COST_VIEW` |
| 18 | Thẻ kho | Một hàng, một kho hoặc tất cả kho; chỉ nhập / xuất / chuyển |
| 21 | Mẫu phiếu | Mỗi công ty tự tạo mẫu cho cả 4 loại phiếu: danh sách hàng có sẵn + trường tuỳ chọn đầu phiếu và trên dòng (chữ, số, ngày, chọn một, có / không); hiện trên màn hình, phiếu in, Excel, lọc danh sách; sửa mẫu không đổi phiếu đã lập; quyền `WAREHOUSE_MANAGE` |
| 20 | Quy mô và nhập liệu | Thiết kế cho hàng nghìn mã và phiếu tới 5.000 dòng; phiếu là màn hình đầy đủ; nhập dòng bằng 4 cách (tìm gõ mã, quét mã vạch, chọn từ danh sách có lọc, dán / Excel); danh sách phân trang ở server |
| 19 | Triển khai | **Backend Kho riêng (`backend/warehouse` tự chạy được như `hrm`, jar `core` + `warehouse`, server riêng), database chung**; tiền tố bảng `wh_` giữ, tiền tố lớp Java `Wh` bỏ |

Còn mở: ngưỡng cảnh báo "chưa ghi nhận" của phiếu tồn (cố định cho công ty hay theo từng hàng); danh mục hàng đặt ở lõi hay module kho (mục 7); cách nhập Excel cho mã phụ; trị giá xuất sản phẩm có BOM mới chỉ gồm vật tư, chưa tính nhân công / chi phí chung.

## 10. Các bước làm (mỗi bước build + test xanh, vào `dev`, giao diện duyệt ảnh trước khi commit)

0. ~~Tách `backend/app` + test-jar dùng chung~~ — đã xong (07/11/2026).
0b. Backend Kho riêng (mục 6c): lõi chạy không cần `hrm`, `backend/warehouse` tự chạy được (main class + cấu hình + đóng gói jar), Flyway riêng, module tự đăng ký vào DB (`registered_modules`), CI + Dockerfile; kiểm bằng khởi động thật và đăng nhập bằng tài khoản có sẵn.
1. Module `warehouse`: migration V107, entity / repository (hàng, mã phụ, BOM, loại kho, kho, gán kho, phiếu + dòng + bản chụp vật tư, tồn, sổ kho), `StockMath` + test thuần.
2. Dịch vụ + API (hàng, BOM, kho + gán người, phiếu nhập / xuất / chuyển / tồn, ghi sổ, tồn, sổ kho, lọc theo phạm vi kho) + `WarehouseFeatureModule` + quyền + nhật ký + test; chạy thật bằng API.
2b. Mẫu phiếu (bảng, API, màn hình Mẫu phiếu, đếm nhanh, trường tuỳ chọn trên phiếu in / Excel / lọc).
3. In phiếu (`PrintPage` + `pdf-link`) cho phiếu đã ghi sổ.
3b. Mức dùng thực tế + cảnh báo (`/stock/usage`, `/stock/count-warnings`).
3c. `AppTheme` cho phép mỗi app đặt màu chính (Kho: xanh lá), kiểm app Nhân sự không đổi hình.
3d. Ảnh minh hoạ giao diện → chủ dự án duyệt → `apps/warehouse` + l10n + trợ giúp + ảnh tư liệu.
4. Excel danh mục hàng / kho, tài liệu hệ thống sinh lại, CI workflow riêng cho app kho.

## 11. Ghi chú thực hiện (24/11/2026) — chỗ làm khác bản thiết kế

- **Danh mục module không lưu ở bảng `registered_modules`** (mục 6c.3): thay vào đó có jar nhỏ `backend/warehouse-contract` chỉ chứa `WarehouseFeatureModule` + chuỗi chữ / Excel của module; `backend/app` (assembly nhân sự) và `backend/warehouse` cùng phụ thuộc jar này nên màn công ty của nhân sự thấy module Kho mà `hrm` không nhập code Kho. Lý do: ít đổi lõi, giữ ServiceLoader hiện có.
- **Flyway:** chuỗi lõi + nhân sự nằm ở jar nhân sự và phải chạy trước một lần trên CSDL dùng chung; Kho dùng bảng lịch sử riêng `flyway_schema_history_warehouse` (baseline 0, `out-of-order`). Migration Kho: `V107__warehouse.sql` (17 bảng `wh_*`, 6 quyền). Số `V{n}` vẫn duy nhất toàn hệ thống.
- **Lõi chạy một mình:** `CoreDefaultsConfig` đăng ký bean mặc định (không làm gì) cho `AccountDirectory`, `DepartmentMembers`, `DepartmentExtension`, `CompanyNoticeContent` khi không có nhân sự.
- **Mức dùng thực tế (`GET /stock/usage`)** có thêm `groupBy=count` (so cặp hai lần đếm liên tiếp) cho cảnh báo.
- **API Excel:** loại `wh_item`, `wh_warehouse` (nhập + xuất), `wh_template_item` (nhập + xuất), `wh_voucher_line` (chỉ xuất, theo kho người xuất được thấy, giá vốn chỉ khi có quyền). In phiếu PDF: `GET /documents/{id}/pdf-link` (khung `PrintPage`, nhật ký `WH_DOC_PRINT`).
- **Chạy nhanh:** `tools/warehouse/run.sh up` (Linux / cloud) hoặc `dev\warehouse.cmd` (Windows) — DB `bosskin_warehouse`, backend nhân sự :8080 (chỉ để migrate lõi + tạo công ty), backend Kho :8081, app web :3100, công ty mẫu `WHDEMO` (`admin@whdemo.local` / `WhDemo2026x`) và dữ liệu mẫu (`seed.py`).
- **Triển khai:** `backend/Dockerfile.warehouse` + jar `bosskin-warehouse-api.jar` ở release `api-latest` (workflow `api-jar.yml`); web `apps/warehouse/Dockerfile` + `warehouse-build.yml`. Chưa tạo project Vibe Host cho Kho (chờ chủ dự án duyệt, theo quy tắc triển khai).

## 12. Giá vốn tạm của phần xuất vượt tồn và điều chỉnh khi nhập bù (25/11/2026, V109)

**Nguyên tắc nền:** sổ kho ghi theo THỨ TỰ GHI SỔ (`moved_at` = lúc ghi sổ, không theo `doc_date`), nên phiếu lùi ngày KHÔNG làm đổi giá vốn các dòng sau và không cần "tính lại" (repost) như ERPNext. Chỗ sai duy nhất còn lại là xuất vượt tồn / hàng chưa từng nhập: giá xuất là giá **tạm** (giá bình quân cũ, hoặc giá nhập mặc định của hàng, hoặc 0) và khi nhập bù về giá thật khác thì chênh lệch không được ghi nhận.

**Cách làm (không sửa sổ kho, không đổi tồn / giá bình quân):**
- `wh_provisional_layers`: mỗi dòng xuất có phần vượt tồn `pq = số xuất − max(tồn, 0)` tạo một lớp (số lượng còn `qty_rem` + giá tạm). Bất biến: Σ `qty_rem` ≤ max(0, −tồn).
- Nhập có **giá thật** (phiếu nhập; chuyển kho từ nguồn có giá đã biết) dùng các lớp cũ → mới và sinh `wh_cost_adjustments` loại `SETTLE`: `(giá thật − giá tạm) × số lượng`. Kế toán (sau này) đọc bảng này để hạch toán lại giá vốn hàng bán.
- Không tất toán: kiểm kê, chuyển kho từ nguồn cũng là giá tạm, phiếu đảo (chỉ dùng lại lớp của chính phiếu gốc, không sinh điều chỉnh).
- Huỷ phiếu xuất đã tất toán: nhập lại theo **giá hiệu lực** (giá tạm + điều chỉnh đã tất toán ÷ số lượng) để giá trị tồn khôi phục đúng, và ghi `REVERSAL` đảo tổng điều chỉnh của dòng đó. Huỷ phiếu nhập đã tất toán: không khôi phục lớp; phiếu xuất đảo tự tạo lớp mới ở giá hiện tại, lần nhập bù sau tất toán tiếp — tổng điều chỉnh của cả chuỗi vẫn đúng.
- Thuần tính toán ở `core/ProvisionalCost` (test `ProvisionalCostTest`); nối vào `VoucherPostingService.persist` cùng giao dịch và cùng khoá dòng tồn.

**API:** `GET /api/v1/warehouse/stock/cost-adjustments?warehouseId&itemId&from&to&page&size` (cần `WAREHOUSE_COST_VIEW`, theo phạm vi kho); thẻ kho thêm `provisionalQty` ở dòng xuất có giá tạm (chỉ khi xem được giá vốn). Giao diện chưa hiển thị (cần duyệt ảnh).

**Giới hạn đã biết:** tồn âm có từ trước V109 không có lớp nên không được tất toán; nhập bù bằng kiểm kê không tất toán; chưa có màn hình hiển thị điều chỉnh.

## 13. Báo cáo Nhập – Xuất – Tồn theo kỳ (25/11/2026, V110)

- **Dữ liệu:** `wh_stock_movements.avg_cost_after` (giá vốn bình quân sau dòng sổ; giá trị tồn sau dòng = `balance_after × avg_cost_after`). Dòng cũ được tính lại ngay trong migration bằng CTE đệ quy phát lại sổ theo id của từng (kho, hàng) đúng quy tắc `StockMath`; đã đối chiếu 100% với `wh_stock_balances` (0 lệch).
- **API:** `GET /api/v1/warehouse/stock/report?from&to&warehouseId&itemId&keyword&kind&group&groupBy=warehouse|item&page&size` → các dòng + `totals` (cộng toàn bộ kết quả lọc, không chỉ trang). Mỗi dòng: tồn đầu, nhập, xuất, tồn cuối (số lượng) và giá trị tương ứng — giá trị chỉ có khi có `WAREHOUSE_COST_VIEW`. Chỉ trả dòng có phát sinh hoặc có tồn đầu / cuối. Theo phạm vi kho của người xem; ngày ngược → `error.warehouse.report_range_invalid`.
- **Quy tắc:** tồn đầu = tồn sau dòng sổ cuối trước kỳ; tồn cuối = tồn sau dòng sổ cuối tới hết kỳ; nhập / xuất tính theo dòng sổ (số lượng × đơn giá dòng). Gộp theo hàng trên mọi kho thì chuyển kho nội bộ KHÔNG tính vào nhập / xuất (kho đi và kho đến cùng trong báo cáo); người chỉ thấy một phần kho hoặc đang lọc một kho thì chuyển kho vẫn tính là nhập / xuất thật. Giá trị đầu + nhập − xuất có thể lệch giá trị cuối một khoản nhỏ do làm tròn giá bình quân và điều chỉnh giá vốn tạm (mục 12).
- **Chưa làm:** màn hình báo cáo (cần ảnh duyệt), xuất Excel, in theo mẫu kế toán.

## 14. Điều chỉnh chênh lệch tồn từ phiếu tồn (25/11/2026, V111)

Không thêm loại phiếu: chênh lệch thừa → phiếu **nhập** nháp, thiếu → phiếu **xuất** nháp, liên kết với phiếu tồn qua `wh_count_adjustments` (không dùng `source_type/source_id` vì cặp đó duy nhất). **Bước xác nhận = ghi sổ phiếu nháp**: người dùng xem lại, sửa (nhập đơn giá cho hàng thừa chưa có giá vốn) rồi ghi sổ; ghi sổ / huỷ / in / phạm vi kho dùng nguyên cơ chế phiếu thường, huỷ phiếu điều chỉnh = phiếu đảo như mọi phiếu.

- `GET /documents/{countId}/adjust-preview` (quyền xem): từng hàng đếm với số đếm, tồn lúc đếm, **tồn sổ sách hiện tại**, chênh lệch = đếm − hiện tại, `alreadyAdjusted`, giá vốn + trị giá (chỉ khi xem được giá vốn).
- `POST /documents/{countId}/adjust` (quyền sửa) body `{itemIds?}`: sinh phiếu nhập nháp (hàng thừa, đơn giá gợi ý = giá vốn hiện tại hoặc giá nhập mặc định, thiếu thì để trống) và phiếu xuất nháp (hàng thiếu); trả `{receipt, issue, skipped}`. Bỏ qua hàng không chênh lệch hoặc đã có phiếu điều chỉnh còn hiệu lực (phiếu đã huỷ / đã xoá không tính, nên huỷ rồi điều chỉnh lại được).
- Chỉ phiếu tồn đã ghi sổ; chênh lệch theo tồn HIỆN TẠI nên sau khi ghi sổ hai phiếu tồn khớp số đếm. Mã lỗi mới `error.warehouse.not_a_count`.
- **Chưa làm:** nút / màn hình (cần ảnh duyệt), điều chỉnh theo kiểm kê định kỳ có người duyệt khác người đếm.

## 15. Kiểm thử phạm vi kho và ẩn giá vốn (25/11/2026)

`tools/warehouse/smoke_scope.py` (chạy trên hai backend đang chạy) tạo vai trò chỉ có `WAREHOUSE_VIEW/EDIT/POST` + người dùng thật qua API nhân sự, gán một kho và kiểm: tồn / thẻ kho / danh sách phiếu / báo cáo chỉ thấy kho được gán; lọc / xem / lập / chuyển tới / huỷ / điều chỉnh ở kho khác → 403 `warehouse_forbidden`; thiếu `WAREHOUSE_COST_VIEW` thì tồn, thẻ kho, báo cáo không trả giá vốn / trị giá và `cost-adjustments` → 403; tài khoản chưa gán kho nào không thấy gì và không lập được phiếu. Test tích hợp tương ứng trong CI vẫn cần viết (cần Docker).

## 16. Giao diện cho mục 12–14 (25/11/2026)

- **Màn "Nhập – Xuất – Tồn"** (`/report`, `screens/stock/report_screen.dart`, menu sau "Tồn kho"): chọn kỳ, kho, "Gộp theo hàng", tìm hàng; dòng tổng cộng toàn bộ kết quả lọc; cột giá trị chỉ hiện khi có `WAREHOUSE_COST_VIEW`; phân trang.
- **Phiếu tồn đã ghi sổ** có nút "Điều chỉnh chênh lệch" (cần quyền sửa) → hộp thoại xem số đếm / tồn sổ sách / chênh lệch (hàng đã điều chỉnh hiện nhãn thay số) → "Tạo phiếu điều chỉnh" mở phiếu nháp vừa tạo để xem lại và ghi sổ.
- **Thẻ kho:** dòng xuất có giá tạm hiện nhãn "Giá tạm" cạnh đơn giá (chỉ khi xem được giá vốn).
- **Màn "Điều chỉnh giá vốn"** (`/cost-adjustments`, chỉ người có `WAREHOUSE_COST_VIEW`): danh sách điều chỉnh khi nhập bù (lọc kho, ngày), liên kết sang phiếu xuất và phiếu nhập bù, dòng đảo khi huỷ phiếu xuất đã tất toán.
- Chưa làm: trợ giúp người dùng cho Kho (chưa có bộ trợ giúp riêng của app Kho).

## 17. Đo hiệu năng ở quy mô thiết kế (25/11/2026)

`tools/warehouse/perf.py [N]` (máy cloud, MySQL cục bộ, ~8.000 mã hàng và ~80.000 dòng sổ trong DB đo): với phiếu **5.000 dòng** — thêm dòng 0,8–1,1 s, **ghi sổ 2,9 s (nhập) / 3,2 s (xuất)**, huỷ bằng phiếu đảo 3,4 s; danh sách tồn trang 50 ≈ 46 ms, thẻ kho một hàng ≈ 17 ms, báo cáo Nhập–Xuất–Tồn theo kho ≈ 225 ms và gộp theo hàng toàn công ty ≈ 284 ms; tổng tồn sau huỷ khớp (500.000 = 5.000 × 100). Đạt mục tiêu "hàng nghìn mã, phiếu tới 5.000 dòng". Chưa đo khi có nhiều người ghi sổ đồng thời và khi sổ lên hàng triệu dòng (báo cáo quét cả sổ trước kỳ theo từng (kho, hàng); nếu chậm thì thêm bảng tồn đầu kỳ theo tháng).

## 18. Ghi sổ đồng thời và lỗi khoá chết đã sửa (25/11/2026)

`tools/warehouse/smoke_concurrency.py` ghi sổ song song bằng nhiều luồng (24 phiếu xuất / nhập trên một hàng; 20 phiếu xuất nhiều mặt hàng thứ tự dòng ngẫu nhiên) và kiểm: không lỗi, tồn = tổng biến động, chuỗi `balance_after` nối tiếp đúng.

**Lỗi tìm ra:** lần chạy đầu cho 2–3 / 24 phiếu HTTP 500 `Deadlock found when trying to get lock`. Nguyên nhân: bước đảm bảo có dòng tồn dùng `INSERT IGNORE`, với dòng đã có nó lấy khoá CHIA SẺ, rồi `SELECT … FOR UPDATE` xin khoá độc quyền — hai phiếu cùng hàng giữ khoá chia sẻ cùng lúc thì chết nhau. Sửa: `INSERT … ON DUPLICATE KEY UPDATE company_id = company_id` (lấy khoá độc quyền ngay, theo thứ tự (kho, hàng) tăng dần). Sau sửa 10 lượt chạy liên tiếp: 0 khoá chết. Quy tắc cho code Kho sau này: không dùng `INSERT IGNORE` trên dòng sẽ bị `FOR UPDATE` trong cùng giao dịch.

**Lỗi thứ hai (cùng đợt, nghiêm trọng hơn):** ghi sổ hoặc huỷ CÙNG MỘT phiếu từ nhiều luồng bị thực hiện nhiều lần (tồn lệch, nhiều dòng sổ trùng). Nguyên nhân: sau khi khoá, trạng thái phiếu được đọc lại bằng `findById` của JPA, trả bản đã nạp từ trước khoá (cache cấp 1) nên luồng đến sau vẫn thấy DRAFT. Sửa: `lock()` trả trạng thái từ chính truy vấn `SELECT … FOR UPDATE` (đọc khoá = bản mới nhất đã commit) và chỉ dùng giá trị đó để kiểm; lớp giá tạm cũng đọc `FOR UPDATE`; điều chỉnh chênh lệch khoá phiếu tồn trước khi đọc bất cứ thứ gì (REPEATABLE READ: đọc thường sau khoá mới thấy dữ liệu người đến trước vừa commit). Quy tắc cho code Kho: trong giao dịch có khoá, mọi kiểm tra điều kiện dựa trên dữ liệu có thể đổi phải đọc bằng truy vấn khoá, không dựa vào entity đã nạp.
**Giới hạn còn lại:** thêm / sửa dòng của phiếu nháp không khoá phiếu nên đúng lúc phiếu đang ghi sổ có thể lọt thêm dòng; huỷ phiếu xuất đúng lúc một phiếu nhập đang tất toán giá tạm của nó có thể dùng tổng điều chỉnh cũ (hiếm; nên tuần tự hoá bằng khoá dòng tồn nếu gặp).

## 19. Xuất Excel báo cáo Nhập – Xuất – Tồn (25/11/2026)

Loại `wh_stock_report` (chỉ xuất, qua khung Excel chung `/api/v1/excel/export`): `StockReportDescriptor` lấy dữ liệu bằng `StockReportService.exportAll` — ĐÚNG hàm của màn hình, nên quyền, phạm vi kho và cách tính giống hệt (tối đa 50.000 dòng). Bộ lọc: kỳ báo cáo (mặc định tháng hiện tại) và cách gộp (theo kho × hàng / gộp theo hàng, gộp thì không tính chuyển kho nội bộ). Cột giá trị để trống nếu người xuất không có `WAREHOUSE_COST_VIEW`. Khoá chữ ở `excel-warehouse-stock_vi/en.properties` (jar `warehouse-contract`). Cần thêm quyền chung `EXCEL_EXPORT` như mọi loại Excel. Nhập lại file này: khung Excel bỏ qua sheet chỉ-xuất. Kiểm: `tools/warehouse/smoke_report_excel.py`.

## 20. Thông báo khi hàng xuống dưới mức tối thiểu (25/11/2026)

`StockAlertService` (gọi trong giao dịch ghi sổ): khi một (kho, hàng) đang ≥ `min_stock` và sau lần ghi sổ < `min_stock` thì gửi thông báo đẩy loại `STOCK_LOW` cho tài khoản còn hoạt động có `WAREHOUSE_VIEW` + `WAREHOUSE_MANAGE` và thấy kho đó. Chỉ báo lúc VƯỢT ngưỡng (đã dưới mức mà xuất tiếp thì không báo lại; nhập lên trên mức rồi xuống lại thì báo lại); hàng không đặt mức tối thiểu và sản phẩm có định mức bị bỏ qua. Nhiều hàng cùng một lần ghi sổ ở cùng kho gộp thành một thông báo. Người nhận và nội dung dựng trong giao dịch, việc đẩy chạy SAU commit trong giao dịch MỚI (`REQUIRES_NEW` — ghi hộp thư trong `afterCommit` mà dùng lại giao dịch cũ thì không được commit) và lỗi gửi không bao giờ làm hỏng ghi sổ. Qua `PushService.notifyUser` (cửa duy nhất). Chữ ở `messages-warehouse_vi/en` (`warehouse.push.low.*`). Loại `STOCK_LOW` CHƯA khai ở `notificationCategories()` nên người dùng chưa tắt được (app Kho chưa có màn cài đặt thông báo; app Nhân sự liệt kê loại cố định) — làm khi có màn cài đặt thông báo chung. Kiểm: `smoke_stock_alert.py`; test `WarehouseMessagesTest` bảo đảm chuỗi của module nạp được (bộ chuỗi trùng tên giữa hai jar sẽ che nhau — đã gặp tệp cũ sót trong `target/classes`, dựng sạch thì hết).

## 21. Test tích hợp của Kho (25/11/2026)

`backend/warehouse/src/test/java/com/bosskin/warehouse/`: nền `WhIntegrationTest` (nền nhân sự `BosskinApplication` + module Kho cùng classpath, MySQL 8 thật qua Testcontainers, công ty riêng đã bật module Kho; `WarehouseApplication` cùng gói nên cùng bị quét → `spring.main.allow-bean-definition-overriding=true` chỉ trong test) và các lớp `*Test` (surefire chỉ nhận tên `*Test`):

- `WarehouseModuleGateTest` — chặn theo module (403 khi tắt, qua cổng khi bật). Bản cũ **hỏng** (hai lớp `@SpringBootConfiguration`, mong 404 trong khi API Kho đã có) → đã sửa.
- `PostingConcurrencyTest` — ghi sổ cùng một phiếu / huỷ cùng một phiếu từ 6 luồng, 16 phiếu song song trên một hàng (chuỗi số dư nối tiếp), phiếu nhiều hàng thứ tự ngẫu nhiên. Đã kiểm độ nhạy: hoàn lại bản sửa "đọc trạng thái bằng truy vấn khoá" thì `samePostOnce` đỏ.
- `CostAndAdjustmentTest` — giá vốn tạm + tất toán, huỷ phiếu xuất đã tất toán, chuyển kho tất toán, điều chỉnh chênh lệch tồn, báo cáo Nhập–Xuất–Tồn.
- `WarehouseMessagesTest` — chuỗi riêng của module nạp được (không trả lại chính khoá).

Chạy: `cd backend && mvn -o -pl warehouse -am test` (cần Docker; phiên cloud: `dockerd &` rồi dùng được, image `mysql:8.0`). Chạy trên MySQL trống cũng là phép thử cài mới: toàn bộ chuỗi V1–V111 áp dụng sạch. `WarehouseScopeTest` — phạm vi kho + ẩn giá vốn với tài khoản không phải admin (tồn, thẻ kho, phiếu, báo cáo, điều chỉnh; người chưa gán kho không thấy gì). Cùng nội dung với `smoke_scope.py`.

## 22. Mẫu phiếu in và sổ kho theo chế độ kế toán — kết quả tra cứu (25/11/2026, CHƯA kiểm chứng văn bản gốc)

Nguồn: bài của KPMG, Forvis Mazars, LuatVietnam, Thư viện Pháp luật, MISA AMIS, Kế toán Lê Ánh / Thiên Ưng (không có bản PDF gốc của Bộ Tài chính trong kết quả tra). Đối chiếu bản gốc trước khi áp dụng.

- **Hiệu lực:** Thông tư 99/2025/TT-BTC (ban hành 27/10/2025) thay Thông tư 200/2014 (cùng 75/2015, 53/2016), hiệu lực từ **01/01/2026**, áp dụng cho năm tài chính bắt đầu từ ngày đó. Mẫu phiếu nhập kho 01-VT và phiếu xuất kho 02-VT nay nằm ở Phụ lục I của TT 99; thẻ kho **S12-DN**, sổ chi tiết vật liệu / dụng cụ / sản phẩm / hàng hoá **S10-DN**, bảng tổng hợp chi tiết **S11-DN** ở Phụ lục III (tổng S11-DN phải bằng cộng các S10-DN). 03-VT là biên bản kiểm nghiệm, không phải thẻ kho.
- **Doanh nghiệp được tự thiết kế biểu mẫu** (theo trích Điều 12 khoản 2 ở một nguồn thứ cấp; nếu không thiết kế thì dùng mẫu phụ lục) → không bắt buộc ép bố cục phiếu của Kho đúng 01-VT / 02-VT. Cần xác nhận lại với kế toán của khách.
- **Đối chiếu với Kho hiện tại:** thẻ kho (`/stock/ledger`) tương ứng S12-DN (một hàng, một kho hoặc mọi kho); báo cáo Nhập–Xuất–Tồn (mục 13) tương ứng S11-DN; mỗi thẻ kho một hàng cùng quy cách ở một kho — khớp nguyên tắc nêu trong nguồn.
- **Khoảng trống so với 01-VT / 02-VT (theo các nguồn thứ cấp, chưa chắc là bắt buộc):** người giao / người nhận hàng, số chứng từ gốc kèm theo, cột "Theo chứng từ" so với "Thực nhập" (Kho chỉ có một số lượng), chỗ ký người lập / thủ kho / kế toán trưởng (phiếu in hiện có chỗ ký), số liên.
- **Việc làm tiếp khi có xác nhận:** (1) thêm trường "người giao / nhận" và "chứng từ gốc kèm theo" vào đầu phiếu (qua trường tuỳ chọn của mẫu phiếu — đã hỗ trợ, không cần đổi schema) và in ra; (2) nếu khách cần "Theo chứng từ" ≠ "Thực nhập" thì thêm cột số lượng theo chứng từ ở dòng phiếu nhập; (3) xuất sổ S10-DN / S11-DN / S12-DN dạng Excel đúng cột phụ lục. Không làm trước khi có bản gốc.
