-- Đơn giá giờ tăng ca cơ bản của bậc lương theo giờ (NULL = dùng đơn giá cơ bản); dùng cho giờ OT nằm ngoài mọi khung giờ của bậc
ALTER TABLE salary_grades ADD COLUMN base_ot_rate decimal(15,2) NULL;
