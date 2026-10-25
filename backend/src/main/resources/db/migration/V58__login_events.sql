-- Nhật ký đăng nhập & mật khẩu: mọi lần đăng nhập thành công / sai / bị khoá / bị chặn, mở khoá, đổi và đặt lại mật khẩu.
-- Tách khỏi audit_logs vì lần đăng nhập sai không có người dùng đăng nhập và phải ghi được cả khi yêu cầu bị từ chối.
CREATE TABLE `login_events` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `event_type` varchar(30) NOT NULL,
  `account_type` enum('USER','SYSTEM_ADMIN') NOT NULL DEFAULT 'USER',
  `email` varchar(150) DEFAULT NULL,
  `user_id` bigint DEFAULT NULL,
  `company_id` bigint DEFAULT NULL,
  `actor_email` varchar(150) DEFAULT NULL,
  `reason` varchar(60) DEFAULT NULL,
  `detail` varchar(500) DEFAULT NULL,
  `ip` varchar(64) DEFAULT NULL,
  `user_agent` varchar(255) DEFAULT NULL,
  `request_id` varchar(64) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_login_events_company_time` (`company_id`, `created_at`),
  KEY `idx_login_events_email_time` (`email`, `created_at`),
  KEY `idx_login_events_type_time` (`event_type`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
