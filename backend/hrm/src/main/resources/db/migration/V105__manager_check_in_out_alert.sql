-- Quản lý nhận thông báo mỗi lần nhân viên mình quản lý trực tiếp check-in / check-out (mặc định tắt, quản lý tự bật ở Thông báo → Cài đặt).
ALTER TABLE `users`
  ADD COLUMN `notif_check_in_alert` tinyint(1) NOT NULL DEFAULT 0 AFTER `notif_early_leave_alert`,
  ADD COLUMN `notif_check_out_alert` tinyint(1) NOT NULL DEFAULT 0 AFTER `notif_check_in_alert`;
