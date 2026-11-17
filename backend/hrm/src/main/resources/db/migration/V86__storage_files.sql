-- Sổ tệp lưu trữ (S3 / thư mục local): mỗi tệp một dòng, nhớ kích thước để thống kê dung lượng theo công ty / loại mà không phải liệt kê kho.
-- Không có khoá ngoại tới bảng của module nào (chỉ tới companies) — module nào ghi tệp cũng đăng ký được.
CREATE TABLE storage_files (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  company_id    BIGINT        NOT NULL,
  storage_key   VARCHAR(500)  NOT NULL,
  category      VARCHAR(30)   NOT NULL,
  file_name     VARCHAR(255)  DEFAULT NULL,
  content_type  VARCHAR(100)  DEFAULT NULL,
  size_bytes    BIGINT        NOT NULL DEFAULT 0,
  created_by    BIGINT        DEFAULT NULL,
  created_at    DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  deleted_at    DATETIME(6)   DEFAULT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_storage_key (storage_key),
  KEY ix_storage_company (company_id, deleted_at, category),
  CONSTRAINT fk_storage_company FOREIGN KEY (company_id) REFERENCES companies (id)
);
