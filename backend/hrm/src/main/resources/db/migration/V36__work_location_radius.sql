-- Địa điểm làm việc làm vùng chấm công của ca: toạ độ + bán kính (m). Ca gắn địa điểm có toạ độ thì chấm vào / ra phải trong vòng tròn này
-- (thay vị trí công ty / phòng ban / nhân viên cho ca đó). Địa điểm không có toạ độ thì không giới hạn.
ALTER TABLE work_locations ADD COLUMN radius_meters int NOT NULL DEFAULT 100;
