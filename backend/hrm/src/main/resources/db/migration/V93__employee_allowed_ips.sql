-- Danh sách IP mạng được phép riêng của từng nhân viên (kiểm tra IP chấm công, chỉ gắn cờ); NULL = theo phòng ban / công ty
ALTER TABLE employees ADD COLUMN allowed_ips TEXT NULL;
