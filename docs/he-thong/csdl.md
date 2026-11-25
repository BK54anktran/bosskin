<!-- Tự sinh bởi tools/docs/gen_he_thong.py — không sửa tay; sửa code rồi chạy lại. -->

# Cơ sở dữ liệu

MySQL 8, utf8mb4. Lược đồ tại migration **V111 – warehouse count adjustments**, 111 bảng (không kể `flyway_schema_history`). Mọi thay đổi lược đồ đi qua file Flyway mới `backend/hrm/src/main/resources/db/migration/V<n>__<mô_tả>.sql`, không sửa file cũ; Hibernate chạy `ddl-auto: validate` nên entity lệch DB thì app không khởi động. Hầu hết bảng nghiệp vụ có `company_id` (tách dữ liệu theo công ty — xem [kiến trúc](kien-truc.md#da-cong-ty)).

Ký hiệu: 🔑 khoá chính · ↗ khoá ngoại (bảng.cột, hành vi khi xoá) · `∅` không có mặc định.

## Mục lục

- **Công ty & tài khoản**: [`companies`](#companies), [`fcm_notification_logs`](#fcm_notification_logs), [`fcm_tokens`](#fcm_tokens), [`login_attempts`](#login_attempts), [`login_events`](#login_events), [`permissions`](#permissions), [`role_permission_dept_scopes`](#role_permission_dept_scopes), [`role_permissions`](#role_permissions), [`roles`](#roles), [`system_admins`](#system_admins), [`trial_reminders`](#trial_reminders), [`trial_requests`](#trial_requests), [`trial_signups`](#trial_signups), [`user_notifications`](#user_notifications), [`user_permission_dept_scopes`](#user_permission_dept_scopes), [`user_permissions`](#user_permissions), [`user_roles`](#user_roles), [`user_sessions`](#user_sessions), [`users`](#users)
- **Tổ chức & nhân viên**: [`departments`](#departments), [`document_types`](#document_types), [`employee_code_counters`](#employee_code_counters), [`employee_dependents`](#employee_dependents), [`employee_documents`](#employee_documents), [`employee_face_templates`](#employee_face_templates), [`employee_job_histories`](#employee_job_histories), [`employee_locations`](#employee_locations), [`employees`](#employees), [`positions`](#positions), [`profile_edit_requests`](#profile_edit_requests)
- **Hợp đồng**: [`contract_allowances`](#contract_allowances), [`contract_appendices`](#contract_appendices), [`labor_contracts`](#labor_contracts)
- **Ca làm**: [`shift_assignments`](#shift_assignments), [`shift_registration_round_departments`](#shift_registration_round_departments), [`shift_registration_rounds`](#shift_registration_rounds), [`shift_registrations`](#shift_registrations), [`shift_rotations`](#shift_rotations), [`shift_swap_requests`](#shift_swap_requests), [`work_shifts`](#work_shifts)
- **Chấm công**: [`attendance_approve_leaves`](#attendance_approve_leaves), [`attendance_note_handlings`](#attendance_note_handlings), [`attendance_period_locks`](#attendance_period_locks), [`attendance_requests`](#attendance_requests), [`attendances`](#attendances)
- **Nghỉ phép**: [`leave_accrual_rules`](#leave_accrual_rules), [`leave_grants`](#leave_grants), [`leave_ledger_entries`](#leave_ledger_entries), [`leave_requests`](#leave_requests), [`leave_types`](#leave_types)
- **Lịch & ngày lễ**: [`holidays`](#holidays), [`work_calendars`](#work_calendars)
- **Lương & thuế**: [`formula_variables`](#formula_variables), [`payrolls`](#payrolls), [`salary_formulas`](#salary_formulas), [`salary_grade_bands`](#salary_grade_bands), [`salary_grades`](#salary_grades), [`salary_histories`](#salary_histories), [`tax_policies`](#tax_policies)
- **Kho (warehouse)**: [`wh_bom_lines`](#wh_bom_lines), [`wh_cost_adjustments`](#wh_cost_adjustments), [`wh_count_adjustments`](#wh_count_adjustments), [`wh_doc_counters`](#wh_doc_counters), [`wh_document_field_values`](#wh_document_field_values), [`wh_document_fields`](#wh_document_fields), [`wh_document_line_parts`](#wh_document_line_parts), [`wh_document_lines`](#wh_document_lines), [`wh_documents`](#wh_documents), [`wh_item_codes`](#wh_item_codes), [`wh_items`](#wh_items), [`wh_provisional_layers`](#wh_provisional_layers), [`wh_stock_balances`](#wh_stock_balances), [`wh_stock_movements`](#wh_stock_movements), [`wh_template_fields`](#wh_template_fields), [`wh_template_items`](#wh_template_items), [`wh_user_warehouses`](#wh_user_warehouses), [`wh_voucher_templates`](#wh_voucher_templates), [`wh_warehouse_types`](#wh_warehouse_types), [`wh_warehouses`](#wh_warehouses)
- **Nhật ký, Excel, khác**: [`audit_logs`](#audit_logs), [`billing_items`](#billing_items), [`billing_subscriptions`](#billing_subscriptions), [`demo_data_marks`](#demo_data_marks), [`demo_data_runs`](#demo_data_runs), [`department_shifts`](#department_shifts), [`excel_history`](#excel_history), [`job_run_claims`](#job_run_claims), [`kpi_assignments`](#kpi_assignments), [`kpi_entries`](#kpi_entries), [`kpi_files`](#kpi_files), [`kpi_set_versions`](#kpi_set_versions), [`kpi_sets`](#kpi_sets), [`kpi_targets`](#kpi_targets), [`payment_request_counters`](#payment_request_counters), [`payment_request_lines`](#payment_request_lines), [`payment_requests`](#payment_requests), [`piece_entries`](#piece_entries), [`piece_prices`](#piece_prices), [`piece_products`](#piece_products), [`rate_limit_hits`](#rate_limit_hits), [`storage_files`](#storage_files), [`storage_folders`](#storage_folders), [`timeclock_devices`](#timeclock_devices), [`timeclock_punches`](#timeclock_punches), [`timeclock_sync_logs`](#timeclock_sync_logs), [`work_locations`](#work_locations), [`workflow_actions`](#workflow_actions), [`workflow_approvers`](#workflow_approvers), [`workflow_files`](#workflow_files), [`workflow_requests`](#workflow_requests), [`workflow_templates`](#workflow_templates)

## Công ty & tài khoản

### companies

Duy nhất: (code) · (domain) · (signup_email)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `name` | varchar(200) |  | ∅ |  |
| `code` | varchar(50) |  | ∅ |  |
| `domain` | varchar(100) | có | ∅ |  |
| `currency_code` | varchar(3) |  | VND |  |
| `timezone` | varchar(40) |  | Asia/Ho_Chi_Minh |  |
| `logo` | varchar(255) | có | ∅ |  |
| `address` | text | có | ∅ |  |
| `phone` | varchar(20) | có | ∅ |  |
| `email` | varchar(100) | có | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `day_start_time` | time |  | 06:00:00 |  |
| `day_end_time` | time |  | 22:00:00 |  |
| `self_attendance_enabled` | tinyint(1) |  | 1 |  |
| `attendance_day_night_mode` | tinyint(1) |  | 0 |  |
| `attendance_ot_enabled` | tinyint(1) |  | 1 |  |
| `leave_hours_per_day` | decimal(10,2) |  | 8.00 |  |
| `check_in_latitude` | double | có | ∅ |  |
| `check_in_longitude` | double | có | ∅ |  |
| `check_in_radius_meters` | int |  | 100 |  |
| `location_check_enabled` | tinyint(1) |  | 0 |  |
| `check_in_before_minutes` | int |  | 30 |  |
| `check_in_after_minutes` | int |  | 30 |  |
| `check_out_before_minutes` | int |  | 30 |  |
| `check_out_after_minutes` | int |  | 30 |  |
| `standard_work_days` | int |  | 22 |  |
| `payroll_cutoff_day` | int |  | 1 |  |
| `check_in_tolerance_minutes` | int | có | ∅ |  |
| `check_out_tolerance_minutes` | int | có | ∅ |  |
| `rounding_check_in_minutes` | int | có | ∅ |  |
| `rounding_check_out_minutes` | int | có | ∅ |  |
| `rounding_work_minutes` | int | có | ∅ |  |
| `device_binding_enabled` | tinyint(1) |  | 0 |  |
| `require_admin_2fa` | tinyint(1) |  | 0 |  |
| `min_wage_region` | int |  | 1 |  |
| `standard_days_from_calendar` | tinyint(1) |  | 0 |  |
| `approval_mode` | varchar(20) |  | PERMISSION |  |
| `contract_expiry_warning_days` | int |  | 30 |  |
| `employer_social_rate` | decimal(6,4) |  | 0.1750 |  |
| `employer_health_rate` | decimal(6,4) |  | 0.0300 |  |
| `employer_unemployment_rate` | decimal(6,4) |  | 0.0100 |  |
| `shift_registration_enabled` | tinyint(1) |  | 0 |  |
| `check_in_without_shift` | tinyint(1) |  | 0 |  |
| `no_shift_max_session_minutes` | int | có | ∅ |  |
| `no_shift_max_counted_minutes` | int | có | ∅ |  |
| `disabled_features` | varchar(1000) | có | ∅ |  |
| `shift_location_enabled` | tinyint(1) |  | 0 |  |
| `show_punch_location` | tinyint(1) |  | 1 |  |
| `punch_note_enabled` | tinyint(1) |  | 1 |  |
| `workflow_enabled` | tinyint(1) |  | 1 |  |
| `plan` | varchar(10) |  | ACTIVE |  |
| `trial_expires_at` | date | có | ∅ |  |
| `signup_email` | varchar(150) | có | ∅ |  |
| `kpi_enabled` | tinyint(1) |  | 0 |  |
| `piece_enabled` | tinyint(1) |  | 0 |  |
| `deactivated_at` | datetime(6) | có | ∅ |  |
| `purged_at` | datetime(6) | có | ∅ |  |
| `enabled_modules` | varchar(200) | có | ∅ |  |
| `active_until` | date | có | ∅ |  |
| `remember_login_enabled` | tinyint(1) |  | 0 |  |
| `work_locations_enabled` | tinyint(1) |  | 0 |  |
| `face_punch_enabled` | tinyint(1) |  | 0 |  |
| `face_match_threshold` | decimal(4,3) |  | 0.500 |  |
| `face_on_mismatch` | varchar(10) |  | FLAG |  |
| `face_required` | tinyint(1) |  | 0 |  |
| `punch_photo_enabled` | tinyint(1) |  | 0 |  |
| `punch_photo_days` | int |  | 90 |  |
| `ip_check_enabled` | tinyint(1) |  | 0 |  |
| `allowed_ips` | text | có | ∅ |  |
| `ip_check_enforced` | tinyint(1) |  | 0 |  |

### fcm_notification_logs

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `user_id` | bigint | có | ∅ |  |
| `type` | varchar(40) |  | ∅ |  |
| `title` | varchar(200) | có | ∅ |  |
| `data` | varchar(1000) | có | ∅ | JSON {khoá: giá trị} đi kèm (ca, ngày công...) |
| `token_tail` | varchar(16) | có | ∅ | 16 ký tự cuối của FCM token |
| `status` | varchar(20) |  | ∅ | SUCCESS / FAILED / SKIPPED |
| `error_code` | varchar(60) | có | ∅ | mã lỗi FCM (UNREGISTERED, QUOTA_EXCEEDED...) hoặc NOT_CONFIGURED / NO_TOKEN |
| `error_message` | varchar(500) | có | ∅ |  |
| `message_id` | varchar(200) | có | ∅ | mã tin FCM trả về khi gửi thành công |
| `token_dropped` | tinyint(1) |  | 0 | FCM báo token chết, đã gỡ khỏi fcm_tokens |
| `duration_ms` | int | có | ∅ |  |
| `sent_at` | datetime |  | ∅ |  |

### fcm_tokens

Duy nhất: (token)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `user_id` | bigint |  | ∅ | ↗ [users](#users).id (cascade) |
| `token` | varchar(512) |  | ∅ |  |
| `created_at` | datetime(6) |  | CURRENT_TIMESTAMP(6) |  |
| `updated_at` | datetime(6) |  | CURRENT_TIMESTAMP(6) |  |

### login_attempts

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `email_key` | varchar(190) |  | ∅ | 🔑 |
| `failures` | int |  | 0 |  |
| `window_start` | datetime(6) |  | ∅ |  |
| `locked_until` | datetime(6) | có | ∅ |  |

### login_events

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `created_at` | datetime(6) |  | ∅ |  |
| `event_type` | varchar(30) |  | ∅ |  |
| `account_type` | enum('USER','SYSTEM_ADMIN') |  | USER |  |
| `email` | varchar(150) | có | ∅ |  |
| `user_id` | bigint | có | ∅ |  |
| `company_id` | bigint | có | ∅ |  |
| `actor_email` | varchar(150) | có | ∅ |  |
| `reason` | varchar(60) | có | ∅ |  |
| `detail` | varchar(500) | có | ∅ |  |
| `ip` | varchar(64) | có | ∅ |  |
| `user_agent` | varchar(255) | có | ∅ |  |
| `request_id` | varchar(64) | có | ∅ |  |

### permissions

Duy nhất: (code)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `code` | varchar(50) |  | ∅ |  |
| `description` | varchar(200) |  | ∅ |  |
| `module` | varchar(50) |  | ∅ |  |
| `required_rule` | varchar(50) | có | ∅ |  |

### role_permission_dept_scopes

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `role_id` | bigint |  | ∅ | 🔑 ↗ [roles](#roles).id (cascade) |
| `permission_code` | varchar(50) |  | ∅ | 🔑 |
| `department_id` | bigint |  | ∅ | 🔑 |

### role_permissions

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `role_id` | bigint |  | ∅ | 🔑 ↗ [roles](#roles).id (cascade) |
| `permission_id` | bigint |  | ∅ | 🔑 ↗ [permissions](#permissions).id (cascade) |

### roles

Duy nhất: (company_id, name_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `name` | varchar(100) |  | ∅ |  |
| `description` | varchar(200) | có | ∅ |  |
| `is_default` | tinyint(1) |  | 0 |  |
| `is_system` | tinyint(1) |  | 0 |  |
| `role_view_all_company` | tinyint(1) |  | 1 |  |
| `role_view_department_id` | bigint | có | ∅ | ↗ [departments](#departments).id (set null) |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `name_key` | varchar(100) | có | ∅ |  |

### system_admins

Duy nhất: (email)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `email` | varchar(100) |  | ∅ |  |
| `password` | varchar(255) |  | ∅ |  |
| `name` | varchar(100) |  | ∅ |  |
| `enabled` | tinyint(1) |  | 1 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `totp_secret` | varchar(64) | có | ∅ |  |
| `totp_enabled` | tinyint(1) |  | 0 |  |
| `totp_recovery_codes` | text | có | ∅ |  |

### trial_reminders

Duy nhất: (company_id, milestone, expires_on)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `milestone` | int |  | ∅ |  |
| `expires_on` | date |  | ∅ |  |
| `sent_at` | datetime(6) |  | ∅ |  |

### trial_requests

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `full_name` | varchar(100) |  | ∅ |  |
| `company_name` | varchar(150) |  | ∅ |  |
| `phone` | varchar(30) |  | ∅ |  |
| `email` | varchar(150) | có | ∅ |  |
| `company_size` | varchar(30) | có | ∅ |  |
| `need` | varchar(1000) | có | ∅ |  |
| `status` | enum('NEW','CONTACTED','TRIAL','REJECTED') |  | NEW |  |
| `admin_note` | varchar(1000) | có | ∅ |  |
| `source` | varchar(200) | có | ∅ |  |
| `ip` | varchar(64) | có | ∅ |  |
| `consent_at` | datetime(6) | có | ∅ |  |
| `consent_policy_version` | varchar(20) | có | ∅ |  |
| `handled_by` | varchar(150) | có | ∅ |  |
| `handled_at` | datetime(6) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### trial_signups

Duy nhất: (token_hash)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `email` | varchar(150) |  | ∅ |  |
| `full_name` | varchar(100) |  | ∅ |  |
| `company_name` | varchar(150) |  | ∅ |  |
| `phone` | varchar(30) | có | ∅ |  |
| `language` | varchar(5) |  | vi |  |
| `token_hash` | varchar(64) |  | ∅ |  |
| `status` | varchar(12) |  | PENDING |  |
| `expires_at` | datetime |  | ∅ |  |
| `company_id` | bigint | có | ∅ | ↗ [companies](#companies).id (set null) |
| `ip` | varchar(64) | có | ∅ |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `completed_at` | datetime | có | ∅ |  |
| `terms_accepted_at` | datetime(6) | có | ∅ |  |
| `terms_version` | varchar(20) | có | ∅ |  |

### user_notifications

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `user_id` | bigint |  | ∅ | ↗ [users](#users).id (cascade) |
| `type` | varchar(40) |  | ∅ |  |
| `title` | varchar(200) |  | ∅ |  |
| `body` | varchar(1000) |  | ∅ |  |
| `data` | varchar(1000) | có | ∅ | JSON {khoá: giá trị} đi kèm thông báo (ngày công, loại đơn…) |
| `created_at` | datetime(6) |  | ∅ |  |
| `read_at` | datetime(6) | có | ∅ |  |

### user_permission_dept_scopes

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `user_id` | bigint |  | ∅ | 🔑 ↗ [users](#users).id (cascade) |
| `permission_code` | varchar(50) |  | ∅ | 🔑 |
| `department_id` | bigint |  | ∅ | 🔑 |

### user_permissions

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `user_id` | bigint |  | ∅ | 🔑 ↗ [users](#users).id (cascade) |
| `permission_id` | bigint |  | ∅ | 🔑 ↗ [permissions](#permissions).id (cascade) |

### user_roles

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `user_id` | bigint |  | ∅ | 🔑 ↗ [users](#users).id (cascade) |
| `role_id` | bigint |  | ∅ | 🔑 ↗ [roles](#roles).id (cascade) |

### user_sessions

Duy nhất: (jti)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `user_id` | bigint |  | ∅ | ↗ [users](#users).id (cascade) |
| `jti` | varchar(36) |  | ∅ | JWT ID of the refresh token |
| `device_id` | varchar(255) |  | ∅ |  |
| `expires_at` | datetime |  | ∅ |  |
| `revoked` | tinyint(1) |  | 0 |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |

### users

Duy nhất: (employee_id) · (email_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `email` | varchar(100) |  | ∅ |  |
| `password` | varchar(255) |  | ∅ |  |
| `employee_id` | bigint | có | ∅ | ↗ [employees](#employees).id (set null) |
| `enabled` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `shift_reminder_minutes` | int | có | ∅ |  |
| `check_in_out_notif_minutes` | int | có | ∅ | Sá»‘ phÃºt trÆ°á»›c ca (check-in) / sau ca (check-out) Ä‘á»ƒ gá»­i thÃ´ng bÃ¡o. NULL = táº¯t |
| `notif_late_alert` | tinyint(1) |  | 0 |  |
| `notif_early_leave_alert` | tinyint(1) |  | 0 |  |
| `notif_check_in_alert` | tinyint(1) |  | 0 |  |
| `notif_check_out_alert` | tinyint(1) |  | 0 |  |
| `notif_absent_alert` | tinyint(1) |  | 0 |  |
| `notif_absent_minutes` | int | có | ∅ |  |
| `notif_missed_checkout_alert` | tinyint(1) |  | 0 |  |
| `notif_missed_checkout_minutes` | int | có | ∅ |  |
| `email_key` | varchar(100) | có | ∅ |  |
| `must_change_password` | tinyint(1) |  | 0 |  |
| `totp_secret` | varchar(64) | có | ∅ |  |
| `totp_enabled` | tinyint(1) |  | 0 |  |
| `totp_recovery_codes` | text | có | ∅ |  |
| `language` | varchar(5) | có | ∅ |  |
| `notif_muted` | varchar(255) | có | ∅ |  |
| `remember_login_days` | int | có | ∅ |  |

## Tổ chức & nhân viên

### departments

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `name` | varchar(100) |  | ∅ |  |
| `code` | varchar(20) |  | ∅ |  |
| `description` | text | có | ∅ |  |
| `manager_id` | bigint | có | ∅ | ↗ [employees](#employees).id (set null) |
| `parent_id` | bigint | có | ∅ | ↗ [departments](#departments).id (set null) |
| `level` | int |  | 0 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `check_in_latitude` | double | có | ∅ |  |
| `check_in_longitude` | double | có | ∅ |  |
| `check_in_radius_meters` | int |  | 100 |  |
| `check_in_tolerance_minutes` | int | có | ∅ |  |
| `check_out_tolerance_minutes` | int | có | ∅ |  |
| `rounding_check_in_minutes` | int | có | ∅ |  |
| `rounding_check_out_minutes` | int | có | ∅ |  |
| `rounding_work_minutes` | int | có | ∅ |  |
| `code_key` | varchar(20) | có | ∅ |  |
| `work_calendar_id` | bigint | có | ∅ | ↗ [work_calendars](#work_calendars).id (set null) |
| `is_unassigned` | tinyint(1) |  | 0 |  |
| `allowed_ips` | text | có | ∅ |  |

### document_types

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `code` | varchar(30) |  | ∅ |  |
| `name` | varchar(150) |  | ∅ |  |
| `required` | tinyint(1) |  | 0 |  |
| `has_expiry` | tinyint(1) |  | 0 |  |
| `sort_order` | int |  | 0 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `code_key` | varchar(30) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### employee_code_counters

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `company_id` | bigint |  | ∅ | 🔑 ↗ [companies](#companies).id |
| `last_seq` | int |  | ∅ |  |

### employee_dependents

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `full_name` | varchar(100) |  | ∅ |  |
| `relationship` | enum('CHILD','SPOUSE','PARENT','OTHER') |  | ∅ |  |
| `date_of_birth` | date | có | ∅ |  |
| `tax_code` | varchar(20) | có | ∅ |  |
| `identity_no` | varchar(20) | có | ∅ |  |
| `deduction_from` | date |  | ∅ |  |
| `deduction_to` | date | có | ∅ |  |
| `registration_status` | enum('NOT_REGISTERED','PENDING','REGISTERED') |  | PENDING |  |
| `note` | varchar(500) | có | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### employee_documents

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `document_type_id` | bigint |  | ∅ | ↗ [document_types](#document_types).id |
| `title` | varchar(200) | có | ∅ |  |
| `file_key` | varchar(300) |  | ∅ |  |
| `file_name` | varchar(255) |  | ∅ |  |
| `content_type` | varchar(100) |  | ∅ |  |
| `file_size` | bigint |  | ∅ |  |
| `issued_on` | date | có | ∅ |  |
| `expires_on` | date | có | ∅ |  |
| `contract_id` | bigint | có | ∅ | ↗ [labor_contracts](#labor_contracts).id (set null) |
| `status` | enum('PENDING','APPROVED','REJECTED') |  | APPROVED |  |
| `review_note` | varchar(500) | có | ∅ |  |
| `reviewed_by` | bigint | có | ∅ |  |
| `reviewed_at` | datetime(6) | có | ∅ |  |
| `note` | varchar(500) | có | ∅ |  |
| `uploaded_by` | bigint | có | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### employee_face_templates

Duy nhất: (employee_id)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `template` | text |  | ∅ |  |
| `key_id` | varchar(20) |  | ∅ |  |
| `model_version` | varchar(40) |  | ∅ |  |
| `consent_at` | datetime(6) |  | ∅ |  |
| `consent_version` | varchar(20) |  | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### employee_job_histories

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `effective_from` | date |  | ∅ |  |
| `change_type` | enum('HIRE','TRANSFER','PROMOTION','SALARY_CHANGE','MANAGER_CHANGE','OTHER') |  | OTHER |  |
| `department_id` | bigint |  | ∅ | ↗ [departments](#departments).id |
| `position_id` | bigint | có | ∅ | ↗ [positions](#positions).id (set null) |
| `salary_grade_id` | bigint | có | ∅ | ↗ [salary_grades](#salary_grades).id (set null) |
| `manager_id` | bigint | có | ∅ | ↗ [employees](#employees).id (set null) |
| `note` | varchar(500) | có | ∅ |  |
| `applied` | tinyint(1) |  | 0 |  |
| `created_by` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### employee_locations

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `name` | varchar(100) |  | ∅ |  |
| `latitude` | double |  | ∅ |  |
| `longitude` | double |  | ∅ |  |
| `radius_meters` | int |  | 100 |  |

### employees

Duy nhất: (company_id, code_key) · (company_id, email_key) · (company_id, timeclock_code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `employee_code` | varchar(20) |  | ∅ |  |
| `full_name` | varchar(100) |  | ∅ |  |
| `email` | varchar(100) |  | ∅ |  |
| `phone` | varchar(15) | có | ∅ |  |
| `personal_email` | varchar(100) | có | ∅ |  |
| `avatar` | varchar(255) | có | ∅ |  |
| `gender` | enum('MALE','FEMALE','OTHER') |  | ∅ |  |
| `date_of_birth` | date | có | ∅ |  |
| `join_date` | date |  | ∅ |  |
| `leave_date` | date | có | ∅ |  |
| `status` | enum('ACTIVE','INACTIVE','ON_LEAVE') |  | ACTIVE |  |
| `department_id` | bigint |  | ∅ | ↗ [departments](#departments).id |
| `position_id` | bigint | có | ∅ | ↗ [positions](#positions).id |
| `address` | text | có | ∅ |  |
| `identity_card` | varchar(20) | có | ∅ |  |
| `bank_account` | varchar(30) | có | ∅ |  |
| `bank_name` | varchar(100) | có | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `salary_grade_id` | bigint | có | ∅ | ↗ [salary_grades](#salary_grades).id |
| `contract_salary` | decimal(15,2) | có | ∅ | LÆ°Æ¡ng cÆ¡ báº£n theo há»£p Ä‘á»“ng |
| `code_key` | varchar(20) | có | ∅ |  |
| `email_key` | varchar(100) | có | ∅ |  |
| `bound_device_id` | varchar(255) | có | ∅ |  |
| `bound_device_at` | datetime(6) | có | ∅ |  |
| `manager_id` | bigint | có | ∅ | ↗ [employees](#employees).id (set null) |
| `tax_code` | varchar(20) | có | ∅ |  |
| `social_insurance_no` | varchar(20) | có | ∅ |  |
| `health_insurance_place` | varchar(255) | có | ∅ |  |
| `insurance_join_date` | date | có | ∅ |  |
| `timeclock_code` | varchar(32) | có | ∅ |  |
| `timeclock_code_key` | varchar(32) | có | ∅ |  |
| `allowed_ips` | text | có | ∅ |  |

### positions

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `name` | varchar(100) |  | ∅ |  |
| `code` | varchar(20) |  | ∅ |  |
| `department_id` | bigint | có | ∅ | ↗ [departments](#departments).id |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `description` | text | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `code_key` | varchar(20) | có | ∅ |  |

### profile_edit_requests

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `full_name` | varchar(100) | có | ∅ |  |
| `gender` | enum('MALE','FEMALE','OTHER') | có | ∅ |  |
| `date_of_birth` | date | có | ∅ |  |
| `phone` | varchar(15) | có | ∅ |  |
| `personal_email` | varchar(100) | có | ∅ |  |
| `avatar_url` | varchar(255) | có | ∅ |  |
| `status` | enum('PENDING','APPROVED','REJECTED','CANCELLED') |  | PENDING |  |
| `admin_note` | text | có | ∅ |  |
| `processed_by` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `old_full_name` | varchar(100) | có | ∅ |  |
| `old_gender` | enum('MALE','FEMALE','OTHER') | có | ∅ |  |
| `old_date_of_birth` | date | có | ∅ |  |
| `old_phone` | varchar(15) | có | ∅ |  |
| `old_personal_email` | varchar(100) | có | ∅ |  |
| `processed_at` | datetime(6) | có | ∅ |  |

## Hợp đồng

### contract_allowances

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `contract_id` | bigint |  | ∅ | ↗ [labor_contracts](#labor_contracts).id (cascade) |
| `appendix_id` | bigint | có | ∅ | ↗ [contract_appendices](#contract_appendices).id (cascade) |
| `code` | varchar(30) |  | ∅ |  |
| `name` | varchar(150) |  | ∅ |  |
| `amount` | decimal(15,2) |  | ∅ |  |
| `insurable` | tinyint(1) |  | 0 |  |
| `taxable` | tinyint(1) |  | 1 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### contract_appendices

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `contract_id` | bigint |  | ∅ | ↗ [labor_contracts](#labor_contracts).id (cascade) |
| `appendix_no` | varchar(50) |  | ∅ |  |
| `effective_from` | date |  | ∅ |  |
| `base_salary` | decimal(15,2) | có | ∅ |  |
| `insurance_salary` | decimal(15,2) | có | ∅ |  |
| `position_title` | varchar(150) | có | ∅ |  |
| `overrides_allowances` | tinyint(1) |  | 0 |  |
| `note` | varchar(1000) | có | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### labor_contracts

Duy nhất: (company_id, contract_no_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `contract_no` | varchar(50) |  | ∅ |  |
| `contract_type` | enum('PROBATION','FIXED_TERM','INDEFINITE','SEASONAL','SERVICE') |  | ∅ |  |
| `status` | enum('DRAFT','ACTIVE','TERMINATED') |  | DRAFT |  |
| `sign_date` | date | có | ∅ |  |
| `start_date` | date |  | ∅ |  |
| `end_date` | date | có | ∅ |  |
| `base_salary` | decimal(15,2) |  | ∅ |  |
| `insurance_salary` | decimal(15,2) | có | ∅ |  |
| `position_title` | varchar(150) | có | ∅ |  |
| `note` | varchar(1000) | có | ∅ |  |
| `termination_date` | date | có | ∅ |  |
| `termination_reason` | varchar(500) | có | ∅ |  |
| `created_by` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `contract_no_key` | varchar(50) | có | ∅ |  |

## Ca làm

### shift_assignments

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `shift_id` | bigint | có | ∅ | ↗ [work_shifts](#work_shifts).id |
| `work_date` | date |  | ∅ |  |
| `note` | varchar(255) | có | ∅ |  |
| `custom_start_time` | time | có | ∅ |  |
| `custom_end_time` | time | có | ∅ |  |
| `custom_break_start` | time | có | ∅ |  |
| `custom_break_end` | time | có | ∅ |  |
| `created_by` | bigint | có | ∅ |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `approved` | tinyint(1) |  | 0 |  |
| `snapshot_name` | varchar(100) | có | ∅ |  |
| `snapshot_code` | varchar(20) | có | ∅ |  |
| `snapshot_start_time` | time | có | ∅ |  |
| `snapshot_end_time` | time | có | ∅ |  |
| `snapshot_break_start` | time | có | ∅ |  |
| `snapshot_break_end` | time | có | ∅ |  |
| `snapshot_work_minutes` | int | có | ∅ |  |
| `snapshot_color` | varchar(7) | có | ∅ |  |
| `reminder_sent_at` | datetime | có | ∅ |  |
| `check_in_notif_sent_at` | datetime | có | ∅ |  |
| `check_out_notif_sent_at` | datetime | có | ∅ |  |
| `absent_alert_sent_at` | datetime(6) | có | ∅ |  |
| `missed_checkout_alert_sent_at` | datetime(6) | có | ∅ |  |
| `snapshot_shift_type` | varchar(20) | có | ∅ |  |
| `snapshot_required_minutes` | int | có | ∅ |  |
| `work_location_id` | bigint | có | ∅ | ↗ [work_locations](#work_locations).id (set null) |

### shift_registration_round_departments

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `round_id` | bigint |  | ∅ | 🔑 ↗ [shift_registration_rounds](#shift_registration_rounds).id (cascade) |
| `department_id` | bigint |  | ∅ | 🔑 ↗ [departments](#departments).id (cascade) |

### shift_registration_rounds

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `name` | varchar(100) |  | ∅ |  |
| `from_date` | date |  | ∅ |  |
| `to_date` | date |  | ∅ |  |
| `status` | enum('DRAFT','OPEN','CLOSED') |  | DRAFT |  |
| `closes_at` | datetime(6) | có | ∅ |  |
| `earliest_time` | time | có | ∅ |  |
| `latest_time` | time | có | ∅ |  |
| `min_hours` | decimal(4,2) | có | ∅ |  |
| `max_hours` | decimal(4,2) | có | ∅ |  |
| `min_days` | int | có | ∅ |  |
| `needed_per_day` | int | có | ∅ |  |
| `note` | varchar(500) | có | ∅ |  |
| `created_by` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### shift_registrations

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `round_id` | bigint |  | ∅ | ↗ [shift_registration_rounds](#shift_registration_rounds).id (cascade) |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `work_date` | date |  | ∅ |  |
| `kind` | enum('SHIFT','CUSTOM','ANY') |  | ∅ |  |
| `shift_id` | bigint | có | ∅ | ↗ [work_shifts](#work_shifts).id (set null) |
| `start_time` | time | có | ∅ |  |
| `end_time` | time | có | ∅ |  |
| `note` | varchar(255) | có | ∅ |  |
| `status` | enum('PENDING','APPROVED','REJECTED') |  | PENDING |  |
| `assignment_id` | bigint | có | ∅ | ↗ [shift_assignments](#shift_assignments).id (set null) |
| `decided_by` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `decided_at` | datetime(6) | có | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### shift_rotations

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `name` | varchar(100) |  | ∅ |  |
| `pattern` | varchar(2000) |  | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### shift_swap_requests

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `requester_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `requester_assignment_id` | bigint |  | ∅ | ↗ [shift_assignments](#shift_assignments).id |
| `target_employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `target_assignment_id` | bigint | có | ∅ | ↗ [shift_assignments](#shift_assignments).id |
| `reason` | varchar(500) | có | ∅ |  |
| `status` | varchar(20) |  | PENDING |  |
| `processed_by_id` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `processed_at` | datetime(6) | có | ∅ |  |
| `admin_note` | varchar(500) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `manager_approved_by` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `manager_approved_at` | datetime(6) | có | ∅ |  |
| `manager_note` | varchar(500) | có | ∅ |  |

### work_shifts

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `name` | varchar(100) |  | ∅ |  |
| `code` | varchar(20) |  | ∅ |  |
| `start_time` | time | có | ∅ |  |
| `end_time` | time | có | ∅ |  |
| `break_start` | time | có | ∅ |  |
| `break_end` | time | có | ∅ |  |
| `work_minutes` | int | có | ∅ |  |
| `color` | varchar(7) |  | #1976D2 |  |
| `active` | tinyint(1) |  | 1 |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `group_name` | varchar(100) | có | ∅ |  |
| `code_key` | varchar(20) | có | ∅ |  |
| `shift_type` | varchar(20) |  | FIXED |  |
| `required_minutes` | int | có | ∅ |  |

## Chấm công

### attendance_approve_leaves

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `attendance_id` | bigint |  | ∅ | ↗ [attendances](#attendances).id (cascade) |
| `leave_request_id` | bigint |  | ∅ | ↗ [leave_requests](#leave_requests).id (cascade) |
| `leave_type_name` | varchar(100) |  | ∅ |  |
| `paid` | tinyint(1) |  | 0 |  |
| `leave_hours` | double |  | 0 |  |

### attendance_note_handlings

Duy nhất: (attendance_id, kind)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `attendance_id` | bigint |  | ∅ | ↗ [attendances](#attendances).id |
| `kind` | enum('CHECK_IN','CHECK_OUT') |  | ∅ |  |
| `note_snapshot` | varchar(255) |  | ∅ |  |
| `handled_by_user_id` | bigint |  | ∅ | ↗ [users](#users).id |
| `handled_by_name` | varchar(150) |  | ∅ |  |
| `handled_at` | datetime(6) |  | ∅ |  |
| `handle_note` | varchar(500) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### attendance_period_locks

Duy nhất: (company_id, year, month)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `year` | int |  | ∅ |  |
| `month` | int |  | ∅ |  |
| `period_from` | date |  | ∅ |  |
| `period_to` | date |  | ∅ |  |
| `locked` | tinyint(1) |  | 1 |  |
| `locked_at` | datetime(6) | có | ∅ |  |
| `locked_by_id` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `unlocked_at` | datetime(6) | có | ∅ |  |
| `unlocked_by_id` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `unlock_reason` | varchar(500) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### attendance_requests

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `shift_assignment_id` | bigint | có | ∅ | ↗ [shift_assignments](#shift_assignments).id (set null) |
| `request_date` | date |  | ∅ |  |
| `request_type` | varchar(20) |  | ∅ |  |
| `requested_check_in` | time | có | ∅ |  |
| `requested_check_out` | time | có | ∅ |  |
| `requested_overtime_minutes` | int | có | ∅ |  |
| `requested_overtime_scope` | varchar(20) | có | ∅ |  |
| `requested_overtime_period` | varchar(20) | có | ∅ |  |
| `applied` | tinyint(1) |  | 1 |  |
| `note` | text | có | ∅ |  |
| `status` | varchar(20) |  | PENDING |  |
| `admin_note` | text | có | ∅ |  |
| `processed_by` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `processed_at` | datetime(6) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `active_key` | tinyint | có | ∅ |  |
| `manager_approved_by` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `manager_approved_at` | datetime(6) | có | ∅ |  |
| `manager_note` | varchar(500) | có | ∅ |  |
| `requested_overtime_from` | time | có | ∅ |  |
| `requested_overtime_to` | time | có | ∅ |  |

### attendances

Duy nhất: (employee_id, date, slot_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `shift_assignment_id` | bigint | có | ∅ | ↗ [shift_assignments](#shift_assignments).id (set null) |
| `date` | date |  | ∅ |  |
| `check_in` | datetime(6) | có | ∅ |  |
| `check_out` | datetime(6) | có | ∅ |  |
| `status` | enum('PRESENT','ABSENT','LATE','HALF_DAY','LEAVE') | có | ∅ |  |
| `note` | text | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `approved` | tinyint(1) |  | 0 |  |
| `approved_at` | datetime | có | ∅ |  |
| `approved_by_id` | bigint | có | ∅ | ↗ [users](#users).id |
| `snap_actual_hours` | double | có | ∅ |  |
| `snap_day_hours` | double | có | ∅ |  |
| `snap_day_ot` | double | có | ∅ |  |
| `snap_night_hours` | double | có | ∅ |  |
| `snap_night_ot` | double | có | ∅ |  |
| `check_in_latitude` | double | có | ∅ |  |
| `check_in_longitude` | double | có | ∅ |  |
| `check_out_latitude` | double | có | ∅ |  |
| `check_out_longitude` | double | có | ∅ |  |
| `check_in_note` | varchar(255) | có | ∅ |  |
| `check_out_note` | varchar(255) | có | ∅ |  |
| `work_flags` | varchar(120) | có | ∅ | Comma-separated flags: EARLY_IN,LATE_IN,EARLY_OUT,LATE_OUT,ON_TIME,OVERTIME,LEAVE |
| `override_break_minutes` | int | có | ∅ |  |
| `override_ot_day_minutes` | int | có | ∅ |  |
| `override_ot_night_minutes` | int | có | ∅ |  |
| `override_note` | varchar(255) | có | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `deleted_at` | datetime | có | ∅ |  |
| `deleted_by_id` | bigint | có | ∅ | ↗ [users](#users).id |
| `override_check_in` | datetime(6) | có | ∅ |  |
| `override_check_out` | datetime(6) | có | ∅ |  |
| `punch_no` | int |  | 0 |  |
| `slot_key` | bigint | có | ∅ |  |
| `check_in_location_id` | bigint | có | ∅ | ↗ [work_locations](#work_locations).id (set null) |
| `check_out_location_id` | bigint | có | ∅ | ↗ [work_locations](#work_locations).id (set null) |
| `check_in_face_result` | varchar(12) | có | ∅ |  |
| `check_in_face_distance` | decimal(5,3) | có | ∅ |  |
| `check_out_face_result` | varchar(12) | có | ∅ |  |
| `check_out_face_distance` | decimal(5,3) | có | ∅ |  |
| `check_in_photo_key` | varchar(255) | có | ∅ |  |
| `check_out_photo_key` | varchar(255) | có | ∅ |  |
| `check_in_ip` | varchar(45) | có | ∅ |  |
| `check_in_ip_result` | varchar(10) | có | ∅ |  |
| `check_out_ip` | varchar(45) | có | ∅ |  |
| `check_out_ip_result` | varchar(10) | có | ∅ |  |
| `snap_hour_minutes` | text | có | ∅ |  |

## Nghỉ phép

### leave_accrual_rules

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `department_id` | bigint | có | ∅ | ↗ [departments](#departments).id |
| `name` | varchar(100) |  | ∅ |  |
| `frequency` | enum('MONTHLY','YEARLY') |  | ∅ |  |
| `day_of_month` | int | có | ∅ |  |
| `month_of_year` | int | có | ∅ |  |
| `min_tenure_years` | int |  | 0 |  |
| `valid_from` | date | có | ∅ |  |
| `valid_to` | date | có | ∅ |  |
| `expire_after_days` | int | có | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `grant_days` | decimal(10,2) | có | ∅ |  |
| `grant_hours` | decimal(10,2) | có | ∅ |  |

### leave_grants

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `leave_type_id` | bigint | có | ∅ | ↗ [leave_types](#leave_types).id |
| `source` | enum('MANUAL','AUTO') |  | ∅ |  |
| `granted_at` | date |  | ∅ |  |
| `valid_from` | date | có | ∅ |  |
| `valid_to` | date | có | ∅ |  |
| `note` | varchar(500) | có | ∅ |  |
| `accrual_rule_id` | bigint | có | ∅ | ↗ [leave_accrual_rules](#leave_accrual_rules).id |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `grant_days` | decimal(10,2) | có | ∅ |  |
| `grant_hours` | decimal(10,2) | có | ∅ |  |
| `used_days` | decimal(10,2) |  | 0.00 |  |
| `used_hours` | decimal(10,2) |  | 0.00 |  |
| `version` | bigint |  | 0 |  |

### leave_ledger_entries

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `grant_id` | bigint |  | ∅ | ↗ [leave_grants](#leave_grants).id |
| `request_id` | bigint |  | ∅ | ↗ [leave_requests](#leave_requests).id |
| `kind` | enum('DEDUCT','REFUND') |  | ∅ |  |
| `days` | decimal(10,4) |  | 0.0000 |  |
| `hours` | decimal(10,4) |  | 0.0000 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### leave_requests

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `reason` | varchar(500) | có | ∅ |  |
| `status` | enum('PENDING','APPROVED','REJECTED','CANCELLED') |  | PENDING |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `leave_type_id` | bigint |  | ∅ | ↗ [leave_types](#leave_types).id |
| `mode` | enum('DAY_RANGE','HOUR_RANGE') |  | ∅ |  |
| `from_date` | date |  | ∅ |  |
| `to_date` | date |  | ∅ |  |
| `from_time` | time | có | ∅ |  |
| `to_time` | time | có | ∅ |  |
| `requested_amount` | decimal(10,2) |  | ∅ |  |
| `admin_note` | varchar(500) | có | ∅ |  |
| `processed_by` | bigint | có | ∅ | ↗ [users](#users).id |
| `processed_at` | datetime(6) | có | ∅ |  |
| `applied` | tinyint(1) |  | 1 |  |
| `parent_id` | bigint | có | ∅ | ↗ [leave_requests](#leave_requests).id (cascade) |
| `manager_approved_by` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `manager_approved_at` | datetime(6) | có | ∅ |  |
| `manager_note` | varchar(500) | có | ∅ |  |

### leave_types

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `code` | varchar(50) |  | ∅ |  |
| `name` | varchar(100) |  | ∅ |  |
| `unit` | enum('DAY','HOUR') |  | ∅ |  |
| `deduct_per_day` | decimal(10,2) |  | 1.00 |  |
| `is_paid` | tinyint(1) |  | 1 |  |
| `requires_balance` | tinyint(1) |  | 1 |  |
| `active` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `description` | varchar(255) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `code_key` | varchar(50) | có | ∅ |  |

## Lịch & ngày lễ

### holidays

Duy nhất: (company_key, date_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint | có | ∅ | ↗ [companies](#companies).id (cascade) |
| `holiday_date` | date |  | ∅ |  |
| `name` | varchar(150) |  | ∅ |  |
| `type` | enum('HOLIDAY','COMPENSATORY','SWAP_WORKDAY') |  | HOLIDAY |  |
| `paid` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `date_key` | date | có | ∅ |  |
| `company_key` | bigint | có | ∅ |  |

### work_calendars

Duy nhất: (company_id, default_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `name` | varchar(100) |  | ∅ |  |
| `week_pattern` | varchar(7) |  | FFFFFOO |  |
| `is_default` | tinyint(1) |  | 0 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `default_key` | tinyint | có | ∅ |  |

## Lương & thuế

### formula_variables

Duy nhất: (company_id, name)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `name` | varchar(50) |  | ∅ |  |
| `label` | varchar(100) |  | ∅ |  |
| `expression` | text |  | ∅ |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `show_in_formula` | tinyint(1) |  | 1 |  |
| `category` | varchar(50) | có | ∅ |  |

### payrolls

Duy nhất: (employee_id, monthly_key) · (employee_id, period_from, period_to)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `year` | int |  | ∅ |  |
| `month` | int |  | ∅ |  |
| `base_salary` | decimal(15,2) |  | ∅ |  |
| `allowance` | decimal(15,2) |  | 0.00 |  |
| `bonus` | decimal(15,2) |  | 0.00 |  |
| `overtime_pay` | decimal(15,2) |  | 0.00 |  |
| `gross_salary` | decimal(15,2) |  | ∅ |  |
| `social_insurance` | decimal(15,2) |  | ∅ |  |
| `health_insurance` | decimal(15,2) |  | ∅ |  |
| `unemployment_insurance` | decimal(15,2) |  | ∅ |  |
| `personal_income_tax` | decimal(15,2) |  | ∅ |  |
| `other_deductions` | decimal(15,2) |  | 0.00 |  |
| `net_salary` | decimal(15,2) |  | ∅ |  |
| `status` | enum('DRAFT','APPROVED','PAID') |  | DRAFT |  |
| `note` | text | có | ∅ |  |
| `paid_at` | datetime(6) | có | ∅ |  |
| `approved_at` | datetime(6) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `present_days` | int | có | ∅ |  |
| `total_overtime_hours` | decimal(8,2) | có | ∅ |  |
| `custom_deductions` | json | có | ∅ |  |
| `day_hours` | decimal(8,2) | có | ∅ |  |
| `night_hours` | decimal(8,2) | có | ∅ |  |
| `day_ot` | decimal(8,2) | có | ∅ |  |
| `night_ot` | decimal(8,2) | có | ∅ |  |
| `pay_type` | varchar(10) | có | ∅ |  |
| `standard_work_days` | decimal(5,2) | có | ∅ |  |
| `period_from` | date | có | ∅ |  |
| `period_to` | date | có | ∅ |  |
| `income_entries` | json | có | ∅ | Thu nháº­p thÃªm snapshot: {"VAR": {label, amount}} |
| `allowance_entries` | json | có | ∅ | Trá»£ cáº¥p snapshot: {"VAR": {label, amount}} |
| `custom_formula` | json | có | ∅ | Inline formula snapshot, chá»‰ Ã¡p dá»¥ng cho payroll nÃ y |
| `salary_grade_id` | bigint | có | ∅ | ↗ [salary_grades](#salary_grades).id (set null) |
| `salary_grade_code` | varchar(50) | có | ∅ |  |
| `salary_grade_name` | varchar(255) | có | ∅ |  |
| `approved_by_id` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `paid_by_id` | bigint | có | ∅ | ↗ [users](#users).id (set null) |
| `family_deduction` | decimal(15,2) | có | ∅ |  |
| `insurance_base` | decimal(15,2) | có | ∅ |  |
| `department_id` | bigint | có | ∅ |  |
| `department_name` | varchar(255) | có | ∅ |  |
| `dependents` | int | có | ∅ |  |
| `employer_social_ins` | decimal(15,2) | có | ∅ |  |
| `employer_health_ins` | decimal(15,2) | có | ∅ |  |
| `employer_unemployment_ins` | decimal(15,2) | có | ∅ |  |
| `period_type` | enum('MONTHLY','CUSTOM') |  | MONTHLY |  |
| `monthly_key` | varchar(7) | có | ∅ |  |
| `display_entries` | json | có | ∅ |  |
| `kpi_snapshot` | mediumtext | có | ∅ |  |
| `piece_snapshot` | mediumtext | có | ∅ |  |
| `manual_items` | json | có | ∅ |  |

### salary_formulas

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `effective_date` | date |  | ∅ |  |
| `expression_gross` | text |  | ∅ |  |
| `expression_net` | text |  | ∅ |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `salary_grade_id` | bigint |  | ∅ | ↗ [salary_grades](#salary_grades).id |
| `name` | varchar(100) |  | ∅ |  |
| `custom_vars` | json | có | ∅ | Private variables: {"VAR_NAME": "expression", ...} |
| `deduction_vars` | json | có | ∅ |  |
| `income_vars` | json | có | ∅ | Thu nháº­p thÃªm: {"VAR": {label, expression}} |
| `allowance_vars` | json | có | ∅ | Trá»£ cáº¥p: {"VAR": {label, expression}} |
| `display_vars` | json | có | ∅ |  |

### salary_grade_bands

Duy nhất: (salary_grade_id, code)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `salary_grade_id` | bigint |  | ∅ | ↗ [salary_grades](#salary_grades).id (cascade) |
| `start_hour` | int |  | ∅ |  |
| `end_hour` | int |  | ∅ |  |
| `rate` | decimal(15,2) |  | ∅ |  |
| `code` | varchar(30) |  | ∅ |  |
| `name` | varchar(100) |  | ∅ |  |
| `ot_rate` | decimal(15,2) | có | ∅ |  |

### salary_grades

Duy nhất: (company_id, grade_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `code` | varchar(20) |  | ∅ |  |
| `name` | varchar(100) |  | ∅ |  |
| `pay_type` | enum('DAILY','HOURLY','MONTHLY','PIECE') |  | DAILY |  |
| `base_rate` | decimal(15,2) |  | ∅ |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `department_id` | bigint | có | ∅ | ↗ [departments](#departments).id |
| `company_id` | bigint | có | ∅ | ↗ [companies](#companies).id |
| `deleted` | tinyint(1) |  | 0 |  |
| `grade_key` | varchar(80) | có | ∅ |  |
| `piece_coefficient` | decimal(8,4) |  | 1.0000 |  |
| `base_ot_rate` | decimal(15,2) | có | ∅ |  |

### salary_histories

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id |
| `base_salary` | decimal(15,2) |  | ∅ |  |
| `effective_date` | date |  | ∅ |  |
| `note` | text | có | ∅ |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |

### tax_policies

Duy nhất: (effective_from)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `effective_from` | date |  | ∅ |  |
| `personal_deduction` | decimal(15,2) |  | ∅ | Giảm trừ bản thân / tháng |
| `dependent_deduction` | decimal(15,2) |  | ∅ | Giảm trừ mỗi người phụ thuộc / tháng |
| `pit_brackets` | varchar(1000) |  | ∅ | JSON [{"upTo":10000000,"rate":0.05},...,{"upTo":null,"rate":0.35}] theo tháng |
| `reference_wage` | decimal(15,2) |  | ∅ | Mức tham chiếu (= lương cơ sở) — trần BHXH/BHYT |
| `insurance_cap_multiplier` | int |  | 20 |  |
| `unemployment_cap_multiplier` | int |  | 20 |  |
| `min_wage_region1` | decimal(15,2) |  | ∅ |  |
| `min_wage_region2` | decimal(15,2) |  | ∅ |  |
| `min_wage_region3` | decimal(15,2) |  | ∅ |  |
| `min_wage_region4` | decimal(15,2) |  | ∅ |  |
| `note` | varchar(500) | có | ∅ |  |
| `updated_by` | varchar(150) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

## Kho (warehouse)

### wh_bom_lines

Duy nhất: (product_id, item_id)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `product_id` | bigint |  | ∅ | ↗ [wh_items](#wh_items).id |
| `item_id` | bigint |  | ∅ | ↗ [wh_items](#wh_items).id |
| `quantity` | decimal(18,3) |  | ∅ |  |
| `note` | varchar(255) | có | ∅ |  |

### wh_cost_adjustments

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `warehouse_id` | bigint |  | ∅ | ↗ [wh_warehouses](#wh_warehouses).id |
| `item_id` | bigint |  | ∅ | ↗ [wh_items](#wh_items).id |
| `kind` | enum('SETTLE','REVERSAL') |  | SETTLE |  |
| `issue_movement_id` | bigint |  | ∅ | ↗ [wh_stock_movements](#wh_stock_movements).id |
| `receipt_movement_id` | bigint | có | ∅ | ↗ [wh_stock_movements](#wh_stock_movements).id |
| `quantity` | decimal(18,3) |  | 0.000 |  |
| `provisional_cost` | decimal(18,4) |  | 0.0000 |  |
| `actual_cost` | decimal(18,4) |  | 0.0000 |  |
| `delta_value` | decimal(18,2) |  | ∅ |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |

### wh_count_adjustments

Duy nhất: (adjustment_document_id)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `count_document_id` | bigint |  | ∅ | ↗ [wh_documents](#wh_documents).id |
| `adjustment_document_id` | bigint |  | ∅ | ↗ [wh_documents](#wh_documents).id |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |

### wh_doc_counters

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `company_id` | bigint |  | ∅ | 🔑 |
| `doc_type` | varchar(10) |  | ∅ | 🔑 |
| `year` | int |  | ∅ | 🔑 |
| `last_no` | int |  | 0 |  |

### wh_document_field_values

Duy nhất: (field_id, line_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `document_id` | bigint |  | ∅ | ↗ [wh_documents](#wh_documents).id |
| `line_id` | bigint | có | ∅ | ↗ [wh_document_lines](#wh_document_lines).id |
| `field_id` | bigint |  | ∅ | ↗ [wh_document_fields](#wh_document_fields).id |
| `value_text` | varchar(255) | có | ∅ |  |
| `value_number` | decimal(18,4) | có | ∅ |  |
| `value_date` | date | có | ∅ |  |
| `value_bool` | tinyint(1) | có | ∅ |  |
| `line_key` | bigint | có | ∅ |  |

### wh_document_fields

Duy nhất: (document_id, scope, code)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `document_id` | bigint |  | ∅ | ↗ [wh_documents](#wh_documents).id |
| `scope` | enum('HEADER','LINE') |  | ∅ |  |
| `code` | varchar(30) |  | ∅ |  |
| `label` | varchar(60) |  | ∅ |  |
| `label_en` | varchar(60) | có | ∅ |  |
| `field_type` | enum('TEXT','NUMBER','DATE','SELECT','BOOLEAN') |  | TEXT |  |
| `required` | tinyint(1) |  | 0 |  |
| `options` | text | có | ∅ |  |
| `min_value` | decimal(18,4) | có | ∅ |  |
| `max_value` | decimal(18,4) | có | ∅ |  |
| `show_in_print` | tinyint(1) |  | 1 |  |
| `filter_enabled` | tinyint(1) |  | 0 |  |
| `sort_order` | int |  | 0 |  |

### wh_document_line_parts

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `document_id` | bigint |  | ∅ | ↗ [wh_documents](#wh_documents).id |
| `line_id` | bigint |  | ∅ | ↗ [wh_document_lines](#wh_document_lines).id |
| `item_id` | bigint |  | ∅ | ↗ [wh_items](#wh_items).id |
| `quantity` | decimal(18,3) |  | ∅ |  |
| `unit_cost` | decimal(18,4) |  | 0.0000 |  |

### wh_document_lines

Duy nhất: (document_id, item_id)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `document_id` | bigint |  | ∅ | ↗ [wh_documents](#wh_documents).id |
| `item_id` | bigint |  | ∅ | ↗ [wh_items](#wh_items).id |
| `quantity` | decimal(18,3) | có | ∅ |  |
| `book_quantity` | decimal(18,3) | có | ∅ |  |
| `unit_cost` | decimal(18,2) | có | ∅ |  |
| `note` | varchar(255) | có | ∅ |  |
| `sort_order` | int |  | 0 |  |

### wh_documents

Duy nhất: (company_id, count_key) · (company_id, doc_no) · (company_id, source_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `doc_type` | enum('RECEIPT','ISSUE','TRANSFER','COUNT') |  | ∅ |  |
| `doc_no` | varchar(30) |  | ∅ |  |
| `doc_date` | date |  | ∅ |  |
| `warehouse_id` | bigint |  | ∅ | ↗ [wh_warehouses](#wh_warehouses).id |
| `to_warehouse_id` | bigint | có | ∅ | ↗ [wh_warehouses](#wh_warehouses).id |
| `status` | enum('DRAFT','POSTED','CANCELLED') |  | DRAFT |  |
| `counterparty` | varchar(120) | có | ∅ |  |
| `reason` | varchar(255) | có | ∅ |  |
| `reverses_id` | bigint | có | ∅ | ↗ [wh_documents](#wh_documents).id |
| `template_id` | bigint | có | ∅ | ↗ [wh_voucher_templates](#wh_voucher_templates).id (set null) |
| `template_name` | varchar(120) | có | ∅ |  |
| `source_type` | varchar(30) | có | ∅ |  |
| `source_id` | bigint | có | ∅ |  |
| `line_count` | int |  | 0 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_by` | bigint | có | ∅ |  |
| `posted_by` | bigint | có | ∅ |  |
| `posted_at` | datetime(6) | có | ∅ |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `source_key` | varchar(80) | có | ∅ |  |
| `count_key` | varchar(40) | có | ∅ |  |

### wh_item_codes

Duy nhất: (company_id, uniq_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `item_id` | bigint |  | ∅ | ↗ [wh_items](#wh_items).id |
| `code_type` | enum('SUPPLIER','BARCODE') |  | ∅ |  |
| `code` | varchar(64) |  | ∅ |  |
| `supplier` | varchar(120) | có | ∅ |  |
| `note` | varchar(255) | có | ∅ |  |
| `search_text` | varchar(200) |  |  |  |
| `uniq_key` | varchar(260) | có | ∅ |  |

### wh_items

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `code` | varchar(30) |  | ∅ |  |
| `name` | varchar(150) |  | ∅ |  |
| `unit` | varchar(20) |  | ∅ |  |
| `item_group` | varchar(60) | có | ∅ |  |
| `kind` | enum('PRODUCT','ITEM') |  | ITEM |  |
| `min_stock` | decimal(18,3) | có | ∅ |  |
| `purchase_price` | decimal(18,2) | có | ∅ |  |
| `description` | varchar(255) | có | ∅ |  |
| `image_url` | varchar(255) | có | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `search_text` | varchar(300) |  |  |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `code_key` | varchar(30) | có | ∅ |  |

### wh_provisional_layers

Duy nhất: (movement_id)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `warehouse_id` | bigint |  | ∅ | ↗ [wh_warehouses](#wh_warehouses).id |
| `item_id` | bigint |  | ∅ | ↗ [wh_items](#wh_items).id |
| `document_id` | bigint |  | ∅ | ↗ [wh_documents](#wh_documents).id |
| `movement_id` | bigint |  | ∅ | ↗ [wh_stock_movements](#wh_stock_movements).id |
| `quantity` | decimal(18,3) |  | ∅ |  |
| `qty_rem` | decimal(18,3) |  | ∅ |  |
| `unit_cost` | decimal(18,4) |  | ∅ |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |

### wh_stock_balances

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `company_id` | bigint |  | ∅ |  |
| `warehouse_id` | bigint |  | ∅ | 🔑 ↗ [wh_warehouses](#wh_warehouses).id |
| `item_id` | bigint |  | ∅ | 🔑 ↗ [wh_items](#wh_items).id |
| `quantity` | decimal(18,3) |  | 0.000 |  |
| `avg_cost` | decimal(18,4) |  | 0.0000 |  |
| `cost_known` | tinyint(1) |  | 0 |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |

### wh_stock_movements

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `warehouse_id` | bigint |  | ∅ | ↗ [wh_warehouses](#wh_warehouses).id |
| `item_id` | bigint |  | ∅ | ↗ [wh_items](#wh_items).id |
| `document_id` | bigint |  | ∅ | ↗ [wh_documents](#wh_documents).id |
| `line_id` | bigint | có | ∅ |  |
| `part_id` | bigint | có | ∅ |  |
| `quantity_delta` | decimal(18,3) |  | ∅ |  |
| `unit_cost` | decimal(18,4) |  | 0.0000 |  |
| `balance_after` | decimal(18,3) |  | ∅ |  |
| `avg_cost_after` | decimal(18,4) |  | 0.0000 |  |
| `moved_at` | datetime(6) |  | ∅ |  |
| `created_by` | bigint | có | ∅ |  |

### wh_template_fields

Duy nhất: (template_id, code)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `template_id` | bigint |  | ∅ | ↗ [wh_voucher_templates](#wh_voucher_templates).id |
| `scope` | enum('HEADER','LINE') |  | ∅ |  |
| `code` | varchar(30) |  | ∅ |  |
| `label` | varchar(60) |  | ∅ |  |
| `label_en` | varchar(60) | có | ∅ |  |
| `field_type` | enum('TEXT','NUMBER','DATE','SELECT','BOOLEAN') |  | TEXT |  |
| `required` | tinyint(1) |  | 0 |  |
| `options` | text | có | ∅ |  |
| `min_value` | decimal(18,4) | có | ∅ |  |
| `max_value` | decimal(18,4) | có | ∅ |  |
| `show_in_print` | tinyint(1) |  | 1 |  |
| `filter_enabled` | tinyint(1) |  | 0 |  |
| `sort_order` | int |  | 0 |  |

### wh_template_items

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `company_id` | bigint |  | ∅ |  |
| `template_id` | bigint |  | ∅ | 🔑 ↗ [wh_voucher_templates](#wh_voucher_templates).id |
| `item_id` | bigint |  | ∅ | 🔑 ↗ [wh_items](#wh_items).id |
| `sort_order` | int |  | 0 |  |

### wh_user_warehouses

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `company_id` | bigint |  | ∅ |  |
| `user_id` | bigint |  | ∅ | 🔑 ↗ [users](#users).id |
| `warehouse_id` | bigint |  | ∅ | 🔑 ↗ [wh_warehouses](#wh_warehouses).id |

### wh_voucher_templates

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `name` | varchar(120) |  | ∅ |  |
| `doc_type` | enum('RECEIPT','ISSUE','TRANSFER','COUNT') |  | ∅ |  |
| `description` | varchar(255) | có | ∅ |  |
| `sort_order` | int |  | 0 |  |
| `active` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |

### wh_warehouse_types

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `code` | varchar(30) |  | ∅ |  |
| `name` | varchar(100) |  | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `code_key` | varchar(30) | có | ∅ |  |

### wh_warehouses

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `code` | varchar(30) |  | ∅ |  |
| `name` | varchar(120) |  | ∅ |  |
| `address` | varchar(255) | có | ∅ |  |
| `type_id` | bigint | có | ∅ | ↗ [wh_warehouse_types](#wh_warehouse_types).id |
| `note` | varchar(255) | có | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `updated_at` | datetime |  | CURRENT_TIMESTAMP |  |
| `code_key` | varchar(30) | có | ∅ |  |

## Nhật ký, Excel, khác

### audit_logs

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint | có | ∅ |  |
| `actor_user_id` | bigint | có | ∅ |  |
| `actor_email` | varchar(150) | có | ∅ |  |
| `actor_type` | enum('USER','SYSTEM_ADMIN','IMPERSONATE','SYSTEM') |  | ∅ |  |
| `action` | varchar(50) |  | ∅ |  |
| `entity_type` | varchar(50) | có | ∅ |  |
| `entity_id` | varchar(64) | có | ∅ |  |
| `summary` | varchar(500) | có | ∅ |  |
| `detail` | text | có | ∅ |  |
| `ip` | varchar(64) | có | ∅ |  |
| `request_id` | varchar(64) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |

### billing_items

Duy nhất: (code)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `code` | varchar(30) |  | ∅ |  |
| `name` | varchar(150) |  | ∅ |  |
| `unit_price` | bigint |  | 0 |  |
| `active` | tinyint(1) |  | 1 |  |
| `sort_order` | int |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### billing_subscriptions

Duy nhất: (company_id)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `seats` | int |  | 1 |  |
| `period_from` | date | có | ∅ |  |
| `period_to` | date | có | ∅ |  |
| `items_json` | text |  | ∅ |  |
| `note` | varchar(500) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### demo_data_marks

Duy nhất: (table_name, row_id)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `table_name` | varchar(64) |  | ∅ |  |
| `row_id` | bigint |  | ∅ |  |
| `kind` | varchar(10) |  | ∅ |  |
| `marked_at` | datetime(6) |  | ∅ |  |

### demo_data_runs

Duy nhất: (company_id)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `status` | varchar(10) |  | ∅ |  |
| `by_user_id` | bigint | có | ∅ |  |
| `started_at` | datetime(6) |  | ∅ |  |
| `finished_at` | datetime(6) | có | ∅ |  |
| `summary_json` | text | có | ∅ |  |
| `error_code` | varchar(100) | có | ∅ |  |

### department_shifts

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `department_id` | bigint |  | ∅ | 🔑 ↗ [departments](#departments).id (cascade) |
| `shift_id` | bigint |  | ∅ | 🔑 ↗ [work_shifts](#work_shifts).id (cascade) |

### excel_history

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ |  |
| `user_id` | bigint | có | ∅ |  |
| `type` | enum('EXPORT','IMPORT','REPORT') |  | ∅ |  |
| `module` | varchar(1000) |  | ∅ |  |
| `filename` | varchar(255) |  | ∅ |  |
| `file_url` | varchar(1024) | có | ∅ |  |
| `ok_count` | int | có | ∅ |  |
| `error_count` | int | có | ∅ |  |
| `skip_count` | int | có | ∅ |  |
| `created_at` | datetime(6) |  | CURRENT_TIMESTAMP(6) |  |

### job_run_claims

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `job_key` | varchar(80) |  | ∅ | 🔑 |
| `run_key` | varchar(160) |  | ∅ | 🔑 |
| `claimed_at` | datetime(6) |  | CURRENT_TIMESTAMP(6) |  |

### kpi_assignments

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `set_id` | bigint |  | ∅ | ↗ [kpi_sets](#kpi_sets).id (cascade) |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `from_date` | date |  | ∅ |  |
| `to_date` | date | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### kpi_entries

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `set_id` | bigint |  | ∅ | ↗ [kpi_sets](#kpi_sets).id (cascade) |
| `set_version` | int |  | ∅ |  |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `entry_date` | date |  | ∅ |  |
| `values_json` | mediumtext |  | ∅ |  |
| `created_by` | bigint | có | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### kpi_files

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `set_id` | bigint |  | ∅ | ↗ [kpi_sets](#kpi_sets).id (cascade) |
| `entry_id` | bigint | có | ∅ | ↗ [kpi_entries](#kpi_entries).id (cascade) |
| `field_code` | varchar(20) | có | ∅ |  |
| `uploaded_by` | bigint |  | ∅ |  |
| `file_key` | varchar(255) |  | ∅ |  |
| `file_name` | varchar(255) |  | ∅ |  |
| `content_type` | varchar(100) |  | ∅ |  |
| `file_size` | bigint |  | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |

### kpi_set_versions

Duy nhất: (set_id, version)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `set_id` | bigint |  | ∅ | ↗ [kpi_sets](#kpi_sets).id (cascade) |
| `version` | int |  | ∅ |  |
| `spec_json` | mediumtext |  | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |

### kpi_sets

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `code` | varchar(20) |  | ∅ |  |
| `name` | varchar(120) |  | ∅ |  |
| `description` | varchar(500) | có | ∅ |  |
| `period_type` | varchar(10) |  | ∅ |  |
| `calc_months` | varchar(40) |  | ∅ |  |
| `view_role_ids` | varchar(500) | có | ∅ |  |
| `write_role_ids` | varchar(500) | có | ∅ |  |
| `self_entry` | tinyint(1) |  | 0 |  |
| `active` | tinyint(1) |  | 1 |  |
| `version` | int |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `code_key` | varchar(20) | có | ∅ |  |
| `created_by` | bigint | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### kpi_targets

Duy nhất: (set_id, employee_id, period_year, period_month, indicator_code)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `set_id` | bigint |  | ∅ | ↗ [kpi_sets](#kpi_sets).id (cascade) |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `period_year` | int |  | ∅ |  |
| `period_month` | int |  | ∅ |  |
| `indicator_code` | varchar(20) |  | ∅ |  |
| `target` | decimal(20,4) |  | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### payment_request_counters

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `year` | int |  | ∅ | 🔑 |
| `last_seq` | int |  | 0 |  |

### payment_request_lines

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `request_id` | bigint |  | ∅ | ↗ [payment_requests](#payment_requests).id (cascade) |
| `line_no` | int |  | ∅ |  |
| `item_code` | varchar(30) | có | ∅ |  |
| `name` | varchar(150) |  | ∅ |  |
| `seats` | int |  | 1 |  |
| `unit_price` | bigint |  | 0 |  |
| `months` | int |  | 1 |  |
| `amount` | bigint |  | 0 |  |

### payment_requests

Duy nhất: (number)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `number` | varchar(20) | có | ∅ |  |
| `company_ref_id` | bigint | có | ∅ |  |
| `customer_name` | varchar(200) |  | ∅ |  |
| `customer_tax_code` | varchar(30) | có | ∅ |  |
| `customer_address` | varchar(300) | có | ∅ |  |
| `issue_date` | date |  | ∅ |  |
| `due_date` | date | có | ∅ |  |
| `period_from` | date | có | ∅ |  |
| `period_to` | date | có | ∅ |  |
| `subtotal` | bigint |  | 0 |  |
| `tax_percent` | int |  | 0 |  |
| `tax_amount` | bigint |  | 0 |  |
| `total` | bigint |  | 0 |  |
| `status` | varchar(12) |  | DRAFT |  |
| `sent_at` | datetime(6) | có | ∅ |  |
| `paid_at` | date | có | ∅ |  |
| `paid_amount` | bigint | có | ∅ |  |
| `payment_method` | varchar(30) | có | ∅ |  |
| `payment_note` | varchar(300) | có | ∅ |  |
| `einvoice_no` | varchar(40) | có | ∅ |  |
| `note` | varchar(500) | có | ∅ |  |
| `created_by` | bigint | có | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### piece_entries

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `employee_id` | bigint |  | ∅ | ↗ [employees](#employees).id (cascade) |
| `work_date` | date |  | ∅ |  |
| `product_id` | bigint |  | ∅ | ↗ [piece_products](#piece_products).id |
| `quantity` | int |  | ∅ |  |
| `note` | varchar(255) | có | ∅ |  |
| `status` | varchar(10) |  | PENDING |  |
| `created_by` | bigint | có | ∅ |  |
| `approved_by` | bigint | có | ∅ |  |
| `approved_at` | datetime(6) | có | ∅ |  |
| `reject_reason` | varchar(255) | có | ∅ |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### piece_prices

Duy nhất: (product_id, effective_from)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `product_id` | bigint |  | ∅ | ↗ [piece_products](#piece_products).id (cascade) |
| `effective_from` | date |  | ∅ |  |
| `price` | decimal(18,2) |  | ∅ |  |
| `created_by` | bigint | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### piece_products

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `code` | varchar(20) |  | ∅ |  |
| `name` | varchar(120) |  | ∅ |  |
| `unit` | varchar(20) |  | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `code_key` | varchar(20) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### rate_limit_hits

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `bucket` | varchar(160) |  | ∅ |  |
| `hit_at` | datetime(6) |  | ∅ |  |

### storage_files

Duy nhất: (storage_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `storage_key` | varchar(500) |  | ∅ |  |
| `category` | varchar(30) |  | ∅ |  |
| `file_name` | varchar(255) | có | ∅ |  |
| `content_type` | varchar(100) | có | ∅ |  |
| `size_bytes` | bigint |  | 0 |  |
| `created_by` | bigint | có | ∅ |  |
| `created_at` | datetime(6) |  | CURRENT_TIMESTAMP(6) |  |
| `deleted_at` | datetime(6) | có | ∅ |  |
| `folder_id` | bigint | có | ∅ | ↗ [storage_folders](#storage_folders).id |

### storage_folders

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `parent_id` | bigint | có | ∅ | ↗ [storage_folders](#storage_folders).id |
| `name` | varchar(100) |  | ∅ |  |
| `created_by` | bigint | có | ∅ |  |
| `created_at` | datetime(6) |  | CURRENT_TIMESTAMP(6) |  |

### timeclock_devices

Duy nhất: (serial_no) · (ingest_token_hash)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `vendor` | varchar(20) |  | ZK_ADMS |  |
| `serial_no` | varchar(40) | có | ∅ |  |
| `name` | varchar(100) |  | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `accept_from` | date |  | ∅ |  |
| `last_seen_at` | datetime(6) | có | ∅ |  |
| `last_ip` | varchar(45) | có | ∅ |  |
| `last_punch_at` | datetime | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `ingest_token_hash` | varchar(64) | có | ∅ |  |
| `mapping_json` | text | có | ∅ |  |
| `pull_json` | text | có | ∅ |  |
| `pull_secret` | varchar(500) | có | ∅ |  |
| `pull_next_at` | datetime(6) | có | ∅ |  |
| `pull_last_at` | datetime(6) | có | ∅ |  |
| `pull_last_error` | varchar(100) | có | ∅ |  |
| `pull_cursor` | datetime(6) | có | ∅ |  |
| `driver_json` | text | có | ∅ |  |
| `secrets_json` | text | có | ∅ |  |
| `config_version` | int |  | 1 |  |
| `config_updated_by` | bigint | có | ∅ |  |
| `config_updated_at` | datetime(6) | có | ∅ |  |
| `last_sync_ok_at` | datetime(6) | có | ∅ |  |
| `last_error_at` | datetime(6) | có | ∅ |  |
| `last_event_at` | datetime(6) | có | ∅ |  |
| `stream_owner` | varchar(64) | có | ∅ |  |
| `stream_lease_until` | datetime(6) | có | ∅ |  |
| `pull_fail_count` | int |  | 0 |  |

### timeclock_punches

Duy nhất: (device_id, code, punched_at) · (device_id, source_ref)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `device_id` | bigint |  | ∅ | ↗ [timeclock_devices](#timeclock_devices).id (cascade) |
| `code` | varchar(32) |  | ∅ |  |
| `punched_at` | datetime |  | ∅ |  |
| `raw` | varchar(255) | có | ∅ |  |
| `employee_id` | bigint | có | ∅ | ↗ [employees](#employees).id (set null) |
| `status` | enum('APPLIED','DUPLICATE','UNMAPPED','REJECTED') |  | ∅ |  |
| `reason` | varchar(60) | có | ∅ |  |
| `attendance_id` | bigint | có | ∅ | ↗ [attendances](#attendances).id (set null) |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `source_ref` | varchar(64) | có | ∅ |  |
| `source_type` | varchar(20) | có | ∅ |  |
| `source_device` | varchar(64) | có | ∅ |  |

### timeclock_sync_logs

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id |
| `device_id` | bigint |  | ∅ | ↗ [timeclock_devices](#timeclock_devices).id (cascade) |
| `at` | datetime(6) |  | ∅ |  |
| `kind` | varchar(10) |  | ∅ |  |
| `run_by` | varchar(10) |  | ∅ |  |
| `user_id` | bigint | có | ∅ |  |
| `ok` | tinyint(1) |  | ∅ |  |
| `error_code` | varchar(100) | có | ∅ |  |
| `note` | varchar(100) | có | ∅ |  |
| `received` | int |  | 0 |  |
| `applied` | int |  | 0 |  |
| `duplicate` | int |  | 0 |  |
| `unmapped` | int |  | 0 |  |
| `rejected` | int |  | 0 |  |
| `existing` | int |  | 0 |  |
| `invalid` | int |  | 0 |  |
| `duration_ms` | int |  | 0 |  |

### work_locations

Duy nhất: (company_id, code_key)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `code` | varchar(20) |  | ∅ |  |
| `name` | varchar(100) |  | ∅ |  |
| `type` | enum('OFFICE','WAREHOUSE','SITE','HOME','OTHER') |  | OTHER |  |
| `address` | varchar(255) | có | ∅ |  |
| `latitude` | double | có | ∅ |  |
| `longitude` | double | có | ∅ |  |
| `color` | varchar(7) | có | ∅ |  |
| `note` | varchar(255) | có | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `code_key` | varchar(20) | có | ∅ |  |
| `radius_meters` | int |  | 100 |  |
| `direct_entry` | tinyint(1) |  | 0 |  |

### workflow_actions

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `request_id` | bigint |  | ∅ | ↗ [workflow_requests](#workflow_requests).id (cascade) |
| `step_index` | int |  | ∅ |  |
| `actor_user_id` | bigint |  | ∅ |  |
| `actor_name` | varchar(150) |  | ∅ |  |
| `action` | enum('SUBMIT','APPROVE','REJECT','REQUEST_INFO','RESUBMIT','CANCEL','ACTION_DONE','ACTION_FAILED') |  | ∅ |  |
| `note` | varchar(1000) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |

### workflow_approvers

Duy nhất: (request_id, step_index, user_id)

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `request_id` | bigint |  | ∅ | ↗ [workflow_requests](#workflow_requests).id (cascade) |
| `step_index` | int |  | ∅ |  |
| `user_id` | bigint |  | ∅ |  |

### workflow_files

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `request_id` | bigint | có | ∅ | ↗ [workflow_requests](#workflow_requests).id (cascade) |
| `field_key` | varchar(40) | có | ∅ |  |
| `uploaded_by` | bigint |  | ∅ |  |
| `file_key` | varchar(255) |  | ∅ |  |
| `file_name` | varchar(255) |  | ∅ |  |
| `content_type` | varchar(100) |  | ∅ |  |
| `file_size` | bigint |  | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |

### workflow_requests

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `template_id` | bigint |  | ∅ | ↗ [workflow_templates](#workflow_templates).id |
| `template_name` | varchar(120) |  | ∅ |  |
| `template_version` | int |  | ∅ |  |
| `fields_json` | mediumtext |  | ∅ |  |
| `steps_json` | mediumtext |  | ∅ |  |
| `requester_user_id` | bigint |  | ∅ |  |
| `requester_employee_id` | bigint | có | ∅ |  |
| `requester_name` | varchar(150) |  | ∅ |  |
| `values_json` | mediumtext |  | ∅ |  |
| `status` | enum('PENDING','NEEDS_INFO','APPROVED','REJECTED','CANCELLED','ACTION_FAILED') |  | PENDING |  |
| `current_step` | int |  | 0 |  |
| `finished_at` | datetime(6) | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |

### workflow_templates

| Cột | Kiểu | Null | Mặc định | Ghi chú |
|---|---|---|---|---|
| `id` | bigint |  | ∅ | 🔑 tự tăng |
| `company_id` | bigint |  | ∅ | ↗ [companies](#companies).id (cascade) |
| `name` | varchar(120) |  | ∅ |  |
| `description` | varchar(500) | có | ∅ |  |
| `fields_json` | mediumtext |  | ∅ |  |
| `steps_json` | mediumtext |  | ∅ |  |
| `active` | tinyint(1) |  | 1 |  |
| `version` | int |  | 1 |  |
| `deleted` | tinyint(1) |  | 0 |  |
| `created_by` | bigint | có | ∅ |  |
| `created_at` | datetime(6) |  | ∅ |  |
| `updated_at` | datetime(6) |  | ∅ |  |
| `submit_role_ids` | varchar(500) | có | ∅ |  |
| `view_role_ids` | varchar(500) | có | ∅ |  |
