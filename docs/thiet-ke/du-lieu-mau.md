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
Khung core + V75 + API; hrm: 3 phòng ban, 2 chức vụ, 2 bậc lương, 3 ca, 2 loại phép (danh mục) + 8 nhân viên + phân ca từ đầu tháng trước → 7 ngày tới (ngày làm việc) + công thô cho các ca đã qua (vào muộn / sớm vài phút, vài ngày vắng; ghi như nhân viên tự chấm) — công cũ hơn 7 ngày (từ đầu tháng trước) được duyệt bằng ĐÚNG hàm `AttendanceController.approveBulk` (không viết lại cách tính), 7 ngày gần nhất để chờ duyệt + 8 hợp đồng có phụ cấp (1 sắp hết hạn sau 20 ngày, 1 thử việc dạng nháp) + 3 người phụ thuộc + công thức lương cho 2 bậc mẫu + 8 phiếu lương NHÁP của tháng trước (qua `PayrollService.generatePayroll`, gross ~7,8–8,6 triệu) + số dư phép 12 ngày/người (`LeaveService.createManualGrant`) + 4 đơn nghỉ (1 đã duyệt có dòng sổ trừ phép, 2 chờ duyệt, 1 bị từ chối; qua `createRequest` / `approveRequest` / `rejectRequest`). Thử trên MySQL + backend thật: sinh → xem trước → xoá → công ty chỉ còn dữ liệu của khách; khách thêm nhân viên vào phòng mẫu → phòng được giữ (`in_use`); thêm lại sau khi xoá dùng lại mục đã có. Test tích hợp `DemoDataTest` (chạy ở CI).

## Đã làm thêm (giai đoạn 3–4 phần backend, `dev`)
- **Tạo công ty**: `CreateCompanyRequest.sampleData` (true → sinh nền SAU khi giao dịch tạo công ty commit, lỗi không làm hỏng việc tạo công ty); đăng ký dùng thử (`TrialSignupService`) luôn đặt true. System admin: `GET|POST|DELETE /admin/companies/{id}/demo-data` (+ `/clear-preview`).
- **`HrmDemoExtrasProvider`** (chạy sau phần nền): công ty MỚI được bật công tắc KPI / lương sản phẩm / khung giờ / địa điểm / quy trình (nếu tính năng được cấp) để thấy đủ màn; công ty đã có giữ nguyên công tắc, phần nào công tắc tắt thì bỏ qua + báo `feature_off`. Sinh: 2 địa điểm (gắn vào 30 ca sắp tới), 2 khung giờ (không gắn đơn giá), bộ KPI kinh doanh (3 người, mục tiêu + 18 bản ghi tháng trước / tháng này), 2 sản phẩm + đơn giá + sản lượng (nhân viên bậc "Lương sản phẩm"; cũ hơn 7 ngày duyệt sẵn), 1 mẫu đơn quy trình, 1 máy chấm công TẮT. Quản lý trực tiếp cho sơ đồ tổ chức.
- **`DemoSeedContext.markChildren`**: ngay sau khi tạo dòng danh mục có dòng con do dịch vụ tạo kèm (phiên bản bộ KPI, đơn giá sản phẩm) đánh dấu các dòng con `DERIVED`; khi xoá, danh mục chỉ bị giữ lại nếu có dòng KHÁC (của khách) tham chiếu, dòng DERIVED xoá trước.
- Thử trên MySQL + backend thật: tạo công ty với `sampleData:true` → trong vài chục giây có đủ mọi mục trên, `skipped` rỗng; xoá → không còn dòng nào của công ty trong các bảng đó, `kept` rỗng, công tắc đã bật vẫn giữ.

## Sửa sau rà soát advisor (08/11/2026)
- Chỉ duyệt công / sản lượng của NHÂN VIÊN MẪU (`approveBulk` nhận thêm `employeeIds`); địa điểm chỉ gắn vào ca của nhân viên mẫu — công ty đã có dữ liệu bấm "Thêm" không bị duyệt nhầm hay gắn nhầm dữ liệu thật.
- `ForeignKeyGraph`: khoá ngoại `ON DELETE SET NULL` và khoá trỏ về chính bảng (quản lý trực tiếp, quản lý phòng ban, quản lý trong lịch sử công tác) được GỠ liên kết (đặt NULL), không xoá dòng con của khách; thứ tự xoá tính lại theo đường dài nhất trong đồ thị.
- Tài khoản mẫu đánh dấu `OWNER` từng dòng (bỏ `extraRoots`); danh mục còn được dùng qua cột số không có khoá ngoại (phạm vi phòng ban của vai trò / tài khoản, ca trong mẫu xoay ca) thì được giữ (`DemoDataProvider.inUse`).
- Lượt chạy: nhận bằng giao dịch riêng, thêm trạng thái `CLEARING` (xoá cũng giữ lượt, không chạy chồng với thêm), lượt treo > 30 phút coi là hỏng, khởi động lại thì lượt dở dang đánh dấu `FAILED` (`error.demo.interrupted`); công ty không tồn tại / đã bị dọn theo thời hạn lưu → 404.
- Ghi nhật ký `DEMO_DATA_SEED` / `DEMO_DATA_CLEAR` (nhãn ở màn Nhật ký). Đơn nghỉ mẫu thử lùi ngày khi gặp ngày lễ; `DemoDataTest` không còn đòi `skipped` rỗng.
- Còn lại (đã biết): việc nền nhắc hợp đồng sắp hết hạn có thể gửi thông báo cho quản trị về hợp đồng mẫu `M_HD-002`; nhật ký `EMPLOYEE_*` / `CONTRACT_*` của dòng mẫu vẫn còn sau khi xoá; bộ đếm mã nhân viên được khôi phục sau khi sinh (chạy cùng lúc với người tạo nhân viên thật có thể để lại khoảng trống số).

## Chưa làm
- Ghi chú: việc sinh công gọi hàm duyệt hàng loạt của controller chấm công (chưa tách thành service dùng chung — tách khi có chỗ khác cần).
- Giai đoạn 2 còn: quá trình công tác nhiều mốc (hiện chỉ mốc vào làm + mốc bậc lương), quản lý trực tiếp, lịch làm việc, ngày lễ, phiếu lương đã duyệt / đã trả.
- Giao diện (thẻ "Dữ liệu mẫu" ở Cài đặt công ty, hộp xác nhận xoá, ô tích ở hộp tạo công ty `/admin`, Thêm / Xoá ở thẻ công ty).
- Tài liệu nhân sự (cần tệp), đơn quy trình do nhân viên gửi, đơn đổi ca (nhân viên mẫu không đăng nhập).
- Chưa tắt thông báo / nhật ký từng dòng trong lúc sinh (các phần hiện có không gửi thông báo); thêm cờ `DemoRunContext` khi tới phần có thông báo.
- Việc nền (nhắc hợp đồng, cộng phép) chưa bỏ qua nhân viên mẫu.
