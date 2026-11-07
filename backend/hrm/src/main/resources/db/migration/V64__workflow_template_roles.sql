-- Mẫu đơn Quy trình: giới hạn vai trò được gửi / được xem (JSON mảng id vai trò; NULL = không giới hạn)
ALTER TABLE workflow_templates
    ADD COLUMN submit_role_ids VARCHAR(500) NULL,
    ADD COLUMN view_role_ids   VARCHAR(500) NULL;
