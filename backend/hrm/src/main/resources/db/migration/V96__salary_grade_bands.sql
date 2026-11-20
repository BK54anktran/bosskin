-- Khung giờ tính lương theo từng bậc lương theo giờ: mỗi bậc tự đặt giờ (tròn giờ) + đơn giá/giờ cho từng khung (mã khung vẫn là
-- danh mục time_bands). Giờ làm không thuộc khung nào của bậc tính theo giá cơ bản. Lương đọc attendances.snap_hour_minutes (V95).
-- start_hour 0–23; end_hour = start_hour + 1..24 (end_hour > 24 nghĩa là qua nửa đêm).
CREATE TABLE salary_grade_bands (
  id bigint NOT NULL AUTO_INCREMENT,
  salary_grade_id bigint NOT NULL,
  time_band_id bigint NOT NULL,
  start_hour int NOT NULL,
  end_hour int NOT NULL,
  rate decimal(15,2) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_sgb_grade_band (salary_grade_id, time_band_id),
  CONSTRAINT ck_sgb_hours CHECK (start_hour BETWEEN 0 AND 23 AND end_hour > start_hour AND end_hour <= start_hour + 24),
  CONSTRAINT fk_sgb_grade FOREIGN KEY (salary_grade_id) REFERENCES salary_grades (id) ON DELETE CASCADE,
  CONSTRAINT fk_sgb_band FOREIGN KEY (time_band_id) REFERENCES time_bands (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Chép đơn giá khung hiện có (V38). Khung không tròn giờ → giờ bắt đầu = NULL → vi phạm NOT NULL, migration dừng (không tự làm tròn):
-- kiểm dữ liệu trước khi triển khai.
INSERT INTO salary_grade_bands (salary_grade_id, time_band_id, start_hour, end_hour, rate)
SELECT r.salary_grade_id, r.time_band_id,
       CASE WHEN MINUTE(b.start_time) = 0 AND MINUTE(b.end_time) = 0 THEN HOUR(b.start_time) END,
       CASE WHEN b.end_time <= b.start_time THEN HOUR(b.end_time) + 24 ELSE HOUR(b.end_time) END,
       r.rate
FROM salary_grade_band_rates r JOIN time_bands b ON b.id = r.time_band_id;
