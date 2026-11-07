-- Địa điểm làm việc (docs/thiet-ke/dia-diem-lam-viec.md).
--
-- Danh mục địa điểm của công ty (nhà, kho, cửa hàng, công trình, địa điểm A / B / C…) và gắn địa điểm vào phân ca:
-- "nhân viên A, B, C ngày này làm ở đâu". Công ty bật / tắt ở Cài đặt (companies.shift_location_enabled, mặc định tắt)
-- và system admin bật / tắt tính năng SHIFT_LOCATION (companies.disabled_features, không đổi cột).
-- Địa điểm đã dùng trong phân ca không xoá được (chỉ ngừng dùng: active = 0) để báo cáo cũ luôn có tên địa điểm.
ALTER TABLE companies ADD COLUMN shift_location_enabled tinyint(1) NOT NULL DEFAULT 0;

-- type: OFFICE (văn phòng / cửa hàng) | WAREHOUSE (kho) | SITE (công trình / địa điểm ngoài) | HOME (làm tại nhà) | OTHER.
CREATE TABLE work_locations (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  code varchar(20) NOT NULL,
  name varchar(100) NOT NULL,
  type enum('OFFICE','WAREHOUSE','SITE','HOME','OTHER') NOT NULL DEFAULT 'OTHER',
  address varchar(255) DEFAULT NULL,
  latitude double DEFAULT NULL,
  longitude double DEFAULT NULL,
  color varchar(7) DEFAULT NULL,
  note varchar(255) DEFAULT NULL,
  active tinyint(1) NOT NULL DEFAULT 1,
  deleted tinyint(1) NOT NULL DEFAULT 0,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  code_key varchar(20) GENERATED ALWAYS AS (IF(deleted, NULL, code)) VIRTUAL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_work_location_company_code (company_id, code_key),
  KEY idx_work_location_company (company_id, active),
  CONSTRAINT fk_work_location_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE shift_assignments
  ADD COLUMN work_location_id bigint DEFAULT NULL,
  ADD KEY idx_shift_assignment_location (work_location_id, work_date),
  ADD CONSTRAINT fk_shift_assignment_location FOREIGN KEY (work_location_id) REFERENCES work_locations (id) ON DELETE SET NULL;

-- Quyền: xem danh mục, quản lý danh mục, gán địa điểm khi xếp ca (cần thêm SHIFT_MANAGE để xếp ca).
INSERT INTO permissions (code, description, module, required_rule) VALUES
('WORK_LOCATION_VIEW', 'Xem danh mục địa điểm làm việc', 'SHIFT', 'SHIFT_VIEW'),
('WORK_LOCATION_MANAGE', 'Tạo / sửa / xoá địa điểm làm việc', 'SHIFT', 'WORK_LOCATION_VIEW'),
('WORK_LOCATION_ASSIGN', 'Gán địa điểm làm việc khi xếp ca', 'SHIFT', 'WORK_LOCATION_VIEW');

-- Admin của các công ty đã có: đủ ba quyền. Công ty mới: RoleService / CompanyService cấp mọi quyền cho Admin.
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code IN ('WORK_LOCATION_VIEW', 'WORK_LOCATION_MANAGE', 'WORK_LOCATION_ASSIGN')
WHERE r.name = 'Admin' AND r.deleted = 0;
