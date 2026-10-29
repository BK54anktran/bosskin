-- Xoá HẲN "Công ty test" (mã TEST, đuôi @test.com) do tools/demo/seed_test_company.py tạo, cùng toàn bộ dữ liệu của nó.
-- Không đụng công ty khác. Chạy lại seed_test_company.py sau đó để tạo mới.
--
-- CẢNH BÁO: xoá cứng, không hoàn tác. Sao lưu DB trước (runbook mục 5). Chỉ chạy khi chắc chắn muốn bỏ công ty đang đặt ở @code / @domain bên dưới.
-- Cách chạy: mysql -h <host> -u <user> -p <tên DB> < tools/demo/clear_test_company.sql
--            (hoặc dán cả file vào khung SQL của công cụ quản trị DB). Lược đồ: V58 (cập nhật 26/10/2026: thêm quy trình, khung giờ, địa điểm, thông báo, nhật ký đăng nhập, đăng ký dùng thử).
-- Không xoá file tài liệu đã tải lên kho (S3 / thư mục local, đường dẫn company-<id>/...) — dọn tay nếu cần.
--
-- Khoá ngoại vẫn BẬT: sót bảng nào thì MySQL báo lỗi và không xoá dòng đó (an toàn hơn tắt kiểm tra).
-- Cả file trong một transaction: lỗi giữa chừng → đóng kết nối là huỷ hết.

-- MySQL Workbench bật "safe update" mặc định (lỗi 1175 với UPDATE / DELETE … JOIN) → tắt trong phiên này, bật lại ở cuối.
SET SQL_SAFE_UPDATES = 0;

-- Công ty cần xoá: chỉ sửa HAI dòng dưới (mã + đuôi email). COLLATE để khớp cột, tránh lỗi 1267 khi kết nối Workbench dùng collation khác.
SET @code   := 'TEST'     COLLATE utf8mb4_unicode_ci;
SET @domain := 'test.com' COLLATE utf8mb4_unicode_ci;

SET @cid := (SELECT id FROM companies WHERE code = @code AND domain = @domain);
SELECT IFNULL(CONCAT('Xoá công ty ', @code, ', id = ', @cid), CONCAT('Không có công ty ', @code, ' / ', @domain, ' — không xoá gì')) AS thong_bao;

START TRANSACTION;

-- 1. Gỡ các tham chiếu vòng trong công ty
UPDATE users        SET employee_id = NULL WHERE company_id = @cid;
UPDATE departments  SET manager_id = NULL, parent_id = NULL, work_calendar_id = NULL WHERE company_id = @cid;
UPDATE employees    SET manager_id = NULL WHERE company_id = @cid;
UPDATE roles        SET role_view_department_id = NULL WHERE company_id = @cid;
UPDATE leave_requests SET parent_id = NULL WHERE company_id = @cid;

-- 2. Chấm công, phép, ca
DELETE FROM timeclock_punches WHERE company_id = @cid;
DELETE FROM timeclock_devices WHERE company_id = @cid;
DELETE al FROM attendance_approve_leaves al JOIN attendances a ON a.id = al.attendance_id
  JOIN employees e ON e.id = a.employee_id WHERE e.company_id = @cid;
DELETE al FROM attendance_approve_leaves al JOIN leave_requests r ON r.id = al.leave_request_id WHERE r.company_id = @cid;
DELETE FROM leave_ledger_entries WHERE company_id = @cid;
DELETE FROM leave_requests WHERE company_id = @cid;
DELETE ar FROM attendance_requests ar JOIN employees e ON e.id = ar.employee_id WHERE e.company_id = @cid;
DELETE FROM shift_swap_requests WHERE company_id = @cid;
DELETE x FROM shift_registrations x JOIN shift_registration_rounds r ON r.id = x.round_id WHERE r.company_id = @cid;
DELETE x FROM shift_registration_round_departments x JOIN shift_registration_rounds r ON r.id = x.round_id WHERE r.company_id = @cid;
DELETE FROM shift_registration_rounds WHERE company_id = @cid;
DELETE a FROM attendances a JOIN employees e ON e.id = a.employee_id WHERE e.company_id = @cid;
DELETE sa FROM shift_assignments sa JOIN employees e ON e.id = sa.employee_id WHERE e.company_id = @cid;
DELETE FROM shift_rotations WHERE company_id = @cid;
DELETE ds FROM department_shifts ds JOIN departments d ON d.id = ds.department_id WHERE d.company_id = @cid;
DELETE FROM attendance_period_locks WHERE company_id = @cid;
DELETE FROM leave_grants WHERE company_id = @cid;
DELETE FROM leave_accrual_rules WHERE company_id = @cid;

-- 2b. Quy trình tự tạo (V52+)
DELETE x FROM workflow_actions x JOIN workflow_requests r ON r.id = x.request_id WHERE r.company_id = @cid;
DELETE x FROM workflow_approvers x JOIN workflow_requests r ON r.id = x.request_id WHERE r.company_id = @cid;
DELETE FROM kpi_entries WHERE company_id = @cid;
DELETE FROM kpi_targets WHERE company_id = @cid;
DELETE FROM kpi_assignments WHERE company_id = @cid;
DELETE x FROM kpi_set_versions x JOIN kpi_sets k ON k.id = x.set_id WHERE k.company_id = @cid;
DELETE FROM kpi_sets WHERE company_id = @cid;
DELETE FROM workflow_files WHERE company_id = @cid;
DELETE FROM workflow_requests WHERE company_id = @cid;
DELETE FROM workflow_templates WHERE company_id = @cid;

-- 3. Hồ sơ nhân viên, hợp đồng, lương
DELETE d FROM employee_documents d JOIN employees e ON e.id = d.employee_id WHERE e.company_id = @cid;
DELETE ca FROM contract_allowances ca JOIN labor_contracts c ON c.id = ca.contract_id WHERE c.company_id = @cid;
DELETE cp FROM contract_appendices cp JOIN labor_contracts c ON c.id = cp.contract_id WHERE c.company_id = @cid;
DELETE FROM labor_contracts WHERE company_id = @cid;
DELETE x FROM employee_dependents x JOIN employees e ON e.id = x.employee_id WHERE e.company_id = @cid;
DELETE x FROM employee_locations x JOIN employees e ON e.id = x.employee_id WHERE e.company_id = @cid;
DELETE FROM employee_job_histories WHERE company_id = @cid;
DELETE x FROM profile_edit_requests x JOIN employees e ON e.id = x.employee_id WHERE e.company_id = @cid;
DELETE x FROM salary_histories x JOIN employees e ON e.id = x.employee_id WHERE e.company_id = @cid;
DELETE x FROM payrolls x JOIN employees e ON e.id = x.employee_id WHERE e.company_id = @cid;

-- 4. Tài khoản
DELETE x FROM user_sessions x JOIN users u ON u.id = x.user_id WHERE u.company_id = @cid;
DELETE x FROM user_roles x JOIN users u ON u.id = x.user_id WHERE u.company_id = @cid;
DELETE x FROM user_permissions x JOIN users u ON u.id = x.user_id WHERE u.company_id = @cid;
DELETE x FROM user_permission_dept_scopes x JOIN users u ON u.id = x.user_id WHERE u.company_id = @cid;
DELETE x FROM fcm_notification_logs x JOIN users u ON u.id = x.user_id WHERE u.company_id = @cid;
DELETE x FROM fcm_tokens x JOIN users u ON u.id = x.user_id WHERE u.company_id = @cid;
DELETE x FROM user_notifications x JOIN users u ON u.id = x.user_id WHERE u.company_id = @cid;
DELETE FROM login_events WHERE company_id = @cid OR user_id IN (SELECT id FROM users WHERE company_id = @cid);
-- Dòng sót không gắn company_id: đăng nhập sai / email lạ (company_id trống) của tài khoản @test.com,
-- và nhật ký thao tác của system admin trên chính công ty này (tạo / sửa công ty, bật tính năng).
-- Đuôi test.com là duy nhất của công ty TEST (định danh V22) nên khớp theo email là an toàn. Chạy được cả khi công ty đã xoá bằng bản script cũ.
DELETE FROM login_events WHERE email LIKE CONCAT('%@', @domain) COLLATE utf8mb4_unicode_ci;
DELETE FROM audit_logs WHERE entity_type = 'COMPANY' AND entity_id = CAST(@cid AS CHAR) COLLATE utf8mb4_unicode_ci;
DELETE FROM excel_history WHERE company_id = @cid;
DELETE FROM audit_logs WHERE company_id = @cid;
DELETE FROM employees WHERE company_id = @cid;
DELETE FROM users WHERE company_id = @cid;

-- 5. Danh mục của công ty
DELETE x FROM role_permission_dept_scopes x JOIN roles r ON r.id = x.role_id WHERE r.company_id = @cid;
DELETE x FROM role_permissions x JOIN roles r ON r.id = x.role_id WHERE r.company_id = @cid;
DELETE FROM roles WHERE company_id = @cid;
DELETE x FROM salary_grade_band_rates x JOIN salary_grades g ON g.id = x.salary_grade_id WHERE g.company_id = @cid;
DELETE FROM time_bands WHERE company_id = @cid;
DELETE f FROM salary_formulas f JOIN salary_grades g ON g.id = f.salary_grade_id WHERE g.company_id = @cid;
DELETE FROM salary_grades WHERE company_id = @cid;
DELETE p FROM positions p JOIN departments d ON d.id = p.department_id WHERE d.company_id = @cid;
DELETE FROM document_types WHERE company_id = @cid;
DELETE FROM leave_types WHERE company_id = @cid;
DELETE FROM work_locations WHERE company_id = @cid;
DELETE FROM work_shifts WHERE company_id = @cid;
DELETE FROM formula_variables WHERE company_id = @cid;
DELETE FROM holidays WHERE company_id = @cid;
DELETE FROM employee_code_counters WHERE company_id = @cid;
DELETE FROM departments WHERE company_id = @cid;
DELETE FROM work_calendars WHERE company_id = @cid;
DELETE FROM trial_reminders WHERE company_id = @cid;
DELETE FROM trial_signups WHERE company_id = @cid;
DELETE FROM companies WHERE id = @cid;

COMMIT;

SELECT IF(@cid IS NULL, CONCAT('Không có công ty ', @code, ' — không xoá gì'),
          IF(EXISTS (SELECT 1 FROM companies WHERE id = @cid), CONCAT('CÒN công ty ', @code, ' — kiểm tra lỗi phía trên'), CONCAT('Đã xoá xong công ty ', @code)))
  AS ket_qua;

SET SQL_SAFE_UPDATES = 1;
