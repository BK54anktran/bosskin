-- Thông báo đẩy tới NHIỀU thiết bị của một tài khoản (điện thoại + máy tính...): bỏ ràng buộc "mỗi tài khoản một thiết bị".
-- Một token vẫn chỉ thuộc một tài khoản (uk_fcm_tokens_token). Khoá ngoại cần một chỉ mục theo user_id nên tạo chỉ mục thường trước khi gỡ chỉ mục duy nhất.
ALTER TABLE `fcm_tokens` ADD INDEX `idx_fcm_tokens_user` (`user_id`);
ALTER TABLE `fcm_tokens` DROP INDEX `uk_fcm_tokens_user`;
