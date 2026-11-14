-- Ghi nhớ đăng nhập lâu: công ty bật chức năng, từng tài khoản tự chọn 30 ngày / 90 ngày / vĩnh viễn.
-- NULL / chức năng tắt = như cũ (refresh token theo app.jwt.refresh-expiration, 7 ngày).
ALTER TABLE companies ADD COLUMN remember_login_enabled tinyint(1) NOT NULL DEFAULT 0;
ALTER TABLE users ADD COLUMN remember_login_days int DEFAULT NULL;
