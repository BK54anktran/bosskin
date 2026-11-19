-- Chấm công bằng khuôn mặt (web, mức 2 cách A): trình duyệt tính vector đặc trưng, máy chủ chỉ lưu (mã hoá) và so khớp.
-- Công tắc công ty mặc định TẮT. Ngưỡng = khoảng cách Euclid tối đa coi là khớp. FLAG = cho chấm nhưng gắn cờ; BLOCK = chặn.
ALTER TABLE companies
  ADD COLUMN face_punch_enabled   tinyint(1)    NOT NULL DEFAULT 0,
  ADD COLUMN face_match_threshold decimal(4,3)  NOT NULL DEFAULT 0.500,
  ADD COLUMN face_on_mismatch     varchar(10)   NOT NULL DEFAULT 'FLAG';

-- Mẫu khuôn mặt của nhân viên (dữ liệu sinh trắc học: mã hoá AES-GCM bằng FACE_SECRET, không bao giờ trả ra API / log / Excel).
CREATE TABLE employee_face_templates (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  company_id      BIGINT       NOT NULL,
  employee_id     BIGINT       NOT NULL,
  template        TEXT         NOT NULL,
  key_id          VARCHAR(20)  NOT NULL,
  model_version   VARCHAR(40)  NOT NULL,
  consent_at      DATETIME(6)  NOT NULL,
  consent_version VARCHAR(20)  NOT NULL,
  created_at      DATETIME(6)  NOT NULL,
  updated_at      DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_face_employee (employee_id),
  KEY ix_face_company (company_id),
  CONSTRAINT fk_face_company  FOREIGN KEY (company_id)  REFERENCES companies (id),
  CONSTRAINT fk_face_employee FOREIGN KEY (employee_id) REFERENCES employees (id)
);

-- Kết quả so khớp của từng lượt chấm (NULL = không áp dụng): MATCH | MISMATCH | NO_TEMPLATE.
ALTER TABLE attendances
  ADD COLUMN check_in_face_result    varchar(12)  DEFAULT NULL,
  ADD COLUMN check_in_face_distance  decimal(5,3) DEFAULT NULL,
  ADD COLUMN check_out_face_result   varchar(12)  DEFAULT NULL,
  ADD COLUMN check_out_face_distance decimal(5,3) DEFAULT NULL;

-- Quyền: tự đăng ký / xoá mẫu của mình; quản lý mẫu của người khác. Cấp theo quyền đang có để giữ nguyên người dùng hiện tại.
INSERT INTO permissions (code, description, module, required_rule) VALUES
('FACE_SELF', 'Đăng ký và xoá mẫu khuôn mặt của chính mình để chấm công', 'FACE', 'ATTENDANCE_SELF'),
('FACE_MANAGE', 'Xoá mẫu khuôn mặt của nhân viên khác và xem kết quả so khớp', 'FACE', NULL);

INSERT INTO role_permissions (role_id, permission_id)
SELECT DISTINCT rp.role_id, n.id FROM role_permissions rp
JOIN permissions o ON o.id = rp.permission_id AND o.code = 'ATTENDANCE_SELF'
JOIN permissions n ON n.code = 'FACE_SELF';
INSERT INTO user_permissions (user_id, permission_id)
SELECT DISTINCT up.user_id, n.id FROM user_permissions up
JOIN permissions o ON o.id = up.permission_id AND o.code = 'ATTENDANCE_SELF'
JOIN permissions n ON n.code = 'FACE_SELF';

INSERT INTO role_permissions (role_id, permission_id)
SELECT DISTINCT rp.role_id, n.id FROM role_permissions rp
JOIN permissions o ON o.id = rp.permission_id AND o.code = 'COMPANY_SETTING_MANAGE'
JOIN permissions n ON n.code = 'FACE_MANAGE';
INSERT INTO user_permissions (user_id, permission_id)
SELECT DISTINCT up.user_id, n.id FROM user_permissions up
JOIN permissions o ON o.id = up.permission_id AND o.code = 'COMPANY_SETTING_MANAGE'
JOIN permissions n ON n.code = 'FACE_MANAGE';
