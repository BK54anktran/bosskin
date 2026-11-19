<!--
BẢN NHÁP chính sách bảo vệ dữ liệu cá nhân của BossKin.
Soạn từ mã nguồn (nhánh dev) theo bộ kiểm tra vn-law-check. KHÔNG phải tư vấn pháp lý.
- [ĐIỀN: ...] = thông tin không có trong code, chủ dự án tự điền.
- [KIỂM TRA: ...] = suy ra từ code, cần chủ dự án / luật sư xác nhận.
- Các chú thích "Căn cứ: ..." (dạng comment HTML) để đối chiếu, xoá khi đăng chính thức. Phần "PHỤ LỤC NỘI BỘ" ở cuối cũng xoá.
Chưa commit, chưa đăng lên landing / app.
Ghi chú 03/11/2026: chủ dự án quyết định bỏ bước luật sư xem lại; các ghi chú "[KIỂM TRA: luật sư …]" đã gỡ, rủi ro pháp lý do chủ dự án tự chịu. Tài liệu này vẫn KHÔNG phải tư vấn pháp lý.
-->

# Chính sách bảo vệ dữ liệu cá nhân của BossKin

**Cập nhật lần cuối:** 03/11/2026 · **Phiên bản:** 0.1 (bản nháp)

## 1. Chúng tôi là ai

Trần Ngọc Anh, cá nhân (gọi là "BossKin", "chúng tôi") vận hành phần mềm chấm công, xếp ca, nghỉ phép và tính lương BossKin tại `bosskin.io.vn` (trang giới thiệu), `app.bosskin.io.vn` (bản web), `api.bosskin.io.vn` (máy chủ) và ứng dụng Android.

- Mã số doanh nghiệp / mã số thuế: cá nhân, chưa có mã số thuế
- Địa chỉ: 134/143/5 Dương Thị Mười, phường Tân Thới Hiệp, TP. Hồ Chí Minh
- Email tiếp nhận yêu cầu về dữ liệu cá nhân: bosskinhrm@gmail.com
- Số điện thoại hỗ trợ: 0865 854 002

**Hai vai trò của chúng tôi:**
- **Với dữ liệu của người đăng ký dùng thử và liên hệ tư vấn** (mục 2.A): chúng tôi tự quyết định mục đích xử lý, nên chúng tôi là bên kiểm soát dữ liệu.
- **Với dữ liệu nhân viên mà doanh nghiệp khách hàng nhập vào BossKin** (mục 2.B): doanh nghiệp khách hàng (người sử dụng lao động) quyết định mục đích, chúng tôi xử lý theo hướng dẫn của họ để cung cấp phần mềm.

<!-- Căn cứ: Điều 9 khoản 2 Luật 91/2025/QH15: người dùng phải biết rõ bên kiểm soát dữ liệu. Vai trò bên kiểm soát / bên xử lý: số điều chưa xác minh. -->

## 2. Dữ liệu chúng tôi xử lý và mục đích

### 2.A. Người đăng ký dùng thử, liên hệ tư vấn, quản trị công ty

| Dữ liệu | Khi nào thu | Dùng để làm gì |
|---|---|---|
| Họ tên, tên công ty, số điện thoại, email, quy mô công ty, nội dung cần tư vấn | Khi bạn điền biểu mẫu đăng ký dùng thử trên trang giới thiệu | Liên hệ tư vấn dùng thử; gửi email xác nhận và thông tin tài khoản dùng thử |
| Địa chỉ IP khi gửi biểu mẫu | Khi bạn gửi biểu mẫu | Chống gửi trùng và chống spam |
| Email và mật khẩu (mật khẩu được lưu dưới dạng băm, không lưu nguyên văn) | Khi bạn kích hoạt tài khoản dùng thử | Tạo và quản lý tài khoản quản trị công ty |
| Nhật ký đăng nhập: email, thời điểm, kết quả, địa chỉ IP, thông tin trình duyệt | Mỗi lần đăng nhập, đăng nhập sai, đổi hoặc đặt lại mật khẩu | Bảo mật tài khoản, phát hiện đăng nhập bất thường |

### 2.B. Nhân viên của doanh nghiệp khách hàng (dữ liệu do doanh nghiệp nhập)

| Nhóm dữ liệu | Dùng để làm gì |
|---|---|
| Hồ sơ: họ tên, email công việc và cá nhân, số điện thoại, ảnh đại diện, phòng ban, chức vụ, quản lý trực tiếp, quá trình công tác | Quản lý nhân sự |
| Giấy tờ và tài chính: số CCCD, số tài khoản và tên ngân hàng, mã số thuế, số sổ BHXH, nơi đăng ký BHYT, người phụ thuộc (họ tên, quan hệ, mã số thuế, CCCD) | Tính lương, bảo hiểm, thuế thu nhập cá nhân |
| Hợp đồng lao động, phụ lục, phụ cấp; tệp tài liệu nhân sự (ví dụ bản scan giấy tờ) | Quản lý hợp đồng và hồ sơ |
| Chấm công: giờ vào ra, ca làm, ghi chú khi chấm, **toạ độ vị trí lúc chấm công**, dữ liệu từ máy chấm công | Tính công, kiểm tra chấm công đúng địa điểm |
| Chấm công bằng khuôn mặt (chỉ khi doanh nghiệp bật và bạn đồng ý): **mẫu khuôn mặt** (dãy số đặc trưng tính ngay trên trình duyệt của bạn, không phải ảnh), kết quả so khớp mỗi lần chấm và, nếu doanh nghiệp bật lưu ảnh, **ảnh chụp lúc chấm công** | Xác minh người chấm công đúng là nhân viên |
| Nghỉ phép, đổi ca, đơn từ và quy trình phê duyệt | Quản lý phép, ca làm, phê duyệt |
| Lương, thưởng, khấu trừ, phiếu lương | Tính và chi trả lương |
| Mã thiết bị nhận thông báo và nội dung thông báo | Gửi nhắc ca, kết quả duyệt đơn |
| Nhật ký thao tác (ai làm gì, lúc nào) | Kiểm soát nội bộ, bảo mật |

Chúng tôi không dùng dữ liệu cho mục đích khác ngoài các bảng trên khi chưa hỏi ý kiến bạn.

<!-- Căn cứ: Điều 9 khoản 2 điểm a, khoản 4 điểm a Luật 91/2025. Bảng 2.A lấy từ biểu mẫu `landing/hrm/index.html` + bảng trial_requests (V12) + login_events (V58). Bảng 2.B lấy từ bảng employees, employee_dependents, employee_documents, attendances, payrolls (xem phụ lục). -->

## 3. Dữ liệu nhạy cảm

Trong mục 2.B có dữ liệu cá nhân nhạy cảm hoặc cần bảo vệ chặt: số CCCD, số tài khoản ngân hàng, mã số thuế, số sổ BHXH, dữ liệu tài chính, **dữ liệu vị trí** và **dữ liệu sinh trắc học (mẫu khuôn mặt, ảnh khuôn mặt)**. Chúng tôi chỉ xử lý các dữ liệu này để thực hiện mục đích ghi ở mục 2.B và áp dụng các biện pháp ở mục 7.

**Dữ liệu khuôn mặt:**

- Chỉ được xử lý khi doanh nghiệp bật chức năng chấm công bằng khuôn mặt **và** bạn tích đồng ý rõ ràng trước khi đăng ký. Hệ thống ghi lại thời điểm và phiên bản chính sách bạn đồng ý.
- Bạn có thể xoá mẫu khuôn mặt của mình bất cứ lúc nào ở mục *Thông tin cá nhân*; đây cũng là cách rút lại sự đồng ý.
- Mẫu khuôn mặt là dãy số tính ngay trên trình duyệt của bạn. Ảnh khuôn mặt không được gửi lên máy chủ, trừ khi doanh nghiệp bật lưu ảnh chấm công: khi đó ảnh chụp lúc bạn bấm nút Chụp được lưu riêng tư và tự xoá sau số ngày doanh nghiệp đặt (mục 5).
- Dữ liệu khuôn mặt không được gửi cho bất kỳ bên thứ ba nào và không dùng vào mục đích nào khác ngoài xác minh chấm công.
- Kết quả "không khớp" chỉ để quản lý xem lại; hệ thống không tự động xử phạt dựa trên kết quả đó và nhận diện có thể sai.
- Nếu doanh nghiệp yêu cầu bắt buộc dùng khuôn mặt, doanh nghiệp chịu trách nhiệm về căn cứ xử lý và thông báo cho bạn; hãy hỏi bộ phận nhân sự của doanh nghiệp nếu bạn không muốn dùng.

<!-- Căn cứ: dữ liệu sinh trắc học thuộc nhóm dữ liệu cá nhân nhạy cảm (Luật 91/2025, NĐ 356/2025 — số điều chưa xác minh); đồng ý rõ ràng ghi ở employee_face_templates.consent_at / consent_version (V89). Mức rủi ro pháp lý do chủ dự án tự chịu (quyết định 03/11/2026), tài liệu này không phải tư vấn pháp lý. -->

<!-- Căn cứ: Điều 2 khoản 3 Luật 91/2025; NĐ 356/2025 (danh mục nhạy cảm, số điều chưa xác minh). -->

## 4. Ai nhận dữ liệu của bạn

| Bên nhận | Dữ liệu | Lý do |
|---|---|---|
| Nhà cung cấp máy chủ và cơ sở dữ liệu: VibeHost (vibehost.vn), vận hành và hỗ trợ tại Việt Nam | Toàn bộ dữ liệu ở mục 2 | Lưu trữ và chạy hệ thống |
| Nhà cung cấp kho lưu trữ tệp: VNG Cloud / GreenNode (VINADATA JSC), vùng Hà Nội, Việt Nam | Ảnh, ảnh chụp lúc chấm công (nếu doanh nghiệp bật), tệp tài liệu nhân sự, tệp Excel lịch sử, nhật ký hệ thống | Lưu tệp |
| Google (Gmail, qua giao thức SMTP), nước ngoài | Email, họ tên, nội dung thư xác nhận và nhắc dùng thử; thông tin đăng ký dùng thử gửi tới hộp thư của đội BossKin | Gửi email |
| Google (Firebase Cloud Messaging), nước ngoài | Mã thiết bị, tiêu đề và nội dung thông báo (có thể gồm tên nhân viên, giờ ca) | Gửi thông báo đẩy tới điện thoại |
| Discord, nước ngoài | Họ tên, tên công ty, số điện thoại, email, quy mô và nội dung cần tư vấn của người đăng ký dùng thử; tên công ty khi nhắc hết hạn dùng thử | Báo cho đội BossKin khi có đăng ký mới hoặc dùng thử sắp hết hạn |
| OpenStreetMap | Ô bản đồ được tải qua máy chủ của chúng tôi, nên OpenStreetMap nhận địa chỉ của máy chủ, không nhận địa chỉ của bạn | Hiển thị bản đồ |

Khi bạn bấm nút mở Google Maps ở màn chi tiết chấm công, toạ độ trong liên kết được gửi tới Google theo thao tác của bạn.

**Gói cho AI:** tính năng này chỉ tạo một tệp để người quản trị tự dán vào dịch vụ AI mà họ chọn. BossKin không gửi dữ liệu cho dịch vụ AI nào. Mặc định tệp không kèm dữ liệu cá nhân; số CCCD, mã số thuế, số tài khoản, số sổ BHXH luôn được che trong tệp.

Chúng tôi không bán dữ liệu cá nhân của bạn.

<!-- Căn cứ: Điều 7 khoản 6 Luật 91/2025 cấm mua bán dữ liệu cá nhân. Nguồn: FcmService, PushService, mẫu push.* ở messages_vi.properties; NotifyService (Discord); landing/hrm/index.html (Ahrefs); MapTileService; AiPackService. -->

## 5. Nơi lưu, chuyển dữ liệu ra nước ngoài, thời gian lưu

Cơ sở dữ liệu và máy chủ ứng dụng của BossKin chạy trên hạ tầng của VibeHost (vận hành và hỗ trợ tại Việt Nam); kho lưu trữ tệp đặt tại Việt Nam (VNG Cloud, vùng Hà Nội). Một số dịch vụ ở mục 4 (Google Firebase, Google Gmail, Discord) đặt ở nước ngoài. Việc dùng các dịch vụ này là chuyển dữ liệu cá nhân ra nước ngoài.

**Thời gian lưu:**
- Dữ liệu nhân viên: trong thời gian doanh nghiệp khách hàng còn sử dụng BossKin và sau đó 6 tháng kể từ khi chấm dứt hợp đồng, rồi xoá hoặc ẩn danh, trừ khi pháp luật yêu cầu lưu lâu hơn.
- Dữ liệu của công ty dùng thử sau khi hết hạn mà không chuyển sang gói trả phí: 90 ngày kể từ ngày hết hạn, sau đó xoá hoặc ẩn danh.
- Yêu cầu dùng thử không phát triển thành khách hàng: 6 tháng, sau đó xoá.
- Nhật ký đăng nhập, nhật ký thao tác và nhật ký hệ thống: tối thiểu 12 tháng.
- Mẫu khuôn mặt: đến khi bạn hoặc quản lý xoá, hoặc khi nhân viên nghỉ việc hoặc công ty bị xoá dữ liệu thì tự xoá.
- Ảnh chụp lúc chấm công (nếu doanh nghiệp bật): số ngày doanh nghiệp đặt, từ 7 đến 365 ngày (mặc định 90), quá hạn tự xoá hẳn khỏi kho lưu trữ.

<!-- Căn cứ: Điều 20 khoản 1-2 Luật 91/2025; Điều 14 khoản 1 điểm b (xoá khi hoàn thành mục đích); Điều 16, 20 NĐ 333/2026 (lưu nhật ký tối thiểu 12 tháng). Hiện code chưa có cơ chế tự xoá theo thời hạn: cần làm hoặc ghi đúng thực tế. -->

## 6. Cookie và công cụ theo dõi

Trang giới thiệu, bản web và ứng dụng của BossKin không dùng cookie quảng cáo, không nhúng công cụ thống kê hay theo dõi hành vi của bên thứ ba. Vì vậy chúng tôi không hiện biểu ngữ cookie. Nếu sau này thêm công cụ thống kê, chúng tôi sẽ xin đồng ý trước khi nạp và cập nhật mục này.

<!-- Căn cứ: Điều 9 khoản 4 điểm d, Điều 28 khoản 3, 5 Luật 91/2025; luật không có điều riêng về cookie (chưa xác minh). -->

## 7. Biện pháp bảo vệ dữ liệu

Chúng tôi áp dụng các biện pháp sau (đều có trong hệ thống):
- Mật khẩu được băm, không lưu nguyên văn.
- Hỗ trợ xác thực hai bước; bắt buộc với quản trị viên hệ thống.
- Khoá tạm tài khoản khi đăng nhập sai nhiều lần.
- Phân quyền theo vai trò và phạm vi phòng ban; dữ liệu nhạy cảm của nhân viên (CCCD, số tài khoản, mã số thuế, số sổ BHXH) bị che với người không có quyền xem.
- Tệp tài liệu nhân sự để ở chế độ riêng tư, chỉ mở bằng liên kết tạm thời hết hạn sau vài phút.
- Ghi nhật ký các thao tác nhạy cảm.
- Mẫu khuôn mặt được mã hoá bằng khoá riêng, không hiển thị trên giao diện, không ghi vào nhật ký, không xuất ra Excel; ảnh chụp lúc chấm công để ở chế độ riêng tư, chỉ người có quyền riêng và đúng phạm vi phòng ban mới xem được, mỗi lần xem được ghi nhật ký.


<!-- Căn cứ: Luật 116/2025 (Điều 40-41, biện pháp bảo vệ, ứng phó sự cố). Không viết cam kết mà hệ thống không làm. -->

## 8. Quyền của bạn

Bạn có quyền:
- biết chúng tôi đang xử lý dữ liệu nào của bạn;
- đồng ý, không đồng ý hoặc rút lại sự đồng ý;
- xem, chỉnh sửa hoặc yêu cầu chỉnh sửa dữ liệu;
- yêu cầu cung cấp, xoá, hạn chế xử lý dữ liệu, phản đối việc xử lý;
- khiếu nại, tố cáo, khởi kiện theo quy định pháp luật;
- ngừng nhận tin quảng cáo bất cứ lúc nào.

**Nếu bạn là nhân viên của một doanh nghiệp dùng BossKin:** dữ liệu của bạn do doanh nghiệp quản lý, nên hãy liên hệ bộ phận nhân sự của doanh nghiệp trước. Bạn cũng có thể gửi yêu cầu tới chúng tôi, chúng tôi sẽ chuyển và phối hợp với doanh nghiệp đó.

**Cách yêu cầu:** gửi email tới bosskinhrm@gmail.com. Chúng tôi:
- xác nhận đã nhận yêu cầu và hướng dẫn thủ tục trong **2 ngày làm việc**;
- cho xem, chỉnh sửa, cung cấp dữ liệu trong **10 ngày** (15 ngày nếu cần bên xử lý dữ liệu hoặc bên thứ ba cùng thực hiện);
- xử lý yêu cầu rút đồng ý, hạn chế, phản đối trong **15 ngày** (20 ngày nếu cần bên xử lý hoặc bên thứ ba ngừng xử lý);
- xoá dữ liệu trong **20 ngày** (30 ngày nếu cần bên xử lý hoặc bên thứ ba cùng xoá).

Yêu cầu phức tạp có thể được gia hạn một lần và chúng tôi sẽ báo lý do cho bạn. Mức gia hạn tối đa: 15 ngày với yêu cầu rút đồng ý, hạn chế, phản đối; 10 ngày với yêu cầu xem, chỉnh sửa, cung cấp; 20 ngày với yêu cầu xoá.

<!-- Căn cứ: Điều 4 khoản 1, Điều 10 khoản 2, Điều 14 Luật 91/2025; Điều 5 NĐ 356/2025 (thời hạn; gia hạn một lần, tối đa 15 / 10 / 20 ngày tương ứng). Không tự rút ngắn hay kéo dài. Hiện app chưa có chức năng xoá tài khoản / dữ liệu: cần quy trình xử lý thủ công hoặc làm chức năng. -->

## 9. Khi có sự cố

Nếu xảy ra lộ hoặc mất dữ liệu cá nhân, chúng tôi thông báo cho cơ quan chuyên trách bảo vệ dữ liệu cá nhân theo quy định, chậm nhất 72 giờ kể từ khi phát hiện. 

<!-- Căn cứ: Điều 23 khoản 1 Luật 91/2025; Mẫu 08 theo NĐ 356/2025. Cần có quy trình nội bộ thật để thực hiện. -->

## 10. Thay đổi chính sách

Khi thay đổi mục đích hoặc loại dữ liệu xử lý, chúng tôi thông báo trên trang giới thiệu và xin lại sự đồng ý nếu cần.

---

<!--
PHỤ LỤC NỘI BỘ — xoá trước khi đăng

A. Chỗ phải điền / xác nhận
- [ĐIỀN] tên pháp nhân, mã số thuế, địa chỉ, email và số điện thoại tiếp nhận yêu cầu; ngày cập nhật.
- [ĐIỀN] thời gian lưu: dữ liệu nhân viên sau khi chấm dứt, yêu cầu dùng thử không thành khách, nhật ký.
- [ĐIỀN] nhà cung cấp gửi email (SMTP) và nơi đặt máy chủ của họ.
- [KIỂM TRA] phân vai bên kiểm soát / bên xử lý; thỏa thuận xử lý dữ liệu với khách hàng.
- [KIỂM TRA] Discord còn nhận họ tên / SĐT / email người đăng ký không; Ahrefs thu dữ liệu gì, có đặt cookie không.
- [KIỂM TRA] dữ liệu vị trí và hành vi trực tuyến có thuộc nhóm nhạy cảm theo NĐ 356/2025 không.
- Supabase: bản nháp viết cho trạng thái SAU khi đã chuyển hết về MySQL. Chỉ đăng khi đã chuyển xong và đã gỡ khoá.
- Hai cam kết ở mục 7 phụ thuộc cấu hình, đổi bằng biến môi trường: bắt buộc 2FA cho quản trị hệ thống (`REQUIRE_SYSADMIN_2FA`, mặc định bật) và thời hạn liên kết tài liệu (`DOCUMENTS_LINK_TTL_SECONDS`, mặc định 300 giây). Giữ nguyên giá trị này trên môi trường thật, hoặc sửa chính sách khi đổi.

B. Chính sách không tự giải quyết được (cần làm thật)
1. Biểu ngữ cookie: trang giới thiệu đang nạp Ahrefs ngay khi mở trang. Chỉ nạp sau khi người dùng đồng ý.
2. Link tới chính sách này ở biểu mẫu dùng thử, chân trang landing, trang đăng nhập app / web, và màn Hồ sơ trong app.
3. Biểu mẫu dùng thử: hiện chỉ gửi cờ "đồng ý", chưa lưu bằng chứng (thời điểm, phiên bản chính sách). Cần lưu để kiểm chứng.
4. Nhân viên: cần thông báo và xin đồng ý rõ ngay trong app (nhất là vị trí lúc chấm công), tách khỏi việc chấp nhận điều khoản dùng dịch vụ.
5. Chức năng / quy trình xoá tài khoản và dữ liệu, trả lời yêu cầu quyền trong thời hạn.
6. Quy trình báo sự cố trong 72 giờ.
7. Hồ sơ chuyển dữ liệu xuyên biên giới (Firebase, Discord, Ahrefs; và giai đoạn đã lưu ở Tokyo) và hồ sơ đánh giá tác động / nhân sự bảo vệ dữ liệu: bên bán dịch vụ xử lý dữ liệu có thể không được miễn (Điều 38 Luật 91/2025). Hỏi luật sư.
8. Mã hoá đường truyền: bỏ thiết lập cho phép kết nối không mã hoá trên bản Android trước khi cam kết.
9. Tự xoá dữ liệu theo thời hạn lưu: hiện chưa có.

C. Bảng bằng chứng
- Biểu mẫu dùng thử: landing/hrm/index.html (name, company, phone, email, size, need, consent), backend TrialRequestService + V12.
- Nhật ký đăng nhập (email, IP, user agent): V58 login_events.
- Nhân viên: employees (CCCD, tài khoản ngân hàng, MST, BHXH), employee_dependents, employee_documents, attendances (toạ độ), payrolls.
- Thông báo: FcmService, PushService, mẫu push.* trong messages_vi.properties.
- Thông báo nội bộ: service/notify (Discord, email).
- Thống kê trang: landing/hrm/index.html nạp analytics.ahrefs.com.
- Bản đồ: MapTileService (proxy OpenStreetMap).
- Gói AI: com.bosskin.aipack (che CCCD / MST / tài khoản / BHXH, mặc định không kèm dữ liệu cá nhân).
- Bảo mật: BCrypt (SecurityConfig), 2FA (TwoFactorService), khoá đăng nhập (LoginAttemptService), che dữ liệu nhạy cảm (SensitiveData), liên kết tài liệu tạm 300 giây (DocumentStorageService).
-->
