-- Sản phẩm có định mức (BOM) có thể có tồn riêng: bật → nhập / đếm / chuyển / xuất như hàng thường; xuất thiếu tồn riêng thì phần thiếu trừ vật tư theo định mức.
-- Mặc định 0 (giữ cách chạy cũ: sản phẩm có định mức không có tồn riêng, chỉ xuất và trừ vật tư).
ALTER TABLE `wh_items` ADD COLUMN `own_stock` tinyint(1) NOT NULL DEFAULT 0 AFTER `kind`;

-- Số lượng của dòng phiếu xuất được trừ theo định mức lúc ghi sổ (NULL = không tách: hàng thường, hoặc phiếu cũ)
ALTER TABLE `wh_document_lines` ADD COLUMN `bom_quantity` decimal(18,3) DEFAULT NULL AFTER `book_quantity`;
