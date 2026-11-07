-- Nhắc lịch dùng thử (29/10/2026): mỗi (công ty, mốc 20/10/3/1 ngày, ngày hết hạn) nhắc đúng MỘT lần.
-- Việc nền chiếm chỗ bằng INSERT IGNORE vào bảng này rồi mới gửi (an toàn khi chạy nhiều instance / khởi động lại giữa ngày).
-- expires_on nằm trong khoá để công ty được gia hạn (đổi ngày hết hạn) thì nhắc lại theo ngày mới.
CREATE TABLE `trial_reminders` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `company_id` bigint NOT NULL,
  `milestone` int NOT NULL,
  `expires_on` date NOT NULL,
  `sent_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_trial_reminder` (`company_id`, `milestone`, `expires_on`),
  CONSTRAINT `fk_trial_reminder_company` FOREIGN KEY (`company_id`) REFERENCES `companies` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
