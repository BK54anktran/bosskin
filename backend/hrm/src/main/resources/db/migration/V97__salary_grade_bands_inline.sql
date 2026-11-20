-- Khung giờ khai thẳng trong bậc lương: mã (tên biến công thức) + tên nằm ở salary_grade_bands, không còn trỏ danh mục time_bands.
-- Dữ liệu đã chép sang từ time_bands nên bỏ cột time_band_id (clean schema).
-- TODO: drop after deploy (migration riêng, sau khi chủ dự án đồng ý): bảng time_bands, salary_grade_band_rates, cột attendances.snap_band_hours,
-- companies.time_band_enabled — đã không còn code đọc / ghi.
ALTER TABLE salary_grade_bands ADD COLUMN code varchar(30) NULL, ADD COLUMN name varchar(100) NULL;
UPDATE salary_grade_bands g JOIN time_bands b ON b.id = g.time_band_id SET g.code = b.code, g.name = b.name;
ALTER TABLE salary_grade_bands MODIFY code varchar(30) NOT NULL, MODIFY name varchar(100) NOT NULL;
-- Thứ tự quan trọng: khoá ngoại fk_sgb_grade cần một chỉ mục bắt đầu bằng salary_grade_id, nên thêm khoá mới TRƯỚC khi bỏ khoá cũ.
ALTER TABLE salary_grade_bands ADD UNIQUE KEY uq_sgb_grade_code (salary_grade_id, code);
ALTER TABLE salary_grade_bands DROP FOREIGN KEY fk_sgb_band;
ALTER TABLE salary_grade_bands DROP INDEX uq_sgb_grade_band;
ALTER TABLE salary_grade_bands DROP COLUMN time_band_id;

-- Bỏ quyền TIME_BAND_MANAGE (không còn tính năng khung giờ ở cài đặt công ty): các bảng gán quyền theo khoá ngoại / mã quyền đều dọn theo.
DELETE FROM role_permission_dept_scopes WHERE permission_code = 'TIME_BAND_MANAGE';
DELETE FROM user_permission_dept_scopes WHERE permission_code = 'TIME_BAND_MANAGE';
DELETE FROM permissions WHERE code = 'TIME_BAND_MANAGE';
