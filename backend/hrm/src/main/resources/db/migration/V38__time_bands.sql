-- Khung giờ tính công / đơn giá theo khung (docs/thiet-ke/khung-gio-tinh-cong.md).
--
-- Công ty tự khai báo số khung giờ tuỳ ý trong ngày (vd. 07:00–17:00, 17:00–22:00, 22:00–05:00 qua nửa đêm), mỗi khung có TÊN BIẾN do
-- công ty đặt (code). Khi duyệt công, giờ làm (thường + tăng ca) được chia theo khung và lưu dạng phút ở attendances.snap_band_hours;
-- lương dùng biến <CODE> / <CODE>_OT / <CODE>_RATE (đơn giá lấy từ bậc lương) và BAND_PAY / BAND_OT_PAY.
-- Hai lớp bật / tắt như địa điểm làm việc: tính năng TIME_BAND (system admin, companies.disabled_features) và công tắc công ty
-- companies.time_band_enabled (mặc định tắt). Khung đã tạo không xoá, chỉ ngừng dùng (active = 0) để công đã duyệt và công thức cũ vẫn hợp lệ.
ALTER TABLE companies ADD COLUMN time_band_enabled tinyint(1) NOT NULL DEFAULT 0;

CREATE TABLE time_bands (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  code varchar(30) NOT NULL,
  name varchar(100) NOT NULL,
  start_time time NOT NULL,
  end_time time NOT NULL,
  sort_order int NOT NULL DEFAULT 0,
  active tinyint(1) NOT NULL DEFAULT 1,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_time_band_company_code (company_id, code),
  KEY idx_time_band_company (company_id, active),
  CONSTRAINT fk_time_band_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Giờ theo khung của từng công đã duyệt: {"CODE":{"m":phút thường,"ot":phút tăng ca}} (NULL = chưa có / tính năng tắt lúc duyệt).
ALTER TABLE attendances ADD COLUMN snap_band_hours text DEFAULT NULL;

-- Đơn giá mỗi giờ của bậc lương theo từng khung.
CREATE TABLE salary_grade_band_rates (
  id bigint NOT NULL AUTO_INCREMENT,
  salary_grade_id bigint NOT NULL,
  time_band_id bigint NOT NULL,
  rate decimal(15,2) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_grade_band (salary_grade_id, time_band_id),
  CONSTRAINT fk_gbr_grade FOREIGN KEY (salary_grade_id) REFERENCES salary_grades (id) ON DELETE CASCADE,
  CONSTRAINT fk_gbr_band FOREIGN KEY (time_band_id) REFERENCES time_bands (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Quyền quản lý khung giờ: chỉ Admin của công ty (quyền xem lấy theo PAYROLL_VIEW).
INSERT INTO permissions (code, description, module, required_rule) VALUES
('TIME_BAND_MANAGE', 'Bật / cấu hình khung giờ tính công (đơn giá theo khung ở bậc lương)', 'PAYROLL', 'PAYROLL_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code = 'TIME_BAND_MANAGE'
WHERE r.name = 'Admin' AND r.deleted = 0;
