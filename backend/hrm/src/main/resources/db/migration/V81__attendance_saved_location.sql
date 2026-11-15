-- Đánh dấu "địa điểm đã lưu": lúc tự chấm vào / ra có toạ độ nằm trong bán kính của một địa điểm làm việc đang dùng (gần nhất nếu nhiều vòng chồng nhau)
-- thì dòng công ghi nhận địa điểm đó (lượt vào và lượt ra riêng). NULL = ngoài mọi địa điểm đã lưu / không có toạ độ / công ty tắt chức năng địa điểm.
-- Địa điểm bị xoá (xoá mềm) thì dòng công vẫn giữ liên kết; xoá cứng (không xảy ra ở app) → SET NULL.
ALTER TABLE attendances
  ADD COLUMN check_in_location_id bigint DEFAULT NULL,
  ADD COLUMN check_out_location_id bigint DEFAULT NULL,
  ADD CONSTRAINT fk_attendance_in_location FOREIGN KEY (check_in_location_id) REFERENCES work_locations (id) ON DELETE SET NULL,
  ADD CONSTRAINT fk_attendance_out_location FOREIGN KEY (check_out_location_id) REFERENCES work_locations (id) ON DELETE SET NULL;
