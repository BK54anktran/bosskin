# MCP cho system admin (V109)

Máy chủ MCP nằm ngay trong backend (`POST /mcp`, Streamable HTTP / JSON-RPC 2.0) để Claude hoặc công cụ MCP khác xem và thao tác dữ liệu của một công ty (cửa hàng) thay system admin.

## Khoá MCP
- System admin tạo ở trang `/admin` → tab **Khoá MCP** (`/admin/mcp-keys`): đặt tên, hạn dùng (tuỳ chọn), **chọn công ty** và **chọn quyền** (mã quyền trong `permissions`). Khoá dạng `bkmcp_…`, hiện **một lần** khi tạo; DB chỉ giữ SHA-256 (`mcp_api_keys.key_hash`) và 12 ký tự đầu để nhận diện.
- **Sửa khoá** (`PUT /admin/mcp-keys/{id}`; giao diện bấm vào dòng khoá đang chờ duyệt): đổi tên, hạn dùng (giữ nguyên hoặc chọn lại), công ty, quyền; khoá thô không đổi và không hiện lại. Nhật ký `MCP_KEY_UPDATE`.
- Bảng: `mcp_api_keys`, `mcp_api_key_companies`, `mcp_api_key_permissions` (xem `csdl.md`).
- Bật / tắt / xoá / **sửa** khoá có hiệu lực ngay: `JwtAuthFilter` đọc lại khoá trong DB ở mỗi request (còn bật, chưa hết hạn, công ty còn trong danh sách) và lấy **quyền từ DB**, không tin quyền ghi trong token 2 phút — nên hạ quyền / đổi công ty không bị trễ.
- Khoá chạy dưới danh nghĩa system admin đã tạo nó (`owner_email`): nếu tài khoản này bị khoá thì khoá MCP cũng vô hiệu.

## Cách hoạt động
1. Client gọi `POST /mcp` với `Authorization: Bearer bkmcp_…`. Khoá sai: 401, quá nhiều lần sai từ một IP: 429.
2. Công cụ: `whoami`, `list_companies`, `list_endpoints`, `call_api`.
3. `call_api(company_id, method, path, query, body)` chỉ nhận công ty nằm trong khoá và đường dẫn `/api/v1/**` (trừ `auth`, `public`). Nó gọi lại chính REST API qua vòng lặp nội bộ bằng token 2 phút (`JwtUtil.generateMcpToken`) mang **đúng tập quyền của khoá** và `mcpKeyId`. Vì đi qua API thật nên quyền, tính năng / module công ty đang tắt, kiểm tra nghiệp vụ và nhật ký áp y như người dùng thật.
4. Token của khoá là `SysAdminImpersonateUser` ở chế độ `restricted`: **không** toàn quyền như impersonate thường, và các chốt chặn `GrantGuard` / `AccountGuard` (cấp quyền vượt mình, đổi mật khẩu người quyền cao hơn…) vẫn áp (`isFullPower`). Không có phạm vi phòng ban riêng: khoá thấy cả công ty trong phạm vi quyền đã chọn.
5. **Xác nhận hai bước cho thao tác ghi (26/11/2026):** `call_api` với POST / PUT / PATCH / DELETE lần đầu **không thực thi**, chỉ trả bản xem trước (`willCall`: công ty, phương thức, đường dẫn, query, nội dung; `current`: dữ liệu hiện tại khi sửa / xoá) cùng `confirm_token`. Chỉ khi gọi lại y hệt kèm `confirm_token` mới thực thi. Mã = hạn + HMAC-SHA256 (khoá = băm của khoá MCP) trên dấu vân tay thao tác (khoá, công ty, phương thức, đường dẫn, query, nội dung), hết hạn sau 5 phút, dùng một lần (`JobClaimService`, nhiều bản API vẫn đúng một lần). Đổi bất kỳ phần nào của yêu cầu thì mã không khớp. GET không cần xác nhận. Áp cho mọi khoá (chưa có công tắc theo khoá). Bản xem trước không đoán được kết quả nghiệp vụ của API (không chạy thử rồi hoàn tác vì có thông báo đẩy, ghi tệp, việc nền).
6. **Mọi** lượt `call_api` (cả GET, vì khoá có thể đọc lương / CCCD / ngân hàng) ghi nhật ký `MCP_CALL` (công ty, tên khoá, đường dẫn, mã trả về; chỉ ghi lúc thực thi, không ghi lúc xem trước); API đích tự ghi nhật ký riêng với người thực hiện là email system admin.

## Khoá nằm trong địa chỉ (cho ô "Thêm trình kết nối" của ứng dụng Claude)
Ô "Thêm trình kết nối tùy chỉnh" của ứng dụng Claude (claude.ai / Claude Desktop) chỉ có **OAuth** hoặc **không xác thực**, không có chỗ nhập header. Vì vậy cùng máy chủ còn nhận khoá trong đường dẫn: `POST /mcp/bkmcp_…` (cách bên website Hùng Phát đã dùng, `/api/mcp/<key>`).
- Cách thêm: ô tên đặt tuỳ ý, ô URL dán `https://<địa chỉ API>/mcp/<khoá>`, **không** chọn / nhập OAuth. Chạy đúng như đường header: cùng kiểm tra khoá, công ty, quyền, hạn, xác nhận hai bước khi ghi, nhật ký, giới hạn tần suất (khoá sai tính chung bộ đếm `mcpfail`).
- **CORS (sửa 27/11/2026):** trình kết nối của ứng dụng Claude gọi kèm `Origin: https://claude.ai`; trước đây cấu hình CORS chung chỉ cho `CORS_ALLOWED_ORIGINS` nên `/mcp` trả 403 "Invalid CORS request" ngay bước kiểm tra đầu và ô kết nối báo "không có máy chủ nào phản hồi". Nay `/mcp` và `/mcp/**` nhận mọi Origin (không cookie, `allowCredentials=false`, chỉ nhận khoá bí mật), còn `/api/v1/**` và `/admin/**` vẫn chỉ cho origin trong whitelist. Cấu hình ở `SecurityConfig.corsConfigurationSource()` — mẫu cụ thể phải đăng ký TRƯỚC `/**` (Spring lấy mẫu khớp đầu tiên). Test `McpKeyTest.cors_*`.
- `GET /mcp/<khoá>` vẫn trả 405; phản hồi `/mcp**` có `Referrer-Policy: no-referrer`; khoá không bao giờ được ghi lại trong nhật ký / thông báo lỗi của ứng dụng.
- **Rủi ro đã biết:** khoá trong địa chỉ có thể xuất hiện trong nhật ký của máy chủ trung gian (Vibe Host / Traefik) và lịch sử / cấu hình của ứng dụng Claude. Cách giảm: tạo **một khoá riêng** cho kết nối này, chỉ một công ty, quyền xem (nút "Chỉ quyền xem") và có hạn dùng; tắt hoặc xoá khoá khi không dùng. Lộ địa chỉ = lộ khoá: ai có địa chỉ là gọi được, không qua 2FA.

## Bảng dữ liệu tuỳ biến qua MCP (27/11/2026)
- Mọi API `/api/v1/custom-tables/**` dùng được qua `call_api` (và hiện trong `list_endpoints`) với đúng quyền của khoá: `CUSTOM_TABLE_VIEW` (đọc bảng / dòng), `CUSTOM_TABLE_EDIT` (thêm / sửa / xoá dòng), `CUSTOM_TABLE_MANAGE` (tạo / sửa bảng); công ty phải bật tính năng `CUSTOM_TABLE`. Không có quyền → 403 / 404 như người dùng thường.
- Tạo / sửa bảng: `POST /custom-tables`, `PUT /custom-tables/{code}` — mỗi cột có `label`, `type`, `required`, `options`, `decimals`, `showInList`, **`description`** (mô tả ngắn ≤ 200 ký tự, hiện ở biểu tượng ⓘ cạnh tên cột) và **`groupLabel`** (nhóm tiêu đề, tuỳ chọn, ≤ 60 ký tự: các cột LIỀN NHAU cùng `groupLabel` hiển thị dưới một ô tiêu đề gộp, Excel cũng có 2 tầng gộp ô). Khi sửa bảng đã có dữ liệu phải gửi lại đủ `key` của từng cột và gửi cả `groupLabel` và `description` nếu muốn giữ (khoá vắng = bị xoá).
- Đọc: `GET /custom-tables` (danh sách + cột + `groupLabel` + khoá `c1…`), `GET /custom-tables/{code}/records` (query `from`, `to`, `keyword`, `page`, `size`, `col.<khoá cột>=giá trị` để lọc theo cột).
- Ghi nhiều dòng một lần: `POST /custom-tables/{code}/records/bulk` với `{"rows":[{"values":{"c1":10,"c2":"2026-11-27"}},{"id":5,"values":{"c3":50}}]}` — `id` trống = thêm, có = sửa dòng đó (khoá cột vắng = giữ nguyên); tối đa 500 dòng, tất cả hoặc không dòng nào (lỗi trả `error.customtable.bulk_row|<số dòng>|<mã lỗi>`). Đi qua bước xem trước + xác nhận như mọi thao tác ghi, nên cả lô chỉ cần MỘT lần xác nhận.
- Excel (loại `custom_table:<mã>` của `/api/v1/excel/**`) là tệp nhị phân / multipart nên **không dùng được qua MCP** — dùng `records/bulk`. Nhân viên / phòng ban trong `values` là **id** (lấy từ `GET /custom-tables/options/employees` và `GET /departments`).
- Đã kiểm trên backend chạy thật: `list_endpoints` thấy các đường dẫn mới; `call_api` GET trả dòng; POST `records/bulk` trả bản xem trước + `confirm_token`, gọi lại kèm token tạo đúng 2 dòng. Test: `CustomTableExcelTest.bulk_json_allOrNothing`.

## Cấu hình client
Claude Code: `claude mcp add --transport http bosskin https://<địa chỉ API>/mcp --header "Authorization: Bearer bkmcp_…"`.
Hoặc `mcp.json`: `{"mcpServers":{"bosskin":{"type":"http","url":"https://<địa chỉ API>/mcp","headers":{"Authorization":"Bearer bkmcp_…"}}}}`.

## Bảo mật (audit 26/11/2026)
- Xác thực: so SHA-256 của khoá thô qua chỉ mục duy nhất; khoá 256 bit nên không dò được. Sai khoá bị đếm riêng theo IP (30 lần / 10 phút → 429), cộng hạn mức chung 600 lượt / phút / IP (`RateLimiter`, bảng dùng chung nhiều bản API).
- Nội dung yêu cầu chỉ được đọc **sau** khi xác thực và tối đa 1 MB (trước đây bị đọc cả với người chưa có khoá).
- `/mcp` không dùng cookie / phiên và không bật CORS nên CSRF / trang web lạ không gọi được; khoá nằm ở header `Authorization`.
- `call_api` chỉ gọi `127.0.0.1` + `/api/v1/**` (loại `auth`, `public`, `..`, `//`, `?`, `#`, `\`), không theo chuyển hướng; công ty luôn lấy từ token (không đổi được bằng nội dung yêu cầu).
- Quyền của khoá không vượt quyền đã chọn: `restricted` + `GrantGuard` / `AccountGuard` (không cấp quyền vượt mình, không sửa vai trò Admin mặc định / admin đầu tiên).
- Rủi ro còn lại — **do cách dùng, không vá bằng code**: (1) khoá không qua 2FA, lộ khoá = toàn quyền đã chọn tới khi hết hạn / bị tắt → ưu tiên đặt hạn, tắt khoá không dùng; (2) khoá có `USER_MANAGE` / `ROLE_MANAGE` có thể tạo tài khoản / vai trò sống lâu hơn khoá (trong giới hạn quyền của khoá) → không cấp hai quyền này trừ khi cần; (3) kết quả công cụ chứa dữ liệu do người dùng công ty nhập (tên, ghi chú) có thể chứa chỉ dẫn gài cho mô hình (prompt injection) → khoá ghi nên chỉ một công ty, dùng "chỉ quyền xem" cho khoá mặc định, bật bước duyệt thao tác ghi ở client MCP.

## Giới hạn
Chỉ phương thức POST (không có luồng SSE); không batch; kết quả quá 60.000 ký tự bị cắt (dùng phân trang); tệp nhị phân (Excel / PDF) không trả về và không tải lên được (nhập hàng loạt dùng JSON, ví dụ bảng dữ liệu tuỳ biến `records/bulk`). Test: `McpKeyTest`.
