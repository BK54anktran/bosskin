-- V42: quản lý nhận báo khi nhân viên QUÊN CHECK-OUT (có check-in nhưng quá giờ ra ca N phút vẫn chưa check-out).
--  * users.notif_missed_checkout_alert / notif_missed_checkout_minutes: công tắc + số phút chờ (NULL = mặc định 15, hợp lệ 5–120).
--  * shift_assignments.missed_checkout_alert_sent_at: đánh dấu đã báo cho phân ca này (mỗi phân ca đúng một lần;
--    việc nền chiếm bằng UPDATE ... WHERE missed_checkout_alert_sent_at IS NULL — độc lập với cột báo vắng của V41).
ALTER TABLE `users`
  ADD COLUMN `notif_missed_checkout_alert` tinyint(1) NOT NULL DEFAULT 0 AFTER `notif_absent_minutes`,
  ADD COLUMN `notif_missed_checkout_minutes` int DEFAULT NULL AFTER `notif_missed_checkout_alert`;

ALTER TABLE `shift_assignments`
  ADD COLUMN `missed_checkout_alert_sent_at` datetime(6) DEFAULT NULL AFTER `absent_alert_sent_at`;
