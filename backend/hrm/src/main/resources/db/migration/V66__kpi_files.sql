-- V66: tệp / ảnh đính kèm bản ghi KPI (trường loại FILE). entry_id NULL = đã tải lên nhưng chưa gắn vào bản ghi nào.
-- Tệp nằm ở kho riêng (DocumentStorageService), tải bằng link ký hạn ngắn như tệp quy trình.
CREATE TABLE kpi_files (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  set_id bigint NOT NULL,
  entry_id bigint DEFAULT NULL,
  field_code varchar(20) DEFAULT NULL,
  uploaded_by bigint NOT NULL,
  file_key varchar(255) NOT NULL,
  file_name varchar(255) NOT NULL,
  content_type varchar(100) NOT NULL,
  file_size bigint NOT NULL,
  created_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_kpi_file_entry (entry_id),
  KEY idx_kpi_file_uploader (uploaded_by, entry_id),
  CONSTRAINT fk_kpi_file_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE,
  CONSTRAINT fk_kpi_file_set FOREIGN KEY (set_id) REFERENCES kpi_sets (id) ON DELETE CASCADE,
  CONSTRAINT fk_kpi_file_entry FOREIGN KEY (entry_id) REFERENCES kpi_entries (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
