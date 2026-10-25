-- V54: quyền xem mọi đơn quy trình tách riêng (WORKFLOW_VIEW) — có phạm vi phòng ban như các quyền *_VIEW khác.
-- Ở nhóm riêng "WORKFLOW_VIEW" để PermissionConsistencyService không tự thêm Xem cho mọi vai trò có quyền Gửi đơn.
-- WORKFLOW_MANAGE (dựng mẫu) yêu cầu có WORKFLOW_VIEW; phạm vi phòng ban đã cấu hình trên WORKFLOW_MANAGE chuyển sang WORKFLOW_VIEW.
INSERT INTO permissions (code, description, module, required_rule) VALUES
('WORKFLOW_VIEW', 'Xem mọi đơn quy trình của công ty (theo phạm vi phòng ban)', 'WORKFLOW_VIEW', NULL);

UPDATE permissions SET description = 'Tạo / sửa quy trình và mẫu đơn', required_rule = 'WORKFLOW_VIEW' WHERE code = 'WORKFLOW_MANAGE';

INSERT INTO role_permissions (role_id, permission_id)
SELECT DISTINCT rp.role_id, v.id FROM role_permissions rp
JOIN permissions m ON m.id = rp.permission_id AND m.code = 'WORKFLOW_MANAGE'
JOIN permissions v ON v.code = 'WORKFLOW_VIEW';

INSERT INTO user_permissions (user_id, permission_id)
SELECT DISTINCT up.user_id, v.id FROM user_permissions up
JOIN permissions m ON m.id = up.permission_id AND m.code = 'WORKFLOW_MANAGE'
JOIN permissions v ON v.code = 'WORKFLOW_VIEW';

UPDATE role_permission_dept_scopes SET permission_code = 'WORKFLOW_VIEW' WHERE permission_code = 'WORKFLOW_MANAGE';
UPDATE user_permission_dept_scopes SET permission_code = 'WORKFLOW_VIEW' WHERE permission_code = 'WORKFLOW_MANAGE';
