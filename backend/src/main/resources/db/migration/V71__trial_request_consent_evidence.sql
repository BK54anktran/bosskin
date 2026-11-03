-- Bằng chứng đồng ý của người gửi form dùng thử: thời điểm đồng ý + phiên bản chính sách bảo vệ dữ liệu đang áp dụng lúc đó.
-- Dòng cũ (trước V71) để NULL: lúc đó chưa lưu bằng chứng.
ALTER TABLE `trial_requests`
  ADD COLUMN `consent_at` datetime(6) DEFAULT NULL AFTER `ip`,
  ADD COLUMN `consent_policy_version` varchar(20) DEFAULT NULL AFTER `consent_at`;
