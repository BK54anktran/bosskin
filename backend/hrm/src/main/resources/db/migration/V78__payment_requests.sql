-- V78: quản lý đề nghị thanh toán + gói dịch vụ của công ty (system admin, 11/2026; thiết kế: docs/thiet-ke/de-nghi-thanh-toan.md).
--
-- Đây là SỔ NỘI BỘ của BossKin: phiếu "Đề nghị thanh toán" gửi khách trước khi thu tiền, KHÔNG phải hoá đơn GTGT (hoá đơn điện tử phát hành ở hệ thống khác,
-- chỉ ghi lại số hiệu ở einvoice_no để đối chiếu).
--
-- * billing_items            bảng giá theo chức năng (đồng / người / tháng); giá được CHÉP vào dòng phiếu / gói lúc dùng nên đổi giá không đổi phiếu cũ.
-- * billing_subscriptions    gói của từng công ty: số người, kỳ, các mục đã chọn (JSON chép tên + giá). Chỉ để theo dõi, không tự khoá công ty khi hết kỳ.
-- * payment_requests (+ lines, counters)  phiếu. Số phiếu chỉ cấp khi chuyển sang SENT (nháp xoá được nên không để lỗ hổng số).
--
-- payment_requests.company_ref_id CỐ Ý không đặt tên company_id và không có khoá ngoại: chứng từ kế toán phải giữ lại khi công ty bị xoá dữ liệu theo thời hạn lưu
-- (CompanyPurgeService xoá mọi bảng có cột company_id hoặc khoá ngoại tới bảng thuộc công ty; ba bảng phiếu còn nằm trong SKIP của nó). Tên khách được chép vào phiếu.
-- billing_subscriptions thì có company_id + khoá ngoại nên bị xoá cùng công ty.
-- Tiền là số nguyên đồng (VND). Mọi cột có DEFAULT khớp Java (tools/ops/check_db_defaults.py).
CREATE TABLE billing_items (
  id bigint NOT NULL AUTO_INCREMENT,
  code varchar(30) NOT NULL,
  name varchar(150) NOT NULL,
  unit_price bigint NOT NULL DEFAULT 0,
  active tinyint(1) NOT NULL DEFAULT 1,
  sort_order int NOT NULL DEFAULT 0,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_billing_item_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE billing_subscriptions (
  id bigint NOT NULL AUTO_INCREMENT,
  company_id bigint NOT NULL,
  seats int NOT NULL DEFAULT 1,
  period_from date DEFAULT NULL,
  period_to date DEFAULT NULL,
  items_json text NOT NULL,
  note varchar(500) DEFAULT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_billing_subscription_company (company_id),
  KEY idx_billing_subscription_end (period_to),
  CONSTRAINT fk_billing_subscription_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE payment_requests (
  id bigint NOT NULL AUTO_INCREMENT,
  number varchar(20) DEFAULT NULL,
  company_ref_id bigint DEFAULT NULL,
  customer_name varchar(200) NOT NULL,
  customer_tax_code varchar(30) DEFAULT NULL,
  customer_address varchar(300) DEFAULT NULL,
  issue_date date NOT NULL,
  due_date date DEFAULT NULL,
  period_from date DEFAULT NULL,
  period_to date DEFAULT NULL,
  subtotal bigint NOT NULL DEFAULT 0,
  tax_percent int NOT NULL DEFAULT 0,
  tax_amount bigint NOT NULL DEFAULT 0,
  total bigint NOT NULL DEFAULT 0,
  status varchar(12) NOT NULL DEFAULT 'DRAFT',
  sent_at datetime(6) DEFAULT NULL,
  paid_at date DEFAULT NULL,
  paid_amount bigint DEFAULT NULL,
  payment_method varchar(30) DEFAULT NULL,
  payment_note varchar(300) DEFAULT NULL,
  einvoice_no varchar(40) DEFAULT NULL,
  note varchar(500) DEFAULT NULL,
  created_by bigint DEFAULT NULL,
  deleted tinyint(1) NOT NULL DEFAULT 0,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_payment_request_number (number),
  KEY idx_payment_request_status (status, due_date),
  KEY idx_payment_request_company (company_ref_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE payment_request_lines (
  id bigint NOT NULL AUTO_INCREMENT,
  request_id bigint NOT NULL,
  line_no int NOT NULL,
  item_code varchar(30) DEFAULT NULL,
  name varchar(150) NOT NULL,
  seats int NOT NULL DEFAULT 1,
  unit_price bigint NOT NULL DEFAULT 0,
  months int NOT NULL DEFAULT 1,
  amount bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_payment_request_line_request (request_id, line_no),
  CONSTRAINT fk_payment_request_line_request FOREIGN KEY (request_id) REFERENCES payment_requests (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Bộ đếm số phiếu theo năm (khoá dòng bằng SELECT … FOR UPDATE, như employee_code_counters).
CREATE TABLE payment_request_counters (
  year int NOT NULL,
  last_seq int NOT NULL DEFAULT 0,
  PRIMARY KEY (year)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
