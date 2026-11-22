-- Xử lý ghi chú lúc chấm công: tính năng ATT_NOTE_HANDLE (system admin bật cho từng công ty), quyền riêng, đánh dấu "đã xử lý" kèm ghi chú xử lý.
-- Công ty đã có từ trước: tắt tính năng (system admin phải bật). Công ty mới: tắt sẵn qua FeatureModule.defaultOffFeatures().
UPDATE companies SET disabled_features = CONCAT_WS(',', disabled_features, 'ATT_NOTE_HANDLE')
WHERE NOT FIND_IN_SET('ATT_NOTE_HANDLE', COALESCE(disabled_features, ''));

-- Mỗi dòng = một ghi chú (lượt vào hoặc ra của một dòng công) đã được xử lý. Bỏ đánh dấu = xoá dòng (nhật ký thao tác giữ nội dung cũ).
-- note_snapshot là chữ ghi chú lúc xử lý: nhân viên chấm lại làm ghi chú đổi thì dấu cũ không còn áp (hiện lại "Chưa xử lý").
CREATE TABLE attendance_note_handlings (
  id                  BIGINT       NOT NULL AUTO_INCREMENT,
  company_id          BIGINT       NOT NULL,
  attendance_id       BIGINT       NOT NULL,
  kind                ENUM('CHECK_IN','CHECK_OUT') NOT NULL,
  note_snapshot       VARCHAR(255) NOT NULL,
  handled_by_user_id  BIGINT       NOT NULL,
  handled_by_name     VARCHAR(150) NOT NULL,
  handled_at          DATETIME(6)  NOT NULL,
  handle_note         VARCHAR(500) NULL,
  created_at          DATETIME(6)  NOT NULL,
  updated_at          DATETIME(6)  NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_att_note_handling (attendance_id, kind),
  KEY idx_att_note_handling_company (company_id, attendance_id),
  CONSTRAINT fk_att_note_handling_company FOREIGN KEY (company_id) REFERENCES companies (id),
  CONSTRAINT fk_att_note_handling_att FOREIGN KEY (attendance_id) REFERENCES attendances (id),
  CONSTRAINT fk_att_note_handling_user FOREIGN KEY (handled_by_user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO permissions (code, description, module, required_rule) VALUES
('ATTENDANCE_NOTE_HANDLE', 'Xử lý ghi chú chấm công', 'ATTENDANCE', 'ATTENDANCE_VIEW');

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON p.code = 'ATTENDANCE_NOTE_HANDLE'
WHERE r.name = 'Admin' AND r.deleted = 0;
