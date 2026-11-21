-- Phút làm việc theo từng ô 1 giờ lúc duyệt công (JSON); NULL = công chưa có (bù bằng việc chạy riêng)
ALTER TABLE attendances ADD COLUMN snap_hour_minutes text NULL;
