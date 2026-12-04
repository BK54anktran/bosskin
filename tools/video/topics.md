# Hàng đợi chủ đề video hằng ngày

Tác vụ định kỳ lấy **chủ đề đầu tiên có trạng thái `chờ`**, làm xong đổi sang `đã dựng YYYY-MM-DD` (hoặc `cần duyệt`). Thêm chủ đề mới ở cuối bảng.
Quy tắc nội dung: **tạm thời KHÔNG làm chủ đề về luật / thuế / bảo hiểm / mức lương theo quy định** (chỉ nói về tính năng và công việc hằng ngày của BossKin); không nêu con số pháp lý; ví dụ số liệu (nếu có) phải tính lại và ghi "ví dụ minh hoạ"; không hứa tính năng BossKin chưa có; xem `tools/video/README.md`.

Giọng: **do chủ dự án tạo bằng Muse AI** (tác vụ chỉ viết kịch bản + in lời đọc; khi nhận file giọng thì dựng bằng `--audio`). Không dùng `--edge` hay `--fake-voice` cho bản giao. Kiểu video mẫu: `scripts/di-tre-5-phut.json` (clip nền + ảnh app thật + phụ đề + màn kết).

Trạng thái: `chờ` → `chờ giọng` (đã viết kịch bản, đang chờ file giọng) → `đã dựng YYYY-MM-DD`.

Nhóm **đời thường** (ghi "**Đời thường.**"): mở bằng một tình huống ai cũng gặp (kể chuyện ngắn, có thể hội thoại 1–2 câu, giọng gần gũi, hài nhẹ), rồi dẫn tới cách BossKin giúp. Không chê bai hay đổ lỗi cho nhân viên lẫn quản lý (cả hai bên đều có lý), không dùng tên thật, không bịa số liệu hoặc câu chuyện "khách hàng đã nói". Sau tình huống thì chỉ nêu tính năng có thật. Hàng đợi được xen kẽ: một chủ đề đời thường rồi một chủ đề tính năng.

| # | Chủ đề (tiêu đề video) | Ý chính / việc phải kiểm | Trạng thái |
|---|---|---|---|
| 1 | Thuế TNCN 2026: lương nhân viên bị trừ thuế khác đi | `scripts/thue-tncn-2026.json` (đối chiếu Điều 9 Luật 109/2025/QH15 trước khi đăng) | đã dựng 2026-10-18 |
| 14 | Đi trễ 5 phút có bị tính là đi trễ không? | **Đời thường.** Tranh cãi vài phút giữa nhân viên và quản lý; BossKin: dung sai đi trễ / về sớm cài theo công ty hoặc phòng ban, số liệu rõ ràng ai cũng xem được | đã dựng 2026-10-19 |
| 8 | Chủ quán còn chấm công bằng sổ? | Chấm công trên điện thoại, xếp ca, bảng công; BossKin: chấm công GPS, ca đêm / ca gãy / ca linh hoạt (không nêu quy định luật) | đã dựng 2026-10-26 |
| 2 | Chấm công ca đêm đúng luật | Ca đêm qua ngày, tính giờ làm đêm và phụ cấp; chỉ nêu mức luật khi đã tra nguồn (Bộ luật Lao động 2019, Nghị định 145/2020); BossKin: ca đêm, chấm công qua đêm | tạm bỏ (về luật) |
| 15 | Quản lý ngại nhắc nhân viên đi trễ? | **Đời thường.** Quản lý ngại nhắc, nhân viên không biết mình bị tính; BossKin: báo đi trễ / về sớm cho quản lý trực tiếp, để hệ thống nhắc thay | đã dựng 2026-10-27 |
| 3 | Cuối tháng chốt công mất bao lâu? | Chốt công thủ công vs duyệt hàng loạt; BossKin: duyệt công hàng loạt, bảng công, sửa giờ; không bịa số phút tiết kiệm | đã dựng 2026-10-29 |
| 16 | Quên chấm công, về nhà mới nhớ | **Đời thường.** Quên chấm ra, nhắn xin sửa giờ qua tin nhắn bị trôi; BossKin: đơn sửa giờ trên app, quản lý duyệt có ghi nhận | đã dựng 2026-10-30 |
| 6 | Chấm công GPS: chống chấm hộ | Chấm theo vị trí, gắn một thiết bị / nhân viên; BossKin: GPS + gắn thiết bị | đã dựng 2026-11-02 (hẹn đăng tháng 11) |
| 17 | Xin nghỉ qua Zalo, tin nhắn bị trôi mất | **Đời thường.** Xin nghỉ nhắn trong nhóm chat, quản lý quên, cuối tháng cãi nhau; BossKin: đơn nghỉ trên app, duyệt một chạm, sổ phép | đã dựng 2026-11-03 (hẹn đăng tháng 11) |
| 9 | Xếp ca cho cả xưởng trong vài phút | Lưới ca, mẫu xoay ca, đổi ca giữa nhân viên; BossKin: xếp ca, xoay ca, đổi / nhường ca | đã dựng 2026-11-05 (hẹn đăng tháng 11) |
| 18 | Đổi ca nhắn nhóm chat, rối tung hết | **Đời thường.** Ai đổi với ai, ai trực hôm nào; BossKin: đổi / nhường ca trên app, quản lý duyệt | đã dựng 2026-11-06 (hẹn đăng tháng 11) |
| 10 | Duyệt đơn nghỉ phép, sửa giờ chỉ trong một chạm | Đơn nghỉ, đơn sửa giờ, quản lý trực tiếp duyệt; BossKin: duyệt đơn, quản lý trực tiếp, thông báo | đã dựng 2026-11-07 (hẹn đăng tháng 11) |
| 19 | "Lương em sao ít vậy?" — câu hỏi cuối tháng | **Đời thường.** Cuối tháng nhân viên thắc mắc, kế toán giải thích từng khoản; BossKin: phiếu lương từng nhân viên tự xem, công và khoản cộng trừ rõ (không nêu mức luật) | đã dựng 2026-11-09 (hẹn đăng tháng 11) |
| 11 | Phiếu lương gửi thẳng tới điện thoại nhân viên | Nhân viên xem phiếu lương, lịch sử công trên app; BossKin: phiếu lương cá nhân (không nêu mức thuế / bảo hiểm theo luật) | đã dựng 2026-11-10 (hẹn đăng tháng 11) |
| 20 | Cuối tháng ngồi đối chiếu bảng công đến khuya | **Đời thường.** Chốt công bằng giấy và Excel; BossKin: bảng công, duyệt hàng loạt, sửa giờ (không bịa số phút tiết kiệm) | đã dựng 2026-11-12 (hẹn đăng tháng 11) |
| 12 | Quản lý biết ai đi trễ ngay lúc đó | Báo đi trễ / về sớm cho quản lý trực tiếp, hộp thư thông báo dùng chung; BossKin: thông báo cho quản lý | đã dựng 2026-11-13 (hẹn đăng tháng 11) |
| 21 | Chủ đi vắng vẫn biết hôm nay ai đi làm | **Đời thường.** Đi công tác vẫn xem được; BossKin: màn Tổng quan, ai đã chấm công / nghỉ phép / chưa chấm | đã dựng 2026-11-14 (hẹn đăng tháng 11) |
| 13 | Từ file Excel sang BossKin: nhập dữ liệu có khó không? | Nhập Excel có xem trước, file mẫu; BossKin: nhập / xuất Excel, xem trước trước khi nhập | đã dựng 2026-10-20 (dựng lại 2026-10-24 theo chuẩn 30 ngày) |
| 22 | Ca đêm: vào tối nay, ra sáng mai thì chấm thế nào? | **Đời thường.** Ca qua ngày hay bị tính nhầm; BossKin: chấm công qua đêm, công tính về đúng ngày làm (không nêu quy định luật) | đã dựng 2026-11-16 (hẹn đăng tháng 11) |
| 4 | Người phụ thuộc: đăng ký thế nào để khỏi sót | Giảm trừ 6,2 triệu/người/tháng (NQ 110/2025/UBTVQH15), hồ sơ đăng ký, mã số thuế người phụ thuộc; BossKin: quản lý người phụ thuộc theo tháng | tạm bỏ (về luật) |
| 23 | Nhân viên mới tuần đầu: tài khoản, hồ sơ, hợp đồng ở đâu? | **Đời thường.** Tuần đầu tiên rối giấy tờ; BossKin: hồ sơ nhân viên, hợp đồng, giấy tờ, cảnh báo hết hạn (chỉ nói tính năng) | đã dựng 2026-11-17 (hẹn đăng tháng 11) |
| 5 | Quỹ phép năm: nhân viên còn bao nhiêu ngày? | Sổ phép, quỹ theo loại phép; nêu số ngày phép năm theo luật chỉ khi đã tra nguồn; BossKin: sổ phép, sổ trừ/hoàn | đã dựng 2026-11-19 (hẹn đăng tháng 11) |
| 24 | Nhân viên thấy không công bằng vì không thấy dữ liệu | **Đời thường.** Nhân viên không biết mình đã chấm những ngày nào; BossKin: nhân viên tự xem lịch sử chấm công, vị trí chấm, đơn đã gửi | đã dựng 2026-11-20 (hẹn đăng tháng 11) |
| 7 | Bảng lương: thưởng, phụ cấp, tăng ca tính ra sao | Công thức lương, phụ cấp chịu thuế / không chịu thuế, tăng ca; BossKin: công thức riêng, phiếu lương | đã dựng 2026-11-21 (hẹn đăng tháng 11) |
| 25 | Quy trình tự tạo: mẫu đơn và chuỗi duyệt | `scripts/mau-don-tu-tao.json` | đã dựng 2026-11-23 (hẹn đăng tháng 11) |
| 26 | KPI tuỳ biến theo công ty | `scripts/kpi-tuy-bien.json` | đã dựng 2026-11-24 (hẹn đăng tháng 11) |
| 27 | Phân quyền vừa đủ | `scripts/phan-quyen-vua-du.json` | đã dựng 2026-11-26 (hẹn đăng tháng 11) |
| 28 | Hợp đồng, giấy tờ sắp hết hạn | `scripts/hop-dong-het-han.json` | đã dựng 2026-11-27 (hẹn đăng tháng 11) |
| 29 | Lịch làm việc và ngày lễ theo phòng ban | `scripts/lich-lam-viec-ngay-le.json` | đã dựng 2026-11-28 (hẹn đăng tháng 11) |
| 30 | Sơ đồ tổ chức: ai quản lý ai | `scripts/ai-quan-ly-ai.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-05) |
| 31 | Chấm công bằng khuôn mặt | `scripts/cham-cong-khuon-mat.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-07) |
| 32 | Mỗi ca một địa điểm làm việc | `scripts/dia-diem-lam-viec.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-08) |
| 33 | Đơn tăng ca ghi rõ từ giờ đến giờ | `scripts/tang-ca-don-rieng.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-10) |
| 34 | Nhân viên tự đăng ký lịch làm việc | `scripts/dang-ky-lich-lam-viec.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-11) |
| 35 | Hồ sơ nhân viên thiếu giấy tờ | `scripts/tai-lieu-thieu.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-12) |
| 36 | Thiết lập nhanh cho công ty mới | `scripts/thiet-lap-nhanh.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-14) |
| 37 | Dữ liệu mẫu để xem thử | `scripts/du-lieu-mau.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-15) |
| 38 | Khoá kỳ công sau khi chốt | `scripts/khoa-ky-cong.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-17) |
| 39 | Nhân viên nghỉ việc, dọn dẹp thế nào | `scripts/nghi-viec-giu-ho-so.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-18) |
| 40 | Quá trình công tác của nhân viên | `scripts/qua-trinh-cong-tac.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-19) |
| 41 | Tăng lương giữa tháng bằng phụ lục | `scripts/phu-luc-hop-dong.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-21) |
| 42 | Tự tạo bảng dữ liệu riêng | `scripts/bang-du-lieu-rieng.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-22) |
| 43 | Phát tài khoản hàng loạt | `scripts/phat-tai-khoan-hang-loat.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-24) |
| 44 | Bật xác thực hai lớp | `scripts/xac-thuc-2-lop.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-25) |
| 45 | Đổi thông tin cá nhân phải qua duyệt | `scripts/sua-ho-so-co-duyet.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-26) |
| 46 | Chấm công nhiều lượt khi không có ca | `scripts/cham-cong-nhieu-luot.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-28) |
| 47 | Ghi chú và vị trí lúc chấm công | `scripts/ghi-chu-vi-tri-cham-cong.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-29) |
| 48 | Múi giờ và tiền tệ theo công ty | `scripts/mui-gio-tien-te.json` | đã dựng 2026-12-04 (hẹn đăng 2026-12-31) |
