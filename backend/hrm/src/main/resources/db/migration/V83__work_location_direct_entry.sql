-- Địa điểm nhập trực tiếp tại ca (khi công ty tắt "Quản lý địa điểm"): dòng ẩn, không hiện ở danh mục / menu / Excel,
-- gộp theo tên + vị trí + bán kính (mã sinh từ các giá trị đó).
ALTER TABLE work_locations ADD COLUMN direct_entry tinyint(1) NOT NULL DEFAULT 0;
