-- V57: dùng thử tự động 30 ngày từ trang giới thiệu.
-- companies.plan: ACTIVE (đang sử dụng — mọi công ty có sẵn) | TRIAL (dùng thử, hết hạn ở trial_expires_at thì khoá đăng nhập, giữ dữ liệu;
-- system admin chuyển ACTIVE hoặc đổi ngày để gia hạn). signup_email = email khách đăng ký dùng thử (unique, chống tạo trùng).
ALTER TABLE companies
  ADD COLUMN plan varchar(10) NOT NULL DEFAULT 'ACTIVE',
  ADD COLUMN trial_expires_at date NULL,
  ADD COLUMN signup_email varchar(150) NULL,
  ADD UNIQUE KEY uq_company_signup_email (signup_email);

-- Yêu cầu đăng ký dùng thử chờ xác nhận email: token chỉ lưu dạng băm SHA-256, hết hạn sau 24 giờ.
CREATE TABLE trial_signups (
  id bigint NOT NULL AUTO_INCREMENT,
  email varchar(150) NOT NULL,
  full_name varchar(100) NOT NULL,
  company_name varchar(150) NOT NULL,
  phone varchar(30) NULL,
  language varchar(5) NOT NULL DEFAULT 'vi',
  token_hash varchar(64) NOT NULL,
  status varchar(12) NOT NULL DEFAULT 'PENDING',   -- PENDING | COMPLETED
  expires_at datetime NOT NULL,
  company_id bigint NULL,
  ip varchar(64) NULL,
  created_at datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  completed_at datetime NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uq_trial_signup_token (token_hash),
  KEY ix_trial_signup_email (email),
  CONSTRAINT fk_trial_signup_company FOREIGN KEY (company_id) REFERENCES companies (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
