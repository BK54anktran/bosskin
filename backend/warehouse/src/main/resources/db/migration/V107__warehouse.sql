-- Module Kho (WAREHOUSE) — đợt 1 (thiết kế: docs/thiet-ke/warehouse.md).
-- Backend Kho chạy migration này bằng bảng lịch sử RIÊNG (flyway_schema_history_warehouse); bảng lõi (companies, users, roles, permissions…)
-- do chuỗi của backend nhân sự tạo trước, nên Kho chỉ có khoá ngoại tới bảng lõi hoặc bảng wh_*.
-- Danh mục / phiếu xoá mềm (deleted), mã duy nhất theo công ty dùng cột sinh *_key (NULL khi đã xoá); bảng con xoá cứng; sổ kho chỉ thêm.

CREATE TABLE `wh_warehouse_types` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `code` varchar(30) NOT NULL,
  `name` varchar(100) NOT NULL,
  `active` tinyint(1) NOT NULL DEFAULT 1,
  `deleted` tinyint(1) NOT NULL DEFAULT 0,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `code_key` varchar(30) GENERATED ALWAYS AS (IF(`deleted`, NULL, `code`)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_wtype_company_code` (`company_id`, `code_key`),
  CONSTRAINT `fk_wh_wtype_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wh_warehouses` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `code` varchar(30) NOT NULL,
  `name` varchar(120) NOT NULL,
  `address` varchar(255) DEFAULT NULL,
  `type_id` bigint DEFAULT NULL,
  `note` varchar(255) DEFAULT NULL,
  `active` tinyint(1) NOT NULL DEFAULT 1,
  `deleted` tinyint(1) NOT NULL DEFAULT 0,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `code_key` varchar(30) GENERATED ALWAYS AS (IF(`deleted`, NULL, `code`)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_warehouse_company_code` (`company_id`, `code_key`),
  KEY `idx_wh_warehouse_type` (`type_id`),
  CONSTRAINT `fk_wh_warehouse_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`),
  CONSTRAINT `fk_wh_warehouse_type` FOREIGN KEY (`type_id`) REFERENCES `wh_warehouse_types` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Phạm vi dữ liệu theo kho: người dùng chỉ thấy kho được gán (trừ vai trò có WAREHOUSE_ALL_WAREHOUSES); chưa gán = không thấy kho nào
CREATE TABLE `wh_user_warehouses` (
  `company_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  PRIMARY KEY (`user_id`, `warehouse_id`),
  KEY `idx_wh_uw_warehouse` (`warehouse_id`),
  KEY `idx_wh_uw_company` (`company_id`),
  CONSTRAINT `fk_wh_uw_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_wh_uw_warehouse` FOREIGN KEY (`warehouse_id`) REFERENCES `wh_warehouses` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wh_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `code` varchar(30) NOT NULL,
  `name` varchar(150) NOT NULL,
  `unit` varchar(20) NOT NULL,
  `item_group` varchar(60) DEFAULT NULL,
  `kind` enum('PRODUCT','ITEM') NOT NULL DEFAULT 'ITEM',
  `min_stock` decimal(18,3) DEFAULT NULL,
  `purchase_price` decimal(18,2) DEFAULT NULL,
  `description` varchar(255) DEFAULT NULL,
  `image_url` varchar(255) DEFAULT NULL,
  `active` tinyint(1) NOT NULL DEFAULT 1,
  `deleted` tinyint(1) NOT NULL DEFAULT 0,
  -- Chữ thường, bỏ dấu, ghép mã + tên: tìm không phân biệt hoa thường / dấu (do ứng dụng ghi)
  `search_text` varchar(300) NOT NULL DEFAULT '',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `code_key` varchar(30) GENERATED ALWAYS AS (IF(`deleted`, NULL, `code`)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_item_company_code` (`company_id`, `code_key`),
  KEY `idx_wh_item_company_kind` (`company_id`, `kind`, `active`),
  KEY `idx_wh_item_company_name` (`company_id`, `name`),
  KEY `idx_wh_item_company_group` (`company_id`, `item_group`),
  CONSTRAINT `fk_wh_item_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Mã phụ: một hàng nhiều mã (mã nhà cung cấp, mã vạch). Mã vạch duy nhất cả công ty; mã nhà cung cấp duy nhất theo (nhà cung cấp, mã)
CREATE TABLE `wh_item_codes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `code_type` enum('SUPPLIER','BARCODE') NOT NULL,
  `code` varchar(64) NOT NULL,
  `supplier` varchar(120) DEFAULT NULL,
  `note` varchar(255) DEFAULT NULL,
  `search_text` varchar(200) NOT NULL DEFAULT '',
  `uniq_key` varchar(260) GENERATED ALWAYS AS (CONCAT(`code_type`, '|', IF(`code_type` = 'BARCODE', '', COALESCE(`supplier`, '')), '|', `code`)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_itemcode` (`company_id`, `uniq_key`),
  KEY `idx_wh_itemcode_code` (`company_id`, `code`),
  KEY `idx_wh_itemcode_item` (`item_id`),
  CONSTRAINT `fk_wh_itemcode_item` FOREIGN KEY (`item_id`) REFERENCES `wh_items` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Định mức vật tư một cấp: sản phẩm (PRODUCT) gồm các vật tư (ITEM) kèm số lượng cho 1 đơn vị sản phẩm
CREATE TABLE `wh_bom_lines` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `product_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `quantity` decimal(18,3) NOT NULL,
  `note` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_bom` (`product_id`, `item_id`),
  KEY `idx_wh_bom_item` (`item_id`),
  KEY `idx_wh_bom_company` (`company_id`),
  CONSTRAINT `fk_wh_bom_product` FOREIGN KEY (`product_id`) REFERENCES `wh_items` (`id`),
  CONSTRAINT `fk_wh_bom_item` FOREIGN KEY (`item_id`) REFERENCES `wh_items` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Mẫu phiếu: danh sách hàng có sẵn + trường tuỳ chọn ở đầu phiếu / trên dòng hàng
CREATE TABLE `wh_voucher_templates` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `name` varchar(120) NOT NULL,
  `doc_type` enum('RECEIPT','ISSUE','TRANSFER','COUNT') NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  `sort_order` int NOT NULL DEFAULT 0,
  `active` tinyint(1) NOT NULL DEFAULT 1,
  `deleted` tinyint(1) NOT NULL DEFAULT 0,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_wh_tpl_company_type` (`company_id`, `doc_type`, `active`),
  CONSTRAINT `fk_wh_tpl_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wh_template_items` (
  `company_id` bigint NOT NULL,
  `template_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `sort_order` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`template_id`, `item_id`),
  KEY `idx_wh_tplitem_order` (`template_id`, `sort_order`),
  KEY `idx_wh_tplitem_item` (`item_id`),
  KEY `idx_wh_tplitem_company` (`company_id`),
  CONSTRAINT `fk_wh_tplitem_template` FOREIGN KEY (`template_id`) REFERENCES `wh_voucher_templates` (`id`),
  CONSTRAINT `fk_wh_tplitem_item` FOREIGN KEY (`item_id`) REFERENCES `wh_items` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wh_template_fields` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `template_id` bigint NOT NULL,
  `scope` enum('HEADER','LINE') NOT NULL,
  `code` varchar(30) NOT NULL,
  `label` varchar(60) NOT NULL,
  `label_en` varchar(60) DEFAULT NULL,
  `field_type` enum('TEXT','NUMBER','DATE','SELECT','BOOLEAN') NOT NULL DEFAULT 'TEXT',
  `required` tinyint(1) NOT NULL DEFAULT 0,
  `options` text DEFAULT NULL,
  `min_value` decimal(18,4) DEFAULT NULL,
  `max_value` decimal(18,4) DEFAULT NULL,
  `show_in_print` tinyint(1) NOT NULL DEFAULT 1,
  `filter_enabled` tinyint(1) NOT NULL DEFAULT 0,
  `sort_order` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_tplfield_code` (`template_id`, `code`),
  KEY `idx_wh_tplfield_company` (`company_id`),
  CONSTRAINT `fk_wh_tplfield_template` FOREIGN KEY (`template_id`) REFERENCES `wh_voucher_templates` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Bộ đếm số phiếu theo công ty × loại × năm
CREATE TABLE `wh_doc_counters` (
  `company_id` bigint NOT NULL,
  `doc_type` varchar(10) NOT NULL,
  `year` int NOT NULL,
  `last_no` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`company_id`, `doc_type`, `year`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wh_documents` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `doc_type` enum('RECEIPT','ISSUE','TRANSFER','COUNT') NOT NULL,
  `doc_no` varchar(30) NOT NULL,
  `doc_date` date NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `to_warehouse_id` bigint DEFAULT NULL,
  `status` enum('DRAFT','POSTED','CANCELLED') NOT NULL DEFAULT 'DRAFT',
  `counterparty` varchar(120) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `reverses_id` bigint DEFAULT NULL,
  `template_id` bigint DEFAULT NULL,
  `template_name` varchar(120) DEFAULT NULL,
  `source_type` varchar(30) DEFAULT NULL,
  `source_id` bigint DEFAULT NULL,
  `line_count` int NOT NULL DEFAULT 0,
  `deleted` tinyint(1) NOT NULL DEFAULT 0,
  `created_by` bigint DEFAULT NULL,
  `posted_by` bigint DEFAULT NULL,
  `posted_at` datetime(6) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  -- phiếu sinh tự động từ module khác: sinh lại không tạo trùng
  `source_key` varchar(80) GENERATED ALWAYS AS (IF(`source_type` IS NULL OR `deleted`, NULL, CONCAT(`source_type`, '|', `source_id`))) VIRTUAL,
  -- mỗi (kho, ngày) chỉ một phiếu tồn còn hiệu lực
  `count_key` varchar(40) GENERATED ALWAYS AS (IF(`doc_type` = 'COUNT' AND `status` = 'POSTED' AND `deleted` = 0, CONCAT(`warehouse_id`, '|', `doc_date`), NULL)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_doc_no` (`company_id`, `doc_no`),
  UNIQUE KEY `uq_wh_doc_source` (`company_id`, `source_key`),
  UNIQUE KEY `uq_wh_doc_count` (`company_id`, `count_key`),
  KEY `idx_wh_doc_type_date` (`company_id`, `doc_type`, `doc_date`),
  KEY `idx_wh_doc_status` (`company_id`, `status`),
  KEY `idx_wh_doc_warehouse` (`warehouse_id`),
  KEY `idx_wh_doc_template` (`template_id`),
  CONSTRAINT `fk_wh_doc_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`),
  CONSTRAINT `fk_wh_doc_warehouse` FOREIGN KEY (`warehouse_id`) REFERENCES `wh_warehouses` (`id`),
  CONSTRAINT `fk_wh_doc_to_warehouse` FOREIGN KEY (`to_warehouse_id`) REFERENCES `wh_warehouses` (`id`),
  CONSTRAINT `fk_wh_doc_reverses` FOREIGN KEY (`reverses_id`) REFERENCES `wh_documents` (`id`),
  CONSTRAINT `fk_wh_doc_template` FOREIGN KEY (`template_id`) REFERENCES `wh_voucher_templates` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wh_document_lines` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `document_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  -- NULL = chưa nhập (chỉ khi phiếu còn nháp; dòng trống bị bỏ khi ghi sổ / chốt). Phiếu tồn: số đếm thực tế
  `quantity` decimal(18,3) DEFAULT NULL,
  `book_quantity` decimal(18,3) DEFAULT NULL,
  `unit_cost` decimal(18,2) DEFAULT NULL,
  `note` varchar(255) DEFAULT NULL,
  `sort_order` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_line_doc_item` (`document_id`, `item_id`),
  KEY `idx_wh_line_doc_order` (`document_id`, `sort_order`, `id`),
  KEY `idx_wh_line_item` (`item_id`),
  KEY `idx_wh_line_company` (`company_id`),
  CONSTRAINT `fk_wh_line_doc` FOREIGN KEY (`document_id`) REFERENCES `wh_documents` (`id`),
  CONSTRAINT `fk_wh_line_item` FOREIGN KEY (`item_id`) REFERENCES `wh_items` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Vật tư đã trừ của một dòng xuất sản phẩm có BOM, chụp lúc ghi sổ (phiếu đảo dùng đúng bản chụp, không đọc lại BOM)
CREATE TABLE `wh_document_line_parts` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `document_id` bigint NOT NULL,
  `line_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `quantity` decimal(18,3) NOT NULL,
  `unit_cost` decimal(18,4) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_wh_part_line` (`line_id`),
  KEY `idx_wh_part_doc` (`document_id`),
  KEY `idx_wh_part_company` (`company_id`),
  CONSTRAINT `fk_wh_part_doc` FOREIGN KEY (`document_id`) REFERENCES `wh_documents` (`id`),
  CONSTRAINT `fk_wh_part_line` FOREIGN KEY (`line_id`) REFERENCES `wh_document_lines` (`id`),
  CONSTRAINT `fk_wh_part_item` FOREIGN KEY (`item_id`) REFERENCES `wh_items` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Bản chụp trường tuỳ chọn của mẫu vào phiếu (sửa mẫu về sau không đổi phiếu đã lập) và giá trị đã nhập
CREATE TABLE `wh_document_fields` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `document_id` bigint NOT NULL,
  `scope` enum('HEADER','LINE') NOT NULL,
  `code` varchar(30) NOT NULL,
  `label` varchar(60) NOT NULL,
  `label_en` varchar(60) DEFAULT NULL,
  `field_type` enum('TEXT','NUMBER','DATE','SELECT','BOOLEAN') NOT NULL DEFAULT 'TEXT',
  `required` tinyint(1) NOT NULL DEFAULT 0,
  `options` text DEFAULT NULL,
  `min_value` decimal(18,4) DEFAULT NULL,
  `max_value` decimal(18,4) DEFAULT NULL,
  `show_in_print` tinyint(1) NOT NULL DEFAULT 1,
  `filter_enabled` tinyint(1) NOT NULL DEFAULT 0,
  `sort_order` int NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_docfield_code` (`document_id`, `scope`, `code`),
  KEY `idx_wh_docfield_company` (`company_id`),
  CONSTRAINT `fk_wh_docfield_doc` FOREIGN KEY (`document_id`) REFERENCES `wh_documents` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wh_document_field_values` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `document_id` bigint NOT NULL,
  `line_id` bigint DEFAULT NULL,
  `field_id` bigint NOT NULL,
  `value_text` varchar(255) DEFAULT NULL,
  `value_number` decimal(18,4) DEFAULT NULL,
  `value_date` date DEFAULT NULL,
  `value_bool` tinyint(1) DEFAULT NULL,
  `line_key` bigint GENERATED ALWAYS AS (COALESCE(`line_id`, 0)) VIRTUAL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_fieldvalue` (`field_id`, `line_key`),
  KEY `idx_wh_fieldvalue_doc` (`document_id`, `field_id`),
  KEY `idx_wh_fieldvalue_text` (`field_id`, `value_text`),
  KEY `idx_wh_fieldvalue_company` (`company_id`),
  CONSTRAINT `fk_wh_fieldvalue_doc` FOREIGN KEY (`document_id`) REFERENCES `wh_documents` (`id`),
  CONSTRAINT `fk_wh_fieldvalue_line` FOREIGN KEY (`line_id`) REFERENCES `wh_document_lines` (`id`),
  CONSTRAINT `fk_wh_fieldvalue_field` FOREIGN KEY (`field_id`) REFERENCES `wh_document_fields` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Tồn hiện tại theo kho × hàng (bộ nhớ đệm của sổ kho, dựng lại được từ wh_stock_movements)
CREATE TABLE `wh_stock_balances` (
  `company_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `quantity` decimal(18,3) NOT NULL DEFAULT 0,
  `avg_cost` decimal(18,4) NOT NULL DEFAULT 0,
  `cost_known` tinyint(1) NOT NULL DEFAULT 0,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`warehouse_id`, `item_id`),
  KEY `idx_wh_balance_company_item` (`company_id`, `item_id`),
  KEY `idx_wh_balance_item` (`item_id`),
  CONSTRAINT `fk_wh_balance_warehouse` FOREIGN KEY (`warehouse_id`) REFERENCES `wh_warehouses` (`id`),
  CONSTRAINT `fk_wh_balance_item` FOREIGN KEY (`item_id`) REFERENCES `wh_items` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Sổ kho: nguồn sự thật, CHỈ THÊM (không sửa / xoá)
CREATE TABLE `wh_stock_movements` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `document_id` bigint NOT NULL,
  `line_id` bigint DEFAULT NULL,
  `part_id` bigint DEFAULT NULL,
  `quantity_delta` decimal(18,3) NOT NULL,
  `unit_cost` decimal(18,4) NOT NULL DEFAULT 0,
  `balance_after` decimal(18,3) NOT NULL,
  `moved_at` datetime(6) NOT NULL,
  `created_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_wh_move_item` (`company_id`, `item_id`, `warehouse_id`, `id`),
  KEY `idx_wh_move_document` (`document_id`),
  KEY `idx_wh_move_warehouse` (`warehouse_id`, `moved_at`),
  CONSTRAINT `fk_wh_move_warehouse` FOREIGN KEY (`warehouse_id`) REFERENCES `wh_warehouses` (`id`),
  CONSTRAINT `fk_wh_move_item` FOREIGN KEY (`item_id`) REFERENCES `wh_items` (`id`),
  CONSTRAINT `fk_wh_move_document` FOREIGN KEY (`document_id`) REFERENCES `wh_documents` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Quyền nhóm WAREHOUSE (bảng permissions là bảng lõi dùng chung). Mặc định chỉ vai trò Admin; không cấp cho vai trò "Nhân viên".
INSERT INTO permissions (code, description, module, required_rule) VALUES
('WAREHOUSE_VIEW', 'Xem hàng, kho, phiếu, tồn kho và thẻ kho', 'WAREHOUSE', NULL),
('WAREHOUSE_EDIT', 'Lập, sửa, xoá phiếu nháp', 'WAREHOUSE', 'WAREHOUSE_VIEW'),
('WAREHOUSE_POST', 'Ghi sổ và huỷ phiếu', 'WAREHOUSE', 'WAREHOUSE_VIEW'),
('WAREHOUSE_MANAGE', 'Quản lý danh mục hàng, định mức, kho, mẫu phiếu và gán người vào kho', 'WAREHOUSE', 'WAREHOUSE_VIEW'),
('WAREHOUSE_COST_VIEW', 'Xem giá vốn và trị giá', 'WAREHOUSE', 'WAREHOUSE_VIEW'),
('WAREHOUSE_ALL_WAREHOUSES', 'Thấy và thao tác mọi kho (không cần được gán)', 'WAREHOUSE', 'WAREHOUSE_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code LIKE 'WAREHOUSE\_%'
WHERE r.name = 'Admin' AND r.deleted = 0;
