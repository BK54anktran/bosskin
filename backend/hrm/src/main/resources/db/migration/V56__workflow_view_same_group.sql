-- V56: WORKFLOW_VIEW về chung nhóm WORKFLOW với Gửi đơn / Dựng mẫu (màn Phân quyền hiện một nhóm, Xem đứng trên Quản lý).
-- WORKFLOW_SUBMIT được miễn "phải có quyền xem" ở PermissionConsistencyService.NO_VIEW_REQUIRED.
UPDATE permissions SET module = 'WORKFLOW' WHERE code = 'WORKFLOW_VIEW';
