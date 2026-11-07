# Muse AI: ảnh app + prompt dựng video

Muse AI hay **tự vẽ giao diện giả** (chữ Anh, logo sai). Cách tránh: đưa cho nó **ảnh app thật** và cấm vẽ giao diện khác.
Ảnh nằm trong `anh/` (đổi từ `landing/hrm/assets/`, không có nét đánh dấu đỏ). Repo công khai nên Muse đọc được qua link raw:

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

## Thêm 93 ảnh trợ giúp (`anh/help/`)

Ảnh chụp từ trang trợ giúp (cùng dữ liệu mẫu "Nội thất An Phát"), JPG 1400 px, link:
`https://raw.githubusercontent.com/BK54anktran/bosskin/main/tools/video/muse/anh/help/<tên>.jpg`

**Lưu ý:** hầu hết ảnh này là ảnh máy tính (ngang) và **có khung đỏ đánh số 1, 2, 3…** do công cụ trợ giúp vẽ thêm (không có bản sạch trong repo; bản gốc chỉ sinh khi chạy lại `help/tools/capture.py`).
Khi dùng cho video: ưu tiên ảnh ở bảng trên (`anh/01`–`08`, sạch); ảnh `help/` dùng để **phóng to một vùng không có khung** hoặc làm "chỉ chỗ", không nhờ Muse xoá khung (nó sẽ vẽ lại giao diện). Cột mô tả suy từ tên ảnh, nên liếc ảnh trước khi dùng.

| Ảnh | Màn hình |
|---|---|
| `help/account-menu.jpg` | Menu tài khoản |
| `help/admin-dashboard.jpg` | Cổng quản trị hệ thống: tổng quan |
| `help/admin-login.jpg` | Cổng quản trị hệ thống: đăng nhập |
| `help/admin-tab-1.jpg` | Quản trị hệ thống: tab 1 |
| `help/admin-tab-2.jpg` | Quản trị hệ thống: tab 2 |
| `help/admin-tab-3.jpg` | Quản trị hệ thống: tab 3 |
| `help/admin-tab-4.jpg` | Quản trị hệ thống: tab 4 |
| `help/admin-tab-5.jpg` | Quản trị hệ thống: tab 5 |
| `help/admin-tab-6.jpg` | Quản trị hệ thống: tab 6 |
| `help/appendix-new.jpg` | Thêm phụ lục hợp đồng |
| `help/att-bulk-approve.jpg` | Duyệt công hàng loạt |
| `help/att-day.jpg` | Chấm công theo ngày |
| `help/att-lock.jpg` | Khoá kỳ công |
| `help/att-month.jpg` | Chấm công theo tháng |
| `help/att-request-new.jpg` | Gửi yêu cầu sửa giờ chấm công |
| `help/att-requests-approve.jpg` | Duyệt yêu cầu sửa giờ |
| `help/att-week.jpg` | Chấm công theo tuần |
| `help/audit.jpg` | Nhật ký thao tác |
| `help/calendar-new.jpg` | Thêm ngày lễ / lịch làm việc |
| `help/checkin.jpg` | Check-in / Check-out (máy tính) |
| `help/contract-detail.jpg` | Chi tiết hợp đồng |
| `help/contract-new.jpg` | Tạo hợp đồng |
| `help/contracts.jpg` | Danh sách hợp đồng lao động |
| `help/dashboard-analytics.jpg` | Tổng quan: biểu đồ phân tích |
| `help/dashboard-attendance.jpg` | Tổng quan: tình hình chấm công |
| `help/dashboard.jpg` | Tổng quan |
| `help/department-new.jpg` | Thêm phòng ban |
| `help/departments.jpg` | Phòng ban |
| `help/dependents.jpg` | Người phụ thuộc |
| `help/docs-expiring.jpg` | Giấy tờ sắp hết hạn |
| `help/docs-missing.jpg` | Giấy tờ còn thiếu |
| `help/docs-pending.jpg` | Giấy tờ chờ duyệt |
| `help/docs-types.jpg` | Loại giấy tờ |
| `help/edit-requests.jpg` | Duyệt yêu cầu sửa hồ sơ |
| `help/employee-documents.jpg` | Giấy tờ của nhân viên |
| `help/employee-edit.jpg` | Sửa nhân viên |
| `help/employee-new-2.jpg` | Thêm nhân viên (bước tiếp) |
| `help/employee-new.jpg` | Thêm nhân viên |
| `help/employee-reset-password.jpg` | Đặt lại mật khẩu nhân viên |
| `help/employee-resign.jpg` | Cho nhân viên nghỉ việc |
| `help/employees.jpg` | Danh sách nhân viên |
| `help/excel-template.jpg` | File Excel mẫu |
| `help/excel.jpg` | Nhập / xuất Excel |
| `help/first-login.jpg` | Đăng nhập lần đầu / đổi mật khẩu |
| `help/home-admin.jpg` | Trang chủ quản trị |
| `help/home-employee.jpg` | Trang chủ nhân viên |
| `help/job-history.jpg` | Quá trình công tác |
| `help/leave-accrual.jpg` | Cộng phép theo kỳ |
| `help/leave-approve.jpg` | Duyệt đơn nghỉ |
| `help/leave-balance.jpg` | Số dư phép của tôi |
| `help/leave-balances-hr.jpg` | Số dư phép (nhân sự) |
| `help/leave-grant.jpg` | Cấp phép |
| `help/leave-new.jpg` | Xin nghỉ phép |
| `help/leave-types.jpg` | Loại phép |
| `help/login.jpg` | Đăng nhập |
| `help/menu-collapse.jpg` | Thu gọn menu bên trái |
| `help/notification-settings.jpg` | Cài đặt thông báo (nhắc ca, báo đi trễ) |
| `help/notifications-page.jpg` | Hộp thư thông báo |
| `help/notifications.jpg` | Chuông thông báo |
| `help/org-chart-dept.jpg` | Sơ đồ tổ chức theo phòng ban |
| `help/org-chart.jpg` | Sơ đồ tổ chức |
| `help/payroll-generate.jpg` | Tạo bảng lương |
| `help/payroll-list.jpg` | Danh sách bảng lương |
| `help/payslip.jpg` | Phiếu lương |
| `help/positions.jpg` | Chức vụ |
| `help/profile-bottom.jpg` | Thông tin cá nhân (phần dưới) |
| `help/profile-dependents.jpg` | Người phụ thuộc của tôi |
| `help/profile-edit-request.jpg` | Gửi yêu cầu sửa hồ sơ |
| `help/profile-more.jpg` | Thông tin cá nhân (thêm) |
| `help/profile-security.jpg` | Bảo mật tài khoản (2FA, đổi mật khẩu) |
| `help/profile.jpg` | Thông tin cá nhân |
| `help/reports.jpg` | Báo cáo |
| `help/role-new.jpg` | Tạo vai trò |
| `help/roles.jpg` | Vai trò & phân quyền |
| `help/salary-formulas.jpg` | Công thức lương |
| `help/salary-grades.jpg` | Bậc lương |
| `help/salary-variables.jpg` | Biến lương |
| `help/self-payroll.jpg` | Phiếu lương của tôi |
| `help/settings-calendar.jpg` | Cài đặt lịch làm việc & ngày lễ |
| `help/settings-general-2.jpg` | Cài đặt công ty (chung, tiếp) |
| `help/settings-general-3.jpg` | Cài đặt công ty (chung, tiếp) |
| `help/settings-general.jpg` | Cài đặt công ty (chung) |
| `help/shift-assign.jpg` | Xếp ca (lưới ca) |
| `help/shift-list.jpg` | Danh sách ca làm |
| `help/shift-new.jpg` | Tạo ca làm |
| `help/shift-quickfill.jpg` | Điền ca nhanh |
| `help/shift-rotation.jpg` | Mẫu xoay ca |
| `help/swap-approve.jpg` | Duyệt đổi ca |
| `help/swap-new.jpg` | Gửi đơn đổi ca |
| `help/swaps.jpg` | Danh sách đổi ca |
| `help/team-approvals.jpg` | Quản lý trực tiếp duyệt đơn của nhóm |
| `help/user-roles.jpg` | Gán vai trò cho người dùng |
| `help/users.jpg` | Người dùng |

## Prompt chung (dán vào Muse, thay phần trong `[ ]`)

```
Hãy dựng một video dọc 9:16, dài khoảng [45–60] giây, tiếng Việt, cho BossKin (phần mềm chấm công, xếp ca, tính lương cho quán và cửa hàng nhỏ).

GIỌNG ĐỌC: dùng file giọng tôi đã tải lên / [hoặc: tạo giọng nữ miền Nam, tự nhiên, nhịp nói chậm vừa, ấm, như đang kể chuyện cho một chủ quán]. Lời đọc đúng từng chữ như sau, không thêm bớt:
[DÁN LỜI ĐỌC]

QUY TẮC HÌNH ẢNH (rất quan trọng):
1. Mọi màn hình ứng dụng PHẢI dùng đúng các ảnh chụp thật tôi đưa dưới đây. Tuyệt đối KHÔNG tự vẽ, tạo lại hay chỉnh sửa giao diện ứng dụng; không đổi chữ, số, màu, logo trong ảnh; không dịch sang tiếng Anh.
2. Không kéo giãn ảnh. Giữ đúng tỉ lệ; ảnh dọc đặt giữa khung hoặc trong khung điện thoại; ảnh ngang đặt trong khung laptop hoặc phóng to chậm vào một vùng (hiệu ứng zoom nhẹ).
3. Ảnh có khung đỏ đánh số (thư mục help): giữ nguyên, chỉ phóng to vùng cần; không xoá khung, không vẽ lại chữ trong ảnh.
3b. Logo: chỉ dùng file logo tôi đưa, không tự vẽ logo hay chữ "BossKin" bằng kiểu chữ khác.
4. Cảnh nền (người thật, quán, văn phòng): cảnh đời thường ở Việt Nam hoặc không lộ quốc gia (tay gõ máy tính, nhìn đồng hồ, quán cà phê, bàn làm việc); không có chữ nước ngoài, không logo thương hiệu khác.
5. Chuyển cảnh: cắt nhanh hoặc mờ nhẹ, KHÔNG làm tối đen giữa các cảnh. Video liên tục, toàn màn hình, không viền, không nền màu khối.
6. Phụ đề tiếng Việt cố định ở 1/3 dưới màn hình, chữ trắng viền tối, mỗi lần 1 câu ngắn khớp giọng đọc. Không lặp chữ nhỏ trùng với phụ đề. Không thêm chữ nào ngoài lời đọc và câu kết.
7. Cảnh cuối (3–4 giây): logo BossKin + câu "Dùng thử miễn phí 30 ngày" + địa chỉ "bosskin.io.vn". Không thêm số điện thoại hay thông tin khác.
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
