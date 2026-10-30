---
title: Lương theo sản phẩm (Sản lượng)
group: Quản trị
who: Người quản lý sản phẩm và đơn giá (quyền Quản lý sản lượng); người ghi hộ và duyệt sản lượng (quyền Ghi hộ và duyệt sản lượng); nhân viên bậc "Sản phẩm" ghi sản lượng của mình
summary: Công ty khai báo sản phẩm và đơn giá theo ngày hiệu lực, nhân viên ghi sản lượng, quản lý duyệt, rồi đưa số tiền vào công thức lương.
---

## Lương theo sản phẩm là gì

Với công nhân trả lương theo số lượng làm ra, tiền một bản ghi = **số lượng × đơn giá của sản phẩm tại ngày làm × hệ số của bậc lương**. BossKin cộng các bản ghi **đã duyệt** trong kỳ thành các biến cho công thức lương; công ty tự quyết định cộng vào lương thế nào (hệ thống không tự cộng).
Tính năng do quản trị hệ thống bật cho công ty (*Lương theo sản phẩm*), sau đó công ty bật công tắc **Bật lương theo sản phẩm cho công ty** ở *Cài đặt công ty → Sản lượng* (mặc định **tắt**). Menu **Sản lượng** nằm ở nhóm *Ca & chấm công*, ngay sau Chấm công.

![Thẻ bật / tắt ở Cài đặt công ty](img:san-luong-caidat)

## Bậc lương loại "Sản phẩm"

Ở *Bảng lương → Bậc lương → Thêm bậc lương* chọn loại **Sản phẩm** (chỉ hiện khi công ty đã bật lương theo sản phẩm). Bậc này không có lương cơ bản, chỉ có **Hệ số đơn giá sản phẩm** (lớn hơn 0 và tối đa 10): thợ bậc cao dùng hệ số lớn hơn, ví dụ 1,2; phụ việc 0,8. Gán nhân viên vào bậc này như mọi bậc lương khác. Chỉ nhân viên ở bậc *Sản phẩm* mới ghi được sản lượng.

![Hộp bậc lương loại Sản phẩm](img:san-luong-bac)

## Sản phẩm và đơn giá (quyền Quản lý sản lượng)

Menu **Sản lượng** → tab **Sản phẩm & đơn giá** → **Thêm sản phẩm**: **Mã** (chữ in hoa, số, gạch dưới, không đổi được), **Tên**, **Đơn vị tính**, và đơn giá đầu tiên kèm **Áp dụng từ**. Mở sản phẩm để **Thêm mốc đơn giá**: đơn giá của một ngày là mốc có ngày áp dụng gần nhất không sau ngày đó, nên tăng giá giữa kỳ thì các ngày trước vẫn tính giá cũ. Sản phẩm đã có sản lượng không xoá được, hãy tắt *Đang sử dụng*.

![Hộp sản phẩm và các mốc đơn giá](img:san-luong-sp)

## Ghi và duyệt sản lượng

Tab **Sản lượng**: lọc theo ngày, trạng thái, phòng ban hoặc tên nhân viên.
- **Ghi sản lượng**: chọn nhân viên (nhân viên chỉ thấy chính mình), ngày, sản phẩm, số lượng (số nguyên) và ghi chú. Không ghi được cho ngày chưa tới.
- Bản ghi mới ở trạng thái **Chờ duyệt**. Người có quyền *Ghi hộ và duyệt sản lượng* bấm **Duyệt** hoặc **Từ chối** (kèm lý do), hoặc **Duyệt tất cả chờ duyệt** trong khoảng ngày đang lọc. Không ai tự duyệt sản lượng của chính mình.
- Nhân viên sửa / xoá được bản ghi của mình khi còn **Chờ duyệt**. Quản lý sửa số liệu của bản đã duyệt thì bản ghi quay về *Chờ duyệt*.
- Kỳ công đã khoá hoặc đã có phiếu lương được duyệt thì không ghi, sửa, xoá hay duyệt sản lượng của các ngày trong kỳ đó.
- Nhân viên nhận thông báo khi sản lượng được duyệt hoặc bị từ chối (bật / tắt ở *Thông báo → Cài đặt*).

![Danh sách sản lượng](img:san-luong-ds)

![Hộp ghi sản lượng](img:san-luong-ghi)

## Đưa sản lượng vào công thức lương

Các biến (xem ở tab *Biến số*): `PIECE_PAY` (tổng tiền sản phẩm trong kỳ), `PIECE_PAY_OFFDAY` (phần làm vào ngày nghỉ hằng tuần), `PIECE_PAY_HOLIDAY` (phần làm vào ngày lễ), `PIECE_COEF` (hệ số của bậc lương), và với mỗi sản phẩm `PIECE_<MÃ>_QTY` (số lượng) và `PIECE_<MÃ>_PAY` (thành tiền). Mọi biến luôn có, bằng 0 khi không có sản lượng.
Ví dụ công thức cho bậc *Sản phẩm*: tổng thu nhập = `PIECE_PAY`; muốn trả thêm 200% cho ngày lễ thì cộng thêm `PIECE_PAY_HOLIDAY * 1`. Lương tối thiểu vùng không tự kiểm: công ty tự đảm bảo trong công thức (biến `INSURANCE_FLOOR` là lương tối thiểu vùng; chỉ so sánh đúng khi làm đủ công chuẩn). BHXH vẫn tính theo lương đóng bảo hiểm trong hợp đồng.
Thiếu đơn giá ở ngày làm thì tạo phiếu lương báo lỗi và nêu rõ nhân viên, sản phẩm, ngày. Phiếu lương lưu lại sản lượng, đơn giá và hệ số đã dùng để đối chiếu.
