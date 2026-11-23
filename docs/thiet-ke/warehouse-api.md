# Warehouse — hợp đồng API (JSON) cho backend và app

Nguồn: `docs/thiet-ke/warehouse.md` (nghiệp vụ). Tài liệu này CHỐT tên endpoint và dạng JSON để backend (`backend/warehouse`) và app (`apps/warehouse`) làm song song.
Tiền tố `/api/v1/warehouse`. Mọi API cần JWT (tài khoản công ty) + module `WAREHOUSE` bật. Số: `quantity`/`minStock` 3 số lẻ, tiền 2 số lẻ (giá vốn 4), gửi/nhận bằng số JSON.
Lỗi: HTTP 4xx, mã lỗi dạng khoá `error.warehouse.xxx` hoặc `error.warehouse.xxx|tham số` (như các module khác). Trang: `{content,page,size,totalElements,totalPages,last}` (`page` bắt đầu từ 0, `size` mặc định 50, tối đa 200).
Quyền: `WAREHOUSE_VIEW` xem; `_EDIT` lập/sửa phiếu nháp; `_POST` ghi sổ/huỷ; `_MANAGE` danh mục hàng, định mức, kho, loại kho, mẫu phiếu, gán người; `_COST_VIEW` thấy giá vốn/trị giá (không có thì BỎ trường, không trả 0); `_ALL_WAREHOUSES` thấy mọi kho.
Phạm vi kho: người dùng chỉ thấy/thao tác kho trong `wh_user_warehouses` (trừ có `_ALL_WAREHOUSES`); danh sách kho cho người có `_MANAGE` hiện mọi kho. Mã `kind`: `PRODUCT` | `ITEM`; loại phiếu `docType`: `RECEIPT|ISSUE|TRANSFER|COUNT`; trạng thái `DRAFT|POSTED|CANCELLED`.

## Hàng (WH_ITEMS)
- `GET /items?kind&keyword&group&active&page&size` → trang `ItemResponse`; `GET /items/{id}` → `ItemResponse` (kèm `codes`); `GET /items/groups` → `["Nội thất",…]`.
- `POST /items`, `PUT /items/{id}` body `ItemUpsert`; `PATCH /items/{id}/active` body `{active}`. `code` không đổi sau khi tạo, chữ hoa `[A-Z0-9][A-Z0-9_.-]{0,29}`; không đổi `kind` khi đã có phát sinh/BOM; hàng có phát sinh không xoá, chỉ ngừng dùng.
- `ItemResponse` = `{id,code,name,unit,kind,itemGroup,minStock,purchasePrice,description,imageUrl,active,hasBom,codes:[CodeDTO]}`; `ItemUpsert` = các trường đó trừ `id`,`hasBom`,`codes`.
- `GET|PUT /items/{id}/codes`: `CodeDTO` = `{id?,codeType:"SUPPLIER"|"BARCODE",code,supplier?,note?}`; PUT body `{codes:[CodeDTO]}` thay cả danh sách, trả `[CodeDTO]`.
- `GET|PUT /items/{id}/bom`: GET → `[{itemId,itemCode,itemName,unit,quantity,note}]`; PUT body `{lines:[{itemId,quantity,note?}]}` (chỉ PRODUCT, thành phần chỉ ITEM, không trùng; rỗng = bỏ BOM; đang có tồn ≠ 0 thì không thêm BOM: `error.warehouse.bom_has_stock|mã`).
- `GET /items/search?q&kind&warehouseId&limit=20` → `[ItemHit]`; `GET /items/by-code?code` → `[ItemHit]`. `ItemHit` = `{id,code,name,unit,kind,hasBom,stock?,matchedCode?,matchedType?}` (`stock` = tồn ở `warehouseId` nếu có). Tìm không phân biệt hoa thường/dấu, theo mã nội bộ, mã vạch, mã NCC, tên.

## Kho (WH_STOCK)
- `GET /warehouses?typeId&keyword&active&page&size` → trang `WarehouseResponse` = `{id,code,name,address,typeId,typeName,note,active,memberCount}`; `POST /warehouses`, `PUT /warehouses/{id}` body `{code,name,address,typeId,note,active}`; `PATCH /warehouses/{id}/active`.
- `GET|PUT /warehouses/{id}/members`: GET → `[{userId,name,email}]`; PUT body `{userIds:[…]}`; `GET /warehouses/user-options?keyword` → `[{id,name,email}]` (tài khoản của công ty để chọn).
- `GET /warehouse-types?active` → `[{id,code,name,active}]` (không phân trang); `POST`, `PUT /{id}` body `{code,name,active}`; `PATCH /{id}/active`.

## Phiếu (WH_STOCK)
- `VoucherSummary` = `{id,docNo,docType,docDate,warehouseId,warehouseCode,warehouseName,toWarehouseId,toWarehouseName,status,counterparty,reason,lineCount,templateId,templateName,reversesId,createdByName,postedByName,postedAt,sourceType}`.
- `GET /documents?type&status&warehouseId&from&to&keyword&templateId&fieldCode&fieldValue&fieldFrom&fieldTo&page&size` → trang `VoucherSummary` (mặc định mới nhất trước; chỉ kho trong phạm vi).
- `POST /documents` body `{docType,docDate?,warehouseId,toWarehouseId?,counterparty?,reason?,templateId?}` → `VoucherDetail`. Có `templateId`: sao chép hàng của mẫu thành dòng nháp (`quantity` trống, đúng thứ tự) và chụp cấu trúc trường vào phiếu (mẫu phải cùng `docType`). `docDate` mặc định hôm nay theo múi giờ công ty, không được ở tương lai (`error.warehouse.doc_date_future`).
- `GET /documents/{id}` → `VoucherDetail` = `VoucherSummary` + `{fields:[VoucherFieldDef],headerValues:{code:value},canEdit,canPost}`; `PUT /documents/{id}` body `{docDate,warehouseId,toWarehouseId,counterparty,reason}` (chỉ nháp); `DELETE /documents/{id}` (chỉ nháp); `PUT /documents/{id}/fields` body `{values:{code:value}}` (giá trị đầu phiếu).
- `POST /documents/{id}/post` → `VoucherDetail`; `POST /documents/{id}/cancel` → `{voucher:VoucherDetail,reversal:VoucherDetail|null}` (phiếu tồn huỷ trực tiếp, `reversal` = null; loại khác tạo phiếu đảo ghi sổ ngay). `GET /documents/{id}/pdf-link` → `{url}` (chỉ phiếu đã ghi sổ).
- Dòng: `GET /documents/{id}/lines?page&size&keyword&uncounted` → trang `LineResponse` = `{id,itemId,itemCode,itemName,unit,kind,hasBom,quantity,bookQuantity,unitCost,note,sortOrder,stock,willBeNegative,fields:{code:value},parts:[{itemId,itemCode,itemName,unit,quantity}]}` (`parts` = vật tư sẽ trừ / đã trừ khi dòng là sản phẩm có BOM; `unitCost` chỉ có khi `_COST_VIEW`).
- `GET /documents/{id}/lines/summary` → `{lineCount,totalQuantity,negativeCount,uncountedCount}`.
- `POST /documents/{id}/lines` body `{lines:[{itemId,quantity?,unitCost?,note?,fields?}]}` (≤ 500 dòng/lần, tổng ≤ 5.000 dòng/phiếu `error.warehouse.doc_too_many_lines|n`; hàng đã có thì cộng dồn) → `{added,merged,lineCount}`; `PATCH /documents/{id}/lines/{lineId}` body `{quantity?,unitCost?,note?,fields?}`; `DELETE /documents/{id}/lines/{lineId}`; `DELETE /documents/{id}/lines` body `{lineIds:[…]}`.
- Dán / Excel: `POST /documents/{id}/lines/paste-preview` body `{rows:[{code,quantity?,unitCost?,note?}]}` → `{validCount,notFoundCount,ambiguousCount,rows:[{index,code,status:"OK"|"NOT_FOUND"|"AMBIGUOUS"|"INVALID",itemId?,itemCode?,itemName?,matchedType?,candidates?:[ItemHit],message?}]}`; `POST /documents/{id}/lines/paste-apply` body `{rows:[{itemId,quantity?,unitCost?,note?}]}` → `{added,merged,lineCount}`.
- Quy tắc ghi sổ (nhập/xuất/chuyển): dòng `quantity` trống bị bỏ khỏi phiếu; không chặn thiếu tồn (tồn âm); xuất sản phẩm có BOM tách thành vật tư (bản chụp), nhập/chuyển/đếm sản phẩm có BOM bị chặn `error.warehouse.bom_product_no_stock|mã`; chốt phiếu tồn không đổi tồn, chụp `bookQuantity`, mỗi kho × ngày một phiếu tồn hiệu lực `error.warehouse.count_exists|ngày`; trường bắt buộc phải đủ `error.warehouse.field_required|nhãn`.
- `VoucherFieldDef` = `{id,scope:"HEADER"|"LINE",code,label,labelEn,fieldType:"TEXT"|"NUMBER"|"DATE"|"SELECT"|"BOOLEAN",required,options:[{value,label,labelEn}],minValue,maxValue,showInPrint,filterEnabled,sortOrder}`. Giá trị: TEXT/SELECT chuỗi, NUMBER số, DATE `yyyy-MM-dd`, BOOLEAN true/false.

## Tồn, thẻ kho, mức dùng, tổng quan (WH_STOCK)
- `GET /stock?warehouseId&itemId&keyword&kind&group&belowMin&negative&groupBy=warehouse|item&page&size` → trang `StockRow` = `{warehouseId,warehouseCode,warehouseName,itemId,itemCode,itemName,unit,kind,itemGroup,quantity,minStock,status:"OK"|"BELOW_MIN"|"NEGATIVE",avgCost?,value?,costKnown?}` (`groupBy=item`: bỏ `warehouse*`, gộp mọi kho trong phạm vi; `avgCost`/`value`/`costKnown` chỉ có khi `_COST_VIEW`).
- `GET /stock/ledger?itemId&warehouseId&from&to&page&size` → `{item:ItemHit,opening,closing,entries:trang LedgerRow}`, `LedgerRow` = `{movementId,docId,docNo,docType,docDate,description,warehouseId,warehouseCode,inQty,outQty,balanceAfter,unitCost?,value?,createdByName,postedAt,forProduct?}` (xem hàng bắt buộc `itemId`; chuyển kho hiện 2 dòng khi xem mọi kho).
- `GET /stock/usage?warehouseId&itemId&from&to&groupBy=day|week|month|quarter|year` → `[UsageRow]` = `{itemId,itemCode,itemName,unit,periodFrom,periodTo,countOpening,received,countClosing,actualUsage,recorded,unrecorded,warning:null|"NEGATIVE_USAGE"|"UNRECORDED_HIGH"|"NO_COUNT"}`; `GET /stock/count-warnings?warehouseId&from&to` → `[UsageRow]` chỉ dòng có `warning`.
- `GET /overview` → `{itemCount,warehouseCount,draftCount,belowMin:[OverviewStock],negative:[OverviewStock]}`, `OverviewStock` = `{itemId,itemCode,itemName,unit,warehouseCode,quantity,minStock}`.

## Mẫu phiếu (WH_STOCK, ghi cần `_MANAGE`)
- `TemplateResponse` = `{id,name,docType,description,sortOrder,active,itemCount,fields:[VoucherFieldDef]}`.
- `GET /voucher-templates?docType&active&keyword` → `[TemplateResponse]` (tối đa 200); `POST`, `PUT /voucher-templates/{id}` body `{name,docType,description,sortOrder,active,fields:[VoucherFieldDef]}` (tối đa 20 trường đầu phiếu, 6 trường dòng; `code` `[a-z0-9_]{1,30}` duy nhất trong mẫu); `PATCH /{id}/active`; `POST /{id}/clone`; `DELETE /{id}`.
- Hàng của mẫu: `GET /voucher-templates/{id}/items?page&size` → trang `{itemId,itemCode,itemName,unit,sortOrder}`; `POST` body `{itemIds:[…]}` (thêm theo lô, tối đa 5.000/mẫu); `DELETE` body `{itemIds:[…]}`; `PUT /voucher-templates/{id}/items/order` body `{itemIds:[…thứ tự mới]}`.

## Excel (khung chung `/api/v1/excel/**`)
Loại: `wh_item` (kèm mã phụ, định mức), `wh_warehouse` (kèm loại kho), `wh_template_item` (tên mẫu, mã hàng, thứ tự), `wh_voucher_line` (số phiếu nháp, mã hàng, số lượng, giá nhập, ghi chú, trường dòng). Khai báo ở `WarehouseFeatureModule.excelTypes()`.
