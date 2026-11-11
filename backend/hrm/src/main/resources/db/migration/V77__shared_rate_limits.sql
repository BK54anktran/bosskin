-- Chạy nhiều bản API (11/2026): bộ đếm chống dò mật khẩu và giới hạn tần suất dùng chung giữa các bản, thay cho bộ nhớ từng bản.
-- login_attempts: một dòng / tài khoản (email, system admin có tiền tố "system:"); thời điểm lưu theo UTC (đồng hồ của LoginAttemptService).
-- rate_limit_hits: mỗi lượt gọi một dòng theo "xô" (vd. trial:<ip>, maplink:<userId>); đếm trong cửa sổ trượt. Dòng cũ được dọn tự động.
CREATE TABLE `login_attempts` (
  `email_key` varchar(190) NOT NULL,
  `failures` int NOT NULL DEFAULT 0,
  `window_start` datetime(6) NOT NULL,
  `locked_until` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`email_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `rate_limit_hits` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `bucket` varchar(160) NOT NULL,
  `hit_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_rate_limit_bucket_at` (`bucket`, `hit_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
