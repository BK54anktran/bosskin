-- Chấm công khuôn mặt: công ty có thể BẮT BUỘC (chưa đăng ký khuôn mặt thì không tự chấm công được). Mặc định không bắt buộc.
ALTER TABLE companies ADD COLUMN face_required tinyint(1) NOT NULL DEFAULT 0;
