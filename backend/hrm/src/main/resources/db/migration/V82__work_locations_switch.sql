-- Tách công tắc "Quản lý địa điểm" (menu + danh mục địa điểm) khỏi "Ca làm gắn địa điểm" (shift_location_enabled).
-- Công ty đang bật chức năng cũ giữ nguyên hành vi: cả hai công tắc cùng bật.
ALTER TABLE companies ADD COLUMN work_locations_enabled tinyint(1) NOT NULL DEFAULT 0;
UPDATE companies SET work_locations_enabled = shift_location_enabled;
