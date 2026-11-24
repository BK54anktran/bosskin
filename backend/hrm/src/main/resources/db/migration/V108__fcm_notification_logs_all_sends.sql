-- V108: fcm_notification_logs ghi MỌI lượt máy chủ gửi lên FCM (trước chỉ ghi nhắc ca / check-in / check-out).
--  * Cột riêng của nhắc ca (shift_name, shift_start, work_date, minutes_before) gộp vào `data` (JSON) — bảng thuộc lõi, không giữ khái niệm nhân sự.
--  * Thêm: type (loại thông báo), title, status mở rộng (SUCCESS | FAILED | SKIPPED), error_code (mã FCM), message_id (FCM trả về),
--    token_dropped (token chết đã bị gỡ), duration_ms (thời gian gọi FCM).
--  * Không lưu token đầy đủ nữa: chỉ 16 ký tự cuối (token là thông tin định danh thiết bị) — cũng cho dòng cũ.
--  * user_id cho phép NULL (lượt gửi không gắn tài khoản).
ALTER TABLE `fcm_notification_logs`
  ADD COLUMN `type` varchar(40) DEFAULT NULL COMMENT 'loại thông báo (SHIFT_REMINDER, TEST, ...)' AFTER `user_id`,
  ADD COLUMN `title` varchar(200) DEFAULT NULL AFTER `type`,
  ADD COLUMN `data` varchar(1000) DEFAULT NULL COMMENT 'JSON {khoá: giá trị} đi kèm (ca, ngày công...)' AFTER `title`,
  ADD COLUMN `token_tail` varchar(16) DEFAULT NULL COMMENT '16 ký tự cuối của FCM token' AFTER `data`,
  ADD COLUMN `error_code` varchar(60) DEFAULT NULL COMMENT 'mã lỗi FCM (UNREGISTERED, QUOTA_EXCEEDED...) hoặc NOT_CONFIGURED / NO_TOKEN' AFTER `status`,
  ADD COLUMN `message_id` varchar(200) DEFAULT NULL COMMENT 'mã tin FCM trả về khi gửi thành công' AFTER `error_message`,
  ADD COLUMN `token_dropped` tinyint(1) NOT NULL DEFAULT 0 COMMENT 'FCM báo token chết, đã gỡ khỏi fcm_tokens' AFTER `message_id`,
  ADD COLUMN `duration_ms` int DEFAULT NULL AFTER `token_dropped`;

UPDATE `fcm_notification_logs` SET
  `type` = IF(`minutes_before` = 0, 'CHECK_IN_OUT_REMINDER', 'SHIFT_REMINDER'),
  `data` = CAST(JSON_OBJECT('shiftName', `shift_name`, 'shiftStart', TIME_FORMAT(`shift_start`, '%H:%i'),
                            'workDate', CAST(`work_date` AS CHAR), 'minutesBefore', `minutes_before`) AS CHAR),
  `token_tail` = RIGHT(`fcm_token`, 16);

ALTER TABLE `fcm_notification_logs`
  DROP COLUMN `shift_name`,
  DROP COLUMN `shift_start`,
  DROP COLUMN `work_date`,
  DROP COLUMN `minutes_before`,
  DROP COLUMN `fcm_token`,
  MODIFY `user_id` bigint DEFAULT NULL,
  MODIFY `type` varchar(40) NOT NULL,
  MODIFY `status` varchar(20) NOT NULL COMMENT 'SUCCESS | FAILED | SKIPPED',
  ADD KEY `idx_fcm_logs_user` (`user_id`, `id`),
  ADD KEY `idx_fcm_logs_sent` (`sent_at`),
  ADD KEY `idx_fcm_logs_status` (`status`, `sent_at`);
