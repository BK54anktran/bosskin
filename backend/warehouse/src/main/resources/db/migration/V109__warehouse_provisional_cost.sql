-- Giá vốn tạm của phần xuất vượt tồn và các khoản điều chỉnh khi nhập bù (docs/thiet-ke/warehouse.md mục 12).
-- Sổ kho (wh_stock_movements) vẫn chỉ thêm; hai bảng này là dữ liệu bổ sung, không khoá ngoại sang module khác.

-- Lớp giá tạm: phần vượt tồn của mỗi dòng xuất, còn bao nhiêu chưa được nhập bù (qty_rem) và giá tạm đã dùng
CREATE TABLE `wh_provisional_layers` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `document_id` bigint NOT NULL,
  `movement_id` bigint NOT NULL,
  `quantity` decimal(18,3) NOT NULL,
  `qty_rem` decimal(18,3) NOT NULL,
  `unit_cost` decimal(18,4) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_wh_layer_movement` (`movement_id`),
  KEY `idx_wh_layer_open` (`warehouse_id`, `item_id`, `qty_rem`, `id`),
  KEY `idx_wh_layer_doc` (`document_id`),
  KEY `idx_wh_layer_company` (`company_id`),
  CONSTRAINT `fk_wh_layer_warehouse` FOREIGN KEY (`warehouse_id`) REFERENCES `wh_warehouses` (`id`),
  CONSTRAINT `fk_wh_layer_item` FOREIGN KEY (`item_id`) REFERENCES `wh_items` (`id`),
  CONSTRAINT `fk_wh_layer_doc` FOREIGN KEY (`document_id`) REFERENCES `wh_documents` (`id`),
  CONSTRAINT `fk_wh_layer_movement` FOREIGN KEY (`movement_id`) REFERENCES `wh_stock_movements` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Điều chỉnh giá vốn hàng xuất (CHỈ THÊM). SETTLE: nhập bù về với giá thật, delta = (giá thật − giá tạm) × số lượng.
-- REVERSAL: phiếu xuất đã tất toán bị huỷ, đảo lại tổng điều chỉnh của dòng xuất đó (receipt_movement_id NULL).
CREATE TABLE `wh_cost_adjustments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `warehouse_id` bigint NOT NULL,
  `item_id` bigint NOT NULL,
  `kind` enum('SETTLE','REVERSAL') NOT NULL DEFAULT 'SETTLE',
  `issue_movement_id` bigint NOT NULL,
  `receipt_movement_id` bigint DEFAULT NULL,
  `quantity` decimal(18,3) NOT NULL DEFAULT 0,
  `provisional_cost` decimal(18,4) NOT NULL DEFAULT 0,
  `actual_cost` decimal(18,4) NOT NULL DEFAULT 0,
  `delta_value` decimal(18,2) NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_wh_costadj_company` (`company_id`, `created_at`),
  KEY `idx_wh_costadj_item` (`warehouse_id`, `item_id`),
  KEY `idx_wh_costadj_issue` (`issue_movement_id`),
  CONSTRAINT `fk_wh_costadj_warehouse` FOREIGN KEY (`warehouse_id`) REFERENCES `wh_warehouses` (`id`),
  CONSTRAINT `fk_wh_costadj_item` FOREIGN KEY (`item_id`) REFERENCES `wh_items` (`id`),
  CONSTRAINT `fk_wh_costadj_issue` FOREIGN KEY (`issue_movement_id`) REFERENCES `wh_stock_movements` (`id`),
  CONSTRAINT `fk_wh_costadj_receipt` FOREIGN KEY (`receipt_movement_id`) REFERENCES `wh_stock_movements` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
