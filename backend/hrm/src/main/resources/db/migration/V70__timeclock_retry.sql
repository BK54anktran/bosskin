-- V70: thử lại có lùi dần cho máy chấm công kiểu thăm dò (HTTP_PULL, ZK_TCP).
-- pull_fail_count: số lần đồng bộ lỗi LIÊN TIẾP (0 = lần gần nhất thành công). Lỗi → lần gọi kế tiếp sau min(chu kỳ, 30 giây × 2^(số lần lỗi − 1))
-- thay vì chờ trọn một chu kỳ; thành công → về 0. Cấu hình hạn yêu cầu (timeoutSeconds) và thử lại tức thì (maxRetries) nằm trong pull_json.
ALTER TABLE timeclock_devices
  ADD COLUMN pull_fail_count int NOT NULL DEFAULT 0;
