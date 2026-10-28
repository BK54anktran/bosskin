-- V62: nền tảng kết nối máy chấm công đa giao thức (docs/thiet-ke/may-cham-cong.md, mục "Nền tảng kết nối").
-- V59–V61 đã đẩy lên nhánh dev nên KHÔNG sửa; mọi thay đổi lược đồ của đợt này nằm ở đây. Các cột pull_* (V61) là trạng thái
-- chung của MỌI driver kiểu thăm dò (HTTP_PULL, ZK_TCP…): lịch gọi, lần gọi gần nhất, lỗi gần nhất, mốc đã lấy tới.
--
-- driver_json: cấu hình riêng của driver mới (WEBSOCKET, MQTT, ZK_TCP) — không chứa bí mật; HTTP_PULL vẫn dùng pull_json.
-- secrets_json: map "tên bí mật → bản mã AES-GCM" (driver cần nhiều bí mật: mật khẩu, comm key, token…), không bao giờ trả ra API.
-- config_version / config_updated_*: phiên bản + người / lúc sửa cấu hình gần nhất; driver kiểu streaming khởi động lại phiên khi phiên bản đổi.
-- last_sync_ok_at / last_error_at: tách "đồng bộ thành công gần nhất" và "lỗi gần nhất" khỏi "lần gọi gần nhất" (pull_last_at).
-- last_event_at: streaming — lượt quẹt / tin sự kiện gần nhất; last_seen_at (V59) = bằng chứng còn sống gần nhất (tin, pong, phản hồi hợp lệ).
-- stream_owner / stream_lease_until: giữ chỗ cho việc nghe liên tục — chỉ một instance nghe một máy; hết hạn thì instance khác nhận.
--
-- timeclock_punches.source_ref: mã bản ghi do nguồn cấp (nếu có) để chống trùng không chỉ dựa vào giờ; source_type: loại sự kiện nguồn
-- (chỉ để tham khảo, hướng vào / ra của máy vẫn không được tin); source_device: mã thiết bị nguồn (nếu một nguồn gộp nhiều máy).

ALTER TABLE timeclock_devices
  ADD COLUMN driver_json text DEFAULT NULL,
  ADD COLUMN secrets_json text DEFAULT NULL,
  ADD COLUMN config_version int NOT NULL DEFAULT 1,
  ADD COLUMN config_updated_by bigint DEFAULT NULL,
  ADD COLUMN config_updated_at datetime(6) DEFAULT NULL,
  ADD COLUMN last_sync_ok_at datetime(6) DEFAULT NULL,
  ADD COLUMN last_error_at datetime(6) DEFAULT NULL,
  ADD COLUMN last_event_at datetime(6) DEFAULT NULL,
  ADD COLUMN stream_owner varchar(64) DEFAULT NULL,
  ADD COLUMN stream_lease_until datetime(6) DEFAULT NULL,
  ADD KEY idx_timeclock_device_stream (active, stream_lease_until);

ALTER TABLE timeclock_punches
  ADD COLUMN source_ref varchar(64) DEFAULT NULL,
  ADD COLUMN source_type varchar(20) DEFAULT NULL,
  ADD COLUMN source_device varchar(64) DEFAULT NULL,
  ADD UNIQUE KEY uq_timeclock_punch_ref (device_id, source_ref);
