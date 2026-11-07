-- Đơn tăng ca nhập "từ giờ – đến giờ" thay cho số phút + ngày/đêm + trong/ngoài ca: chấm công tự tính phần trong ca / ngoài ca,
-- giờ ngày / đêm và chia theo khung giờ tính công. Đơn cũ (số phút + phạm vi + ngày/đêm) vẫn tính như trước.
-- Bỏ cột chọn khung của V48 (không còn dùng: khung được suy ra từ khoảng giờ).
ALTER TABLE attendance_requests DROP FOREIGN KEY fk_att_req_ot_band;
ALTER TABLE attendance_requests
    DROP COLUMN requested_overtime_band_id,
    ADD COLUMN requested_overtime_from TIME NULL,
    ADD COLUMN requested_overtime_to TIME NULL;
