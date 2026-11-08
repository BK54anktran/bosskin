-- Dữ liệu mẫu cho công ty (08/11/2026): lượt chạy + dấu các dòng do bộ sinh mẫu tạo (để nút "Xoá dữ liệu mẫu" xoá đúng dòng đó).
CREATE TABLE demo_data_runs (
  id            BIGINT      NOT NULL AUTO_INCREMENT,
  company_id    BIGINT      NOT NULL,
  status        VARCHAR(10) NOT NULL,
  by_user_id    BIGINT      NULL,
  started_at    DATETIME(6) NOT NULL,
  finished_at   DATETIME(6) NULL,
  summary_json  TEXT        NULL,
  error_code    VARCHAR(100) NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_demo_run_company (company_id),
  CONSTRAINT fk_demo_run_company FOREIGN KEY (company_id) REFERENCES companies (id)
);

CREATE TABLE demo_data_marks (
  id          BIGINT      NOT NULL AUTO_INCREMENT,
  company_id  BIGINT      NOT NULL,
  table_name  VARCHAR(64) NOT NULL,
  row_id      BIGINT      NOT NULL,
  kind        VARCHAR(10) NOT NULL,
  marked_at   DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_demo_mark (table_name, row_id),
  KEY ix_demo_mark_company (company_id, kind),
  CONSTRAINT fk_demo_mark_company FOREIGN KEY (company_id) REFERENCES companies (id)
);
