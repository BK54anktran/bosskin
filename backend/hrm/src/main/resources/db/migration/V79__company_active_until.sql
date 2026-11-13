-- V79: ngày sử dụng đến của công ty "Đang sử dụng" (13/11/2026; ghi nhận thu phiếu Đề nghị thanh toán đặt bằng ngày hết kỳ của phiếu).
-- Chỉ để theo dõi — hết ngày KHÔNG tự khoá công ty (khác dùng thử: trial_expires_at). NULL = chưa khai báo.
ALTER TABLE companies ADD COLUMN active_until date DEFAULT NULL;
