-- Phiếu lương theo khoảng ngày tuỳ chọn (từ ngày – đến ngày), ngoài phiếu theo tháng (docs/thiet-ke/phieu-luong-khoang-ngay.md).
-- period_type: MONTHLY (kỳ lương của tháng, như cũ) | CUSTOM (khoảng ngày do người dùng chọn; year / month = tháng của ngày cuối để xếp danh sách).
-- Mỗi NV chỉ một phiếu MONTHLY / tháng (monthly_key) và không có hai phiếu cùng khoảng ngày; chống chồng ngày kiểm ở PayrollService.
ALTER TABLE payrolls ADD COLUMN period_type enum('MONTHLY','CUSTOM') NOT NULL DEFAULT 'MONTHLY';

ALTER TABLE payrolls
  ADD COLUMN monthly_key varchar(7) GENERATED ALWAYS AS (IF(period_type = 'MONTHLY', CONCAT(`year`, '-', LPAD(`month`, 2, '0')), NULL)) VIRTUAL,
  ADD UNIQUE KEY uq_payroll_monthly (employee_id, monthly_key),
  ADD UNIQUE KEY uq_payroll_period (employee_id, period_from, period_to),
  DROP INDEX uq_payroll;
