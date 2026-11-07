-- V68: lương theo sản phẩm (docs/thiet-ke/luong-san-pham.md).
--
-- Công ty khai báo sản phẩm / công đoạn + đơn giá theo ngày hiệu lực; nhân viên ở bậc lương loại PIECE ghi sản lượng từng ngày, quản lý duyệt.
-- Tiền = số lượng × đơn giá tại ngày làm × hệ số của bậc lương; kết quả thành BIẾN cho công thức lương (PIECE_PAY…), không tự cộng vào lương.
-- Hai lớp bật / tắt như KPI: tính năng PIECE (system admin) + companies.piece_enabled (mặc định tắt, cần PIECE_MANAGE để đổi).
ALTER TABLE companies ADD COLUMN piece_enabled tinyint(1) NOT NULL DEFAULT 0;

-- Sản lượng / đơn giá / hệ số đã dùng khi tính phiếu lương (để đối chiếu; phiếu đã duyệt không đổi theo).
ALTER TABLE payrolls ADD COLUMN piece_snapshot mediumtext DEFAULT NULL;

-- Bậc lương loại PIECE (chỉ có hệ số nhân đơn giá, không có lương cơ bản).
ALTER TABLE salary_grades
    MODIFY COLUMN pay_type ENUM('DAILY','HOURLY','MONTHLY','PIECE') NOT NULL DEFAULT 'DAILY',
    ADD COLUMN piece_coefficient decimal(8,4) NOT NULL DEFAULT 1;

CREATE TABLE piece_products (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  code varchar(20) NOT NULL,
  name varchar(120) NOT NULL,
  unit varchar(20) NOT NULL,
  active tinyint(1) NOT NULL DEFAULT 1,
  deleted tinyint(1) NOT NULL DEFAULT 0,
  code_key varchar(20) GENERATED ALWAYS AS (IF(deleted, NULL, code)) VIRTUAL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_piece_product_code (company_id, code_key),
  KEY idx_piece_product_company (company_id, active),
  CONSTRAINT fk_piece_product_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Đơn giá theo ngày hiệu lực: giá tại ngày D = dòng có effective_from lớn nhất <= D. Xoá cứng có chủ ý (mốc giá không có tham chiếu; ghi nhật ký).
CREATE TABLE piece_prices (
  id bigint NOT NULL AUTO_INCREMENT,
  product_id bigint NOT NULL,
  effective_from date NOT NULL,
  price decimal(18,2) NOT NULL,
  created_by bigint DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_piece_price (product_id, effective_from),
  CONSTRAINT fk_piece_price_product FOREIGN KEY (product_id) REFERENCES piece_products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- status: PENDING | APPROVED | REJECTED. Một người có thể nhiều dòng cùng ngày / cùng sản phẩm (nhiều lô).
CREATE TABLE piece_entries (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  employee_id bigint NOT NULL,
  work_date date NOT NULL,
  product_id bigint NOT NULL,
  quantity int NOT NULL,
  note varchar(255) DEFAULT NULL,
  status varchar(10) NOT NULL DEFAULT 'PENDING',
  created_by bigint DEFAULT NULL,
  approved_by bigint DEFAULT NULL,
  approved_at datetime(6) DEFAULT NULL,
  reject_reason varchar(255) DEFAULT NULL,
  deleted tinyint(1) NOT NULL DEFAULT 0,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_piece_entry_company_date (company_id, work_date),
  KEY idx_piece_entry_employee (employee_id, work_date),
  CONSTRAINT fk_piece_entry_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
  CONSTRAINT fk_piece_entry_employee FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE,
  CONSTRAINT fk_piece_entry_product FOREIGN KEY (product_id) REFERENCES piece_products (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Quyền: PIECE_SELF (ghi / xem sản lượng của chính mình, nhóm riêng để không kéo theo PIECE_VIEW), PIECE_VIEW (theo phạm vi phòng ban),
-- PIECE_EDIT (ghi hộ, sửa, duyệt), PIECE_MANAGE (danh mục sản phẩm + đơn giá, bật / tắt).
INSERT INTO permissions (code, description, module, required_rule) VALUES
('PIECE_SELF', 'Ghi và xem sản lượng của chính mình', 'PIECE', NULL),
('PIECE_VIEW', 'Xem sản lượng của nhân viên (theo phạm vi phòng ban)', 'PIECE', NULL),
('PIECE_EDIT', 'Ghi hộ, sửa và duyệt sản lượng', 'PIECE', 'PIECE_VIEW'),
('PIECE_MANAGE', 'Quản lý sản phẩm, đơn giá và bật / tắt lương theo sản phẩm', 'PIECE', 'PIECE_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code IN ('PIECE_SELF', 'PIECE_VIEW', 'PIECE_EDIT', 'PIECE_MANAGE')
WHERE r.name = 'Admin' AND r.deleted = 0;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code = 'PIECE_SELF'
WHERE r.is_default = 1 AND r.deleted = 0 AND r.name <> 'Admin';
