-- Phòng ban mặc định "Chưa phân phòng ban": nhân viên tạo mới không chọn phòng ban thì gán vào phòng này
-- (tạo lúc cần, mỗi công ty tối đa một phòng có cờ này). Cột employees.department_id vẫn NOT NULL.
ALTER TABLE departments ADD COLUMN is_unassigned tinyint(1) NOT NULL DEFAULT 0;
