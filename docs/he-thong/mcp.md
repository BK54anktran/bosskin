# MCP cho system admin (V109)

Máy chủ MCP nằm ngay trong backend (`POST /mcp`, Streamable HTTP / JSON-RPC 2.0) để Claude hoặc công cụ MCP khác xem và thao tác dữ liệu của một công ty (cửa hàng) thay system admin.

## Khoá MCP
- System admin tạo ở trang `/admin` → tab **Khoá MCP** (`/admin/mcp-keys`): đặt tên, hạn dùng (tuỳ chọn), **chọn công ty** và **chọn quyền** (mã quyền trong `permissions`). Khoá dạng `bkmcp_…`, hiện **một lần** khi tạo; DB chỉ giữ SHA-256 (`mcp_api_keys.key_hash`) và 12 ký tự đầu để nhận diện.
- Bảng: `mcp_api_keys`, `mcp_api_key_companies`, `mcp_api_key_permissions` (xem `csdl.md`).
- Bật / tắt / xoá khoá có hiệu lực ngay (token đang sống cũng bị từ chối, vì `JwtAuthFilter` kiểm lại khoá ở mỗi request).
- Khoá chạy dưới danh nghĩa system admin đã tạo nó (`owner_email`): nếu tài khoản này bị khoá thì khoá MCP cũng vô hiệu.

## Cách hoạt động
1. Client gọi `POST /mcp` với `Authorization: Bearer bkmcp_…`. Khoá sai: 401, quá nhiều lần sai từ một IP: 429.
2. Công cụ: `whoami`, `list_companies`, `list_endpoints`, `call_api`.
3. `call_api(company_id, method, path, query, body)` chỉ nhận công ty nằm trong khoá và đường dẫn `/api/v1/**` (trừ `auth`, `public`). Nó gọi lại chính REST API qua vòng lặp nội bộ bằng token 2 phút (`JwtUtil.generateMcpToken`) mang **đúng tập quyền của khoá** và `mcpKeyId`. Vì đi qua API thật nên quyền, tính năng / module công ty đang tắt, kiểm tra nghiệp vụ và nhật ký áp y như người dùng thật.
4. Token của khoá là `SysAdminImpersonateUser` ở chế độ `restricted`: **không** toàn quyền như impersonate thường, và các chốt chặn `GrantGuard` / `AccountGuard` (cấp quyền vượt mình, đổi mật khẩu người quyền cao hơn…) vẫn áp (`isFullPower`). Không có phạm vi phòng ban riêng: khoá thấy cả công ty trong phạm vi quyền đã chọn.
5. Thao tác ghi (POST / PUT / PATCH / DELETE) ghi thêm nhật ký `MCP_CALL` (công ty, tên khoá, đường dẫn, mã trả về); API đích tự ghi nhật ký riêng với người thực hiện là email system admin.

## Cấu hình client
Claude Code: `claude mcp add --transport http bosskin https://<địa chỉ API>/mcp --header "Authorization: Bearer bkmcp_…"`.
Hoặc `mcp.json`: `{"mcpServers":{"bosskin":{"type":"http","url":"https://<địa chỉ API>/mcp","headers":{"Authorization":"Bearer bkmcp_…"}}}}`.

## Giới hạn
Chỉ phương thức POST (không có luồng SSE); không batch; kết quả quá 60.000 ký tự bị cắt (dùng phân trang); tệp nhị phân (Excel / PDF) không trả về. Test: `McpKeyTest`.
