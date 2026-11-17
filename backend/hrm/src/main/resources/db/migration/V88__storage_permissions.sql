-- Quyền riêng cho khu vực "File của công ty" của màn Quản lý file (trước đó dùng chung quyền cài đặt công ty).
-- Xem / tải · Tải lên + tạo thư mục · Đổi tên + xoá. Tải lên và Quản lý cần có Xem (required_rule).
-- Các loại tệp của module khác (tài liệu, KPI, quy trình, lịch sử Excel) vẫn theo quyền của module đó.
INSERT INTO permissions (code, description, module, required_rule) VALUES
('STORAGE_VIEW', 'Xem và tải file trong mục File của công ty', 'STORAGE', NULL),
('STORAGE_UPLOAD', 'Tạo thư mục và tải file lên mục File của công ty', 'STORAGE', 'STORAGE_VIEW'),
('STORAGE_MANAGE', 'Đổi tên và xoá file, thư mục trong mục File của công ty', 'STORAGE', 'STORAGE_VIEW');

-- Giữ nguyên hành vi hiện tại: vai trò / tài khoản đang có quyền cài đặt công ty (nay là điều kiện duy nhất) được cấp đủ 3 quyền mới.
INSERT INTO role_permissions (role_id, permission_id)
SELECT DISTINCT rp.role_id, n.id FROM role_permissions rp
JOIN permissions o ON o.id = rp.permission_id AND o.code = 'COMPANY_SETTING_MANAGE'
JOIN permissions n ON n.code IN ('STORAGE_VIEW', 'STORAGE_UPLOAD', 'STORAGE_MANAGE');

INSERT INTO user_permissions (user_id, permission_id)
SELECT DISTINCT up.user_id, n.id FROM user_permissions up
JOIN permissions o ON o.id = up.permission_id AND o.code = 'COMPANY_SETTING_MANAGE'
JOIN permissions n ON n.code IN ('STORAGE_VIEW', 'STORAGE_UPLOAD', 'STORAGE_MANAGE');
