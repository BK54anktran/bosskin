-- Tự check-in/check-out (ATTENDANCE_SELF) không còn phụ thuộc quyền xem dữ liệu chấm công (ATTENDANCE_VIEW).
-- Cùng với FeatureModule.noViewRequiredPermissions(): bật Tự check-in không còn tự kéo theo ATTENDANCE_VIEW.
UPDATE permissions SET required_rule = NULL WHERE code = 'ATTENDANCE_SELF';
