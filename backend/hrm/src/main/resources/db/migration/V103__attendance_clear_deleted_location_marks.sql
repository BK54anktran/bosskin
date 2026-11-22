-- Dữ liệu cũ: lượt chấm còn trỏ tới địa điểm đã xoá mềm làm lịch sử chấm công báo lỗi 500 (không tìm thấy địa điểm).
-- Bỏ dấu địa điểm đã lưu của các lượt đó (coi như chưa gán địa điểm; toạ độ vẫn còn). Chỉ sửa dữ liệu, không đổi lược đồ.
UPDATE attendances a JOIN work_locations w ON w.id = a.check_in_location_id AND w.deleted = 1
   SET a.check_in_location_id = NULL;
UPDATE attendances a JOIN work_locations w ON w.id = a.check_out_location_id AND w.deleted = 1
   SET a.check_out_location_id = NULL;
