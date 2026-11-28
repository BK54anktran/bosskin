-- Đánh dấu có mặt thủ công (không ca, không giờ vào / ra): công tắc theo công ty (mặc định tắt) + cờ trên dòng công.
ALTER TABLE companies ADD COLUMN manual_present_enabled tinyint(1) NOT NULL DEFAULT 0;
ALTER TABLE attendances ADD COLUMN manual_present tinyint(1) NOT NULL DEFAULT 0;
