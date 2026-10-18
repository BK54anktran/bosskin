# Hàng đợi chủ đề video hằng ngày

Tác vụ định kỳ lấy **chủ đề đầu tiên có trạng thái `chờ`**, làm xong đổi sang `đã dựng YYYY-MM-DD` (hoặc `cần duyệt`). Thêm chủ đề mới ở cuối bảng.
Quy tắc nội dung: ví dụ số liệu phải tính lại, số liệu luật / thuế phải tra nguồn chính thống và ghi vào `disclaimer`; không hứa tính năng BossKin chưa có; xem `tools/video/README.md`.

| # | Chủ đề (tiêu đề video) | Ý chính / việc phải kiểm | Trạng thái |
|---|---|---|---|
| 1 | Thuế TNCN 2026: lương nhân viên bị trừ thuế khác đi | `scripts/thue-tncn-2026.json` (đối chiếu Điều 9 Luật 109/2025/QH15 trước khi đăng) | đã dựng 2026-10-18 |
| 2 | Chấm công ca đêm đúng luật | Ca đêm qua ngày, tính giờ làm đêm và phụ cấp; chỉ nêu mức luật khi đã tra nguồn (Bộ luật Lao động 2019, Nghị định 145/2020); BossKin: ca đêm, chấm công qua đêm | chờ |
| 3 | Cuối tháng chốt công mất bao lâu? | Chốt công thủ công vs duyệt hàng loạt; BossKin: duyệt công hàng loạt, bảng công, sửa giờ; không bịa số phút tiết kiệm | chờ |
| 4 | Người phụ thuộc: đăng ký thế nào để khỏi sót | Giảm trừ 6,2 triệu/người/tháng (NQ 110/2025/UBTVQH15), hồ sơ đăng ký, mã số thuế người phụ thuộc; BossKin: quản lý người phụ thuộc theo tháng | chờ |
| 5 | Quỹ phép năm: nhân viên còn bao nhiêu ngày? | Sổ phép, quỹ theo loại phép; nêu số ngày phép năm theo luật chỉ khi đã tra nguồn; BossKin: sổ phép, sổ trừ/hoàn | chờ |
| 6 | Chấm công GPS: chống chấm hộ | Chấm theo vị trí, gắn một thiết bị / nhân viên; BossKin: GPS + gắn thiết bị | chờ |
| 7 | Bảng lương: thưởng, phụ cấp, tăng ca tính ra sao | Công thức lương, phụ cấp chịu thuế / không chịu thuế, tăng ca; BossKin: công thức riêng, phiếu lương | chờ |
