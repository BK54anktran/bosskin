-- Chấm công không cần xếp ca (V25): giới hạn thời gian của một lượt chấm.
--  * no_shift_max_session_minutes: quá số phút này kể từ lúc chấm vào mà chưa chấm ra → không còn chấm ra được (lượt coi như không có check-out). NULL = 24 giờ như cũ.
--  * no_shift_max_counted_minutes: tối đa số phút được tính công của một lượt (chấm ra muộn hơn vẫn bị trừ về mức này). NULL = không giới hạn.
ALTER TABLE companies
    ADD COLUMN no_shift_max_session_minutes INT NULL AFTER check_in_without_shift,
    ADD COLUMN no_shift_max_counted_minutes INT NULL AFTER no_shift_max_session_minutes;
