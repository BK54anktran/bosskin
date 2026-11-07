-- Ghi chú nhân viên nhập lúc tự check-in / check-out (hiện ở lịch sử chấm công)
ALTER TABLE attendances
  ADD COLUMN check_in_note varchar(255) NULL AFTER check_out_longitude,
  ADD COLUMN check_out_note varchar(255) NULL AFTER check_in_note;
