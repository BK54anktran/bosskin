-- Bảng dữ liệu tuỳ biến (mini database): công ty tự tạo bảng, tự khai cột; dòng lưu JSON theo khoá cột.
-- Thiết kế: docs/thiet-ke/doi-tuong-tuy-bien.md. Số V115 chọn cao để không trùng V107–V111 của nhánh warehouse-dev.
CREATE TABLE `custom_tables` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `code` varchar(20) NOT NULL,
  `name` varchar(100) NOT NULL,
  `icon` varchar(30) NOT NULL DEFAULT 'table',
  `show_in_menu` tinyint(1) NOT NULL DEFAULT '0',
  `menu_order` int NOT NULL DEFAULT '0',
  `view_role_ids` varchar(300) DEFAULT NULL,
  `edit_role_ids` varchar(300) DEFAULT NULL,
  `self_entry` varchar(10) NOT NULL DEFAULT 'NONE',
  `deleted` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_custom_tables_company` (`company_id`),
  CONSTRAINT `fk_custom_tables_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Mã bảng duy nhất trong công ty (bỏ qua bảng đã xoá): cột sinh VIRTUAL thêm sau khi có khoá ngoại, như V1__baseline.sql.
ALTER TABLE `custom_tables`
    ADD COLUMN `code_key` VARCHAR(20) GENERATED ALWAYS AS (IF(`deleted`, NULL, `code`)) VIRTUAL,
    ADD UNIQUE KEY `uq_custom_tables_company_code` (`company_id`, `code_key`);

CREATE TABLE `custom_table_columns` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `table_id` bigint NOT NULL,
  `col_key` varchar(10) NOT NULL,
  `label` varchar(100) NOT NULL,
  `col_type` varchar(12) NOT NULL,
  `required` tinyint(1) NOT NULL DEFAULT '0',
  `options` text DEFAULT NULL,
  `decimals` int NOT NULL DEFAULT '0',
  `show_in_list` tinyint(1) NOT NULL DEFAULT '1',
  `sort_order` int NOT NULL DEFAULT '0',
  `archived` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_custom_table_columns_key` (`table_id`, `col_key`),
  CONSTRAINT `fk_custom_table_columns_table` FOREIGN KEY (`table_id`) REFERENCES `custom_tables` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `custom_table_records` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `table_id` bigint NOT NULL,
  `employee_id` bigint DEFAULT NULL,
  `department_id` bigint DEFAULT NULL,
  `record_date` date DEFAULT NULL,
  `data` json NOT NULL,
  `search_text` varchar(2000) NOT NULL DEFAULT '',
  `created_by` bigint DEFAULT NULL,
  `updated_by` bigint DEFAULT NULL,
  `deleted` tinyint(1) NOT NULL DEFAULT '0',
  `created_at` datetime(6) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_custom_records_date` (`table_id`, `record_date`),
  KEY `idx_custom_records_employee` (`table_id`, `employee_id`, `record_date`),
  KEY `idx_custom_records_dept` (`table_id`, `department_id`),
  KEY `idx_custom_records_company` (`company_id`),
  CONSTRAINT `fk_custom_records_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_custom_records_table` FOREIGN KEY (`table_id`) REFERENCES `custom_tables` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_custom_records_employee` FOREIGN KEY (`employee_id`) REFERENCES `employees` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_custom_records_department` FOREIGN KEY (`department_id`) REFERENCES `departments` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Quyền (nhóm CUSTOM_TABLE): VIEW (theo phạm vi phòng ban), EDIT (thêm / sửa / xoá dòng), SELF (nhập dòng của chính mình, theo cờ của từng bảng),
-- MANAGE (tạo / sửa bảng và cột).
INSERT INTO permissions (code, description, module, required_rule) VALUES
('CUSTOM_TABLE_VIEW', 'Xem dữ liệu các bảng tuỳ biến (theo phạm vi phòng ban)', 'CUSTOM_TABLE', NULL),
('CUSTOM_TABLE_EDIT', 'Thêm, sửa, xoá dòng của bảng tuỳ biến', 'CUSTOM_TABLE', 'CUSTOM_TABLE_VIEW'),
('CUSTOM_TABLE_SELF', 'Nhập / xem dòng của chính mình ở bảng tuỳ biến cho phép', 'CUSTOM_TABLE', NULL),
('CUSTOM_TABLE_MANAGE', 'Tạo và sửa bảng tuỳ biến (cột, menu, quyền theo bảng)', 'CUSTOM_TABLE', 'CUSTOM_TABLE_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code IN ('CUSTOM_TABLE_VIEW', 'CUSTOM_TABLE_EDIT', 'CUSTOM_TABLE_SELF', 'CUSTOM_TABLE_MANAGE')
WHERE r.name = 'Admin' AND r.deleted = 0;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code = 'CUSTOM_TABLE_SELF'
WHERE r.is_default = 1 AND r.deleted = 0 AND r.name <> 'Admin';
