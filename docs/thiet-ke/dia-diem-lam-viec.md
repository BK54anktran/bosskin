# Địa điểm làm việc gắn vào phân ca (V35, 20/10/2026)

Yêu cầu của chủ dự án: xếp nhân viên A, B, C đi làm ở đâu (nhà, kho, địa điểm A / B / C…); bật / tắt trong Cài đặt; phân quyền đầy đủ;
lưu tên các vị trí; báo cáo có thông tin địa điểm.

## Quyết định thiết kế (đã tự chọn mặc định hợp lý — chủ dự án có thể đổi)
| Vấn đề | Chọn | Lý do |
|---|---|---|
| Địa điểm gắn ở đâu | **Từng phân ca** (`shift_assignments.work_location_id`), không gắn theo nhân viên / phòng ban | Cùng nhân viên ngày này ở kho, ngày kia ở nhà; hai ca trong ngày có thể ở hai nơi |
| Bắt buộc chọn địa điểm? | Không (NULL = chưa gắn) | Công ty bật chức năng nhưng ca cũ / xoay ca / đăng ký lịch chưa có địa điểm |
| Địa điểm có giới hạn chấm công theo GPS? | **Có, khi địa điểm có toạ độ** (V36: `radius_meters`, mặc định 100 m): ca gắn địa điểm đó thì chấm vào / ra phải trong vòng tròn, **thay** vị trí nhân viên / phòng ban / công ty cho ca đó và áp cả khi công ty không bật "kiểm tra vị trí". Không có toạ độ = ca đó chấm ở đâu cũng được (31/10/2026: không rơi về vị trí phòng ban / công ty dù công ty bật "kiểm tra vị trí"; trước đó rơi về quy tắc cũ) | Yêu cầu chủ dự án 20/10: "vòng xanh theo vị trí ca, cho phép check-in / out" |
| Xoá địa điểm đã dùng | Chặn (`error.work_location.in_use`), chỉ **ngừng dùng** (`active = 0`) | Báo cáo cũ luôn có tên; không cần snapshot tên vào phân ca |
| Hai lớp bật / tắt | Hai tính năng ĐỘC LẬP (system admin, V84): `WORK_LOCATION` (quản lý địa điểm) và `SHIFT_LOCATION` (gắn vào ca) **và** hai công tắc công ty ở Cài đặt (`work_locations_enabled`, `shift_location_enabled`, mặc định tắt; V82). Tắt danh mục mà bật gắn vào ca → nhập địa điểm trực tiếp tại ca (V83) | Cùng cách với Đăng ký lịch (V23) |
| Đổi ca / nhường ca | Địa điểm **đi theo ca** (người nhận làm ở địa điểm của ca) | Đổi ca là đổi cả nơi làm; đơn giản, không thêm bước |
| Xoay ca, duyệt đăng ký lịch | Sinh ca **không** kèm địa điểm; gán sau (hàng loạt / xếp nhanh) | Mẫu xoay ca chưa có khái niệm địa điểm; mở rộng sau nếu cần |

## Dữ liệu
- `work_locations` (company_id, `code` duy nhất theo công ty qua cột sinh `code_key` — không phân biệt hoa thường, `name`, `type` OFFICE | WAREHOUSE | SITE | HOME | OTHER,
  `address`, `latitude` / `longitude` (cả hai hoặc không), `radius_meters` (V36, 10–5000, mặc định 100), `color` #RRGGBB, `note`, `active`, xoá mềm `deleted`).
- `shift_assignments.work_location_id` → `work_locations` (ON DELETE SET NULL; thực tế không hard-delete).
- `companies.shift_location_enabled`.

## Chấm công theo địa điểm của ca (V36)
- `GET /attendances/self/today` trả thêm `workLocation` {tên, mã, địa chỉ, toạ độ, bán kính, `geofenced`} của ca đang xét (ca đang chấm vào / ra, không thì ca đang hiển thị) và `shifts[].workLocationName/Code/Address`;
  `geofenced` = địa điểm có toạ độ → `allowedLocations` là đúng một vòng tròn `source = "workLocation"` (FE vẽ vòng xanh / đỏ như vị trí công ty, nút Check-in / out chỉ bấm được khi trong vòng).
- Mở Google Maps (20/10): dòng địa điểm ở thẻ ca Check-in và danh sách Địa điểm bấm được → `https://www.google.com/maps/search/?api=1&query=<lat>,<lng>` (không có toạ độ thì tìm theo địa chỉ); `ShiftInfo` trả thêm `workLocationLatitude/Longitude`; FE `widgets/open_maps_link.dart` + `openGoogleMaps` (`url_launcher`).
- `POST /attendances/self/check-in|check-out`: kiểm theo `ShiftTarget.shiftAssignment` — thiếu toạ độ → `error.attendance.location_required`, ngoài vòng → `error.attendance.out_of_work_location|<tên>`; độ chính xác GPS (150 m) và toạ độ giả lập kiểm như khi bật kiểm tra vị trí.
- Chấm công hộ (quản lý) và chấm không ca không bị ảnh hưởng. Nhiều ca trong ngày: mỗi ca theo địa điểm của chính ca đó.

## Quyền (module SHIFT)
| Mã | Việc | Cần |
|---|---|---|
| `WORK_LOCATION_VIEW` | Xem danh mục, menu Địa điểm làm việc, báo cáo địa điểm | `SHIFT_VIEW` |
| `WORK_LOCATION_MANAGE` | Tạo / sửa / ngừng dùng / xoá địa điểm | `WORK_LOCATION_VIEW` |
| `WORK_LOCATION_ASSIGN` | Gắn / đổi địa điểm khi xếp ca (đơn lẻ, xếp nhanh, hàng loạt, Excel) | `WORK_LOCATION_VIEW` + `SHIFT_MANAGE` (kiểm ở controller) + phạm vi phòng ban của `SHIFT_VIEW` |
Admin của công ty có sẵn đủ ba quyền (migration + công ty mới). Mọi người xem được ca của mình thì thấy tên địa điểm của ca đó (nằm trong dữ liệu ca) mà không cần `WORK_LOCATION_VIEW`.

## API
`/api/v1/work-locations` (GET `?includeInactive`, POST, PUT `/{id}`, DELETE `/{id}`); `PATCH /api/v1/shifts/assignments/{id}/location`;
`POST /api/v1/shifts/assignments/location` (nhân viên × khoảng ngày × bỏ qua thứ → số ca đổi); `POST /shifts/assignments` và `/assignments/bulk` nhận `workLocationId`
(bulk: trống = giữ địa điểm đang có khi đổi ca); `GET /api/v1/reports/work-locations?from&to&deptId&locationId`.
Tắt chức năng → 403 `error.work_location.disabled`; tính năng tắt → 403 `error.company.feature_disabled` (bảng `FeatureRoutes`).

## Giao diện
Ca làm: tab **Địa điểm** (danh mục, tìm, tạo / sửa / xoá, hiện cả ngừng dùng), ô **Địa điểm** trong hộp chọn ca + nút **Chỉ đổi địa điểm**, ô địa điểm ở bảng **Xếp nhanh**,
nút **Gán địa điểm hàng loạt**, mã địa điểm trên thanh ca. Bảng công / chấm công theo ngày: ghim + tên địa điểm ở tooltip. Cài đặt công ty → Chung: công tắc. Báo cáo: **Phân ca theo địa điểm**.

## Excel
Sheet `work_location` (nhập trước phân ca, `@Order(35)`); phân công ca (dạng dòng) thêm cột Mã địa điểm (nhập được) + Tên địa điểm (chỉ đọc): trống = giữ nguyên, `-` = bỏ,
mã khác = gắn (cần chức năng bật + `WORK_LOCATION_ASSIGN` khi giá trị đổi). Ca không đổi → sửa ghi chú / địa điểm tại chỗ, không xoá / tạo lại (giữ liên kết dòng công; cũng sửa luôn
lỗi nhập lại nguyên file phân ca vốn bị coi là đổi). Phân công dạng bảng ngang không mang địa điểm (ô giữ phân ca đang có nên địa điểm không mất; ca tạo mới chưa có địa điểm).

## Chưa làm (mở rộng sau)
Xoay ca / đăng ký lịch kèm địa điểm; địa điểm trong thông báo nhắc ca; báo cáo theo ngày dạng lưới người × ngày;
lọc lưới phân ca theo địa điểm; ảnh chụp trang trợ giúp cho tab Địa điểm (cần môi trường thử có dữ liệu, `help/tools/capture.py`).
