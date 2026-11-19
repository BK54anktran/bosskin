-- Kiểm tra IP mạng khi tự chấm công (chỉ GẮN CỜ, không chặn): công ty khai danh sách IP / CIDR được phép; phòng ban có thể khai riêng
-- (không khai thì lấy của phòng cha → công ty), giống thứ tự của kiểm tra vị trí GPS. Công tắc công ty mặc định TẮT.
ALTER TABLE companies
  ADD COLUMN ip_check_enabled tinyint(1) NOT NULL DEFAULT 0,
  ADD COLUMN allowed_ips      text       NULL;

ALTER TABLE departments
  ADD COLUMN allowed_ips text NULL;

-- Kết quả của từng lượt chấm: IP máy gọi + MATCH | MISMATCH (NULL = không áp dụng / chưa cấu hình danh sách).
ALTER TABLE attendances
  ADD COLUMN check_in_ip         varchar(45) NULL,
  ADD COLUMN check_in_ip_result  varchar(10) NULL,
  ADD COLUMN check_out_ip        varchar(45) NULL,
  ADD COLUMN check_out_ip_result varchar(10) NULL;
