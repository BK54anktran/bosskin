-- Chiếm lượt việc nền khi chạy nhiều bản API cùng lúc (11/2026): mỗi (job_key, run_key) chỉ một bản chiếm được.
-- Bản nào INSERT IGNORE thành công (1 dòng) thì làm việc, bản khác bỏ qua (xem core/service/JobClaimService).
-- Cùng cách với trial_reminders nhưng dùng chung cho mọi việc nền không có dấu "đã làm" riêng ở dữ liệu nghiệp vụ.
-- Không khoá ngoại: khoá chạy không thuộc công ty nào; dòng cũ được dọn tự động (JobClaimService.purgeOld).
CREATE TABLE `job_run_claims` (
  `job_key` varchar(80) NOT NULL,
  `run_key` varchar(160) NOT NULL,
  `claimed_at` datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`job_key`, `run_key`),
  KEY `idx_job_run_claims_at` (`claimed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
