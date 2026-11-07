-- V43: quyền xem nhật ký thao tác (AUDIT_VIEW) tách khỏi nhóm "Công ty" sang nhóm riêng "AUDIT".
-- Trước đây AUDIT_VIEW là quyền *_VIEW duy nhất của nhóm COMPANY nên PermissionConsistencyService coi nó là "quyền xem" của cả nhóm:
-- vai trò còn COMPANY_MANAGE thì mỗi lần lưu AUDIT_VIEW bị tự thêm lại, không tắt được. Tách nhóm để bật / tắt độc lập.
-- Chỉ đổi nhóm hiển thị; vai trò đang có AUDIT_VIEW giữ nguyên.
UPDATE permissions SET module = 'AUDIT' WHERE code = 'AUDIT_VIEW';
