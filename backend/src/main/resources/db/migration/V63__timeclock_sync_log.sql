-- V63: nhật ký đồng bộ máy chấm công (docs/thiet-ke/may-cham-cong.md, mục "Nhật ký đồng bộ").
-- Mỗi lần server gọi máy (kiểu thăm dò: tự động hoặc bấm "Gọi ngay") ghi một dòng: kết quả, mã lỗi, số lượt theo trạng thái, thời gian chạy.
-- Máy kiểu streaming (WebSocket, MQTT) chỉ ghi lúc đổi trạng thái (mở / đóng phiên, nối được, đổi mã lỗi), không ghi từng tin — lượt quẹt đã có ở timeclock_punches.
-- Không chứa bí mật hay mã nhân viên. Dòng cũ tự dọn theo app.timeclock.log-retention-days (mặc định 90 ngày).
CREATE TABLE timeclock_sync_logs (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  device_id bigint NOT NULL,
  at datetime(6) NOT NULL,
  kind varchar(10) NOT NULL,
  run_by varchar(10) NOT NULL,
  user_id bigint DEFAULT NULL,
  ok tinyint(1) NOT NULL,
  error_code varchar(100) DEFAULT NULL,
  note varchar(100) DEFAULT NULL,
  received int NOT NULL DEFAULT 0,
  applied int NOT NULL DEFAULT 0,
  duplicate int NOT NULL DEFAULT 0,
  unmapped int NOT NULL DEFAULT 0,
  rejected int NOT NULL DEFAULT 0,
  existing int NOT NULL DEFAULT 0,
  invalid int NOT NULL DEFAULT 0,
  duration_ms int NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_sync_log_device (device_id, at),
  KEY idx_sync_log_company (company_id, at),
  CONSTRAINT fk_sync_log_device FOREIGN KEY (device_id) REFERENCES timeclock_devices (id) ON DELETE CASCADE,
  CONSTRAINT fk_sync_log_company FOREIGN KEY (company_id) REFERENCES companies (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
