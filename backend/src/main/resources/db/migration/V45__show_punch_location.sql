-- Công tắc công ty: hiện ghim vị trí lúc tự chấm ở bảng công / theo ngày của quản lý (mặc định bật như hiện tại)
ALTER TABLE companies ADD COLUMN show_punch_location tinyint(1) NOT NULL DEFAULT 1;
