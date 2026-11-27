-- Số bảng dữ liệu tuỳ biến tối đa của công ty (system admin đặt; mặc định 20)
ALTER TABLE companies ADD COLUMN custom_table_limit INT NOT NULL DEFAULT 20;
