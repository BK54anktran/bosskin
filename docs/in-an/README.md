# Bộ tài liệu in đi sale

| File | Khổ | Dùng |
|---|---|---|
| `pdf/poster-a3.pdf` | A3 dọc (297 × 420 mm), 1 mặt | Treo / dựng tại văn phòng khách, sự kiện. Có QR đăng ký dùng thử + Zalo |
| `pdf/poster-bang-gia-a3.pdf` | A3 dọc, 1 mặt | Poster **bảng giá** (từ 5.000đ/NV/tháng, 3 gói theo chức năng) + dùng thử miễn phí 1 tháng + hỗ trợ cài đặt, xử lý sự cố 24/24. Giá gói 2, 3 ghi "báo giá theo quy mô" — có giá thì sửa HTML |
| `pdf/to-gioi-thieu-a4.pdf` | A4, **2 mặt** (in đảo mặt cạnh dài) | Tờ giới thiệu để lại cho khách: vấn đề, tính năng, hồ sơ nhân sự, cho ai, bắt đầu, hỏi đáp |
| `pdf/kich-ban-ban-hang.pdf` + `.docx` | A4, 4 trang | Kịch bản cho nhân viên kinh doanh: chuẩn bị, mở đầu, câu hỏi nhu cầu, demo trên Công ty test, xử lý từ chối, chốt, theo dõi + tin nhắn Zalo mẫu. **Sửa ở `kich-ban-ban-hang.md`** rồi chạy lại `build.py` |
| `pdf/phieu-thu-a4.pdf` + `.docx` | A4, 1 mặt | **Phiếu thu / biên lai thanh toán** khi khách trả tiền gói: khách hàng (+ mã công ty BossKin), bảng nội dung (gói, số nhân viên, đơn giá, số tháng, thành tiền — dòng gói 1 ghi sẵn "từ 5.000đ", gói 2 / 3 "báo giá theo quy mô"), tổng + giảm giá + VAT + bằng chữ, kỳ sử dụng, đợt và hình thức thanh toán, thông tin xuất hoá đơn VAT, 3 chữ ký, phần BossKin ghi ngày kích hoạt / số hoá đơn. Bản `.docx` điền / sửa trên máy được, ô vuông là ô tích bấm được (sinh bằng `node phieu-thu-docx.js`, cần `npm i docx`; phần dùng chung của các bản Word ở `docx-common.js`). Phiếu thu = xác nhận ĐÃ nhận tiền (khách giữ 1 liên); hoá đơn thanh toán ở dưới = đề nghị thanh toán gửi TRƯỚC khi thu |
| `pdf/de-nghi-thanh-toan-a4.pdf` + `.docx` | A4, 1 mặt | **Hoá đơn thanh toán / đề nghị thanh toán GỬI KHÁCH** (trước khi khách trả tiền): đơn vị cung cấp (SĐT, website in sẵn), khách hàng, kỳ sử dụng + bảng nội dung như phiếu thu, tổng + VAT + bằng chữ, **hướng dẫn thanh toán** (chủ tài khoản, số tài khoản, ngân hàng, nội dung chuyển khoản, hạn thanh toán), chọn xuất hoá đơn VAT, 3 chữ ký. Không thay hoá đơn GTGT điện tử. Số tài khoản của BossKin để trống — in sẵn được khi có thông tin. Bản `.docx` có ô tích bấm được (`node de-nghi-thanh-toan-docx.js`) |
| `pdf/phieu-bao-gia-a4.pdf` + `.docx` | A4, 1 mặt | **Phiếu báo giá** gói 50 nhân viên, 1 tháng, GỬI KHÁCH trước khi chốt: 6 dòng chức năng (vận hành bảo trì 5.000đ, chấm công GPS 5.000đ, máy chấm công 7.000đ, quản lý phép 3.000đ, quản lý đơn 3.000đ, lưu trữ dữ liệu 3.000đ — đồng / NV / tháng; 26.000đ/NV) = 1.300.000đ + VAT 10% 130.000đ = **1.430.000đ**, bằng chữ, điều khoản (dùng thử, hỗ trợ, thanh toán, hiệu lực). Để trống số phiếu, ngày lập, hiệu lực, thông tin khách. Đổi giá / số người → sửa `phieu-bao-gia-a4.html` + `phieu-bao-gia-docx.js` (`node phieu-bao-gia-docx.js`) rồi `build.py phieu-bao-gia-a4` |
| `tin-nhan-lay-thong-tin.md` | Văn bản | 3 tin Zalo / email mẫu: mở đầu, bảng hỏi nhanh lấy thông tin (khớp phiếu đăng ký), hướng dẫn sau khi tạo tài khoản; kèm cột dữ liệu danh sách nhân viên. Sao chép gửi thẳng, không cần build |
| `pdf/phieu-dang-ky-a4.pdf` | A4, 1 mặt | Khách điền tay: doanh nghiệp, người liên hệ, nhu cầu, **mã công ty + đuôi email** để tạo tài khoản dùng thử |

Ảnh PNG từng trang (200 dpi) ở `anh/` — gửi Zalo / Facebook, hoặc kéo vào Canva: `poster-a3-1.png`, `to-gioi-thieu-a4-1.png` / `-2.png`,
`phieu-dang-ky-a4-1.png`, `kich-ban-ban-hang-1…4.png`.

## In
- Giấy gợi ý: poster couche 200–250 g (có thể cán mờ); tờ giới thiệu couche 150 g in 2 mặt; phiếu đăng ký giấy văn phòng 80 g.
- Nền màu chạy sát mép: dặn nhà in **in tràn lề** (hoặc chấp nhận viền trắng nhỏ khi in máy văn phòng).
- Chữ đã nhúng sẵn trong PDF (font Be Vietnam Pro, giấy phép OFL ở `fonts/OFL.txt`) — nhà in không cần cài font.
- Giá chỉ có ở `poster-bang-gia-a3` (khớp mục Bảng giá trên landing; thiết kế `docs/thiet-ke/bang-gia-landing.md`) và dòng gói ở `phieu-thu-a4` / `de-nghi-thanh-toan-a4` (+ `docx-common.js`). Các tài liệu khác chưa có giá. Đổi giá → sửa cả poster, phiếu thu, hoá đơn thanh toán, landing và tài liệu thiết kế.

## Sửa và xuất lại
Nội dung ở `poster-a3.html`, `to-gioi-thieu-a4.html`, `phieu-dang-ky-a4.html` (+ `common.css`), ảnh ở `img/`
(chép từ `landing/hrm/assets/`, QR tạo bằng thư viện `qrcode`: `qr-web` → https://bosskin.io.vn/#lien-he, `qr-zalo` → https://zalo.me/0865854002).
```
pip install playwright && python -m playwright install chromium
python docs/in-an/build.py [tên …]  # chỉ dựng tài liệu nêu tên, vd. phieu-thu-a4 · → pdf/*.pdf, pdf/kich-ban-ban-hang.docx (cần pandoc + pip install markdown), preview/*.png
```
Đổi số điện thoại / website → sửa cả 3 file HTML + tạo lại QR, giữ khớp `landing/hrm/site-config.js`.
Đổi tính năng / ảnh màn hình chính → cập nhật cùng trang giới thiệu (quy tắc 2).
