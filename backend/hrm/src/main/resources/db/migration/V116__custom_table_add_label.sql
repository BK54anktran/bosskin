-- Nhãn nút thêm dòng do công ty tự đặt (trống = chữ mặc định "Thêm dòng")
ALTER TABLE custom_tables ADD COLUMN add_label VARCHAR(40) NULL;
