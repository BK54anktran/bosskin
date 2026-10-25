-- Công tắc thông báo theo loại cho từng tài khoản: danh sách mã loại đang TẮT, cách nhau bằng dấu phẩy (NULL = bật hết,
-- giữ nguyên hành vi hiện tại). Mã hợp lệ: User.NOTIF_CATEGORIES.
ALTER TABLE users ADD COLUMN notif_muted varchar(255) NULL;
