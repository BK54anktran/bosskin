-- Gỡ phần khung giờ tính công kiểu cũ (đã thay bằng salary_grade_bands từ V96–V97, không còn code đọc / ghi).
-- Xem TODO ở V97. Bảng salary_grade_band_rates trỏ time_bands nên xoá trước.
DROP TABLE salary_grade_band_rates;
DROP TABLE time_bands;
ALTER TABLE attendances DROP COLUMN snap_band_hours;
ALTER TABLE companies DROP COLUMN time_band_enabled;
