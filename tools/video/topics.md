# Hàng đợi chủ đề video hằng ngày

Tác vụ định kỳ lấy **chủ đề đầu tiên có trạng thái `chờ`**, làm xong đổi sang `đã dựng YYYY-MM-DD` (hoặc `cần duyệt`). Thêm chủ đề mới ở cuối bảng.
Quy tắc nội dung: **tạm thời KHÔNG làm chủ đề về luật / thuế / bảo hiểm / mức lương theo quy định** (chỉ nói về tính năng và công việc hằng ngày của BossKin); không nêu con số pháp lý; ví dụ số liệu (nếu có) phải tính lại và ghi "ví dụ minh hoạ"; không hứa tính năng BossKin chưa có; xem `tools/video/README.md`.

| # | Chủ đề (tiêu đề video) | Ý chính / việc phải kiểm | Trạng thái |
|---|---|---|---|
| 1 | Thuế TNCN 2026: lương nhân viên bị trừ thuế khác đi | `scripts/thue-tncn-2026.json` (đối chiếu Điều 9 Luật 109/2025/QH15 trước khi đăng) | đã dựng 2026-10-18 |
| 2 | Chấm công ca đêm đúng luật | Ca đêm qua ngày, tính giờ làm đêm và phụ cấp; chỉ nêu mức luật khi đã tra nguồn (Bộ luật Lao động 2019, Nghị định 145/2020); BossKin: ca đêm, chấm công qua đêm | tạm bỏ (về luật) |
| 3 | Cuối tháng chốt công mất bao lâu? | Chốt công thủ công vs duyệt hàng loạt; BossKin: duyệt công hàng loạt, bảng công, sửa giờ; không bịa số phút tiết kiệm | chờ |
| 4 | Người phụ thuộc: đăng ký thế nào để khỏi sót | Giảm trừ 6,2 triệu/người/tháng (NQ 110/2025/UBTVQH15), hồ sơ đăng ký, mã số thuế người phụ thuộc; BossKin: quản lý người phụ thuộc theo tháng | tạm bỏ (về luật) |
| 5 | Quỹ phép năm: nhân viên còn bao nhiêu ngày? | Sổ phép, quỹ theo loại phép; nêu số ngày phép năm theo luật chỉ khi đã tra nguồn; BossKin: sổ phép, sổ trừ/hoàn | chờ |
| 6 | Chấm công GPS: chống chấm hộ | Chấm theo vị trí, gắn một thiết bị / nhân viên; BossKin: GPS + gắn thiết bị | chờ |
| 7 | Bảng lương: thưởng, phụ cấp, tăng ca tính ra sao | Công thức lương, phụ cấp chịu thuế / không chịu thuế, tăng ca; BossKin: công thức riêng, phiếu lương | chờ |
| 8 | Chủ quán còn chấm công bằng sổ? | Chấm công trên điện thoại, xếp ca, bảng công; BossKin: chấm công GPS, ca đêm / ca gãy / ca linh hoạt (không nêu quy định luật) | chờ |
| 9 | Xếp ca cho cả xưởng trong vài phút | Lưới ca, mẫu xoay ca, đổi ca giữa nhân viên; BossKin: xếp ca, xoay ca, đổi / nhường ca | chờ |
| 10 | Duyệt đơn nghỉ phép, sửa giờ chỉ trong một chạm | Đơn nghỉ, đơn sửa giờ, quản lý trực tiếp duyệt; BossKin: duyệt đơn, quản lý trực tiếp, thông báo | chờ |
| 11 | Phiếu lương gửi thẳng tới điện thoại nhân viên | Nhân viên xem phiếu lương, lịch sử công trên app; BossKin: phiếu lương cá nhân (không nêu mức thuế / bảo hiểm theo luật) | chờ |
| 12 | Quản lý biết ai đi trễ ngay lúc đó | Báo đi trễ / về sớm cho quản lý trực tiếp, hộp thư thông báo dùng chung; BossKin: thông báo cho quản lý | chờ |
| 13 | Từ file Excel sang BossKin: nhập dữ liệu có khó không? | Nhập Excel có xem trước, file mẫu; BossKin: nhập / xuất Excel, xem trước trước khi nhập | chờ |
