-- Đơn tăng ca chọn khung giờ tính công (tuỳ chọn): số phút OT của đơn ghi thẳng vào khung đã chọn khi duyệt công.
-- NULL = tự chia theo giờ có mặt (như trước). Khung không bị xoá, chỉ ngừng dùng nên khoá ngoại luôn còn hiệu lực.
ALTER TABLE attendance_requests
    ADD COLUMN requested_overtime_band_id BIGINT NULL,
    ADD CONSTRAINT fk_att_req_ot_band FOREIGN KEY (requested_overtime_band_id) REFERENCES time_bands (id);
