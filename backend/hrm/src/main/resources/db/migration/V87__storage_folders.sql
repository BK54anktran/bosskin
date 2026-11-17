-- Thư mục do người dùng tự tạo trong màn Quản lý file (khu vực "File của công ty"); các thư mục theo loại tệp là cố định, không nằm ở đây.
-- Chỉ có khoá ngoại tới companies và tới chính nó / sổ tệp (bảng lõi), không tới bảng của module nào.
CREATE TABLE storage_folders (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  company_id  BIGINT       NOT NULL,
  parent_id   BIGINT       DEFAULT NULL,
  name        VARCHAR(100) NOT NULL,
  created_by  BIGINT       DEFAULT NULL,
  created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY ix_storage_folder (company_id, parent_id),
  CONSTRAINT fk_storage_folder_company FOREIGN KEY (company_id) REFERENCES companies (id),
  CONSTRAINT fk_storage_folder_parent FOREIGN KEY (parent_id) REFERENCES storage_folders (id)
);

ALTER TABLE storage_files
  ADD COLUMN folder_id BIGINT DEFAULT NULL,
  ADD KEY ix_storage_file_folder (folder_id),
  ADD CONSTRAINT fk_storage_file_folder FOREIGN KEY (folder_id) REFERENCES storage_folders (id);
