-- Phiếu lương tháng tạo trước khi có period_from / period_to (NULL) không bị kiểm tra chồng ngày bắt được.
-- Điền khoảng ngày theo ngày chốt kỳ lương hiện tại của công ty (giống PayrollPeriod.of): cutoff <= 1 → 01..cuối tháng,
-- ngược lại cutoff của tháng trước .. cutoff - 1 của tháng này (ngày vượt số ngày của tháng thì lấy ngày cuối tháng).
UPDATE payrolls p
  JOIN employees e ON e.id = p.employee_id
  JOIN companies c ON c.id = e.company_id
SET p.period_from = IF(c.payroll_cutoff_day <= 1,
        STR_TO_DATE(CONCAT(p.`year`, '-', p.`month`, '-01'), '%Y-%m-%d'),
        DATE_ADD(DATE_SUB(STR_TO_DATE(CONCAT(p.`year`, '-', p.`month`, '-01'), '%Y-%m-%d'), INTERVAL 1 MONTH),
                 INTERVAL (LEAST(c.payroll_cutoff_day,
                     DAY(LAST_DAY(DATE_SUB(STR_TO_DATE(CONCAT(p.`year`, '-', p.`month`, '-01'), '%Y-%m-%d'), INTERVAL 1 MONTH)))) - 1) DAY)),
    p.period_to = IF(c.payroll_cutoff_day <= 1,
        LAST_DAY(STR_TO_DATE(CONCAT(p.`year`, '-', p.`month`, '-01'), '%Y-%m-%d')),
        DATE_ADD(STR_TO_DATE(CONCAT(p.`year`, '-', p.`month`, '-01'), '%Y-%m-%d'),
                 INTERVAL (LEAST(c.payroll_cutoff_day - 1,
                     DAY(LAST_DAY(STR_TO_DATE(CONCAT(p.`year`, '-', p.`month`, '-01'), '%Y-%m-%d')))) - 1) DAY))
WHERE p.period_from IS NULL OR p.period_to IS NULL;
