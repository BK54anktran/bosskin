-- Quy trình tự tạo (đợt 2): bước "hành động" tự đổi dữ liệu khi duyệt xong (đổi bậc lương / chức vụ / điều chuyển phòng ban).
-- Đơn có thể dừng ở ACTION_FAILED khi hành động lỗi (người có WORKFLOW_MANAGE thực thi lại sau khi sửa nguyên nhân).
ALTER TABLE workflow_requests
  MODIFY status enum('PENDING','NEEDS_INFO','APPROVED','REJECTED','CANCELLED','ACTION_FAILED') NOT NULL DEFAULT 'PENDING';
ALTER TABLE workflow_actions
  MODIFY action enum('SUBMIT','APPROVE','REJECT','REQUEST_INFO','RESUBMIT','CANCEL','ACTION_DONE','ACTION_FAILED') NOT NULL;
