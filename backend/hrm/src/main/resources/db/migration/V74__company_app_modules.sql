-- Công tắc cấp module cho từng công ty (hệ sinh thái nhiều app: HRM, SALES, WAREHOUSE...).
-- enabled_modules = danh sách mã module BẬT, cách nhau dấu phẩy; NULL = mặc định (chỉ các module khai báo defaultEnabled, hiện là HRM).
-- Tính năng của module đang tắt coi như tắt hết (Company.disabledFeatureSet); cột disabled_features giữ nguyên công tắc từng tính năng.
ALTER TABLE companies ADD COLUMN enabled_modules VARCHAR(200) NULL;
