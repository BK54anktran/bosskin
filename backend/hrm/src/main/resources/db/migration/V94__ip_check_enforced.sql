-- Chặn chấm công khi sai IP mạng (mặc định tắt = chỉ gắn cờ)
ALTER TABLE companies ADD COLUMN ip_check_enforced tinyint(1) NOT NULL DEFAULT 0;
