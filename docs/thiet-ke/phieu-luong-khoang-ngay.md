# Phiếu lương theo khoảng ngày tuỳ chọn (V39, 20/10/2026)

Yêu cầu của chủ dự án: ngoài tạo phiếu theo tháng còn tạo được theo khung thời gian (từ ngày nào đến ngày nào).

## Quyết định (mặc định hợp lý, chủ dự án có thể đổi)
| Vấn đề | Chọn | Lý do |
|---|---|---|
| Lưu thế nào | `payrolls.period_type` MONTHLY (như cũ) \| CUSTOM; CUSTOM có `period_from`/`period_to` do người dùng chọn; `year`/`month` = tháng của **ngày cuối** để xếp vào danh sách / báo cáo tháng | Không phải sửa các truy vấn / báo cáo theo tháng |
| Unique | Bỏ `uq_payroll(employee, year, month)`; thay bằng `uq_payroll_monthly(employee, monthly_key)` (cột sinh, chỉ phiếu MONTHLY) + `uq_payroll_period(employee, from, to)` | Một NV có thể có nhiều phiếu khoảng ngày trong một tháng |
| Chồng ngày | Chặn (409 `error.payroll.period_overlap\|từ\|đến`) mọi phiếu chồng ngày với phiếu khác của cùng NV — cả phiếu tháng vs phiếu khoảng ngày | Tránh trả lương hai lần cho cùng ngày công |
| Độ dài | 1–93 ngày (`error.payroll.period_invalid`, `period_too_long\|93`) | Chặn gõ nhầm năm |
| Công chuẩn | `STANDARD_WORK_DAYS` **luôn theo lịch làm việc** của khoảng đó (F 1 / H 0,5, ngày lễ…), bất kể cài đặt "công chuẩn theo lịch" của công ty | Số cố định 22 không có nghĩa với khoảng ngắn |
| Thuế / BH | Giữ cách tính hiện có (chính sách hiệu lực ở **ngày cuối**, người phụ thuộc theo tháng của ngày cuối, BH trên mức đóng của tháng); công thức NET quyết định có trừ hay không | Công ty trả lương theo tuần / theo đợt thường tự đặt công thức riêng; không tự ý chia nhỏ giảm trừ |
| Tính lại / sửa nháp | Giữ nguyên khoảng ngày (`recalculateInPlace` dùng `period_from/to` khi CUSTOM) | |

## Luồng
`POST /api/v1/payrolls/generate` nhận `{employeeId, from, to, formulaId?}` (yyyy-MM-dd) → phiếu CUSTOM; vẫn nhận `{employeeId, year, month, formulaId?}` → phiếu tháng. Quyền PAYROLL_CREATE + phạm vi phòng ban như cũ.
`PayrollService.generateCustom`; phản hồi thêm `periodType`. FE: hộp "Tạo phiếu lương" có nút chọn *Theo tháng / Theo khoảng ngày* (`payroll_screen.dart`, `_GenerateDialog`);
danh sách đã hiện khoảng ngày bằng `formatPayrollPeriod`.

## Chưa làm
Báo cáo / tổng hợp theo tháng gộp cả phiếu khoảng ngày theo tháng của ngày cuối (đúng với việc trả tiền thật nhưng chưa tách riêng); xuất phiếu lương theo khoảng ngày; chia nhỏ giảm trừ gia cảnh / BH theo số ngày.
