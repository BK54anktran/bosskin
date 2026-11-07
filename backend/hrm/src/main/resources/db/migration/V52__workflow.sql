-- Quy trình tự tạo (đợt 1): công ty tự dựng mẫu đơn (các ô nhập, kể cả tệp / ảnh) + chuỗi duyệt tuần tự.
-- Mẫu lưu dạng JSON (fields_json / steps_json); mỗi đơn chụp lại bản mẫu lúc gửi (đổi mẫu không ảnh hưởng đơn đang chạy).
CREATE TABLE workflow_templates (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  name varchar(120) NOT NULL,
  description varchar(500) DEFAULT NULL,
  fields_json mediumtext NOT NULL,
  steps_json mediumtext NOT NULL,
  active tinyint(1) NOT NULL DEFAULT 1,
  version int NOT NULL DEFAULT 1,
  deleted tinyint(1) NOT NULL DEFAULT 0,
  created_by bigint DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_workflow_template_company (company_id, active),
  CONSTRAINT fk_workflow_template_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- status: PENDING (chờ duyệt) | NEEDS_INFO (trả về người gửi bổ sung) | APPROVED | REJECTED | CANCELLED.
CREATE TABLE workflow_requests (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  template_id bigint NOT NULL,
  template_name varchar(120) NOT NULL,
  template_version int NOT NULL,
  fields_json mediumtext NOT NULL,
  steps_json mediumtext NOT NULL,
  requester_user_id bigint NOT NULL,
  requester_employee_id bigint DEFAULT NULL,
  requester_name varchar(150) NOT NULL,
  values_json mediumtext NOT NULL,
  status enum('PENDING','NEEDS_INFO','APPROVED','REJECTED','CANCELLED') NOT NULL DEFAULT 'PENDING',
  current_step int NOT NULL DEFAULT 0,
  finished_at datetime(6) DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_workflow_request_company (company_id, status, created_at),
  KEY idx_workflow_request_requester (requester_user_id, created_at),
  KEY idx_workflow_request_template (template_id),
  CONSTRAINT fk_workflow_request_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
  CONSTRAINT fk_workflow_request_template FOREIGN KEY (template_id) REFERENCES workflow_templates (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Người được duyệt ở bước hiện tại của đơn (tính lại mỗi khi sang bước mới): "chờ tôi duyệt" = dòng của tôi ở current_step.
CREATE TABLE workflow_approvers (
  id bigint NOT NULL AUTO_INCREMENT,
  request_id bigint NOT NULL,
  step_index int NOT NULL,
  user_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_workflow_approver (request_id, step_index, user_id),
  KEY idx_workflow_approver_user (user_id, step_index),
  CONSTRAINT fk_workflow_approver_request FOREIGN KEY (request_id) REFERENCES workflow_requests (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE workflow_actions (
  id bigint NOT NULL AUTO_INCREMENT,
  request_id bigint NOT NULL,
  step_index int NOT NULL,
  actor_user_id bigint NOT NULL,
  actor_name varchar(150) NOT NULL,
  action enum('SUBMIT','APPROVE','REJECT','REQUEST_INFO','RESUBMIT','CANCEL') NOT NULL,
  note varchar(1000) DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_workflow_action_request (request_id, id),
  CONSTRAINT fk_workflow_action_request FOREIGN KEY (request_id) REFERENCES workflow_requests (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Tệp / ảnh đính kèm: tải lên trước (request_id NULL), gắn vào đơn khi gửi. file_key là khoá kho riêng tư, không phải URL.
CREATE TABLE workflow_files (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  request_id bigint DEFAULT NULL,
  field_key varchar(40) DEFAULT NULL,
  uploaded_by bigint NOT NULL,
  file_key varchar(255) NOT NULL,
  file_name varchar(255) NOT NULL,
  content_type varchar(100) NOT NULL,
  file_size bigint NOT NULL,
  created_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_workflow_file_request (request_id),
  KEY idx_workflow_file_uploader (uploaded_by, request_id),
  CONSTRAINT fk_workflow_file_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
  CONSTRAINT fk_workflow_file_request FOREIGN KEY (request_id) REFERENCES workflow_requests (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Quyền: WORKFLOW_SUBMIT = gửi đơn + xem đơn của mình (người được chỉ định duyệt không cần quyền riêng);
-- WORKFLOW_MANAGE = tạo / sửa mẫu, xem mọi đơn của công ty.
INSERT INTO permissions (code, description, module, required_rule) VALUES
('WORKFLOW_SUBMIT', 'Gửi đơn theo quy trình tự tạo của công ty', 'WORKFLOW', NULL),
('WORKFLOW_MANAGE', 'Tạo / sửa quy trình và mẫu đơn, xem mọi đơn quy trình', 'WORKFLOW', 'WORKFLOW_SUBMIT');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code IN ('WORKFLOW_SUBMIT', 'WORKFLOW_MANAGE')
WHERE r.name = 'Admin' AND r.deleted = 0;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code = 'WORKFLOW_SUBMIT'
WHERE r.is_default = 1 AND r.deleted = 0 AND r.name <> 'Admin';
