-- Đơn giá giờ tăng ca riêng của từng khung giờ trong bậc lương (NULL = dùng đơn giá thường của khung)
ALTER TABLE salary_grade_bands ADD COLUMN ot_rate decimal(15,2) NULL;
