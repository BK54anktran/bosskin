-- Tách tính năng (system admin bật / tắt theo công ty) "Địa điểm làm việc" thành hai:
--   WORK_LOCATION  = Quản lý địa điểm (menu + danh mục)
--   SHIFT_LOCATION = Gắn địa điểm vào ca (giữ mã cũ)
-- Công ty đã tắt SHIFT_LOCATION thì tắt luôn WORK_LOCATION để giữ nguyên hành vi (mã mới không có trong danh sách = bật).
UPDATE companies SET disabled_features = CONCAT_WS(',', disabled_features, 'WORK_LOCATION')
WHERE FIND_IN_SET('SHIFT_LOCATION', disabled_features) AND NOT FIND_IN_SET('WORK_LOCATION', disabled_features);
