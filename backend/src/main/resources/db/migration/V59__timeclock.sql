-- V59: kết nối máy chấm công (docs/thiet-ke/may-cham-cong.md).
--
-- timeclock_devices: máy của công ty, nhận biết bằng số serial (máy họ ZKTeco / ADMS chỉ gửi số serial, không có mật khẩu).
-- Máy đã có lượt quẹt không xoá được (chỉ tắt: active = 0) để lượt quẹt cũ luôn có tên máy.
-- timeclock_punches: lượt quẹt thô từ máy, giữ lại để xử lý lại; mỗi lượt có trạng thái (đã ghi vào công / trùng / chưa gán mã / bị từ chối).
-- employees.timeclock_code: mã (PIN) của nhân viên trên máy — dùng chung cho mọi máy của công ty.
-- Công thức ghép lượt quẹt vào dòng công nằm ở code (AttendancePunchService), không lưu hướng vào / ra của máy.

CREATE TABLE timeclock_devices (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  vendor varchar(20) NOT NULL DEFAULT 'ZK_ADMS',
  serial_no varchar(40) NOT NULL,
  name varchar(100) NOT NULL,
  active tinyint(1) NOT NULL DEFAULT 1,
  -- Chỉ nhận lượt quẹt từ ngày này: máy mới kết nối có thể đẩy cả lịch sử cũ, không để tự tạo công cho các tháng đã qua.
  accept_from date NOT NULL,
  last_seen_at datetime(6) DEFAULT NULL,
  last_ip varchar(45) DEFAULT NULL,
  last_punch_at datetime DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_timeclock_device_serial (serial_no),
  KEY idx_timeclock_device_company (company_id, active),
  CONSTRAINT fk_timeclock_device_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

ALTER TABLE employees
  ADD COLUMN timeclock_code varchar(32) DEFAULT NULL,
  ADD COLUMN timeclock_code_key varchar(32) GENERATED ALWAYS AS (IF(deleted, NULL, timeclock_code)) VIRTUAL,
  ADD UNIQUE KEY uq_employee_timeclock_code (company_id, timeclock_code_key);

-- status: APPLIED (đã ghi vào dòng công) | DUPLICATE (quẹt lặp trong vài chục giây) | UNMAPPED (mã chưa gán cho nhân viên) | REJECTED (reason = mã lỗi).
CREATE TABLE timeclock_punches (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  device_id bigint NOT NULL,
  code varchar(32) NOT NULL,
  punched_at datetime NOT NULL,
  raw varchar(255) DEFAULT NULL,
  employee_id bigint DEFAULT NULL,
  status enum('APPLIED','DUPLICATE','UNMAPPED','REJECTED') NOT NULL,
  reason varchar(60) DEFAULT NULL,
  attendance_id bigint DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_timeclock_punch (device_id, code, punched_at),
  KEY idx_timeclock_punch_company_time (company_id, punched_at),
  KEY idx_timeclock_punch_code (company_id, code, status),
  KEY idx_timeclock_punch_employee (employee_id, punched_at),
  CONSTRAINT fk_timeclock_punch_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
  CONSTRAINT fk_timeclock_punch_device FOREIGN KEY (device_id) REFERENCES timeclock_devices (id) ON DELETE CASCADE,
  CONSTRAINT fk_timeclock_punch_employee FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE SET NULL,
  CONSTRAINT fk_timeclock_punch_attendance FOREIGN KEY (attendance_id) REFERENCES attendances (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Quyền: xem (theo phạm vi phòng ban của nhân viên) và quản lý (thêm máy, gán mã chưa ánh xạ, xử lý lại). Cùng nhóm TIMECLOCK.
INSERT INTO permissions (code, description, module, required_rule) VALUES
('TIMECLOCK_VIEW', 'Xem máy chấm công và lượt quẹt (theo phạm vi phòng ban)', 'TIMECLOCK', NULL),
('TIMECLOCK_MANAGE', 'Thêm / sửa máy chấm công, gán mã chưa ánh xạ, xử lý lại lượt quẹt', 'TIMECLOCK', 'TIMECLOCK_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code IN ('TIMECLOCK_VIEW', 'TIMECLOCK_MANAGE')
WHERE r.name = 'Admin' AND r.deleted = 0;
