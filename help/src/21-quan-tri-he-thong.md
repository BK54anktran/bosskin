---
title: Quản trị hệ thống (nhà cung cấp)
group: Quản trị
who: Quản trị viên hệ thống BossKin (không phải quản trị công ty)
summary: Cổng /admin: công ty khách hàng, yêu cầu dùng thử, quản trị viên, thông số thuế & bảo hiểm, ngày lễ mẫu.
---

Cổng quản trị hệ thống ở địa chỉ `/admin`, tài khoản riêng, **bắt buộc xác thực 2 lớp**.

![Đăng nhập quản trị hệ thống](img:admin-login)

## Công ty

Tạo công ty khách hàng (kèm tài khoản admin đầu tiên), sửa thông tin công ty (nút bút chì), khoá / mở công ty, bắt buộc 2FA cho quản
trị của công ty (nút khiên), và **đăng nhập thay** để hỗ trợ (nút mũi tên) — khi đang xem thay, app hiện dải cảnh báo và mọi thao tác ghi nhật ký.

Khi tạo công ty:

- **Mã công ty** 2–12 ký tự chữ hoa / số, bắt đầu bằng chữ (ví dụ `TH`). Mã này là **tiền tố mã nhân viên** (`TH00001`…) nên
  không được trùng và không được là phần đầu của mã công ty khác (đã có `TH` thì không tạo `THA`). **Không đổi được** sau khi tạo —
  hộp sửa công ty chỉ hiện mã để xem.
- **Đuôi email** bắt buộc (ví dụ `th.com`), không trùng công ty khác. Mọi tài khoản trong công ty — admin đầu tiên, nhân viên tạo
  bằng form hay nhập Excel, tài khoản tạo thêm — phải có email `…@th.com`. Đổi đuôi chỉ được khi không còn tài khoản nào dùng đuôi cũ.

**Gói chức năng:** trong hộp sửa công ty (nút bút chì), tích các gói công ty được dùng — *Chấm công*, *Ca làm*, *Nghỉ phép*, *Tính lương*,
*Hợp đồng lao động*, *Tài liệu nhân sự*, *Báo cáo*. Ví dụ công ty chỉ mua chấm công + ca làm + tính lương thì bỏ tích ba gói còn lại.
Gói bị tắt: menu ẩn với mọi người trong công ty (kể cả admin), API trả lỗi, dữ liệu cũ vẫn giữ — bật lại là dùng tiếp. Chấm công cần Ca làm
(tích Chấm công tự tích Ca làm). Nhân viên, phòng ban, phân quyền, cài đặt công ty luôn có. Mỗi lần đổi ghi nhật ký `COMPANY_MODULES`.
Người đang đăng nhập thấy thay đổi sau khi đăng nhập lại (hoặc khi phiên tự làm mới, tối đa 30 phút).

**Module:** ở đầu phần tính năng trong hộp sửa công ty có khối *Module* — mỗi module (hiện chỉ *Nhân sự*; sau này Bán hàng, Kho, Kế toán…) một ô tích. Công ty mới và công ty cũ chưa chọn gì chỉ có *Nhân sự*.
Bỏ tích một module là tắt cả module đó cùng mọi tính năng của nó; công tắc từng tính năng được giữ nguyên nên bật lại module không phải chọn lại. Công ty bị tắt module Nhân sự: người trong công ty đăng nhập sẽ thấy màn "Công ty chưa kích hoạt module này" (có nút Đăng xuất). Mỗi lần đổi ghi nhật ký `COMPANY_APP_MODULES`.

**Đang sử dụng / Dùng thử:** hộp sửa công ty có ô *Trạng thái sử dụng*. Công ty *Dùng thử* có thêm ô *Hết hạn dùng thử* (còn dùng được hết ngày đó);
qua ngày đó mọi người trong công ty không đăng nhập được (báo "đã hết thời gian dùng thử"), dữ liệu vẫn giữ, bạn vẫn **đăng nhập thay** vào xem được.
Chuyển sang *Đang sử dụng* để mở lại, hoặc đổi ngày hết hạn để gia hạn. Thẻ công ty hiện dòng "Dùng thử đến …" (đỏ khi đã quá hạn).
Công ty do khách tự đăng ký trên trang giới thiệu (xem mục dưới) mặc định là *Dùng thử* 30 ngày.

![Danh sách công ty](img:admin-tab-2)

## Yêu cầu dùng thử

Yêu cầu gửi từ trang giới thiệu. Lọc theo trạng thái (Mới, Đã liên hệ, Đang dùng thử, Không phù hợp), ghi chú, xuất Excel.

**Đăng ký dùng thử tự động** (khi đã cấu hình gửi email): khách điền form (bắt buộc email) → nhận email có liên kết xác nhận (một lần, hiệu lực 24 giờ) → bấm liên kết, tự đặt mật khẩu →
hệ thống tạo công ty *Dùng thử* 30 ngày (không giới hạn nhân viên, admin toàn quyền) và gửi email báo tài khoản. Ở trang kích hoạt khách **chọn đuôi email công ty** (áp cho mọi tài khoản; trùng công ty khác thì báo ngay để đổi) nên tài khoản quản trị mặc định là `admin@<đuôi khách chọn>`. Mỗi email chỉ tạo được một công ty dùng thử. Yêu cầu vẫn nằm ở danh sách này để bạn gọi chốt; công ty mới hiện ở tab Công ty với nhãn dùng thử.

![Yêu cầu dùng thử](img:admin-tab-3)

## Quản trị viên

Tạo quản trị viên hệ thống (mật khẩu sinh tự động, hiện một lần), khoá / mở, đặt lại mật khẩu, gỡ 2FA. Luôn còn ít nhất một quản trị
viên hoạt động; không thao tác lên chính mình.

![Quản trị viên](img:admin-tab-4)

## Thuế & BH

Thông số dùng chung cho mọi công ty, theo **ngày hiệu lực**: giảm trừ bản thân, giảm trừ người phụ thuộc, biểu thuế lũy tiến, mức tham chiếu
và hệ số trần BHXH/BHYT, lương tối thiểu 4 vùng và hệ số trần BHTN. Khi luật đổi, **Thêm chính sách** với ngày hiệu lực mới — các kỳ lương
cũ vẫn tính theo chính sách cũ.

![Thuế & BH](img:admin-tab-5)

## Ngày lễ mẫu

Danh sách ngày lễ mẫu theo năm cho mọi công ty chưa tự chỉnh. Cập nhật ngày nghỉ bù / hoán đổi theo thông báo chính thức hằng năm.

![Ngày lễ mẫu](img:admin-tab-6)

## Lưu trữ

Tab **Lưu trữ** cho biết dung lượng tệp của từng công ty (tài liệu, KPI, quy trình, lịch sử Excel, ảnh và tệp tải lên). Bấm **Quét lại kho** để đối chiếu với kho tệp thực tế: tệp có từ trước được thêm vào, kích thước lệch được sửa; việc quét không xoá hay đổi tệp nào.
