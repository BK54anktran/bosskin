-- Bậc lương theo tháng: BASE_RATE = lương cả tháng (đơn giá ngày = BASE_RATE / STANDARD_WORK_DAYS)
ALTER TABLE salary_grades
    MODIFY COLUMN pay_type ENUM('DAILY','HOURLY','MONTHLY') NOT NULL DEFAULT 'DAILY';
