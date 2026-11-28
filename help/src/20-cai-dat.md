---
title: Cài đặt công ty
group: Quản trị
who: Quản trị công ty
summary: Chấm công, phép, người duyệt đơn, cảnh báo hợp đồng, lương và bảo hiểm, vị trí chấm công, lịch làm việc tuần, ngày lễ.
---

Mở **Cài đặt công ty** (cuối menu). Hai tab: **Chung** và **Lịch làm việc**.

## Thiết lập nhanh (công ty mới)

Mục **Thiết lập nhanh** ở nhóm *Hệ thống* giúp nhập dữ liệu ban đầu theo 5 bước: **Thông tin công ty → Phòng ban → Chức vụ → Bậc lương và ca làm → Nhân viên**. Làm theo thứ tự để bước sau dùng được mã của bước trước, nhưng bước nào cũng bỏ qua được.

Mỗi bước có ba cách nhập:

- **Nhập bảng**: gõ trực tiếp vào bảng, hoặc bấm **Dán từ Excel** để dán cả bảng đã copy từ Excel / Google Sheets (cột cách nhau bằng tab). Bấm **Xem trước** để kiểm tra rồi **Xác nhận** mới lưu. Các cột tham chiếu (**Phòng ban**, **Mã PB cha**, **Chức vụ**, **Bậc lương**, **Loại tính lương**) là ô chọn từ danh sách đã có, cột ngày có nút lịch; không cần gõ mã.
- **Từng dòng**: mở màn quản lý tương ứng để thêm bằng biểu mẫu.
- **File Excel**: tải file mẫu, điền xong chọn file lên; vẫn có bước xem trước.

Bảng luôn bắt đầu trống và chỉ dùng để thêm / cập nhật; nếu công ty đã có dữ liệu, phía trên bảng ghi *Đã có N dòng*. Nhập một mã đã tồn tại thì dòng đó được cập nhật, không tạo trùng. Muốn xem hoặc sửa dữ liệu đã có, dùng màn quản lý tương ứng.

Nhân viên **không bắt buộc** chọn phòng ban hay chức vụ: để trống phòng ban thì nhân viên vào phòng **Chưa phân phòng ban** (chuyển phòng sau ở form sửa). Chỉ người xem được toàn công ty mới tạo được nhân viên kiểu này.

Màn **Tổng quan** có thẻ *Hoàn tất thiết lập* cho người nhập được Excel, hiện tiến độ và tự mất khi xong cả 5 bước; bấm **Ẩn** để tắt thẻ trên máy đó.

## Tab Chung

Các cài đặt xếp thành nhóm gập: **Khu vực & tiền tệ**, **Giờ làm & tính công**, **Cách chấm công**, **Vị trí & thiết bị**, **Phạm vi giờ check-in/out**, **Ca & lịch làm việc**, **Thiết lập phép**, **Người duyệt đơn**, **Lương**. Bấm tên nhóm để mở / đóng, mở được nhiều nhóm cùng lúc. Nút **Lưu** nằm cố định ở đáy màn và lưu mọi thay đổi ở tất cả nhóm, kể cả nhóm đang đóng.

![Thiết lập chấm công, phép, người duyệt](img:settings-general)

| Mục | Ý nghĩa |
|---|---|
| Phân biệt ngày / đêm, Bật chế độ OT | Tách giờ ca đêm; cho phép đăng ký tăng ca |
| Thiết lập phép | 1 ngày phép = bao nhiêu giờ (cho đơn nghỉ theo giờ) |
| **Người duyệt đơn** | *Theo quyền và phạm vi* (mặc định) hoặc *Quản lý trực tiếp duyệt trước, rồi HR* |
| Đăng ký lịch làm việc | Bật: nhân viên có menu *Đăng ký lịch*, Ca làm có tab *Đăng ký lịch* để quản lý mở / đóng đợt và duyệt thành phân ca |
| Địa điểm làm việc | Bật: Ca làm có tab *Địa điểm* (nhà, kho, cửa hàng, địa điểm A / B / C…), chọn địa điểm khi xếp ca, hiện trong bảng công và báo cáo. Tắt: ẩn các mục này, dữ liệu cũ giữ nguyên |
| Báo trước hợp đồng hết hạn | Số ngày (mặc định 30) — hợp đồng / tài liệu hết hạn trong số ngày này hiện cảnh báo |
| **Múi giờ** | Giờ địa phương của công ty (mặc định Asia/Ho_Chi_Minh). Chấm công, ca làm, "hôm nay", ngày công và nhắc ca đều tính theo múi giờ này — công ty ở Thái Lan, Nhật… chọn đúng múi giờ để không bị lệch ngày / đi muộn. Đổi khi đã có dữ liệu chỉ áp dụng từ lúc đổi trở đi. Các việc chạy ngầm hằng ngày (cộng phép, nhắc hợp đồng / tài liệu) vẫn chạy theo giờ Việt Nam |
| **Tiền tệ** | Đơn vị hiển thị số tiền (VND, USD, THB, JPY…): ký hiệu và số lẻ ở lương, chi phí, Tổng quan. Chỉ đổi cách hiển thị, **không tự quy đổi** số đã nhập; thuế và bảo hiểm mặc định là quy định Việt Nam |

![Lương và bảo hiểm](img:settings-general-2)

| Mục | Ý nghĩa |
|---|---|
| Công chuẩn theo lịch làm việc | Bật: công chuẩn mỗi kỳ đếm theo lịch tuần của phòng ban và ngày lễ. Tắt: dùng số cố định bên dưới |
| Số ngày công tiêu chuẩn / tháng | Mặc định 22 |
| Ngày chốt lương | Ngày bắt đầu kỳ (1–28). VD 25 → kỳ tháng 5 là 25/4–24/5 |
| Vùng lương tối thiểu | Vùng I–IV, dùng để tính trần bảo hiểm thất nghiệp và sàn lương đóng BH |
| Tỷ lệ BH công ty đóng | BHXH 17,5% · BHYT 3% · BHTN 1% (hiện ở báo cáo chi phí, không trừ vào lương) |

![Vị trí chấm công và thiết bị](img:settings-general-3)

| Mục | Ý nghĩa |
|---|---|
| Sai số GPS tối đa khi chấm công (mét) | Hiện khi bật kiểm tra vị trí. Mặc định 150, nhập 50–1000. Điện thoại yếu / mạng yếu báo sai số lớn thì nâng lên; máy báo sai số lớn hơn mức này bị từ chối với thông báo "Tín hiệu GPS chưa đủ chính xác" |
| Bật kiểm tra vị trí check-in | Bắt nhân viên đứng trong bán kính quanh vị trí công ty (hoặc vị trí riêng của phòng ban). Đặt vị trí bằng bản đồ, nút **Lấy vị trí hiện tại**, nút **Dán link Google Maps** (dán link địa điểm, kể cả link rút gọn, hệ thống tự lấy toạ độ) hoặc nhập vĩ độ / kinh độ |
| Chỉ chấm công trên thiết bị đã gắn | Lần chấm đầu tự gắn máy; máy khác bị chặn. Đổi máy: nhân sự gỡ thiết bị ở hồ sơ nhân viên |
| Cho chấm vào / ra khi không được xếp ca | Ngày nhân viên không có ca vẫn chấm vào / ra được nhiều lượt trong ngày (mỗi lượt một dòng công; chưa chấm ra thì chưa vào lượt mới): công không gắn ca, không xét đi muộn, giờ làm theo giờ thực tế, vẫn cần duyệt. Ngày có ca vẫn chấm theo khung giờ ca |
| Cho phép đánh dấu có mặt (không cần ca, giờ vào / ra) | Tắt (mặc định). Bật: màn Chấm công (xem Theo ngày) có nút **Đánh dấu có mặt** — ghi 1 ngày có mặt đã duyệt, không ca, không giờ; lương và tổng hợp tính là có mặt. Tắt lại chỉ ẩn nút, ngày đã đánh dấu vẫn tính |
| Cho nhân viên ghi chú lúc chấm công | Bật (mặc định): màn Check-in có ô ghi chú và Chấm công có tab **Ghi chú**. Tắt: ẩn ô ghi chú và tab; ghi chú đã lưu trước đó vẫn còn ở dữ liệu, ghi chú gửi lên sau khi tắt bị bỏ qua |
| Hiện vị trí lúc chấm cho quản lý | Bật (mặc định): ô giờ vào / ra ở bảng công và chấm công theo ngày có ghim 📍, bấm để xem bản đồ và mở Google Maps. Tắt: máy chủ không trả toạ độ cho quản lý; nhân viên vẫn xem được vị trí của chính mình |
| Kiểm tra IP mạng khi chấm công (chỉ gắn cờ) | Khai báo IP hoặc dải IP (vd. `203.0.113.0/24`, mỗi dòng một mục) của mạng công ty; nút **Thêm IP hiện tại** điền IP máy đang dùng. Mặc định lượt chấm từ ngoài danh sách vẫn được chấp nhận và quản lý thấy cờ "ngoài mạng công ty" ở chi tiết lượt chấm; bật **Chặn chấm công khi sai IP** thì lượt chấm đó bị từ chối (nhân viên gửi yêu cầu chấm công để quản lý duyệt). Phòng ban có thể khai báo danh sách riêng (hộp sửa phòng ban); để trống thì lấy của phòng cha, rồi của công ty. Từng nhân viên cũng có thể có danh sách riêng ở form nhân viên (ưu tiên cao nhất) |
| Giờ tối đa của một lượt chấm (không ca) | Hiện khi bật mục trên. Quá số giờ này kể từ lúc chấm vào mà chưa chấm ra thì không chấm ra được nữa — lượt đó coi như không có check-out (nhân viên gửi đơn sửa công, lượt mới vẫn chấm vào được). Để trống = 24 giờ (tối đa 48) |
| Giờ tối đa được tính công mỗi lượt | Chấm ra muộn hơn vẫn chỉ tính tối đa số giờ này, ví dụ đặt 8: vào 8:00, ra 19:00 vẫn tính 8 giờ. Để trống = không giới hạn (tối đa 24) |
| Phạm vi giờ check-in / out | Được chấm sớm / muộn bao nhiêu phút quanh giờ ca |

Nhớ bấm **Lưu** cuối trang.

## Tab Lịch làm việc

![Lịch làm việc tuần và ngày lễ](img:settings-calendar)

### Lịch tuần

Mỗi lịch quy định từng thứ: **làm cả ngày**, **nửa ngày** hay **nghỉ**. *Lịch mặc định* áp cho mọi phòng chưa gán lịch riêng.

1. Bấm **Thêm lịch**, đặt tên (vd. "Xưởng: T7 làm sáng").
2. Bấm vào từng thứ để đổi cả ngày → nửa ngày → nghỉ.
3. Tích các **phòng ban** dùng lịch này → **Lưu**. Phòng con chưa gán lịch dùng lịch của phòng cha.

![Thêm lịch làm việc](img:calendar-new)

### Ngày lễ

Danh sách theo năm (mũi tên đổi năm). Mặc định công ty dùng **mẫu hệ thống** (Tết Dương lịch, Tết Âm lịch, Giỗ Tổ, 30/4, 1/5, 2/9…).
Lần đầu bạn thêm / sửa / xoá một ngày của năm nào, mẫu năm đó được chép thành danh sách riêng của công ty.

- **Thêm ngày lễ**: ngày, tên, loại (*Ngày lễ*, *Nghỉ bù*, *Làm bù*), có hưởng lương không.
- **Xuất / Nhập Excel** để nhập lịch nghỉ Tết theo thông báo hằng năm (có xem trước); **Tải file mẫu** cho file trống có hướng dẫn.

Ảnh hưởng: đơn nghỉ không tính ngày lễ, lưới phân ca và bảng công tô màu ngày lễ, lương có `HOLIDAY_DAYS` (lễ hưởng lương) và
`HOLIDAY_OT_HOURS` (giờ làm ngày lễ).

## Dữ liệu mẫu

Ở cuối tab **Chung** có thẻ **Dữ liệu mẫu** (cần quyền quản lý cài đặt công ty). Công ty dùng thử được tạo sẵn dữ liệu mẫu: vài phòng ban, ca làm, 8 nhân viên mẫu cùng công, nghỉ phép, hợp đồng, phiếu lương nháp và (nếu công ty được bật tính năng) KPI, sản lượng, địa điểm, khung giờ, mẫu đơn, máy chấm công — để bạn xem được các màn hình trước khi nhập dữ liệu thật.

- **Thêm dữ liệu mẫu**: tạo bộ dữ liệu mẫu (chạy nền vài chục giây). Chỉ thêm được khi chưa có dữ liệu mẫu.
- **Xóa dữ liệu mẫu**: xóa nhân viên mẫu và mọi thứ gắn với họ. Hộp xác nhận cho biết số dòng sẽ xóa. Dữ liệu bạn tự nhập được giữ nguyên; phòng ban, ca… mẫu mà bạn đã dùng hoặc đã sửa cũng được giữ lại.

Nhân viên mẫu có tài khoản bị khóa, không đăng nhập được.

## Khuôn mặt (chấm công)

Nhóm **Khuôn mặt** ở tab Chung (hiện khi system admin bật tính năng cho công ty):

| Mục | Ý nghĩa |
|---|---|
| Chấm công bằng khuôn mặt | Bật: nhân viên đăng ký khuôn mặt ở *Thông tin cá nhân*, camera mở khi Check-in / Check-out. Mặc định tắt |
| Bắt buộc dùng khuôn mặt khi chấm công | Bật: chưa đăng ký thì không tự chấm công được. Nên để nhân viên đăng ký xong rồi mới bật |
| Lưu ảnh lúc chấm công | Bật: ảnh chụp lúc nhân viên bấm Chụp được lưu ở kho tệp riêng tư; quản lý có quyền *Quản lý khuôn mặt* bấm mũi tên cạnh kết quả khuôn mặt trong chi tiết lượt chấm để xem. Số ngày giữ 7 – 365 (mặc định 90), quá hạn ảnh tự xoá |
| Ngưỡng khớp | 0,30 – 0,80, càng nhỏ càng chặt (mặc định 0,50) |
| Khi khuôn mặt không khớp | *Cho chấm công và gắn cờ* hoặc *Chặn chấm công*. Kết quả khớp / không khớp hiện trong chi tiết lượt chấm ở Chấm công |

Mẫu khuôn mặt là dữ liệu sinh trắc học: lưu mã hoá, chỉ lưu khi nhân viên đồng ý, tự xoá khi nhân viên nghỉ việc.
