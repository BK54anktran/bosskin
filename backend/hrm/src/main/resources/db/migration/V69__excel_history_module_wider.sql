-- Xuất / nhập "tất cả loại" ghép tên mọi loại dữ liệu vào cột module; thêm nhiều loại Excel mới làm chuỗi vượt 255 ký tự (lỗi 409 khi xuất tất cả).
ALTER TABLE excel_history MODIFY module VARCHAR(1000) NOT NULL;
