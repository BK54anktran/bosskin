-- V65: KPI tuỳ biến theo công ty (docs/thiet-ke/kpi.md).
--
-- Công ty tự dựng bộ KPI: các trường nhập (Nội dung) + chỉ tiêu có trọng số, mục tiêu từng người, thang mức thưởng (Mục tiêu).
-- Sửa bộ KPI = một dòng kpi_set_versions mới (spec_json); bản ghi nhớ set_version. Kết quả KPI (điểm, hệ số, thực tế…) thành BIẾN cho
-- công thức lương — tiền thưởng chỉ tính ở công thức lương, KPI không giữ khoản thưởng riêng.
-- Hai lớp bật / tắt như khung giờ: tính năng KPI (system admin) + companies.kpi_enabled (mặc định tắt).
ALTER TABLE companies ADD COLUMN kpi_enabled tinyint(1) NOT NULL DEFAULT 0;

-- Giá trị KPI đã dùng khi tính phiếu lương (khoảng ngày, phiên bản bộ, từng biến) để đối chiếu; phiếu đã duyệt không đổi theo.
ALTER TABLE payrolls ADD COLUMN kpi_snapshot mediumtext DEFAULT NULL;

-- period_type: MONTHLY | QUARTERLY | YEARLY; calc_months = các tháng tính kết quả, vd. '3,6,9,12'.
-- view_role_ids / write_role_ids: JSON mảng id vai trò (NULL / rỗng = chỉ người có KPI_MANAGE).
CREATE TABLE kpi_sets (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  code varchar(20) NOT NULL,
  name varchar(120) NOT NULL,
  description varchar(500) DEFAULT NULL,
  period_type varchar(10) NOT NULL,
  calc_months varchar(40) NOT NULL,
  view_role_ids varchar(500) DEFAULT NULL,
  write_role_ids varchar(500) DEFAULT NULL,
  self_entry tinyint(1) NOT NULL DEFAULT 0,
  active tinyint(1) NOT NULL DEFAULT 1,
  version int NOT NULL DEFAULT 1,
  deleted tinyint(1) NOT NULL DEFAULT 0,
  code_key varchar(20) GENERATED ALWAYS AS (IF(deleted, NULL, code)) VIRTUAL,
  created_by bigint DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_kpi_set_code (company_id, code_key),
  KEY idx_kpi_set_company (company_id, active),
  CONSTRAINT fk_kpi_set_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE kpi_set_versions (
  id bigint NOT NULL AUTO_INCREMENT,
  set_id bigint NOT NULL,
  version int NOT NULL,
  spec_json mediumtext NOT NULL,
  created_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_kpi_set_version (set_id, version),
  CONSTRAINT fk_kpi_version_set FOREIGN KEY (set_id) REFERENCES kpi_sets (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Áp dụng bộ KPI cho nhân viên theo khoảng ngày (to_date NULL = chưa kết thúc); cùng bộ không chồng ngày (kiểm trong service).
CREATE TABLE kpi_assignments (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  set_id bigint NOT NULL,
  employee_id bigint NOT NULL,
  from_date date NOT NULL,
  to_date date DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_kpi_assign_set (set_id, employee_id),
  KEY idx_kpi_assign_employee (employee_id, from_date),
  CONSTRAINT fk_kpi_assign_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
  CONSTRAINT fk_kpi_assign_set FOREIGN KEY (set_id) REFERENCES kpi_sets (id) ON DELETE CASCADE,
  CONSTRAINT fk_kpi_assign_employee FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Mục tiêu của từng người theo từng chỉ tiêu, ở THÁNG TÍNH (period_year / period_month = tháng có kết quả, vd. quý 1 → tháng 3).
CREATE TABLE kpi_targets (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  set_id bigint NOT NULL,
  employee_id bigint NOT NULL,
  period_year int NOT NULL,
  period_month int NOT NULL,
  indicator_code varchar(20) NOT NULL,
  target decimal(20,4) NOT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_kpi_target (set_id, employee_id, period_year, period_month, indicator_code),
  KEY idx_kpi_target_company (company_id, period_year, period_month),
  CONSTRAINT fk_kpi_target_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
  CONSTRAINT fk_kpi_target_set FOREIGN KEY (set_id) REFERENCES kpi_sets (id) ON DELETE CASCADE,
  CONSTRAINT fk_kpi_target_employee FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Bản ghi KPI: một lần ghi của một nhân viên tại một ngày (hằng ngày / mỗi lần phát sinh / một lần cuối tháng đều là bản ghi có ngày).
CREATE TABLE kpi_entries (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  set_id bigint NOT NULL,
  set_version int NOT NULL,
  employee_id bigint NOT NULL,
  entry_date date NOT NULL,
  values_json mediumtext NOT NULL,
  created_by bigint DEFAULT NULL,
  deleted tinyint(1) NOT NULL DEFAULT 0,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_kpi_entry_set_date (company_id, set_id, entry_date),
  KEY idx_kpi_entry_employee (employee_id, entry_date),
  CONSTRAINT fk_kpi_entry_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
  CONSTRAINT fk_kpi_entry_set FOREIGN KEY (set_id) REFERENCES kpi_sets (id) ON DELETE CASCADE,
  CONSTRAINT fk_kpi_entry_employee FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Quyền: KPI_SELF (xem KPI của mình, nhóm riêng để không kéo theo KPI_VIEW), KPI_VIEW (theo phạm vi phòng ban), KPI_MANAGE (dựng bộ, gán, đặt mục tiêu, bật / tắt).
INSERT INTO permissions (code, description, module, required_rule) VALUES
('KPI_SELF', 'Xem KPI của chính mình', 'KPI', NULL),
('KPI_VIEW', 'Xem KPI của nhân viên (theo phạm vi phòng ban)', 'KPI', NULL),
('KPI_MANAGE', 'Dựng bộ KPI, gán KPI cho nhân viên, đặt mục tiêu, bật / tắt KPI', 'KPI', 'KPI_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code IN ('KPI_SELF', 'KPI_VIEW', 'KPI_MANAGE')
WHERE r.name = 'Admin' AND r.deleted = 0;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code = 'KPI_SELF'
WHERE r.is_default = 1 AND r.deleted = 0 AND r.name <> 'Admin';
