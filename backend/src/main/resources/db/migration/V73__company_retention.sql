-- Tự xoá dữ liệu theo thời hạn lưu (RetentionService, mặc định TẮT):
--   deactivated_at = lúc công ty bị vô hiệu hoá (toggle active → false); NULL khi đang hoạt động.
--   purged_at      = lúc đã xoá dữ liệu công ty (dòng companies còn lại chỉ giữ mã / đuôi, đã ẩn danh); công ty đã xoá không bị xử lý lại.
ALTER TABLE `companies`
  ADD COLUMN `deactivated_at` datetime(6) DEFAULT NULL,
  ADD COLUMN `purged_at` datetime(6) DEFAULT NULL;
-- Công ty đã bị vô hiệu hoá từ trước: bắt đầu đếm hạn từ lúc triển khai (không xoá ngay).
UPDATE `companies` SET `deactivated_at` = NOW(6) WHERE `active` = 0;
