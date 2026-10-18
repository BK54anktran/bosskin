# Thuế TNCN 2026: lương của nhân viên thay đổi thế nào? (ví dụ tính cụ thể)

> Bài đăng blog / Facebook. Số liệu theo Luật Thuế TNCN 109/2025/QH15 và Nghị quyết 110/2025/UBTVQH15; kế toán nên đối chiếu văn bản gốc trước khi áp dụng (xem mục Nguồn).
> Trước khi đăng: kiểm lại một lần các con số ở mục "Những gì thay đổi" và hai ví dụ, vì các nguồn công khai còn lệch nhau ở vài chi tiết (ghi chú cuối bài).

## Những gì thay đổi

Từ **kỳ tính thuế 2026**, với thu nhập từ tiền lương, tiền công của người cư trú:

| Hạng mục | Trước | Từ 2026 |
|---|---|---|
| Giảm trừ bản thân | 11.000.000 đ/tháng | **15.500.000 đ/tháng** (186 triệu/năm) |
| Giảm trừ mỗi người phụ thuộc | 4.400.000 đ/tháng | **6.200.000 đ/tháng** |
| Biểu thuế | 7 bậc (5% … 35%) | **5 bậc** |

Biểu thuế lũy tiến 5 bậc (thu nhập tính thuế mỗi tháng):

| Bậc | Phần thu nhập tính thuế | Thuế suất |
|---|---|---|
| 1 | đến 10 triệu | 5% |
| 2 | trên 10 đến 30 triệu | 10% |
| 3 | trên 30 đến 60 triệu | 20% |
| 4 | trên 60 đến 100 triệu | 30% |
| 5 | trên 100 triệu | 35% |

Bảo hiểm bắt buộc phần người lao động vẫn là **8% BHXH + 1,5% BHYT + 1% BHTN = 10,5%** (trong mức trần đóng), và được trừ trước khi tính thuế.

**Công thức:** thu nhập tính thuế = thu nhập chịu thuế − bảo hiểm bắt buộc − giảm trừ bản thân − giảm trừ người phụ thuộc. Thấp hơn 0 thì không phải nộp thuế.

## Ví dụ 1: lương 20 triệu, có 1 người phụ thuộc

- Bảo hiểm 10,5%: 2.100.000 đ
- Thu nhập chịu thuế sau bảo hiểm: 17.900.000 đ
- Trừ giảm trừ bản thân 15.500.000 đ và 1 người phụ thuộc 6.200.000 đ → âm
- **Thuế TNCN: 0 đ.** Lương nhận về (NET): **17.900.000 đ**

## Ví dụ 2: lương 35 triệu, chưa đăng ký người phụ thuộc

- Bảo hiểm 10,5%: 3.675.000 đ
- Thu nhập chịu thuế sau bảo hiểm: 31.325.000 đ
- Trừ giảm trừ bản thân 15.500.000 đ → thu nhập tính thuế **15.825.000 đ**
- Thuế: 10.000.000 × 5% + 5.825.000 × 10% = **1.082.500 đ**
- NET: 35.000.000 − 3.675.000 − 1.082.500 = **30.242.500 đ**

So với cách tính cũ (giảm trừ 11 triệu, biểu 7 bậc), cùng mức lương này phải nộp khoảng **2.415.000 đ**, tức giảm khoảng **1.332.500 đ/tháng**.

Nếu nhân viên đó đăng ký 1 người phụ thuộc: thu nhập tính thuế còn 9.625.000 đ, thuế **481.250 đ**.

## 5 việc kế toán nên rà ngay

1. **Cập nhật mức giảm trừ** 15,5 triệu và 6,2 triệu trong bảng lương (từ tháng của kỳ tính thuế 2026).
2. **Đổi biểu thuế** sang 5 bậc. Công thức Excel cũ dùng 7 bậc sẽ tính sai.
3. **Rà người phụ thuộc:** ai đã đăng ký, ai hết hạn giảm trừ, ai đang chờ cấp mã số thuế. Mỗi người phụ thuộc giờ đáng giá 6,2 triệu/tháng nên sót một người là sai thuế.
4. **Kiểm mức lương đóng bảo hiểm:** trần đóng BHXH / BHYT tính theo mức lương cơ sở, trần BHTN theo lương tối thiểu vùng. Lương cơ sở đổi thì trần đổi.
5. **Quyết toán cuối năm:** nhân viên đã bị trừ thuế theo mức cũ ở đầu năm sẽ được hoàn / bù, nên lưu lại từng kỳ lương dùng chính sách nào.

## Làm sao không phải sửa công thức mỗi lần luật đổi

Trong BossKin, mức giảm trừ, biểu thuế và trần bảo hiểm là **thông số theo ngày hiệu lực** chứ không viết cứng vào công thức: mỗi kỳ lương lấy chính sách có hiệu lực ở ngày cuối kỳ, và phiếu lương lưu lại mức giảm trừ đã dùng. Khi luật thay đổi, chỉ cập nhật thông số, bảng lương cũ không bị tính lại sai. Người phụ thuộc được quản lý theo từng tháng (đăng ký, chờ mã số thuế, hết hạn giảm trừ).

**Dùng thử miễn phí 1 tháng với dữ liệu thật**, có người hỗ trợ nhập danh sách nhân viên và ca làm: bosskin.io.vn

## Nguồn (đối chiếu trước khi áp dụng)

- Luật Thuế thu nhập cá nhân số 109/2025/QH15: https://vbpl.vn/en/van-ban/chi-tiet/luat-thue-thu-nhap-ca-nhan-so-109-2025-qh15--187045
- Nghị quyết 110/2025/UBTVQH15 về điều chỉnh mức giảm trừ gia cảnh: https://thuvienphapluat.vn/van-ban/Thue-Phi-Le-Phi/Nghi-quyet-110-2025-UBTVQH15-muc-giam-tru-gia-canh-thue-thu-nhap-ca-nhan-665865.aspx
- Tổng hợp thay đổi: https://sme.misa.vn/348839/luat-thue-thu-nhap-ca-nhan-moi-so-109-2025-qh15/

## Ghi chú nội bộ (xoá trước khi đăng)

- Một số bài công khai còn ghi giảm trừ khác (14 triệu / 5,6 triệu) hoặc nêu mốc hiệu lực biểu 5 bậc khác nhau (1/1/2026 hay 1/7/2026). Nghị quyết 110/2025 xác nhận 15,5 / 6,2 triệu từ kỳ tính thuế 2026; ngưỡng các bậc 10%, 20%, 30% ở bảng trên khớp với thông số đang cấu hình trong BossKin (`tax_policies` hiệu lực 01/01/2026) nhưng tìm kiếm chưa xác nhận được ngưỡng từng bậc từ văn bản gốc — đọc Điều 9 Luật 109/2025 trước khi đăng.
- Trần đóng BHXH/BHYT theo lương cơ sở 2.530.000 đ (từ 01/07/2026) cũng chỉ thấy ở một số nguồn; bài chỉ nói "theo lương cơ sở" để an toàn.
- Hai ví dụ tính tay với bảo hiểm 10,5% trên toàn bộ lương (chưa chạm trần).
