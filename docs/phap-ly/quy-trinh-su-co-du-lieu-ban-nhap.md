<!--
BẢN NHÁP quy trình xử lý sự cố lộ / mất dữ liệu cá nhân và phối hợp với cơ quan nhà nước của BossKin.
Soạn từ mã nguồn (nhánh dev) và bộ kiểm tra vn-law-check. KHÔNG phải tư vấn pháp lý; luật sư xem lại trước khi áp dụng.
- [ĐIỀN: ...] = thông tin không có trong code, chủ dự án tự điền.
- [KIỂM TRA: ...] = cần xác nhận. "CHƯA XÁC MINH" = số điều / mức phạt chưa đối chiếu toàn văn, không dùng làm căn cứ.
Chưa đưa lên landing / app; không đưa lên main.
-->

# Quy trình xử lý sự cố dữ liệu và phối hợp cơ quan chức năng (bản nháp)

**Phiên bản:** 0.1 · **Người chịu trách nhiệm sự cố:** Trần Ngọc Anh (chủ sở hữu) · **Người thay thế:** chưa có [ĐIỀN: nếu có] · **Trực ngoài giờ:** không có người trực 24/7; cảnh báo tự động gửi qua Discord, xử lý ngay khi nhận được

## 1. Mục đích và phạm vi

Quy định cách BossKin phát hiện, đánh giá, ngăn chặn và báo cáo sự cố làm **lộ, mất, bị truy cập hoặc bị thay đổi trái phép dữ liệu cá nhân** (của nhân viên khách hàng, người đăng ký dùng thử, quản trị viên). Áp dụng cho API, ứng dụng web / Android, trang giới thiệu, kho tệp (VNG vStorage), cơ sở dữ liệu MySQL và các bên xử lý mà BossKin dùng (Vibe Host, dịch vụ gửi email, Firebase Cloud Messaging, Discord dùng cho cảnh báo nội bộ).

<!-- Căn cứ: Điều 23 khoản 1 Luật 91/2025/QH15 (thông báo vi phạm cho cơ quan chuyên trách chậm nhất 72 giờ); mẫu thông báo theo Mẫu 08 NĐ 356/2025 (số điều của NĐ CHƯA XÁC MINH). Cần có quy trình nội bộ thật để thực hiện. -->

## 2. Mốc thời gian phải nhớ

| Mốc | Việc | Ghi chú |
|---|---|---|
| T0 | Thời điểm **phát hiện** (hoặc nhận báo) có dấu hiệu sự cố | Ghi giờ chính xác vào hồ sơ sự cố |
| T0 + 4 giờ | Người chịu trách nhiệm đã nhận việc, mở hồ sơ, bắt đầu ngăn chặn | Nội bộ, không phải luật định |
| T0 + 24 giờ | Có đánh giá sơ bộ: có phải vi phạm bảo vệ dữ liệu cá nhân không, ảnh hưởng ai, dữ liệu gì | Nội bộ |
| **T0 + 72 giờ** | **Gửi thông báo cho cơ quan chuyên trách bảo vệ dữ liệu cá nhân** (Mẫu 08) | Luật 91/2025 Điều 23 khoản 1: "chậm nhất 72 giờ". Nếu chưa đủ thông tin vẫn gửi bản đầu và bổ sung sau [KIỂM TRA: luật sư xác nhận cách bổ sung] |
| Sau đó | Báo cho khách hàng bị ảnh hưởng, khắc phục, tổng kết | Xem mục 6, 7 |

Chuyên trách: theo nguồn tham khảo của bộ kiểm tra, cơ quan chuyên trách là Cục A05 (Bộ Công an) [KIỂM TRA: kênh và địa chỉ nhận thông báo hiện hành do luật sư / cơ quan xác nhận trước khi cần dùng — chưa đối chiếu văn bản].

## 3. Phát hiện — các nguồn cảnh báo hiện có trong hệ thống

Những gì hệ thống đã có (đối chiếu với code, không hứa thêm):
- **Cảnh báo tự động (Discord, webhook riêng):** lỗi 500 chưa xử lý và việc nền ném lỗi (`system-error`, `job-failed`); DB / ổ đĩa / máy chấm công mất kết nối (`ops-health`, `timeclock-offline`). Chỉ có mã request, không có dữ liệu khách.
- **Nhật ký máy chủ:** ghi ra `/data/logs/bosskin.log`, xoay vòng, đưa lên S3 `system-logs/`; xem ở /admin → "Nhật ký máy chủ". Lỗi 500 có dòng `LOI500 rid=<mã request>`.
- **Nhật ký đăng nhập `login_events`:** đăng nhập thành công / sai, khoá tài khoản, bị chặn, đặt lại / đổi mật khẩu, kèm IP và mã request (`GET /admin/login-events`).
- **Nhật ký thao tác `audit_logs`:** thao tác nhạy cảm (sửa công, lương, quyền, xem tài liệu cá nhân `DOCUMENT_VIEW`, xuất mật khẩu tạm…) (`GET /admin/audit-logs`).
- Nguồn báo từ ngoài: khách hàng, nhân viên của khách, nhà nghiên cứu bảo mật, cơ quan chức năng, nhà cung cấp (Vibe Host, VNG). Kênh nhận: bosskinhrm@gmail.com. Tệp `/.well-known/security.txt` của landing đã công bố liên hệ.

[KIỂM TRA: hiện chưa có cảnh báo đăng nhập đáng ngờ tự động (`login-suspicious`), chưa tự dọn nhật ký cũ, chưa giám sát từ bên ngoài khi cả ứng dụng ngừng — nên ghi rõ đây là giới hạn, không viết vào cam kết với khách.]

## 4. Các bước xử lý

1. **Tiếp nhận và mở hồ sơ.** Ghi: giờ phát hiện (T0), nguồn báo, người báo, mô tả ban đầu, mã request / công ty / tài khoản liên quan. Mẫu hồ sơ ở mục 9.
2. **Ngăn chặn ngay** (làm trước, điều tra sau), tuỳ tình huống:
   - nghi lộ mật khẩu / tài khoản: đặt lại mật khẩu và gỡ 2FA có kiểm soát (`POST /users/{id}/reset-password`, quản trị hệ thống), khoá tài khoản; các phiên (refresh token) của tài khoản đó bị thu hồi khi khoá / đặt lại mật khẩu;
   - nghi lộ khoá bí mật (`JWT_SECRET`, khoá S3, mật khẩu DB, webhook, khoá mã hoá `SecretBox`): **đổi khoá** trên Vibe Host (`set_env`) rồi triển khai lại theo runbook (chỉ triển khai buổi tối, trừ sự cố nghiêm trọng đã được chủ dự án quyết); `JWT_SECRET` đổi thì mọi người dùng phải đăng nhập lại;
   - nghi tệp công khai / cấu hình kho tệp sai: sửa chính sách bucket (`avatars/*`, `images/*` là phần duy nhất đọc công khai), thu hồi link ký;
   - nghi lỗ hổng trong code: vá trên `dev`, kiểm thử, gộp `main` theo quy trình, triển khai;
   - sự cố ở nhà cung cấp: liên hệ nhà cung cấp, yêu cầu báo cáo, cân nhắc chuyển dịch vụ.
3. **Bảo toàn chứng cứ** trước khi dọn dẹp: sao chép nhật ký máy chủ, `login_events`, `audit_logs`, log nhà cung cấp, ảnh chụp cấu hình vào thư mục hồ sơ sự cố (không để trong repo công khai). Không xoá dữ liệu, không chạy lệnh reset (quy tắc 3 trong CLAUDE.md).
4. **Đánh giá** (trong 24 giờ): dữ liệu gì (loại cá nhân; có dữ liệu nhạy cảm như CCCD, MST, sổ BHXH, tài khoản ngân hàng, vị trí không), bao nhiêu người, của công ty nào, khả năng gây hại (gian lận, mạo danh, lộ lương…), còn đang diễn ra không, đã ngăn chặn chưa. Kết luận: **có / không** là vi phạm bảo vệ dữ liệu cá nhân phải báo; nếu **chưa chắc thì coi là có** và báo (luật sư quyết định).
5. **Báo cơ quan chuyên trách** trong 72 giờ (mục 5).
6. **Báo khách hàng** (mục 6).
7. **Khắc phục và khôi phục**, rồi **tổng kết** (mục 7).

## 5. Thông báo cho cơ quan chuyên trách (Mẫu 08)

Nội dung tối thiểu cần chuẩn bị [KIỂM TRA: đối chiếu đúng các mục của Mẫu 08 theo NĐ 356/2025 bằng bản gốc]:
- thông tin bên báo cáo (tên pháp nhân, địa chỉ, người đại diện, đầu mối: Trần Ngọc Anh);
- mô tả sự cố: thời điểm phát hiện, thời điểm xảy ra (nếu biết), cách thức, hệ thống bị ảnh hưởng;
- loại và số lượng dữ liệu, số chủ thể dữ liệu bị ảnh hưởng, công ty khách hàng liên quan;
- hậu quả đã / có thể xảy ra;
- biện pháp đã thực hiện và dự kiến;
- đầu mối liên hệ.

Gửi qua kênh do cơ quan hướng dẫn [ĐIỀN: sau khi luật sư xác nhận kênh]; lưu bản đã gửi và bằng chứng gửi. Luật không bắt buộc báo cho từng người dùng; nhưng xem mục 6 với khách hàng.

## 6. Thông báo cho khách hàng

- BossKin thường là bên **xử lý** dữ liệu thay mặt khách hàng (bên kiểm soát), nên khách hàng cần biết sớm để thực hiện nghĩa vụ của họ [KIỂM TRA: luật sư xác nhận phân vai và nghĩa vụ từng bên]. Điều khoản dịch vụ và thỏa thuận xử lý dữ liệu nên ghi thời hạn BossKin báo cho khách: 48 giờ kể từ khi xác định có sự cố ảnh hưởng tới dữ liệu của khách.
- Kênh: email tới quản trị viên công ty + thông báo trong ứng dụng; nội dung dùng ngôn ngữ của người nhận. Không gửi dữ liệu cá nhân trong thư, không nêu chi tiết kỹ thuật có thể bị lợi dụng.
- Chỉ ghi vào chính sách / điều khoản cam kết "chúng tôi báo cho bạn" khi bước này thật sự làm được (xem bản nháp chính sách mục 9).

## 7. Sau sự cố

- Khôi phục dịch vụ, rà soát toàn bộ bản vá, kiểm tra lại quyền và khoá bí mật.
- Tổng kết trong 14 ngày: nguyên nhân gốc, dòng thời gian, thiệt hại, việc đã làm, việc cần làm (kèm người phụ trách và hạn); cập nhật runbook / tài liệu bảo mật / kiểm thử (quy tắc 2 trong CLAUDE.md).
- Cập nhật hồ sơ đánh giá tác động nếu có thay đổi lớn [KIỂM TRA: Điều 21–22 Luật 91/2025, toàn văn CHƯA XÁC MINH].
- Lưu hồ sơ sự cố 5 năm.

## 8. Phối hợp với cơ quan nhà nước khi có yêu cầu

- Chỉ phản hồi **yêu cầu bằng văn bản của cơ quan có thẩm quyền**, xác minh danh tính và căn cứ pháp lý; không cung cấp qua điện thoại hay tin nhắn thường. Người tiếp nhận: Trần Ngọc Anh. Chuyển luật sư xem trước khi trả lời.
- Chỉ cung cấp **đúng phạm vi yêu cầu** (công ty, khoảng thời gian, loại dữ liệu), qua kênh an toàn; ghi lại ai yêu cầu, căn cứ, đã cung cấp gì, khi nào.
- Dữ liệu thuộc về khách hàng: trừ khi pháp luật hoặc văn bản yêu cầu cấm tiết lộ, thông báo cho khách hàng liên quan [KIỂM TRA: luật sư].
- Cung cấp nhật ký hệ thống cho cơ quan chuyên trách khi có yêu cầu hợp lệ: các nguồn ở mục 3 là nguồn dữ liệu. Căn cứ Luật An ninh mạng 2025 và NĐ 333/2026: số điều CHƯA XÁC MINH; không viết cam kết thời hạn / nghĩa vụ cụ thể cho tới khi luật sư đối chiếu.

## 9. Mẫu hồ sơ sự cố (sao chép cho từng vụ)

```
Mã hồ sơ: SC-<năm>-<số>            Người phụ trách:
T0 (giờ phát hiện):                 Nguồn báo / người báo:
Mô tả:
Hệ thống ảnh hưởng:                 Công ty khách hàng liên quan:
Loại dữ liệu / số chủ thể:          Có dữ liệu nhạy cảm? (CCCD, MST, BHXH, ngân hàng, vị trí)
Đã ngăn chặn (giờ + việc):
Chứng cứ đã lưu (đường dẫn):
Kết luận đánh giá (24 giờ):         Phải báo cơ quan? (có / không + người quyết)
Đã gửi Mẫu 08 (giờ + kênh):         Đã báo khách hàng (giờ + kênh):
Khắc phục / khôi phục:
Tổng kết + việc sau sự cố:
```

---

<!--
PHỤ LỤC NỘI BỘ — xoá trước khi đăng

A. Đã điền theo mức ĐỀ XUẤT của Claude (chủ dự án xem lại, sửa nếu muốn): người chịu trách nhiệm = chủ sở hữu, không có người trực 24/7 nên mốc phản hồi là 4 giờ, báo khách 48 giờ, tổng kết 14 ngày, lưu hồ sơ 5 năm, email bảo mật dùng chung. Còn cần điền / xác nhận: người chịu trách nhiệm + người thay thế + kênh liên hệ bảo mật; ai trực ngoài giờ (nếu không có người trực thì sửa mốc "1 giờ" cho đúng thực tế); thời hạn báo khách; thời hạn lưu hồ sơ; kênh và địa chỉ nộp Mẫu 08; người tiếp nhận yêu cầu của cơ quan.
B. Luật sư cần xác nhận: BossKin là bên kiểm soát hay bên xử lý của từng loại dữ liệu; nội dung Mẫu 08 theo bản gốc; cách bổ sung thông tin sau 72 giờ; các điều của Luật An ninh mạng 2025 / NĐ 333/2026 về cung cấp dữ liệu cho cơ quan chức năng; hồ sơ đánh giá tác động xử lý dữ liệu và chuyển dữ liệu xuyên biên giới (Vibe Host, Firebase, SMTP, Discord nếu đặt ở nước ngoài) — không thuộc phạm vi tài liệu này nhưng cùng bộ hồ sơ.
C. Việc kỹ thuật còn thiếu (không viết thành cam kết): cảnh báo đăng nhập đáng ngờ; tự dọn / giữ `audit_logs`, `login_events`; thu hồi phiên hàng loạt cho cả công ty khi nghi lộ (hiện đăng xuất / khoá tài khoản / đặt lại mật khẩu thu hồi được phiên từng tài khoản, theo `docs/he-thong/bao-mat.md`; đổi `JWT_SECRET` thì mọi token cũ vô hiệu); xác minh sao lưu / khôi phục trên Vibe Host (runbook còn viết theo AWS cũ); giám sát từ ngoài khi ứng dụng ngừng.
D. Đối chiếu code: `LogTailService` / `AdminLogController` (nhật ký máy chủ), `LoginEventService` (V58), `AuditService`, `AlertService` + `OpsWatchdog`, `docs/runbook.md` mục 6, `docs/he-thong/bao-mat.md`.
-->
