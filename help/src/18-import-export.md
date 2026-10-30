---
title: Import / Export Excel
group: Quản trị
who: Quản trị, nhân sự
summary: Xuất dữ liệu nhiều module ra một file, sửa rồi nhập lại với bước xem trước; nhập dữ liệu ban đầu khi bắt đầu dùng.
---

Mở **Import / Export**.

![Màn Import / Export](img:excel)

## Xuất dữ liệu

1. Tích các module cần xuất (nhân viên, phòng ban, chức vụ, ca, phân công ca, chấm công, bậc lương, công thức, biến, bảng lương,
   loại nghỉ phép, số dư phép). Bỏ trống = xuất tất cả.
2. Bấm **Chọn & Xuất**. File Excel có mỗi module một sheet; cột đầu là **Lệnh**.

Cột chữ (SĐT, CCCD, số tài khoản…) đã định dạng Text nên gõ số 0 ở đầu vẫn giữ nguyên.

## Tải file mẫu (nhập dữ liệu lần đầu)

Công ty mới chưa có dữ liệu để xuất ra làm mẫu: bấm **Tải file mẫu** ở khung **Nhập dữ liệu**.

![Nút Tải file mẫu ở khung Nhập dữ liệu](img:excel-template)

- Mỗi loại dữ liệu một sheet, **chỉ có dòng tiêu đề** đúng các cột nhập được.
- Sheet cuối **Hướng dẫn** liệt kê từng cột: bắt buộc hay không, **ví dụ** và ghi chú (định dạng ngày `dd/MM/yyyy`, giờ `HH:mm`,
  mã tham chiếu lấy ở đâu…). File mở sẵn ở sheet này.
- Điền từ dòng 2, ghi `MERGE` ở cột **Lệnh** cho mỗi dòng cần nhập. Nhân viên mới để trống **Mã NV**, hệ thống tự cấp
  theo mã công ty; nếu tự điền thì mã phải bắt đầu bằng mã công ty (công ty `TH` → `TH0123`), email phải đúng đuôi email công ty —
  sai thì bản xem trước báo lỗi ở dòng đó.
- Điền được cả phòng ban lẫn nhân viên thuộc phòng ban đó trong **cùng một file**: bản xem trước hiểu phòng ban sẽ được tạo trước.

Màn **Hợp đồng** và **Cài đặt công ty → Lịch làm việc** (ngày lễ) cũng có nút **Tải file mẫu** riêng cạnh **Nhập Excel**.

## Nhập dữ liệu

1. Mở file đã xuất (hoặc mẫu), sửa / thêm dòng. Ở cột **Lệnh** ghi `CREATE` (thêm), `UPDATE` (sửa), `MERGE` (thêm hoặc sửa theo mã) hoặc `DELETE` (xoá).
   Dòng để trống cột **Lệnh** bị bỏ qua.
2. Ở khung **Nhập dữ liệu**, chọn file `.xlsx`.
3. BossKin hiện **xem trước** từng dòng: tạo mới, cập nhật (kèm giá trị cũ → mới), xoá, cảnh báo, lỗi.
4. Kiểm tra rồi **xác nhận**. Tải **file kết quả** để xem dòng lỗi, sửa và nhập lại — nhập lại cùng file không tạo trùng.

Xem trước chỉ hiện **dòng có thay đổi**: nhập lại nguyên file vừa xuất sẽ báo không có gì thay đổi. File xuất ở giao diện tiếng Anh
hay tiếng Việt đều nhập lại được.

Thứ tự nhập tự động theo phụ thuộc: phòng ban → chức vụ → bậc lương → ca → loại phép → biến → công thức → nhân viên → số dư phép → phân ca →
chấm công → lương.

> **Lưu ý:** Tài khoản nhân viên tạo từ Excel có mật khẩu ngẫu nhiên. Nhập xong, vào **Phân quyền → Người dùng → Xuất mật khẩu tạm**
> để lấy file mật khẩu phát cho nhân viên.

Phần **Lịch sử** cuối trang ghi các lần xuất / nhập, lọc theo loại, module, ngày.

### Loại dữ liệu xuất / nhập

Ngoài nhân viên, phòng ban, chức vụ, ca, phân công ca, địa điểm, chấm công, bậc lương, công thức, biến, loại nghỉ phép, số dư phép (và bảng lương — chỉ xuất), màn này còn xuất / nhập:
**Cài đặt công ty** (mỗi dòng một cài đặt: cột Mã cài đặt + Giá trị; để trống = giữ nguyên, `-` = bỏ giá trị), **Lịch làm việc**, **Mẫu xoay ca**, **Quy tắc cộng phép**, **Loại tài liệu**,
**Khung giờ tính công** và **Đơn giá theo khung giờ** (khi bật tính năng khung giờ), **Máy chấm công** (chỉ tên, số serial, bật / tắt; địa chỉ và mật khẩu máy làm ở màn Máy chấm công, máy tạo từ file luôn ở trạng thái tắt).

Đợt bổ sung: **Ngày lễ**, **Người phụ thuộc** (MST / CCCD bị che nếu bạn không có quyền xem dữ liệu nhạy cảm), **Quá trình công tác** (chỉ thêm mốc mới hoặc xoá mốc chưa tới ngày; mốc đã có không sửa được),
**Hợp đồng lao động** và **Phụ cấp hợp đồng** (các dòng cùng số hợp đồng là bộ phụ cấp mới; phụ lục, chấm dứt và xoá hợp đồng làm ở màn Hợp đồng),
**Sản phẩm**, **Đơn giá sản phẩm** và **Sản lượng** của lương theo sản phẩm (sản lượng mới luôn ở trạng thái chờ duyệt — duyệt làm ở màn Sản lượng), **Bộ KPI** (cấu hình nằm trong một ô JSON), **Phân công KPI**, **Mục tiêu KPI**
và **Mẫu đơn quy trình** (ô biểu mẫu và chuỗi duyệt là JSON; người duyệt ghi bằng tên vai trò hoặc email), **Bản ghi KPI** (cột Mã bản ghi: có mã = sửa / xoá, trống = thêm mới) và **Đợt đăng ký lịch** (phòng ban theo mã; đăng ký của nhân viên và việc duyệt làm ở màn Đăng ký lịch). Phụ cấp hợp đồng nhập theo kiểu gộp: mỗi dòng thêm / sửa đúng phụ cấp có mã đó, ô trống giữ giá trị cũ, dòng DELETE bỏ phụ cấp đó. Gói AI luôn che CCCD / MST / số tài khoản.
Hai loại **Vai trò** và **Vai trò của tài khoản** chỉ có ở Excel (không có trong gói AI) và theo đúng quy tắc phân quyền: cần quyền quản lý vai trò / người dùng, chỉ cấp được quyền bạn đang có,
không sửa vai trò của chính mình hay vai trò hệ thống, không gán vai trò cho chính mình, không xoá vai trò qua file. Gói AI nhận tối đa 500 dòng mỗi loại một lần.
Mỗi loại chỉ hiện khi công ty có tính năng đó và bạn có quyền. Một số cài đặt nhạy cảm (lương, bảo hiểm, múi giờ…) chỉ sửa được bằng Excel, không cho AI ghi.

## Dùng AI để cài đặt hoặc chuyển dữ liệu

Khi công ty có tính năng **Gói cho AI**, màn này có thêm hai nút: **Tạo gói cho AI** (cạnh **Chọn & Xuất**) và **Nhập kết quả từ AI** (cạnh **Tải file mẫu**).

1. Ở khung **Xuất dữ liệu**, chọn các mục muốn đưa cho AI (không chọn = tất cả), rồi bấm **Tạo gói cho AI**.
2. Chọn **Dựng mới** hoặc **Điều chỉnh**, gõ **nhu cầu của bạn**, đọc cảnh báo rủi ro và tích **Tôi đã hiểu và đồng ý**, bấm **Tạo gói**. Tải tệp `.md` (hoặc **Sao chép**).
   Chọn nhân viên, phân ca, chấm công, bảng lương hoặc số dư phép thì gói kèm dữ liệu thật của **tháng hiện tại** (bỏ tích **Kèm dữ liệu cá nhân** nếu không muốn đưa ra ngoài).
3. Đưa tệp cho trợ lý AI (kèm file Excel cũ nếu muốn AI chuyển đổi). AI sẽ hỏi lại điều còn thiếu rồi trả một khối JSON — hoặc tệp `bosskin-ai-ketqua.json`.
4. Bấm **Nhập kết quả từ AI** và dán JSON, hoặc chọn tệp `.json` ở khung **Nhập dữ liệu**. BossKin hiện **xem trước** như nhập Excel, kèm
   **ngày hiệu lực** của công thức lương: kiểm tra kỹ, tích đồng ý rồi **Xác nhận nhập**.

> **Lưu ý:** AI có thể bịa biến hoặc hiểu sai nghiệp vụ; công thức đúng cú pháp vẫn có thể tính sai lương. Luôn xem trước, đối chiếu bằng số thật và nhờ kế toán / nhân sự xem lại.
> Gói chứa cấu hình và số tiền của công ty — chỉ đưa cho dịch vụ AI bạn tin tưởng. Kết quả của AI không tự áp dụng, chỉ có hiệu lực khi bạn xác nhận. AI chỉ **thêm hoặc sửa** theo mã, không xoá dữ liệu.

Các màn khác (Nhân viên, Hợp đồng, Ca làm, Chấm công, Ngày lễ…) cũng có nút **Xuất Excel / Nhập Excel** riêng, cùng cách làm: luôn
xem trước trước khi nhập.
