-- V61: máy chấm công loại "server gọi vào máy" (vendor HTTP_PULL): server định kỳ gọi một địa chỉ HTTP của máy / phần mềm hãng để lấy
-- lượt quẹt; cách đọc phản hồi dùng lại mapping_json (V60). Máy ở mạng nội bộ cần server tới được (cùng mạng / VPN / mở cổng).
--
-- pull_json: cấu hình gọi (địa chỉ, phương thức, header, thân, kiểu xác thực, tên đăng nhập, chu kỳ, cửa sổ thời gian) — KHÔNG chứa mật khẩu.
-- pull_secret: mật khẩu / token đã mã hoá AES-GCM (khoá lấy từ JWT_SECRET), không bao giờ trả ra API.
-- pull_next_at: lần gọi kế tiếp; việc nền "chiếm" mốc này bằng UPDATE có điều kiện nên nhiều instance không gọi trùng.
-- pull_last_at / pull_last_error: kết quả lần gọi gần nhất (mã lỗi ngắn, null = thành công; `truncated` = lấy chưa hết vì chạm giới hạn trang).
-- pull_cursor: mốc đã lấy tới (giờ địa phương công ty). Lần gọi sau lấy từ (pull_cursor − 30 phút) chứ không phải cả cửa sổ; lần lỗi không đẩy mốc,
-- lần bị cắt (hết trang mà chưa hết dữ liệu) đẩy mốc tới giờ của lượt quẹt mới nhất đã đọc nên lần sau lấy tiếp, không bỏ sót.

ALTER TABLE timeclock_devices
  ADD COLUMN pull_json text DEFAULT NULL,
  ADD COLUMN pull_secret varchar(500) DEFAULT NULL,
  ADD COLUMN pull_next_at datetime(6) DEFAULT NULL,
  ADD COLUMN pull_last_at datetime(6) DEFAULT NULL,
  ADD COLUMN pull_last_error varchar(100) DEFAULT NULL,
  ADD COLUMN pull_cursor datetime(6) DEFAULT NULL,
  ADD KEY idx_timeclock_device_pull (vendor, active, pull_next_at);
