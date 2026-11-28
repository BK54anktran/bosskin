---
title: Bảng công, duyệt và khoá kỳ
group: Quản lý
who: Quản lý chấm công, nhân sự
summary: Xem công theo ngày / tuần / tháng, sửa và duyệt công, duyệt cả kỳ, duyệt yêu cầu chấm công, khoá kỳ công.
---

## Xem bảng công

![Video: xem bảng công theo ngày, theo tháng và duyệt cả kỳ](video:v-cham-cong-bang-cong)

Mở **Chấm công**, chọn cách xem ở ô **Xem theo** (trên điện thoại ô này nằm cùng hàng với ngày; bộ lọc phòng ban / nhân viên xếp gọn bên dưới). Có bốn cách xem, cùng một bảng:

- **Theo ngày** — mọi nhân viên trong một ngày: ca, giờ vào / ra, giờ nghỉ, tổng giờ, tăng ca, trạng thái.
- **Tuần** — lưới 7 ngày.
- **Theo tháng** — từng ngày của một nhân viên (chọn ở ô *Nhân viên*).
- **Khoảng thời gian** — tổng hợp nhiều ngày.

Nếu công ty bật **Cho phép đánh dấu có mặt** (Cài đặt công ty → Chấm công), ở cách xem **Theo ngày** mỗi dòng chưa có giờ vào có thêm nút **Đánh dấu có mặt**: không cần ca, không cần check-in / check-out. Dòng được duyệt ngay, tính **1 ngày có mặt** (lương theo ngày / tháng nhận đủ; giờ công = 0 nên lương theo giờ không có tiền) và được đếm là có mặt ở Tổng quan, báo cáo, bảng công. Dòng này không sửa giờ hay bỏ duyệt được; bấm biểu tượng thùng rác để xoá rồi đánh dấu lại. Tắt công tắc thì ẩn nút, các ngày đã đánh dấu vẫn được tính.

Nếu công ty bật ghi chú lúc chấm, màn có thêm tab **Ghi chú** (cạnh tab **Bảng công**): danh sách ghi chú nhân viên nhập lúc check-in / check-out, lọc theo khoảng ngày (mặc định 7 ngày gần nhất) và tên hoặc mã nhân viên.

Nếu quản trị hệ thống đã bật tính năng **Xử lý ghi chú chấm công** cho công ty, mỗi ghi chú có thêm trạng thái **Chưa xử lý** / **Đã xử lý** và bộ lọc theo trạng thái. Người có quyền **Xử lý ghi chú chấm công** bấm biểu tượng dấu tích để đánh dấu đã xử lý (có thể nhập ghi chú xử lý) và bấm biểu tượng hoàn tác để bỏ đánh dấu. Không thể tự xử lý ghi chú của chính mình. Nếu nhân viên chấm lại làm ghi chú đổi, ghi chú trở về *Chưa xử lý*.

Lọc theo **phòng ban**; bạn chỉ thấy nhân viên trong phạm vi được cấp. Ngày lễ / ngày nghỉ theo lịch được tô màu.

> **Địa điểm đã lưu:** khi nhân viên tự chấm mà vị trí nằm trong bán kính của một địa điểm đã lưu (gần nhất nếu hai vòng chồng nhau), popup chi tiết lượt chấm có thêm dòng **Địa điểm đã lưu** và file Excel xuất có hai cột chỉ xem **Địa điểm đã lưu (vào / ra)**; công ty tắt "Hiện vị trí lúc chấm cho quản lý" thì quản lý không thấy.

> **Địa điểm làm việc:** biểu tượng ghim cạnh tên ca (khi công ty bật chức năng địa điểm) bấm được — mở Google Maps tại đúng vị trí của địa điểm (hoặc tìm theo địa chỉ nếu chưa có toạ độ); rê chuột để xem tên địa điểm.

> **Ghi chú lúc chấm:** nếu nhân viên nhập ghi chú khi check-in / check-out, ô giờ vào / ra có biểu tượng tờ ghi chú nhỏ ở góc — rê chuột (hoặc chạm trên điện thoại) để đọc. Tab **Ghi chú** gom mọi ghi chú vào một danh sách. Cột *Ghi chú check-in* / *Ghi chú check-out* cũng có trong file Excel xuất (chỉ để tham khảo, nhập lại không đổi gì).

![Chấm công theo ngày](img:att-day)

![Chấm công theo tháng của một nhân viên](img:att-month)

Trạng thái thường gặp: *Đúng giờ*, *Đi muộn*, *Về sớm* (theo dung sai phút của công ty / phòng ban), *Vắng*, *Nghỉ phép*.

## Sửa và duyệt từng dòng

Mỗi dòng có nút **sửa** (bút chì) để nhập / chỉnh giờ vào, giờ ra, ghi chú; nút **xoá**; và nút **duyệt** (dấu tích). Công phải được
duyệt mới vào bảng lương. Mọi lần sửa / duyệt / xoá đều ghi vào Nhật ký thao tác.

> **Giờ qua đêm:** Giờ lệch sang ngày khác so với ngày công hiện kèm số **+1** nhỏ phía trên (vd. vào 22:00, ra 06:00 hôm sau). Khi sửa tay chỉ cần nhập giờ; nếu giờ ra nhỏ hơn giờ vào, hệ thống hiểu là ngày hôm sau. Khoảng vào – ra phải dưới 24 giờ.

> **Lưu ý:** Không duyệt được ngày không có ca mà cũng không có dữ liệu chấm (tránh tạo bản ghi vắng sai).

## Duyệt cả kỳ

Duyệt một lần mọi ca chưa duyệt của cả phòng (hoặc cả công ty) trong một kỳ công.

1. Bấm **Duyệt cả kỳ**.
2. Chọn **Kỳ công** và **Phòng ban**.
3. Bấm **Duyệt**. Kết quả báo số dòng đã duyệt, đã duyệt từ trước, bỏ qua.

![Duyệt công cả kỳ](img:att-bulk-approve)

Chỉ duyệt các **ngày đã qua**; dòng chỉ có giờ vào hoặc chỉ có giờ ra bị bỏ lại để bạn kiểm tra và duyệt từng dòng.

## Duyệt yêu cầu chấm công

![Video: duyệt yêu cầu chấm công](video:v-duyet-yeu-cau-cham-cong)

Mở **Yêu cầu chấm công** → tab **Chờ duyệt**. Mỗi yêu cầu hiện giờ đang có và giờ xin sửa. Bấm **Duyệt** hoặc **Từ chối**.

![Duyệt yêu cầu sửa giờ](img:att-requests-approve)

Bạn không tự duyệt được yêu cầu của chính mình.

## Khoá kỳ công

Sau khi chốt công tháng, khoá kỳ để không ai sửa được nữa (bảng lương tính trên số liệu đã chốt).

1. Bấm **Khoá kỳ công** — hộp hiện các kỳ trong năm.
2. Bấm **Khoá** ở kỳ cần chốt. Kỳ đã khoá có nút **Mở lại** (khi cần sửa sai).

![Khoá / mở kỳ công](img:att-lock)

Khi kỳ đã khoá: không sửa / xoá / duyệt công, không phân ca, không gửi yêu cầu chấm công cho ngày trong kỳ.

## Xuất / nhập Excel

**Xuất Excel** tải bảng công đang xem (theo tháng của cả phòng, theo tháng của một nhân viên, hoặc theo ngày). **Nhập Excel** cho phép
sửa giờ hàng loạt hoặc nhập giờ chấm từ máy chấm công cũ: luôn có bước **xem trước** từng dòng (tạo mới / cập nhật / lỗi) trước khi xác nhận.

**Tải PDF** (khi xem theo tháng, tuần hoặc khoảng thời gian, đã chọn một nhân viên) tải bảng công cá nhân dạng PDF, tối đa 93 ngày. Chỉ hiện khi công ty bật tính năng Tải PDF.

Cách sửa nhanh nhất là **xuất → sửa → nhập lại chính file đó**:

1. Xuất bảng công đang xem.
2. Sửa các ô có dấu `*`: *Check-in*, *Check-out*, *Giờ giải lao*, *Tăng ca ngày / đêm* (dạng `HH:mm`), *Trạng thái duyệt* (`true` / `false`);
   ghi `x` ở cột *Xóa* để xoá công ngày đó. Các cột khác chỉ để tham khảo.
3. Nhập lại file. Xem trước chỉ liệt kê **những ô bạn đã sửa** (giá trị cũ → mới); dòng không sửa được bỏ qua, nhập lại nguyên file
   không thay đổi gì.

> **Mẹo:** File xuất bằng giao diện tiếng Anh vẫn nhập lại được khi đang dùng tiếng Việt và ngược lại. Ngày đã sửa mà đang duyệt sẽ được
> tính lại khi duyệt; kỳ công đã khoá thì không nhập được.
