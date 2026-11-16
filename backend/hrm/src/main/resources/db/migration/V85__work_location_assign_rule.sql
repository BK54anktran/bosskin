-- "Gán địa điểm khi xếp ca" thuộc tính năng SHIFT_LOCATION nên không còn đòi quyền Xem danh mục (thuộc WORK_LOCATION, có thể bị tắt riêng):
-- màn Phân quyền chỉ cho tích ô khi đã có quyền đứng trước (required_rule).
UPDATE permissions SET required_rule = 'SHIFT_VIEW' WHERE code = 'WORK_LOCATION_ASSIGN';
