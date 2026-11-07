-- Khối thông tin đầu phiếu lương do công ty tự khai báo (thay 5 dòng mặc định khi có)
ALTER TABLE salary_formulas ADD COLUMN display_vars JSON NULL;
ALTER TABLE payrolls ADD COLUMN display_entries JSON NULL;
