# Muse AI: ảnh app + prompt dựng video

Muse AI hay **tự vẽ giao diện giả** (chữ Anh, logo sai). Cách tránh: đưa cho nó **ảnh app thật** và cấm vẽ giao diện khác.
Ảnh nằm trong `anh/` (đổi từ `landing/assets/`, không có nét đánh dấu đỏ). Repo công khai nên Muse đọc được qua link raw:

`https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/<tên file>`

| File | Màn hình | Dùng khi nói về |
|---|---|---|
| `00-logo-bosskin.png` | Logo BossKin (xanh dương, chữ B) | mở đầu / màn kết |
| `01-dien-thoai-cham-cong.png` | Điện thoại: Check-in / Check-out, bản đồ GPS, ca hôm nay, "Check-in thành công" | chấm công, đi trễ, GPS |
| `02-dien-thoai-phieu-luong.png` | Điện thoại: Phiếu lương của tôi (ngày công, giờ ca, lương thực nhận) | phiếu lương, nhân viên tự xem |
| `03-man-tong-quan.png` | Máy tính: Tổng quan (ai đi làm, nghỉ, chưa chấm công) | chủ quán xem từ xa |
| `04-man-duyet-cong.png` | Máy tính: Chấm công, hộp "Duyệt công cả kỳ" | chốt công, duyệt hàng loạt |
| `05-man-xep-ca.png` | Máy tính: lưới xếp ca theo ngày | xếp ca, đổi ca |
| `06-man-nghi-phep.png` | Máy tính: Nghỉ phép / đơn nghỉ | xin nghỉ, duyệt đơn |
| `07-man-bang-luong.png` | Máy tính: Bảng lương | tính lương |
| `08-man-nhat-ky.png` | Máy tính: Nhật ký thao tác | minh bạch, ai sửa gì |

Ảnh điện thoại (`01`, `02`) dọc, hợp video 9:16. Ảnh máy tính (`03`–`08`) ngang: để Muse **đặt vào khung điện thoại / laptop hoặc phóng to một vùng**, đừng kéo giãn.

## Prompt chung (dán vào Muse, thay phần trong `[ ]`)

```
Hãy dựng một video dọc 9:16, dài khoảng [45–60] giây, tiếng Việt, cho BossKin (phần mềm chấm công, xếp ca, tính lương cho quán và cửa hàng nhỏ).

GIỌNG ĐỌC: dùng file giọng tôi đã tải lên / [hoặc: tạo giọng nữ miền Nam, tự nhiên, nhịp nói chậm vừa, ấm, như đang kể chuyện cho một chủ quán]. Lời đọc đúng từng chữ như sau, không thêm bớt:
[DÁN LỜI ĐỌC]

QUY TẮC HÌNH ẢNH (rất quan trọng):
1. Mọi màn hình ứng dụng PHẢI dùng đúng các ảnh chụp thật tôi đưa dưới đây. Tuyệt đối KHÔNG tự vẽ, tạo lại hay chỉnh sửa giao diện ứng dụng; không đổi chữ, số, màu, logo trong ảnh; không dịch sang tiếng Anh.
2. Không kéo giãn ảnh. Giữ đúng tỉ lệ; ảnh dọc đặt giữa khung hoặc trong khung điện thoại; ảnh ngang đặt trong khung laptop hoặc phóng to chậm vào một vùng (hiệu ứng zoom nhẹ).
3. Logo: chỉ dùng file logo tôi đưa, không tự vẽ logo hay chữ "BossKin" bằng kiểu chữ khác.
4. Cảnh nền (người thật, quán, văn phòng): cảnh đời thường ở Việt Nam hoặc không lộ quốc gia (tay gõ máy tính, nhìn đồng hồ, quán cà phê, bàn làm việc); không có chữ nước ngoài, không logo thương hiệu khác.
5. Chuyển cảnh: cắt nhanh hoặc mờ nhẹ, KHÔNG làm tối đen giữa các cảnh. Video liên tục, toàn màn hình, không viền, không nền màu khối.
6. Phụ đề tiếng Việt cố định ở 1/3 dưới màn hình, chữ trắng viền tối, mỗi lần 1 câu ngắn khớp giọng đọc. Không lặp chữ nhỏ trùng với phụ đề. Không thêm chữ nào ngoài lời đọc và câu kết.
7. Cảnh cuối (3–4 giây): logo BossKin + câu "Dùng thử miễn phí 60 ngày" + địa chỉ "bosskin.io.vn". Không thêm số điện thoại hay thông tin khác.
8. Không nhạc ồn; nếu có nhạc nền thì rất nhỏ, không lời.

DANH SÁCH ẢNH APP (tải từ các link, dùng đúng mục đích ghi bên cạnh):
- https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/00-logo-bosskin.png : logo (cảnh đầu + cảnh cuối)
- https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/01-dien-thoai-cham-cong.png : điện thoại chấm công có GPS
- https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/02-dien-thoai-phieu-luong.png : phiếu lương trên điện thoại
- https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/03-man-tong-quan.png : màn Tổng quan cho chủ quán
- https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/04-man-duyet-cong.png : duyệt công hàng loạt
- https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/05-man-xep-ca.png : xếp ca
- https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/06-man-nghi-phep.png : đơn nghỉ phép
- https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/07-man-bang-luong.png : bảng lương
- https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/08-man-nhat-ky.png : nhật ký thao tác

KỊCH BẢN CẢNH (sắp xếp theo lời đọc; mỗi cảnh 4–8 giây):
Cảnh 1: [cảnh nền đời thường nói về nỗi đau, ví dụ nhìn đồng hồ].
Cảnh 2: [cảnh nền thứ hai].
Cảnh 3: [ảnh app khớp nội dung câu nói, nêu số ảnh].
Cảnh 4: [ảnh app khác].
Cảnh 5: [cảnh nền, 1 câu kết ý].
Cảnh 6: màn kết.
Nếu một câu nói không có ảnh app phù hợp trong danh sách thì dùng cảnh nền đời thường, KHÔNG tự tạo màn hình app.
```

## Đối chiếu nội dung với ảnh (để chọn ảnh cho từng chủ đề)

| Chủ đề | Ảnh nên dùng |
|---|---|
| Đi trễ / chấm công / GPS | `01`, `03` |
| Quên chấm công, xin sửa giờ | `01`, `04` |
| Xếp ca, đổi ca | `05` |
| Nghỉ phép | `06` |
| Cuối tháng chốt công | `04`, `07` |
| Lương em sao ít vậy | `02`, `07` |
| Chủ đi vắng vẫn biết ai đi làm | `03` |
| Minh bạch, ai đã sửa gì | `08` |

Ảnh nào chưa có (ví dụ báo đi trễ cho quản lý, hộp thư thông báo): chụp mới từ `help/img/` hoặc báo để thêm vào `anh/` (đổi webp sang png: `python3 -c "from PIL import Image;Image.open('x.webp').convert('RGB').save('x.png')"`).

## Kiểm bản Muse trả về

- App có đúng chữ **tiếng Việt** như ảnh gốc không (không có "Check-in" thành "Clock in", không chữ Anh lạ).
- Logo đúng (không bị cắt, không vẽ lại).
- Không có đoạn đen giữa các cảnh, không viền / nền khối xanh.
- Phụ đề khớp giọng, không lặp.
- Nếu Muse vẫn vẽ giao diện giả: quay về cách cũ (Muse chỉ tạo **giọng**, tôi dựng bằng `tools/video/make_video.py --audio`).
