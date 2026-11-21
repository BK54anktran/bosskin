> **Cập nhật 20/11/2026 (V95–V97): thiết kế dưới đây đã được thay.** Khung giờ không còn là danh mục chung của công ty và không còn công tắc / tính năng `TIME_BAND`.
> Lúc duyệt công hệ thống luôn lưu phút theo từng ô 1 giờ (`attendances.snap_hour_minutes`); bậc lương **theo giờ** tự khai khung của mình
> (`salary_grade_bands`: mã khung, từ giờ, đến giờ tròn giờ, đơn giá / giờ) ngay trong hộp Bậc lương; giờ nằm ngoài mọi khung của bậc tính theo
> giá cơ bản (`BAND_OUTSIDE_HOURS`, `BAND_OUTSIDE_OT_HOURS`). Bảng `time_bands`, `salary_grade_band_rates`, cột `snap_band_hours`,
> `companies.time_band_enabled` đã gỡ khỏi CSDL ở V100 (21/11/2026); các mô tả `time_bands` / `snap_band_hours` bên dưới là thiết kế lịch sử. Công duyệt cũ: `POST /attendances/backfill-hour-minutes`.

# Khung giờ tính công & đơn giá theo khung ở bậc lương (V38, 20/10/2026)

Yêu cầu của chủ dự án: hiện giờ làm chỉ chia "ngày" và "đêm" (một khung `day_start_time`–`day_end_time` cho cả công ty). Cần lưu chi tiết tới từng
khung giờ trong ngày để tính công kiểu 7–17h là 30k, 17–22h là 50k, 22–05h là 90k. Số khung **tuỳ ý** (không cố định 3), mỗi khung có tên biến do công ty đặt,
đơn giá nhập ở **Bậc lương**.

## Quyết định (chủ dự án chốt)
| Vấn đề | Chọn |
|---|---|
| Khung theo ca hay theo ngày | **Theo giờ trong ngày** (không gắn ca); giờ làm tính vào ngày công bắt đầu ca |
| Quan hệ với ngày / đêm cũ | Cài đặt **riêng**, tách khỏi ngày / đêm; công ty phải **bật** (`companies.time_band_enabled`, mặc định tắt) |
| Dữ liệu cũ | Công đã duyệt trước khi bật **không có** giờ theo khung → biến khung = 0 (không sửa hàng loạt; duyệt lại thì có) |
| Tăng ca | Vẫn là khoản riêng nhưng khi bật thì giờ OT **cũng chia theo khung** (`<MÃ>_OT`) |
| Ai bật / cấu hình | System admin cấp tính năng `TIME_BAND`; chỉ **Admin công ty** (quyền `TIME_BAND_MANAGE`, chỉ cấp cho vai trò Admin) bật công tắc và khai báo khung |
| Đơn giá | Ở **Bậc lương** (`salary_grade_band_rates`), quyền sửa bậc lương hiện có |

## Dữ liệu
- `time_bands(company_id, code, name, start_time, end_time, sort_order, active)`: `code` = **tên biến** công thức (`[A-Z][A-Z0-9_]{0,29}`, không đổi sau khi tạo, unique theo công ty).
  `end_time ≤ start_time` = khung qua nửa đêm. **Không xoá**, chỉ ngừng dùng (`active = 0`) để công đã duyệt và công thức cũ vẫn hợp lệ.
- `attendances.snap_band_hours` (text JSON `{"CODE":{"m":phút thường,"ot":phút tăng ca}}`, phút nguyên để cộng cả kỳ không lệch số lẻ), ghi lúc **duyệt công**
  cùng các `snap_*` cũ. NULL = không có (tính năng tắt lúc duyệt / công cũ). Xoá / làm lại snapshot ở các chỗ bỏ duyệt không cần dọn riêng: dòng chưa duyệt không được lương đọc,
  và duyệt lại luôn ghi đè.
- `salary_grade_band_rates(salary_grade_id, time_band_id, rate)`: đơn giá mỗi giờ.

## Cách chia giờ (`TimeBandSplitter`, `AttendanceCalculationService.applyBandSnapshot`)
Giờ thường và giờ tăng ca là hai nhóm; mỗi nhóm có TỔNG phút cuối cùng (sau làm tròn, giới hạn ca linh hoạt / không ca, sửa tay, đơn làm thêm) và các **khoảng giờ thật**
(`AttendanceCalculator.Result.regularIntervals/outsideIntervals`) làm tỉ trọng. Phút mỗi khung = tổng nhóm × (phần chồng giữa khoảng giờ và khung) / (độ dài TOÀN BỘ khoảng giờ), làm tròn theo phần dư lớn nhất.
**Giờ nằm ngoài mọi khung vẫn là giờ thường (`DAY_HOURS` / `NIGHT_HOURS`) nhưng không dồn sang khung nào** (ví dụ ca 05–13 với khung 07–17: `TIME_7_17` = 6 giờ, 2 giờ 05–07 chỉ nằm trong giờ thường);
công ty muốn tách thì trừ trong công thức (vd. `DAY_HOURS + NIGHT_HOURS - TIME_7_17 - TIME_17_24 - …`). Khung phủ kín trong ca thì tổng phút các khung vẫn đúng bằng tổng nhóm.
- Nhóm thường: khoảng giờ trong ca (không có ca: toàn bộ giờ làm), trừ phần OT chuyển từ giờ thường.
- Nhóm OT: phần có mặt **ngoài ca** (theo thứ tự thời gian) trước; phần OT "chuyển từ giờ thường" lấy từ **cuối** giờ trong ca.
- Nhóm có tổng nhưng không có khoảng giờ (đơn làm thêm bổ sung, sửa tay giờ OT): chia theo phần chồng của khung với giờ trong ca; vẫn không có thì không tính vào khung nào.
- Giờ sửa tay có giờ vào / ra dùng khoảng giờ theo giờ sửa (giờ nghỉ đặt giữa khoảng làm — chỉ xấp xỉ). Khoảng không thuộc khung nào (khung hở) = không tính vào khung.
- Khung không được chồng nhau (kể cả qua nửa đêm), không dài 0 phút. Sửa khung sau khi đã duyệt công **không** làm đổi công đã duyệt (snapshot); muốn áp khung mới thì bỏ duyệt rồi duyệt lại.

## Đơn tăng ca theo khoảng giờ (V49)
- Đơn **OT** nhập "từ giờ – đến giờ" (`attendance_requests.requested_overtime_from/_to`, đến ≤ từ = qua nửa đêm; `requested_overtime_minutes` = độ dài khoảng, scope + period để trống). Đơn cũ (số phút + phạm vi + ngày / đêm) vẫn nhận và tính như trước (V48 đã thêm rồi bỏ cột chọn khung, thay bằng V49).
  Lỗi: `error.attendance.ot_range_required` (thiếu một đầu), `error.attendance.ot_range_invalid` (từ = đến).
- Lúc duyệt công (`AttendanceCalculationService.rangeOvertime`): mỗi khoảng OT được đặt lên trục giờ tuyệt đối (hôm nay hoặc hôm sau — bên chồng nhiều hơn với giờ có mặt, cho ca qua đêm) rồi lấy phần TRÙNG giờ có mặt, tách **trong ca**
  (chuyển từ giờ thường sang OT) và **ngoài ca** (cộng thêm); mỗi phút chỉ tính cho một đơn. Ngày / đêm theo khung ban ngày của công ty khi bật chế độ ngày / đêm (tắt thì tất cả là ngày).
- Khung giờ tính công: phút OT của các đơn theo khoảng giờ chia theo khung đúng từng phút của khoảng (`TimeBandSplitter.distribute`); phần OT còn lại (đơn cũ, giờ ngoài đơn) chia theo giờ có mặt như trước.
- Hệ số OT (150 % / 200 % / 300 %) **không** do hệ thống tạo: công ty tự đặt biến Global và nhân trong công thức (`TIME_17_24_OT * TIME_17_24_RATE * HE_SO_OT`).
- Giờ nằm ngoài mọi khung vẫn là giờ thường nhưng không dồn sang khung nào (xem "Cách chia giờ").

## Lương
`PayrollService.putBandVars`: mỗi khung (kể cả ngừng dùng) có `<MÃ>` (giờ thường), `<MÃ>_OT` (giờ OT), `<MÃ>_RATE` (đơn giá của bậc lương hiệu lực cuối kỳ); `BAND_PAY` = Σ giờ × đơn giá,
`BAND_OT_PAY` = Σ giờ OT × đơn giá (chưa nhân hệ số OT). Tính năng tắt → mọi biến = 0 (công thức cũ không vỡ). Bậc lương đã có đơn giá theo khung mà thiếu giá của khung nhân viên có giờ →
`error.payroll.band_rate_missing|<NV>|<mã>`. Tên khung không được trùng từ khoá, biến hệ thống, biến công ty, `ALLOWANCE_*`, khung khác và hai tên dẫn xuất; tạo biến công ty trùng tên khung bị chặn.

## API & giao diện
- `GET/POST /api/v1/time-bands`, `PUT /{id}` (xem: PAYROLL_VIEW hoặc TIME_BAND_MANAGE; sửa: TIME_BAND_MANAGE), `GET/PUT /api/v1/salary-grades/{id}/band-rates` (xem PAYROLL_VIEW, sửa PAYROLL_CREATE).
  Công tắc công ty ở `PUT /company-settings` (`timeBand`, cần TIME_BAND_MANAGE). Tắt → 403 `error.time_band.disabled`. Nhật ký `TIME_BAND_CREATE|UPDATE|RATES`.
- FE: Cài đặt → Chung có thẻ "Khung giờ tính công" (`company_settings/time_band_section.dart`); hộp Bậc lương có mục "Đơn giá theo khung giờ" khi công ty bật (`CompanyFeatureService.timeBand`).
  Biến theo khung hiện ở tab Biến số (`/formula-variables/all`).

## Tính lại cho công đã duyệt trước khi có khung
Công duyệt TRƯỚC khi khai báo / sửa khung không có `snap_band_hours` → biến khung = 0 → phiếu lương ra 0 (đúng quyết định "dữ liệu cũ bỏ qua", nhưng gây bất ngờ).
`POST /api/v1/attendances/recalculate-bands {from, to, departmentId?}` (ATTENDANCE_APPROVE + TIME_BAND_MANAGE, ≤ 93 ngày, bỏ qua kỳ khoá và công của chính mình) duyệt lại từng dòng công đã duyệt
để ghi giờ theo khung; sau đó vào phiếu lương nháp bấm "Tính lại theo công thức". FE: nút "Tính lại giờ theo khung cho công đã duyệt" ở thẻ Khung giờ (Cài đặt → Chung). Nhật ký `ATTENDANCE_RECALC_BANDS`.

## Chưa làm (đợt sau)
Cột giờ theo khung ở bảng công / theo ngày, phiếu lương và Excel xuất; Excel nhập / xuất danh mục khung; "tính lại" hàng loạt công đã duyệt theo khung mới.
