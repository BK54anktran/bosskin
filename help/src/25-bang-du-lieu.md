---
title: Bảng dữ liệu tuỳ biến
group: Quản trị
who: Người quản lý bảng (quyền *Quản lý bảng dữ liệu*); người xem / nhập dòng theo quyền của bảng; nhân viên tự nhập dòng của mình
summary: Công ty tự tạo bảng riêng (cột, kiểu dữ liệu, liên kết nhân viên / phòng ban), nhập tay hoặc bằng Excel, lọc theo cột và đưa lên menu.
---

## Bảng dữ liệu là gì

Bảng dữ liệu là một "bảng tính nhỏ" của công ty: anh chị tự đặt tên bảng, tự chọn các cột (chữ, số, tiền, ngày, giờ, có / không, lựa chọn, **nhân viên**, **phòng ban**) để ghi những thứ BossKin chưa có sẵn — ví dụ công tác ngoài, bảng công kỹ thuật, sổ mượn thiết bị.
Tính năng do quản trị hệ thống bật cho công ty (*Bảng dữ liệu*). Số bảng tối đa của công ty do quản trị hệ thống đặt (mặc định 20); mỗi bảng tối đa 30 cột, 50.000 dòng.

## Tạo bảng

1. Vào **Cài đặt → Bảng dữ liệu → Thêm bảng**.
2. Điền **Tên bảng** và **Mã bảng** (chữ in hoa, số, gạch dưới — không đổi được sau khi tạo).
3. *Tên nút thêm*: chữ trên nút thêm dòng (để trống thì là "Thêm dòng"). Bật **Hiện ở menu** để bảng có mục riêng trong nhóm **Dữ liệu** (tối đa 8 bảng).
4. *Nhân viên tự nhập*: Không / Xem và nhập dòng của mình. Vai trò được vào bảng và được nhập dòng: chọn vai trò, **để trống = mọi vai trò có quyền**.
5. Thêm các cột: tên cột, kiểu, bắt buộc hay không. Cột **Nhân viên** / **Phòng ban** / **Ngày** *đầu tiên* quyết định dòng thuộc ai, phòng ban nào, ngày nào — dùng để lọc và để giới hạn phạm vi xem.

Bảng đã có dữ liệu thì không đổi được kiểu của cột đã có dữ liệu, và không bỏ / đổi các cột Nhân viên, Phòng ban, Ngày đầu tiên.

## Xem và nhập dòng

Mở bảng từ menu **Dữ liệu**.

- Ô **Từ ngày / Đến ngày** là bắt buộc, mặc định là hôm nay; đổi sang ngày khác để xem dòng của ngày đó.
- **Bộ lọc**: tick cột muốn lọc (chỉ có các cột của bảng này: nhân viên, phòng ban, lựa chọn, có / không, chữ). Ô lọc hiện ra bên dưới, bấm vào để tìm và chọn.
- Nút **Thêm** (tên do công ty đặt) mở form nhập; bấm biểu tượng bút để sửa, thùng rác để xoá.
- Nhân viên chỉ thấy và sửa dòng của chính mình nếu bảng cho phép *Nhân viên tự nhập*; người có quyền sửa dòng thấy theo phạm vi phòng ban của vai trò.

## Xuất / nhập Excel

Bấm dấu ba chấm ở góc phải trên:

Bảng dữ liệu dùng chung màn **Import / Export** của hệ thống (mỗi bảng là một loại dữ liệu trong nhóm **Bảng dữ liệu**), nên có lịch sử xuất / nhập như các loại khác.

- **Xuất Excel**: các dòng bạn được xem; có cột **Lệnh**, cột **ID** và cột tên tham khảo cho nhân viên / phòng ban. Sheet mang tên bảng.
- **Tải file mẫu**: file trống đúng các cột của bảng + sheet Hướng dẫn.
- **Nhập Excel**: chọn file, xem trước (thêm mới / sửa / dòng lỗi) rồi xác nhận. Cột **Lệnh**: `MERGE` (ID trống = thêm dòng mới, có ID = sửa dòng đó), `CREATE` (thêm, không kèm ID), `UPDATE` (sửa, cần ID), `DELETE` (xoá dòng). Để trống Lệnh thì dòng bị bỏ qua. Nhân viên / phòng ban ghi bằng **mã**. Dòng lỗi được báo riêng, các dòng đúng vẫn được nhập. Nhập Excel cần quyền *Nhập bảng dữ liệu* (người chỉ có quyền tự nhập không nhập Excel được).

## Quyền

| Quyền | Làm được |
|---|---|
| Xem bảng dữ liệu | Xem dòng theo phạm vi |
| Nhập bảng dữ liệu | Thêm / sửa / xoá dòng |
| Nhập dữ liệu của tôi | Nhập dòng của chính mình |
| Quản lý bảng dữ liệu | Tạo / sửa / xoá định nghĩa bảng |

## Dùng qua MCP

Khoá MCP có quyền tương ứng đọc / ghi được bảng; nhập nhiều dòng một lần bằng `POST /api/v1/custom-tables/{mã}/records/bulk` (tối đa 500 dòng, một lần xác nhận cho cả lô).
