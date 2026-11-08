# Dữ liệu mẫu cho công ty (08/11/2026)

Mục tiêu (chủ dự án): công ty mới vào không thấy trống trơn — có sẵn dữ liệu mẫu đủ để thấy mọi màn hình; có nút **Xoá dữ liệu mẫu** và nút **Thêm dữ liệu mẫu** cho công ty đã có. Thiết kế đã qua advisor (Opus) ngày 08/11/2026.

## Quyết định
- **Đánh dấu bằng bảng**, không thêm cột `is_demo` vào ~80 bảng: `demo_data_marks (company_id, table_name, row_id, kind)` (V75). `kind = OWNER` là dòng gốc "của mẫu" (nhân viên): xoá nó thì đồ thị khoá ngoại kéo theo MỌI dòng tham chiếu nó (công, phân ca, lịch sử công tác, tài khoản…) mà không cần đánh dấu từng dòng con. `kind = CATALOG` là danh mục dùng chung (phòng ban, chức vụ, bậc lương, ca, loại phép…): khách có thể đã dùng tiếp nên chỉ xoá khi chưa ai tham chiếu và chưa bị sửa (`updated_at` sau lúc đánh dấu); không thì GIỮ và báo trong `kept`.
- **Sinh bằng service nghiệp vụ có sẵn**, không ghi thẳng repository, để dữ liệu mẫu qua đúng các kiểm tra như dữ liệu thật. Mọi ngày tính theo hôm nay của công ty (không cứng ngày).
- **Nhân viên mẫu có tài khoản BỊ KHOÁ** (`enabled=false`, mật khẩu ngẫu nhiên) vì `EmployeeService.create` luôn tạo tài khoản; mã nhân viên mẫu `<MÃ CÔNG TY>M001…` và bộ đếm mã (V19) được trả về như cũ để nhân viên thật đầu tiên vẫn là `<MÃ>00001`. Mã danh mục mẫu có tiền tố `M_`; mã đã có (khách tạo, hoặc dòng mẫu được giữ lần xoá trước) thì dùng lại, không tạo trùng, báo `exists` trong `skipped`.
- **Khung ở core, nội dung ở hrm**: `core/DemoDataProvider` (module nào có dữ liệu mẫu thì cài bean; `extraRoots` khai báo tham chiếu không có khoá ngoại, vd. `users.employee_id`), `service/demo/DemoDataService` (lượt chạy, sinh nền, xoá), `core/db/ForeignKeyGraph` (đồ thị khoá ngoại: gom id thật từng tầng, khoá ngoại trỏ về chính bảng như `manager_id` KHÔNG đi theo mà được gỡ liên kết), `controller/DemoDataController`; hrm: `demo/HrmDemoDataProvider`. Kho sau này cài một provider riêng.
- **Chống bấm hai lần**: `demo_data_runs` (mỗi công ty một dòng, nhận lượt bằng `UPDATE … WHERE status <> 'RUNNING'`). Đang chạy hoặc còn dấu → 409 `error.demo.running` / `already_present`. Chạy nền (executor 2 luồng), giao diện hỏi lại trạng thái.
- **Xoá**: dòng gốc + mọi thứ treo dưới trong MỘT giao dịch, kiểm tra khoá ngoại BẬT (lỗi thì huỷ hết, không để dòng mồ côi); danh mục xoá từng dòng một giao dịch riêng. Không dùng `CompanyPurgeService` (xoá cả công ty, tắt kiểm tra khoá ngoại). Xong thì bỏ dấu: dòng được giữ từ đó là dữ liệu của khách.

## API (`/api/v1/demo-data`, cần `COMPANY_SETTING_MANAGE`, phạm vi cả công ty)
`GET` trạng thái `{present, status NONE|RUNNING|DONE|FAILED, summary{created, skipped}}` · `POST` thêm (202, chạy nền; `Accept-Language: en` → nội dung tiếng Anh) · `GET /clear-preview` `{delete{bảng:số dòng}, kept[]}` · `DELETE` xoá `{deleted, kept}`.

## Đã làm (giai đoạn 1, nhánh `dev`)
Khung core + V75 + API; hrm: 3 phòng ban, 2 chức vụ, 2 bậc lương, 3 ca, 2 loại phép (danh mục) + 8 nhân viên + phân ca 14 ngày trước → 7 ngày tới (ngày làm việc) + công thô cho các ca đã qua (vào muộn / sớm vài phút, vài ngày vắng; ghi như nhân viên tự chấm) — công cũ hơn 7 ngày được duyệt bằng ĐÚNG hàm `AttendanceController.approveBulk` (không viết lại cách tính), 7 ngày gần nhất để chờ duyệt + số dư phép 12 ngày/người (`LeaveService.createManualGrant`) + 4 đơn nghỉ (1 đã duyệt có dòng sổ trừ phép, 2 chờ duyệt, 1 bị từ chối; qua `createRequest` / `approveRequest` / `rejectRequest`). Thử trên MySQL + backend thật: sinh → xem trước → xoá → công ty chỉ còn dữ liệu của khách; khách thêm nhân viên vào phòng mẫu → phòng được giữ (`in_use`); thêm lại sau khi xoá dùng lại mục đã có. Test tích hợp `DemoDataTest` (chạy ở CI).

## Chưa làm
- Ghi chú: việc sinh công gọi hàm duyệt hàng loạt của controller chấm công (chưa tách thành service dùng chung — tách khi có chỗ khác cần).
- Giai đoạn 2: hợp đồng, người phụ thuộc, công thức + phiếu lương, quá trình công tác nhiều mốc, quản lý trực tiếp, lịch làm việc, ngày lễ.
- Giai đoạn 3: giao diện (thẻ "Dữ liệu mẫu" ở Cài đặt công ty, hộp xác nhận xoá, ô tích ở hộp tạo công ty `/admin`, Thêm / Xoá ở thẻ công ty) — **cần chủ dự án duyệt ảnh trước**; `CreateCompanyRequest.sampleData`; tự sinh khi kích hoạt dùng thử (mặc định bật; công tắc KPI / lương sản phẩm / khung giờ / địa điểm / quy trình tự bật cho công ty MỚI để thấy đủ màn).
- Giai đoạn 4: KPI, lương sản phẩm, địa điểm, khung giờ, máy chấm công, mẫu đơn quy trình, tài liệu. Cần thêm ảnh chụp bao đóng (`DERIVED`) cho danh mục có dòng con tạo gián tiếp (bộ KPI → phiên bản, sản phẩm → đơn giá…).
- Chưa tắt thông báo / nhật ký từng dòng trong lúc sinh (các phần hiện có không gửi thông báo); thêm cờ `DemoRunContext` khi tới phần có thông báo.
- Việc nền (nhắc hợp đồng, cộng phép) chưa bỏ qua nhân viên mẫu.
