# Đề nghị thanh toán & gói dịch vụ (system admin) — V78, 11/2026

Sổ nội bộ của BossKin để lập phiếu **Đề nghị thanh toán** gửi khách, theo dõi thu tiền, khai gói của từng công ty và nhắc thu tiền.
**Không phải hoá đơn GTGT**: hoá đơn điện tử hợp pháp phát hành ở hệ thống khác, phiếu chỉ ghi lại số hiệu đó ở `einvoice_no` để đối chiếu.
Chỉ system admin (`/admin/**`). Mẫu in dựa trên `docs/in-an/de-nghi-thanh-toan-a4.html`.

## Quyết định của chủ dự án (12–13/11/2026)
- Phạm vi: sổ phiếu + gói + bảng giá + nhắc thu tiền; bảng giá theo chức năng (đồng / người / tháng); phiếu gắn công ty trên BossKin hoặc khách ngoài.
- Ví dụ chuẩn: 10 người × (GPS 5.000 + ghi chú 5.000 + tính lương 13.000) × 1 tháng, kỳ 21/11 → 21/12 = 230.000 + VAT 10% 23.000 = **253.000**.
- Tên trên giao diện: "Đề nghị thanh toán" (theo khuyến nghị advisor). Cắt khỏi đợt đầu: tự tạo phiếu kỳ sau, thu tiền nhiều lần cho một phiếu.

## Dữ liệu (V78)
| Bảng | Ý nghĩa |
|---|---|
| `billing_items` | Bảng giá: mã không đổi, tên, đơn giá đồng / người / tháng, bật / tắt. Không xoá, chỉ tắt |
| `billing_subscriptions` | Gói của công ty (một dòng / công ty, có `company_id` + khoá ngoại nên đi theo công ty khi bị xoá): số người, kỳ, các mục (JSON chép tên + giá). **Chỉ theo dõi, hết kỳ không tự khoá công ty** |
| `payment_requests` + `payment_request_lines` | Phiếu + dòng. `company_ref_id` **không có khoá ngoại và không tên `company_id`** để chứng từ còn nguyên khi công ty bị xoá dữ liệu (`CompanyPurgeService.SKIP` khai báo rõ). Tên / MST / địa chỉ khách được chép vào phiếu |
| `payment_request_counters` | Bộ đếm số phiếu theo năm |

- **Tiền** là số nguyên đồng. Thành tiền dòng = số người × đơn giá × số tháng. **Thuế tính một lần trên tổng chưa thuế**, làm tròn nửa lên đến đồng (không tính từng dòng). Thuế suất 0 / 5 / 8 / 10 %, lưu trên phiếu. Giới hạn: ≤ 100.000 người, ≤ 120 tháng, đơn giá ≤ 100.000.000, ≤ 30 dòng (`BillingMath`).
- **Giá được chép** vào dòng phiếu và gói lúc dùng: đổi bảng giá không đổi phiếu cũ.
- **Số phiếu** `DN-<năm>-<nnnn>` chỉ cấp khi chuyển sang ĐÃ GỬI (nháp xoá được nên không để lỗ hổng); phiếu huỷ giữ số. Bộ đếm cấp bằng một câu lệnh nguyên tử (`LAST_INSERT_ID`), test gửi 8 phiếu cùng lúc.
- **Trạng thái:** NHÁP (sửa / xoá được) → ĐÃ GỬI (có số; chỉ sửa ghi chú + số hoá đơn điện tử) → ĐÃ THU | ĐÃ HUỶ. Đã thu / đã huỷ không đổi nữa. Thu đủ một lần (số tiền phải bằng tổng, ngày thu không ở tương lai).
- **Ghi nhận thu** phiếu gắn công ty: công ty đang dùng thử → "đang sử dụng" qua `CompanyService.update` (có nhật ký `COMPANY_PLAN`); kỳ của gói được kéo dài tới `period_to` của phiếu. Công ty đã bị xoá dữ liệu thì bỏ qua.
- **Riêng tư:** phiếu chỉ giữ tên + MST + địa chỉ khách (không SĐT / email). Phiếu giữ vô thời hạn để làm chứng từ kế toán → cần một dòng trong Chính sách bảo vệ dữ liệu về việc giữ chứng từ 10 năm (chờ chủ dự án / pháp lý duyệt, không sửa trang công khai khi chưa được phép). Nhật ký thao tác của phiếu **không** gắn `company_id` (nhật ký có `company_id` bị xoá cùng công ty, và nhật ký không phải chứng từ kế toán).

## API `/admin/billing` (SYSTEM_ADMIN)
`GET|POST /items`, `PUT /items/{id}` · `GET /subscriptions`, `GET|PUT /subscriptions/{companyId}` · `GET /summary` ·
`GET|POST /requests` (`?status&companyId&q&from&to&page&size`), `GET|PUT|DELETE /requests/{id}`, `POST /requests/from-subscription/{companyId}` (mặc định thuế 10 %, hạn = lập + 7 ngày, kỳ bắt đầu = `period_to` của gói) ·
`POST /requests/{id}/send|pay|cancel`, `PATCH /requests/{id}/note` · `GET /requests/{id}/pdf` (PDF A4 tải về, dựng ở máy chủ: openhtmltopdf + font Be Vietnam Pro nhúng) · `GET /requests/{id}/print` (HTML một trang A4, mọi dữ liệu động đã thoát ký tự HTML, `Cache-Control: no-store`; web tải bằng token rồi mở bản blob để In / Lưu PDF — không thêm thư viện PDF). Từ 16/11/2026 phiếu dựng bằng khung in dùng chung `com.bosskin.print.PrintPage` (lõi); `PaymentRequestPrinter` chỉ chọn nội dung, bố cục / CSS / thoát ký tự nằm ở khung.
Nhật ký: `BILLING_ITEM_CREATE|UPDATE`, `BILLING_SUBSCRIPTION_SET`, `PAYMENT_REQUEST_CREATE|UPDATE|DELETE|SEND|PAY|CANCEL|NOTE`. Mã lỗi `error.billing.*` (vi + en ở `error_utils.dart`).

## Nhắc thu tiền
`BillingReminderService` (mỗi giờ 10h–20h giờ VN, `BILLING_REMINDER_CRON`): phiếu ĐÃ GỬI còn **3 ngày / đúng hạn / quá hạn 1, 7, 14 ngày**; gói còn **7 ngày / hết kỳ hôm nay** (nhắc lập phiếu kỳ tiếp theo, không tự tạo). Gửi cho đội BossKin qua chủ đề `billing-due` (Discord, webhook riêng `NOTIFY_DISCORD_WEBHOOK_BILLING_DUE`), không gửi khách. Mỗi mốc đúng một lần nhờ `JobClaimService` (an toàn nhiều bản API); chạy mỗi giờ để sự cố lúc 10h không làm mất mốc.

## Chưa làm
Giao diện Flutter đã làm xong (13/11/2026, tab "Đề nghị thanh toán" ở /admin, ảnh ở `docs/hinh-anh/2026-11-13-de-nghi-thanh-toan/`). Chưa làm: seed bảng giá (admin tự nhập giá); thu tiền nhiều lần; tự tạo phiếu kỳ sau; nhắc khách qua email; xuất Excel; dòng giữ chứng từ trong chính sách bảo vệ dữ liệu.

## Test
`PaymentRequestTest` (tích hợp: quyền, vòng đời, thu → công ty, đánh số song song, giữ phiếu khi xoá công ty, in an toàn, nhắc idempotent, lọc), `BillingMathTest`, `VnMoneyWordsTest` (nay ở gói `com.bosskin.print`), `PrintPageTest`.


## Ngày sử dụng đến (V79, 13/11/2026)
Công ty "Đang sử dụng" có `companies.active_until` (chỉ theo dõi, hết ngày không khoá). System admin sửa ở hộp Sửa công ty; ghi nhận thu phiếu có kỳ thì đặt bằng ngày hết kỳ của phiếu (không lùi ngày đã có). Công ty dùng thử được thu phiếu → thành "Đang sử dụng" + ngày này. Chuyển về dùng thử thì xoá ngày.
