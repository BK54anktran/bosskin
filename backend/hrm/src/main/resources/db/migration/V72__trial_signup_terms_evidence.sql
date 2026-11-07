-- Bằng chứng khách đồng ý Điều khoản dịch vụ khi kích hoạt tài khoản dùng thử: thời điểm + phiên bản điều khoản lúc đó.
-- Tách riêng với đồng ý xử lý dữ liệu (trial_requests.consent_*, V71). Dòng cũ (trước V72) để NULL.
ALTER TABLE `trial_signups`
  ADD COLUMN `terms_accepted_at` datetime(6) DEFAULT NULL AFTER `completed_at`,
  ADD COLUMN `terms_version` varchar(20) DEFAULT NULL AFTER `terms_accepted_at`;
