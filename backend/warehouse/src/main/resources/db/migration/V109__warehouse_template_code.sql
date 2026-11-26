-- Mẫu phiếu có mã (duy nhất theo công ty, như mã hàng / mã kho): khoá để nhập / xuất Excel; mỗi công ty tự đặt bộ mẫu riêng.
ALTER TABLE `wh_voucher_templates` ADD COLUMN `code` varchar(30) NULL AFTER `company_id`;
UPDATE `wh_voucher_templates` SET `code` = CONCAT('MAU-', `id`);
ALTER TABLE `wh_voucher_templates` MODIFY COLUMN `code` varchar(30) NOT NULL;
ALTER TABLE `wh_voucher_templates`
  ADD COLUMN `code_key` varchar(30) GENERATED ALWAYS AS (IF(`deleted`, NULL, `code`)) VIRTUAL,
  ADD UNIQUE KEY `uq_wh_tpl_company_code` (`company_id`, `code_key`);
