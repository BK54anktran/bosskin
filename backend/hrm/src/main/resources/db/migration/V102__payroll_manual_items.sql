-- Khoản thêm nhanh trên một phiếu lương nháp: {"TÊN_BIẾN": {group: INCOME|ALLOWANCE|DEDUCTION, label, amount, sortOrder}}.
-- Chỉ áp cho phiếu đó (không đổi công thức); là đầu vào nhập tay nên được giữ khi tính lại; cộng vào TOTAL_INCOME / TOTAL_ALLOWANCE / TOTAL_DEDUCTION_ITEMS.
ALTER TABLE payrolls ADD COLUMN manual_items JSON NULL;
