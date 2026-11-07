-- V60: máy chấm công "chung" (docs/thiet-ke/may-cham-cong.md, mục Cổng chung): máy / phần mềm của hãng bất kỳ đẩy dữ liệu qua HTTP,
-- hoặc nhập file xuất của máy; cách đọc dữ liệu do công ty khai báo (mapping_json) thay vì viết riêng cho từng hãng.
--
-- serial_no: máy loại chung không có số serial → cho phép NULL (khoá duy nhất vẫn áp cho máy có serial).
-- ingest_token_hash: băm SHA-256 của mã bí mật trong địa chỉ nhận dữ liệu của máy loại chung (mã gốc chỉ hiện một lần lúc tạo / tạo lại).
-- mapping_json: cách đọc dữ liệu (định dạng, tên trường / cột, định dạng giờ, múi giờ); dùng cho cả nhận qua HTTP lẫn nhập file.

ALTER TABLE timeclock_devices
  MODIFY serial_no varchar(40) DEFAULT NULL,
  ADD COLUMN ingest_token_hash varchar(64) DEFAULT NULL,
  ADD COLUMN mapping_json text DEFAULT NULL,
  ADD UNIQUE KEY uq_timeclock_device_token (ingest_token_hash);
