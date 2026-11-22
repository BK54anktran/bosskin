---
title: Bảng lương
group: Kế toán
who: Kế toán, quản trị
summary: Bậc lương, biến số, công thức; tạo phiếu lương theo kỳ, chỉnh tay, duyệt, đánh dấu đã trả, xuất phiếu lương.
---

Mở **Bảng lương**. Bốn tab: **Bảng lương**, **Bậc lương**, **Biến số**, **Công thức lương**. Thiết lập một lần ở ba tab sau, rồi hằng tháng
chỉ cần tạo – kiểm tra – duyệt – trả ở tab đầu.

## Bậc lương

Mỗi bậc là một nhóm cách trả lương: **theo ngày**, **theo giờ** hoặc **theo tháng**, kèm đơn giá (bậc theo tháng: nhập lương cả tháng; đơn giá ngày = lương tháng / số ngày công chuẩn, nghỉ không lương hay vào giữa tháng được trừ theo công chuẩn trong công thức, vd. `ROUND(MIN(BASE_RATE, BASE_RATE / STANDARD_WORK_DAYS * (PRESENT_DAYS + PAID_LEAVE_DAYS)))`). Nhân viên gắn với một bậc (ở hồ sơ). Bậc đang có nhân viên dùng (hiện tại hoặc trong quá trình công tác) không xoá được: đổi bậc cho nhân viên trước.

![Bậc lương](img:salary-grades)

**Phiếu báo thiếu phút theo giờ?** Công duyệt từ trước khi hệ thống lưu giờ theo từng khung cần được bù một lần. Admin chạy **Bù ô giờ** cho công đã duyệt (khoảng ngày cần tính), rồi mở phiếu lương nháp bấm **Tính lại theo công thức**.

**Hệ số OT (150 %, 200 %…) do công ty tự đặt:** hệ thống không có hệ số OT sẵn — `<TÊN>_OT` chỉ là số giờ, `BAND_OT_PAY` = giờ OT × đơn giá khung (100 %). Tạo biến Global (ví dụ `HE_SO_OT` = `1.5`) ở tab **Biến số** rồi nhân trong công thức, ví dụ `TIME_17_24_OT * TIME_17_24_RATE * HE_SO_OT`. Giờ nằm ngoài mọi khung vẫn là giờ thường (`DAY_HOURS` / `NIGHT_HOURS`), không dồn sang khung nào; cần tách thì trừ trong công thức.

**Khung giờ tính lương** (chỉ bậc lương *Theo giờ*): trong hộp sửa bậc lương bật **Tính lương theo khung giờ** rồi bấm **Thêm khung**, mỗi khung gồm mã khung (tên biến trong công thức), từ giờ, đến giờ (tròn giờ, đến giờ nhỏ hơn hoặc bằng từ giờ nghĩa là qua nửa đêm), đơn giá một giờ và — khi công ty bật tăng ca — **Đơn giá OT** (để trống = lấy đơn giá thường). Giờ làm nằm ngoài mọi khung của bậc được tính theo đơn giá cơ bản (biến `BAND_OUTSIDE_HOURS`, `BAND_OUTSIDE_OT_HOURS`; giờ OT ngoài khung dùng **Đơn giá OT cơ bản**, biến `BASE_OT_RATE`, để trống = đơn giá cơ bản). Mỗi bậc có bộ khung riêng; cùng một mã ở hai bậc có thể có giờ và giá khác nhau. Nút **Nhân bản** ở dòng bậc lương tạo bậc mới từ bậc cũ (kèm khung giờ, không kèm công thức).

## Biến số

Biến tự định nghĩa (thưởng chuyên cần, hệ số…) dùng trong công thức. Ngoài ra có sẵn **biến hệ thống** do BossKin tính từ dữ liệu:

| Biến | Ý nghĩa |
|---|---|
| `STANDARD_WORK_DAYS`, `PRESENT_DAYS` | Công chuẩn của kỳ, ngày công thực tế |
| `PAID_LEAVE_DAYS`, `UNPAID_LEAVE_DAYS`, `LATE_IN_DAYS` | Ngày nghỉ có / không lương, số ngày đi muộn |
| `DAY_HOURS`, `NIGHT_HOURS`, `DAY_OT`, `NIGHT_OT`, `TOTAL_OT_HOURS` | Giờ ca ngày / đêm, giờ tăng ca |
| `CONTRACT_SALARY`, `ALLOWANCE_<mã>` | Lương và phụ cấp theo hợp đồng / phụ lục hiệu lực trong kỳ |
| `INSURANCE_BASE`, `SOCIAL_INS`, `HEALTH_INS`, `UNEMPLOYMENT_INS`, `TOTAL_INSURANCE` | Lương đóng BH (đã áp sàn / trần) và từng khoản BH người lao động đóng |
| `TOTAL_INCOME`, `TOTAL_ALLOWANCE` | Tổng các dòng ở mục **Thu nhập** / **Trợ cấp** của công thức lương (kể cả khoản thêm nhanh trên phiếu) — ghi vào công thức GROSS, ví dụ `… + TOTAL_INCOME + TOTAL_ALLOWANCE` |
| `TOTAL_DEDUCTION_ITEMS` | Tổng các dòng ở mục **Khoản khấu trừ** (kể cả khoản thêm nhanh) — chỉ dùng trong công thức NET, ví dụ `GROSS - TOTAL_INSURANCE - PIT - TOTAL_DEDUCTION_ITEMS` |
| `PIT` | Thuế TNCN tính theo biểu hiện hành |
| `BONUS`, `ALLOWANCE_MANUAL`, `OTHER_DEDUCTIONS` | Thưởng, phụ cấp, khấu trừ khác nhập tay ở phiếu lương nháp |

Tên biến Global không được trùng biến hệ thống ở trên; riêng `SOCIAL_INS`, `HEALTH_INS`, `UNEMPLOYMENT_INS`, `TOTAL_INSURANCE`, `PIT` công ty được tự định nghĩa lại bằng biến Global cùng tên.
| `PERSONAL_DEDUCTION`, `DEPENDENTS`, `FAMILY_DEDUCTION` | Giảm trừ bản thân, số người phụ thuộc, tổng giảm trừ gia cảnh |
| `HOLIDAY_DAYS`, `HOLIDAY_OT_HOURS` | Ngày lễ hưởng lương, giờ làm ngày lễ |
| `<TÊN>`, `<TÊN>_OT`, `<TÊN>_RATE`, `BAND_PAY`, `BAND_OT_PAY`, `BAND_OUTSIDE_HOURS`, `BAND_OUTSIDE_OT_HOURS` | Khung giờ khai ở bậc lương theo giờ: mỗi khung có giờ thường, giờ tăng ca, đơn giá của bậc; `BAND_PAY` = tổng giờ × đơn giá các khung, `BAND_OT_PAY` = tổng giờ OT × đơn giá (chưa nhân hệ số OT); `BAND_OUTSIDE_*` = giờ nằm ngoài mọi khung của bậc |

![Biến số](img:salary-variables)

## Công thức lương

Mỗi bậc lương có công thức **GROSS** (tổng lương) và **NET** (thực nhận), hiệu lực từ một ngày. Viết bằng biến, phép tính, `IF(...)`,
`ROUND(...)`, `PIT_VN(thu nhập tính thuế)`. Ví dụ:

```
GROSS:  CONTRACT_SALARY * PRESENT_DAYS / STANDARD_WORK_DAYS + CONTRACT_ALLOWANCE + BONUS
NET:    GROSS - TOTAL_INSURANCE - PIT
```

![Công thức lương](img:salary-formulas)

> **Lưu ý:** Mức giảm trừ gia cảnh, biểu thuế và trần bảo hiểm do quản trị hệ thống cập nhật theo luật (theo ngày hiệu lực); kỳ lương dùng
> chính sách hiệu lực ở **ngày cuối kỳ**. Đừng viết cứng các con số này vào công thức.

**Thông tin đầu phiếu:** trong hộp soạn công thức có nhóm *Thông tin đầu phiếu lương* (cạnh *Thu nhập*, *Trợ cấp*, *Khoản khấu trừ*): mỗi dòng gồm
tên hiển thị + biểu thức (ví dụ `PRESENT_DAYS`, `TIME_7_17`). Các dòng này chỉ **hiện ở đầu phiếu**, không cộng vào lương và không dùng làm biến.
Để trống thì phiếu giữ 5 dòng mặc định (ngày công, giờ ca ngày / đêm, OT ngày / đêm). Phiếu đã tạo giữ nguyên, bấm *Tính lại theo công thức* để áp dụng. Công thức sửa riêng trên từng phiếu nháp cũng có nhóm này.

## Tạo bảng lương tháng

![Video: tạo phiếu lương, xem chi tiết, duyệt và thanh toán](video:v-bang-luong-tao-phieu)

1. Đảm bảo công của kỳ đã **duyệt** và (nên) **khoá kỳ công**.
2. Tab **Bảng lương** → **Tạo phiếu lương**.
3. Chọn **Theo tháng** (Tháng / Năm) hoặc **Theo khoảng ngày** (*Từ ngày* – *Đến ngày*, tối đa 93 ngày); tìm và thêm từng nhân viên → **Tạo**.

> **Theo khoảng ngày:** phiếu chỉ tính công đã duyệt trong khoảng đó; công chuẩn tính theo lịch làm việc của khoảng; không được chồng ngày với phiếu khác của cùng nhân viên (kể cả phiếu theo tháng). Thuế / bảo hiểm vẫn tính theo cách của tháng chứa ngày cuối — công thức lương quyết định có dùng hay không.

![Tạo phiếu lương](img:payroll-generate)

Công thức lỗi với ai thì hệ thống báo rõ tên người và biến gây lỗi.

## Kiểm tra, chỉnh, duyệt, trả

Danh sách phiếu theo tháng hiện lương cơ bản, tổng lương gộp, thực nhận, ngày công và trạng thái **Nháp → Đã duyệt → Đã thanh toán**.

![Bảng lương tháng 9](img:payroll-list)

- **Bấm vào phiếu** để xem chi tiết đầy đủ từng khoản. Phiếu nháp có thể nhập thưởng / khoản trừ tay rồi **tính lại**.
- **Ba chấm dọc** ở góc trên bên phải phiếu nháp: **Thêm nhanh khoản**, **Chỉnh sửa**, **Tính lại theo công thức**, **Xóa**. Dưới phiếu chỉ còn nút **Duyệt**.
- **Thêm nhanh khoản:** chọn mục (Thu nhập / Trợ cấp / Khấu trừ), nhập tên biến, tên hiển thị và số tiền — khoản chỉ áp cho **phiếu đó** (không đổi công thức, không đổi phiếu khác), được giữ khi tính lại và cộng vào biến tổng tương ứng. Công thức dùng biến tổng thế nào do bạn quyết định; không đưa biến tổng vào công thức thì khoản chỉ hiện trên phiếu. Chỉ thêm / bỏ được khi phiếu còn **Nháp**.
- Chọn nhiều phiếu (ô vuông bên phải) để **duyệt** hoặc **đánh dấu đã trả** hàng loạt.
- **Xuất phiếu lương** ra Excel (có cột BH công ty đóng và tổng chi phí).
- **Tải PDF** ở hộp chi tiết phiếu: tải phiếu lương của người đó dạng PDF (chỉ hiện khi công ty bật tính năng Tải PDF).

> **Quan trọng:** Không ai tự duyệt, sửa hay trả phiếu lương của chính mình — người khác phải làm. Nhân viên chỉ thấy phiếu từ khi đã duyệt.
