-- Công tắc công ty cho ghi chú lúc chấm công (V37): tắt thì ẩn ô ghi chú ở màn Check-in, ẩn tab "Ghi chú" ở Chấm công và bỏ qua ghi chú app gửi lên.
-- Mặc định bật để công ty đang dùng không đổi hành vi.
ALTER TABLE companies ADD COLUMN punch_note_enabled tinyint(1) NOT NULL DEFAULT 1;
