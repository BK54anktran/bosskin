-- Ảnh chụp lúc chấm công bằng khuôn mặt (mức 1): lưu ở kho tệp riêng tư (S3 / thư mục local) qua DocumentStorageService, chỉ giữ KHOÁ tệp ở dòng công.
-- Công tắc công ty mặc định TẮT; ảnh tự xoá sau punch_photo_days ngày (job nền 03:50 giờ VN).
ALTER TABLE companies
  ADD COLUMN punch_photo_enabled tinyint(1) NOT NULL DEFAULT 0,
  ADD COLUMN punch_photo_days    int        NOT NULL DEFAULT 90;

ALTER TABLE attendances
  ADD COLUMN check_in_photo_key  varchar(255) DEFAULT NULL,
  ADD COLUMN check_out_photo_key varchar(255) DEFAULT NULL;
