-- V41: quản lý nhận báo khi nhân viên VẮNG (quá giờ vào ca N phút mà chưa check-in).
--  * users.notif_absent_alert / notif_absent_minutes: công tắc + số phút chờ (NULL = mặc định 15, hợp lệ 5–120).
--  * shift_assignments.absent_alert_sent_at: đánh dấu đã báo vắng cho phân ca này (mỗi phân ca đúng một lần;
--    việc nền chiếm bằng UPDATE ... WHERE absent_alert_sent_at IS NULL nên chạy nhiều instance vẫn không gửi trùng).
ALTER TABLE `users`
  ADD COLUMN `notif_absent_alert` tinyint(1) NOT NULL DEFAULT 0 AFTER `notif_early_leave_alert`,
  ADD COLUMN `notif_absent_minutes` int DEFAULT NULL AFTER `notif_absent_alert`;

ALTER TABLE `shift_assignments`
  ADD COLUMN `absent_alert_sent_at` datetime(6) DEFAULT NULL AFTER `check_out_notif_sent_at`;
