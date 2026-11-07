-- V55: công tắc công ty bật / tắt quy trình tự tạo (Cài đặt công ty → Quy trình). Mặc định bật; tắt → ẩn menu và API quy trình trả 403.
ALTER TABLE companies ADD COLUMN workflow_enabled tinyint(1) NOT NULL DEFAULT 1;
