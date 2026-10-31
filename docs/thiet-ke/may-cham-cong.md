# Kết nối máy chấm công (thiết kế, 27/10/2026 — nhánh `dev`)

Trạng thái: **giai đoạn 1 đã làm xong phần backend + API trên `dev`** (nhận dữ liệu từ máy họ ZKTeco/ADMS, ghép vào công, quản lý máy, gán mã). Chưa có màn hình FE (làm sau khi chủ dự án duyệt ảnh). **Giao thức ADMS chưa kiểm chứng trên máy thật**: phần ghép công đã có test (`TimeclockAdmsTest`), phần phản hồi bắt tay / `Stamp` lấy từ bản cài mã nguồn mở.

## Mục tiêu và phạm vi
- Nhân viên không có điện thoại thông minh (xưởng, công nhân) vẫn chấm công được bằng máy vân tay / khuôn mặt; dữ liệu máy đi vào **đúng bảng công đang dùng** (`attendances`), nên duyệt công, làm tròn, tăng ca, khung giờ, lương không phải làm lại.
- Tách phần "nói chuyện với từng hãng" khỏi phần "tính công": mọi hãng quy về một **lượt quẹt chuẩn** (`timeclock_punches`); phần ghép công chỉ đọc lượt quẹt chuẩn.
- Giai đoạn 1 chỉ làm bộ chuyển đổi **ZKTeco ADMS / iClock** (máy tự đẩy dữ liệu; cũng là giao thức của Ronald Jack, eSSL, Anviz…). Hãng khác (Hikvision ISAPI, kéo qua LAN bằng chương trình trung gian, nhập file) thêm sau bằng bộ chuyển đổi mới, không đổi phần ghép công.
- **Không** làm trong giai đoạn 1: đẩy danh sách nhân viên xuống máy, ảnh chụp lúc quẹt, chương trình trung gian tại khách, Hikvision, nhập file từ máy, màn hình quản lý (xem "Chưa làm").

## Nguồn tham khảo giao thức (chưa có đặc tả chính thức của hãng — phải thử trên máy thật)
- ADMS: máy gọi `GET /iclock/cdata?SN=…&options=all&pushver=…` (bắt tay), `POST /iclock/cdata?SN=…&table=ATTLOG&Stamp=…` (lượt quẹt, mỗi dòng `PIN⇥YYYY-MM-DD HH:MM:SS⇥status⇥verify⇥…`), `GET /iclock/getrequest?SN=…` (lệnh / nhịp tim), `POST /iclock/devicecmd`, `GET /iclock/ping`, `POST /iclock/fdata`. Phản hồi nhận lượt quẹt: `OK: 1` (một số firmware cần `OK:<số dòng>`).
- Nguồn: gói `tanemrahman/zkteco-adms`, mô-đun Odoo "ADMS Push Attendance" (cộng đồng). Cần đối chiếu với tài liệu PUSH SDK của hãng và máy thật trước khi cam kết với khách.

## Mô hình dữ liệu (migration V59)
- `timeclock_devices`: `company_id`, `vendor` (`ZK_ADMS`), `serial_no` (unique toàn hệ thống — máy chỉ gửi số serial), `name`, `active`, `accept_from` (chỉ nhận lượt quẹt từ ngày này), `last_seen_at`, `last_ip`, `last_punch_at`. Không xoá mềm: máy đã có lượt quẹt chỉ tắt được (`error.timeclock.device_in_use`), máy chưa dùng xoá được.
- `timeclock_punches` (lượt quẹt thô, **không bao giờ xoá**; chỉ ghi lại để chạy lại): `company_id`, `device_id`, `code` (mã trên máy, PIN), `punched_at` (giờ địa phương công ty, `datetime(0)`), `raw` (dòng gốc ≤ 255 ký tự; hướng vào / ra và kiểu xác thực của máy nằm trong đó, **không dùng để ghép**), `employee_id` (NULL nếu chưa ánh xạ), `status` (`APPLIED` | `DUPLICATE` | `UNMAPPED` | `REJECTED`), `reason` (mã lỗi `error.timeclock.*`), `attendance_id`, `created_at` (= lúc nhận). Unique `(device_id, code, punched_at)` → máy gửi lại không tạo trùng.
- `employees.timeclock_code` (NULL = chưa có mã trên máy; unique theo công ty bằng cột sinh `timeclock_code_key`, giống các unique khác có xoá mềm). Một mã dùng chung cho mọi máy của công ty.
- Không thêm cột vào `attendances`: lượt chấm nào đến từ máy nào tra ngược qua `timeclock_punches.attendance_id` (hiện ở popup chi tiết: chưa làm).
- Quyền (nhóm `TIMECLOCK`): `TIMECLOCK_VIEW` (xem máy + lượt quẹt, theo phạm vi phòng ban của nhân viên), `TIMECLOCK_MANAGE` (thêm / sửa / tắt máy, gán mã chưa ánh xạ; cần `TIMECLOCK_VIEW`). Cấp sẵn cho Admin hiện có.
- Tính năng công ty `TIMECLOCK` (nhóm ATTENDANCE, cần `ATT_SHEET`), system admin bật / tắt ở "Sửa công ty". Tắt → API quản lý 403 `error.company.feature_disabled`, máy gửi lên thì bị từ chối như máy lạ.

## Luồng nhận dữ liệu (ADMS)
1. Admin công ty khai báo máy: số serial + tên (+ ngày bắt đầu nhận). Máy chưa khai báo / bị tắt / công ty tắt tính năng hoặc dùng thử hết hạn → **bị bỏ qua** (trả `OK` để máy không thử lại vô hạn, ghi log mức debug) — không tạo dữ liệu.
2. Máy gọi `/iclock/cdata` (không cần đăng nhập, không phải `/api/v1`): xác định máy bằng `SN`. `last_seen_at` / `last_ip` cập nhật mỗi lần gọi.
3. Mỗi dòng ATTLOG đọc được (regex mã + ngày + giờ; dòng sai bị bỏ): sắp theo giờ, lưu thô rồi **xử lý ngay**, mỗi lượt một giao dịch riêng (`REQUIRES_NEW`, `READ_COMMITTED`, khoá dòng nhân viên) — dòng lỗi không làm hỏng cả lô, hai máy đẩy cùng lúc không cùng ghi một dòng công. Lỗi hệ thống thì ném ra để máy gửi lại cả lô (lượt đã lưu được bỏ qua nhờ unique).
4. Xử lý một lượt quẹt (`TimeclockPunchService.apply`):
   - Trước ngày `accept_from` của máy → `REJECTED` / `before_accept_from`.
   - Chưa ánh xạ mã → `UNMAPPED` (hiện ở danh sách chưa gán; gán xong thì xử lý lại các lượt của mã đó).
   - Nhân viên đã nghỉ việc → `REJECTED` / `employee_inactive`; giờ quẹt quá 5 phút sau giờ máy chủ → `time_in_future`.
   - Cách một lượt đã ghi của cùng nhân viên < 120 giây → `DUPLICATE` (quẹt lặp, hai phía). Quẹt sát sau lúc chấm vào (< 120 giây, kể cả chấm vào bằng app hoặc máy khác) cũng là `DUPLICATE`, không đóng dòng công.
   - Ngày công nằm trong kỳ đã khoá → `REJECTED` / `period_locked` (kiểm bằng `PeriodLockService.isLocked`, không ném lỗi).
   - Còn lại dùng **đúng logic chọn ca của chấm công bằng app** (`AttendancePunchService`, tách ra từ `AttendanceController`): có dòng công đang mở (đã vào, chưa ra) → chấm ra; không thì tìm ca đang trong khung chấm vào → chấm vào; ngày không có ca mà công ty bật "chấm công không cần xếp ca" → lượt không theo ca. Không khớp → `REJECTED` / `outside_window` hoặc `no_shift` (quản lý sửa công tay).
   - Dòng công đã duyệt → `REJECTED` / `already_approved`; không chọn được ca → `no_shift` (ngày không có ca), `already_punched` (ca đã đủ vào / ra), `outside_window` (ngoài khung chấm).
   - Trạng thái đi muộn tính như app (`checkInStatus`). Không kiểm GPS / gắn thiết bị / ghi chú (không áp dụng cho máy). **Không gửi thông báo đi muộn / về sớm** cho lượt quẹt từ máy (dữ liệu có thể đến muộn hàng giờ).
5. Phản hồi `OK: <số dòng đọc được>`. Bắt tay `GET /iclock/cdata?SN=…&options=all` trả các tuỳ chọn (`Realtime=1`, `TimeZone=<giờ lệch của công ty>`, `ATTLOGStamp=None`, chỉ `TransFlag=TransData AttLog`) — **chưa kiểm chứng**.

Hướng quẹt (vào / ra) của máy **không được tin**: nhiều máy để mặc định "vào". Ghép dựa vào ca và trạng thái dòng công, giống app.

## Bảo mật
- Giao thức ADMS không có xác thực thật → máy chỉ được nhận khi **số serial đã khai báo** và tính năng + công ty còn hoạt động. Serial là bí mật yếu: tài liệu hướng dẫn khách không công khai serial; sau này thêm danh sách IP cho phép từng máy.
- Cổng nhận nằm ngoài `/api/v1` nên có chuỗi bảo mật riêng (`/iclock/**` công khai, không phiên, không CSRF), giới hạn kích thước thân yêu cầu (≤ 1 MB, ≤ 2000 dòng / lần) và chỉ ghi dữ liệu theo công ty của máy.
- Máy có thể dùng HTTPS cổng 443 (nên dùng, qua `api.bosskin.io.vn`); firmware đời cũ có thể chỉ HTTP — phải thử trên máy thật.
- Giờ trên máy là giờ địa phương không kèm múi giờ: coi là giờ theo **múi giờ của công ty** (máy phải đặt đúng múi giờ). Lượt quẹt có giờ ở tương lai (> 5 phút so với giờ máy chủ) bị `REJECTED` / `time_in_future`.
- Mọi lượt quẹt thô được giữ; thay đổi trên dòng công do máy ghi nhật ký `TIMECLOCK_*` (gán mã, tắt máy, xử lý lại).

## API quản lý (`/api/v1/timeclock`)
- `GET /devices`, `POST /devices`, `PUT /devices/{id}`, `DELETE /devices/{id}` (xoá mềm) — `TIMECLOCK_VIEW` / `TIMECLOCK_MANAGE`.
- `GET /punches?from&to&status&deviceId&employeeId&page&size` — theo phạm vi phòng ban của nhân viên (lượt chưa ánh xạ chỉ người xem cả công ty thấy); mặc định 7 ngày gần nhất.
- `GET /unmapped` (mã chưa gán + số lượt + lần cuối), `POST /unmapped/{code}/assign {employeeId}` — gán mã cho nhân viên (kiểm phạm vi + không trùng mã) rồi xử lý lại mọi lượt của mã đó theo thứ tự thời gian.
- `POST /punches/reprocess {from,to}` — xử lý lại các lượt `REJECTED` / `UNMAPPED` trong khoảng ≤ 62 ngày (sau khi mở khoá kỳ, bổ sung ca…). Luôn đọc lại `accept_from` của máy: lượt cũ hơn vẫn bị từ chối, hạ ngày nhận rồi xử lý lại thì lịch sử mới được ghi. Gán mã và xử lý lại cần xem được cả công ty.
- `PUT /api/v1/employees/{id}` nhận `timeclockCode` (null = giữ, rỗng = xoá).

## Kiểm thử
- Máy giả lập: test gọi `/iclock/cdata` bằng đúng định dạng ADMS (không cần máy thật): ca hành chính, ca qua đêm, ca gãy, không ca, quẹt lặp, máy lạ, mã chưa gán rồi gán, kỳ đã khoá, dòng công đã duyệt, đến muộn không gửi thông báo, máy tắt / tính năng tắt.
- Hồi quy: các test chấm công hiện có (`SelfCheckInTest`, `CheckInWithoutShiftTest`, `AttendanceDateTimeTest`, `AbsentAlertTest`, `MissedCheckoutAlertTest`…) phải xanh sau khi tách `AttendancePunchService`.

## Cổng chung: máy đẩy qua HTTP + server gọi vào máy (V60, V61 — 27/10/2026)
Chủ dự án chốt: chỉ hai cách nhận dữ liệu — (1) **máy đẩy lên server**, (2) **server gọi vào máy**; nhập file xuất của máy coi như nhập Excel thông thường (xem trước rồi mới nhập). Mỗi cách có **mẫu theo hãng** (chỉ nhập vài trường) và chế độ **Tuỳ chỉnh** (tự khai báo mọi thứ). Không viết riêng bộ chuyển đổi cho từng hãng: mọi nguồn đều quy về `TimeclockPunchService.ingest` qua một lớp đọc dữ liệu khai báo được.

| Loại máy (`vendor`) | Chiều | Nhận biết máy | Đọc dữ liệu |
|---|---|---|---|
| `ZK_ADMS` | máy → server (`/iclock/cdata`) | số serial | cố định theo ADMS |
| `GENERIC` | máy / phần mềm → server (`POST /api/v1/public/timeclock/push/{token}`) | mã bí mật 256 bit (đường dẫn, hoặc header `X-Timeclock-Token` / `Authorization: Bearer`); chỉ lưu băm SHA-256, hiện đúng một lần, tạo lại được | `mapping_json` |
| `HTTP_PULL` | server → máy (việc nền, chu kỳ 30 giây – 24 giờ) | địa chỉ + xác thực khai báo ở `pull_json` | `mapping_json` |

- **Cách đọc dữ liệu (`TimeclockMapping`)**: định dạng `JSON` (đường dẫn chấm tới mảng bản ghi + tên trường mã / giờ / ngày), `CSV` (dấu ngăn cách hoặc khoảng trắng `WS`, có / không dòng tiêu đề, cột theo tên hoặc số thứ tự; file Excel đọc sheet đầu như CSV, ô đọc đúng như hiển thị), `QUERY` (tham số URL / form, chỉ cho máy đẩy). Giờ: `ISO` (có / không múi giờ), `EPOCH_S`, `EPOCH_MS` hoặc mẫu `DateTimeFormatter` đọc **nghiêm ngặt** (31/02 là lỗi); `timeZone` cho giờ không tự mang múi giờ; luôn đổi về giờ địa phương của công ty. Không dùng regex do người dùng nhập (cổng công khai, tránh ReDoS). `POST /mapping/test` thử cấu hình trên dữ liệu mẫu dán vào, không ghi gì.
- **Gọi vào máy (`TimeclockPull`)**: URL (http hoặc https) + phương thức + header + thân; biến `{from}` `{to}` (múi giờ và định dạng khai báo) `{fromEpoch}` `{toEpoch}` `{username}` `{password}` `{token}` `{page}` `{offset}` `{pageSize}`; xác thực `NONE | BASIC | DIGEST | BEARER` hoặc tự đặt header / tham số bằng biến; **bước đăng nhập lấy token** (token trong JSON phản hồi hoặc header phản hồi); **phân trang** (`pageSize`, `maxPages`). Mỗi lần gọi lấy `windowMinutes` gần nhất, lượt đã có bị bỏ qua nên cửa sổ gối nhau an toàn. Mật khẩu mã hoá AES-GCM (`core/SecretBox`, khoá từ `JWT_SECRET`), không bao giờ trả ra API; sửa máy không gửi mật khẩu = giữ mật khẩu cũ. Việc nền `TimeclockPullScheduler` (30 giây) chiếm lượt bằng `UPDATE … WHERE pull_next_at <= now` (nhiều instance không gọi trùng); `POST /devices/{id}/poll` gọi ngay.
- **Chống SSRF** (server là bên gọi, địa chỉ do admin công ty nhập): chỉ http / https, không đi theo chuyển hướng, không `user:pass@` trong URL, chặn link-local (gồm metadata đám mây 169.254.x), multicast, 0.0.0.0; loopback / mạng riêng chỉ khi bật `TIMECLOCK_PULL_ALLOW_PRIVATE=true` (cần khi server nằm cùng mạng với máy); kiểm mọi địa chỉ DNS ở mỗi lần gọi (còn khe hở DNS rebinding giữa lúc kiểm và lúc kết nối); thân phản hồi ≤ 1 MB, thời gian chờ 20 giây. Máy ở mạng riêng mà server trên cloud thì không gọi tới được (cần VPN hoặc mở cổng) — nên dùng cách máy đẩy lên.
- **Mẫu theo hãng** (`GET /templates`, tạo máy bằng `template` + `templateValues`, gửi kèm `mapping` / `pull` thì ghi đè phần đó): `ZKTECO_ADMS`, `JSON_FLAT`, `CSV_HEADER`, `QUERY_PARAMS` (máy đẩy); `HIKVISION_ISAPI` (digest + phân trang 30), `ZKBIO_TIME` (đăng nhập `api-token-auth`, header `Authorization: Token`), `SUPREMA_BIOSTAR2` (đăng nhập lấy `bs-session-id`, giờ UTC) (server gọi). **Chưa mẫu nào được đối chiếu với máy / tài liệu chính thức** (`verified = false`): dựng theo tài liệu và diễn đàn công khai (tên trường, mã sự kiện, toán tử lọc có thể sai theo đời máy) — người dùng phải "Gọi thử" / "Thử cấu hình" rồi sửa.
- **Trạng thái hoạt động** (`status` của máy): `DISABLED` (đã tắt), `NEVER` (chưa kết nối lần nào), `ONLINE`, `OFFLINE`, `ERROR` (lần gọi vào máy gần nhất lỗi; mã lỗi ở `pullLastError`: `http_401`, `timeout`, `connect`, `blocked_address`, `login_*`…). Máy ZK: còn sống nếu thấy trong 10 phút; máy `GENERIC` chỉ gửi khi có lượt quẹt nên mốc là 24 giờ (không thể biết chắc "mất kết nối"); máy kéo: lần gọi gần nhất trong 2 chu kỳ + 60 giây.
- **Không làm**: chương trình trung gian kéo qua LAN (chủ dự án loại — kết nối phải nằm trong backend), SDK nhị phân của hãng (xem mục dưới về cách thêm driver).

## Chưa làm (các đợt sau)
- Trang trợ giúp; giao diện nhập file xuất của máy (API đã có). Màn hình FE (Lượt quẹt / Máy / Mã chưa gán, chọn đẩy / kéo, mẫu, tuỳ chỉnh, trạng thái; mẫu ZKTeco TCP / WebSocket / MQTT + nút Thử kết nối) đã được chủ dự án duyệt ảnh 27/10/2026 — ảnh tư liệu ở `docs/hinh-anh/2026-10-27-may-cham-cong/` và `…-driver/`.
- Cột "Mã chấm công" ở Excel nhân viên.
- Chương trình trung gian kéo qua LAN (đã loại), đối chiếu các mẫu hãng và các driver bên dưới với máy thật.
- Đẩy danh sách nhân viên xuống máy (`getrequest`/`devicecmd`), danh sách IP cho phép, ảnh lúc quẹt.
- Thông báo cho quản lý khi máy mất kết nối, dọn lượt quẹt cũ.

## Nền tảng kết nối đa giao thức (V62 — 27/10/2026, nhánh `dev`)
Mọi cách kết nối do **server chủ động mở** (HTTP, WebSocket, MQTT, ZKTeco TCP) chạy trên một khung chung; lượt quẹt luôn đi qua `TimeclockPunchService.ingest` → `AttendancePunchService` như cũ, nên thêm giao thức **không** đụng tới phần ghép công.

**Kiến trúc** (`service/connector/`):
- `TimeclockDriver` (giao diện): `type()`, `mode()` = `POLLING` (runtime gọi `poll` theo chu kỳ: kết nối → đọc → ngắt) hoặc `STREAMING` (`open` một lần, driver giữ kết nối và tự nối lại), `normalize` (kiểm tra + chuẩn hoá cấu hình, ném `error.timeclock.config_invalid|<lý do>`), `secretKeys`, `needsMapping`, `test` (thử, **không ghi gì**).
- `DriverRegistry`: Spring gom mọi `@Component` implement `TimeclockDriver`; trùng mã loại thì không khởi động. **Thêm giao thức mới = một lớp mới**, không sửa runtime, API hay phần ghép công. Giao thức nhị phân / độc quyền (SDK của hãng, giao thức riêng) **không** cấu hình được bằng giao diện: cần viết driver như trên (đó là cơ chế mở rộng, không phải "cấu hình là kết nối được mọi thứ").
- `ConnectorRuntime` (POLLING): đọc cấu hình + bí mật, tính khoảng cần lấy từ mốc `pull_cursor` (gối 30 phút), gọi driver, ghi công, ghi kết quả; chiếm lượt bằng `UPDATE … WHERE pull_next_at <= now`. `ConnectorScheduler` quét 30 giây.
- `StreamManager` (STREAMING): giữ chỗ nghe trong CSDL (`stream_owner`, `stream_lease_until`; gia hạn 15 giây, hết hạn 60 giây) nên chỉ một instance nghe một máy và instance khác tiếp quản khi instance giữ chỗ chết; mở lại phiên khi `config_version` đổi, đóng khi máy tắt / bị xoá / công ty hết dùng được tính năng.
- `NetGuard`: chính sách mạng duy nhất cho mọi kết nối ra ngoài (xem "Bảo mật").
- Bảng `timeclock_devices` thêm `driver_json` (cấu hình, không bí mật), `secrets_json` (bí mật mã hoá từng khoá, `SecretBox` mục đích `timeclock-conn`), `config_version`, `config_updated_by/at`, `last_sync_ok_at`, `last_error_at`, `last_event_at`, `stream_owner`, `stream_lease_until`; `timeclock_punches` thêm `source_ref`, `source_type`, `source_device` (unique `(device_id, source_ref)` để chống trùng theo mã bản ghi nguồn). Loại `HTTP_PULL` vẫn dùng cột V61 (`pull_json`, `pull_secret`) nên máy cũ chạy nguyên.

**Các loại máy**

| `vendor` | Chiều | Cấu hình (`driverConfig`) | Bí mật | Cách đọc dữ liệu | Trạng thái kiểm chứng |
|---|---|---|---|---|---|
| `HTTP_PULL` | gọi vào máy, chu kỳ | `pull` (V61) | `password` | `mapping` | test tích hợp với HTTP server giả; chưa với máy thật |
| `ZK_TCP` | gọi vào máy, chu kỳ | `host`, `port` (4370), `intervalSeconds`, `windowMinutes`, `timeoutSeconds` | `commKey` | cố định (nhị phân) | test với máy ZK **giả tự viết** (Java + `tools/timeclock-mock/zk_tcp_mock.py`); **chưa kiểm chứng trên máy thật, chưa đối chiếu với thư viện tham chiếu** |
| `WEBSOCKET` | server mở kết nối, nhận liên tục | `url` (ws/wss), `authType` NONE/BEARER, `headers`, `subscribeMessage`, `pingSeconds` | `token` | `mapping` (tin văn bản) | test với máy chủ WebSocket giả |
| `MQTT` | server đăng ký chủ đề trên broker | `brokerUrl` (tcp/ssl), `topic`, `qos` 0/1, `keepAliveSeconds`, `username` | `password` | `mapping` (payload văn bản) | test với broker nhúng (Moquette) |
| `ZK_ADMS`, `GENERIC` | máy / phần mềm đẩy lên (V59, V60) | — | — | — | như trước |

**Con trỏ (cursor), chống trùng, lỗi**
- POLLING: mốc chỉ đẩy khi đồng bộ **thành công**; lỗi giữ nguyên mốc; bị cắt do giới hạn (`MAX_RECORDS` = 20 000) thì dừng ở lượt mới nhất đã đọc nên lần sau lấy tiếp, không bỏ sót; mỗi lần lấy gối 30 phút. Chống trùng: khoá `(máy, mã, giờ)` và `(máy, mã bản ghi nguồn)`. **Không bao giờ xoá dữ liệu trên máy / nguồn** (ZK TCP chỉ gửi lệnh đọc: kết nối, xác thực, lấy dung lượng, đọc chấm công, thoát).
- Tách bạch ba thời điểm: `pull_last_at` (lần thử gần nhất), `last_sync_ok_at` (thành công gần nhất), `last_error_at` + `pull_last_error` (mã ngắn: `auth`, `timeout`, `connect`, `blocked_address`, `protocol`, `closed`, `http_401`…).
- STREAMING: tin chỉ tính "còn sống" khi có bằng chứng thật (tin, pong, qua một chu kỳ keep-alive) — socket mở mà im lặng quá `3 × pingSeconds` thì bị cắt và nối lại. Kết nối lại có lùi dần tới 60 giây kèm nhiễu. **MQTT "ONLINE" chỉ là broker còn sống, không chứng minh máy chấm công còn gửi.** MQTT dùng QoS 1 + phiên bền (`cleanSession=false`, mã khách `bosskin-<id máy>`): tin chỉ được xác nhận sau khi ghi công xong (lỗi ghi → Paho đóng kết nối, broker gửi lại); broker giữ tin khi server tạm tắt. WebSocket không có cơ chế gửi lại: tin đến lúc server đứt kết nối thì mất, chỉ lượt đã ghi mới an toàn.

**Bảo mật**
- `NetGuard` áp cho **mọi** kết nối server mở ra: luôn chặn link-local (gồm metadata đám mây), multicast, 0.0.0.0; loopback / mạng riêng chỉ khi `TIMECLOCK_PULL_ALLOW_PRIVATE=true`; kiểm **mọi** địa chỉ DNS; kiểm lại ở **mỗi lần kết nối và kết nối lại**. Socket thô (ZK TCP, MQTT `tcp://`) **ghim địa chỉ đã kiểm** vào kết nối nên chống được DNS rebinding thật sự; `java.net.http` (HTTP, WebSocket) và MQTT `ssl://` không ghim được trên Java 17: chỉ kiểm lại ở mỗi lần kết nối, còn **khe hở rất nhỏ** giữa lúc kiểm và lúc kết nối.
- Dữ liệu từ máy không quyết định được nơi server kết nối: URL / broker / host lấy từ cấu hình, placeholder chỉ cho phép ở path / query (không ở phần host), không đi theo chuyển hướng.
- Giới hạn: thân ≤ 1 MB, gói ZK ≤ 1 MB / tổng ≤ 8 MB, ≤ 500 dòng / tin, ≤ 20 000 bản ghi / lần, mọi thao tác có thời gian chờ và tổng ngân sách 60 giây / lần gọi.
- Bí mật mã hoá AES-GCM, **không bao giờ** trả ra API (chỉ trả tên khoá đã đặt: `secretsSet`), không ghi vào nhật ký, màn thử kết nối che mã nhân viên (`**01`). Sửa không gửi khoá = giữ bí mật cũ; gửi chuỗi rỗng = xoá.
- **Cổng TCP 4370 của ZKTeco không mã hoá và xác thực yếu: không bao giờ mở ra Internet.** Chỉ dùng trong LAN / VPN (server phải ở cùng mạng với máy hoặc qua VPN); nếu server trên cloud thì dùng cách máy đẩy lên.
- **Bí mật không đi theo địa chỉ mới**: bí mật đã lưu chỉ được dùng lại (thử kết nối với `deviceId`, sửa máy không gửi lại bí mật) khi "nơi kết nối" không đổi (ZK: host + cổng; WebSocket: url; MQTT: broker + tên đăng nhập; HTTP: url + url đăng nhập + tên đăng nhập). Đổi nơi mà không gửi lại bí mật thì bí mật cũ bị bỏ (cần bí mật thì báo `config_invalid|token` / `pull_invalid|password`) — chặn việc dùng quyền quản lý để chuyển hướng bí mật tới máy chủ khác. Lưu người sửa cấu hình gần nhất ở `config_updated_by` / `config_updated_at`.
- Mọi API cần `TIMECLOCK_MANAGE`; nhật ký `TIMECLOCK_DEVICE_CREATE|UPDATE|DELETE|TEST`.

**API mới**: `POST/PUT /api/v1/timeclock/devices` nhận `driverConfig` + `secrets`; phản hồi thêm `driverConfig`, `secretsSet`, `configVersion`, `lastSyncOkAt`, `lastErrorAt`, `lastEventAt`; `POST /api/v1/timeclock/devices/test-connection` (`vendor`, `driverConfig`, `secrets`, `mapping`, `deviceId` tuỳ chọn để dùng bí mật đã lưu) trả `ok`, `error`, `total`, `rows` (che mã), `note` (`no_messages` / `broker_only` / `truncated`) — không ghi lượt quẹt nào, tối đa ~20 giây.

**Kiểm thử**: `ZkProtocolTest`, `ZkTcpDriverTest` (17 ca: đọc có / không bộ đệm, kích thước bản ghi 8 / 16 / 40, mật khẩu đúng / sai / thiếu, timeout, sai magic, khung quá lớn, `ACK_ERROR`, rớt giữa chừng, giờ không hợp lệ, lặp, cắt theo giới hạn, địa chỉ bị chặn), `TimeclockZkConnectorTest`, `TimeclockWsConnectorTest`, `TimeclockMqttConnectorTest` (đi qua API thật + CSDL thật), cộng bộ hồi quy ADMS / Generic / Pull / Parser.

**Giới hạn đã biết của `ZK_TCP`**: (1) mỗi lần gọi đọc **toàn bộ** nhật ký trên máy (giao thức không lọc theo giờ) và ta không bao giờ xoá dữ liệu máy, nên khi vượt trần 8 MB (~200 nghìn bản ghi, 40 byte / bản ghi) mọi lần gọi đều lỗi `too_large` — cần dọn nhật ký trên máy theo quy trình của hãng hoặc dùng cách khác; (2) giờ máy hiểu theo múi giờ công ty và mốc chỉ gối 30 phút: máy chạy chậm hơn server quá 30 phút thì lượt quẹt có thể bị bỏ sót sau khi mốc đã vượt qua; chỉnh đồng hồ máy cho đúng.

**Chưa kiểm chứng trên máy thật** (toàn bộ): ZK TCP (khung, checksum, mật khẩu kết nối, cách đọc có bộ đệm, độ dài bản ghi 8 / 16 / 40 tuỳ firmware, mã hoá giờ) chỉ khớp với máy giả viết theo mô tả giao thức; WebSocket và MQTT chỉ thử với máy chủ giả; broker có TLS, tài khoản phân quyền chủ đề chưa thử. Chưa làm: ZK qua UDP, đọc theo mã người dùng 24 byte nhiều firmware khác nhau, MQTT 5, kiểm TLS tuỳ chỉnh (chứng chỉ riêng).

## Nhật ký đồng bộ trong CSDL (V63 — 28/10/2026)
- Bảng `timeclock_sync_logs`: mỗi lần server gọi vào máy kiểu thăm dò (HTTP, ZK TCP — tự động hoặc bấm "Gọi ngay") ghi **một dòng**: thời điểm (`at`, giờ cố định của lịch gọi như `pull_last_at`), `kind` = `POLL`, `run_by` = `AUTO` | `MANUAL` + `user_id` người bấm, `ok`, `error_code` (`auth`, `timeout`, `connect`, `blocked_address`, `protocol`, `http_401`, `internal`…), số lượt theo trạng thái (`received`, `applied`, `duplicate`, `unmapped`, `rejected`, `existing`, `invalid`), `duration_ms`, `note` (`truncated` khi lấy chưa hết).
- Máy kiểu streaming (WebSocket, MQTT) **chỉ ghi khi đổi trạng thái** (`kind` = `STREAM`): `SESSION_OPENED`, `CONNECTED` (lần có bằng chứng sống đầu tiên sau khi mở / sau lỗi), một dòng lỗi khi đổi mã lỗi (không lặp lại cho mỗi lần thử nối lại), `SESSION_CLOSED`. Không ghi từng tin — lượt quẹt đã nằm ở `timeclock_punches`.
- Không chứa bí mật, địa chỉ hay mã nhân viên. Ghi nhật ký **không bao giờ làm hỏng** việc đồng bộ (giao dịch riêng, lỗi ghi chỉ vào log ứng dụng). Xoá máy thì xoá luôn nhật ký của máy (`ON DELETE CASCADE`; máy đã có lượt quẹt vốn không xoá được).
- Dọn: việc nền 03:20 hằng ngày xoá dòng cũ hơn `TIMECLOCK_LOG_RETENTION_DAYS` (mặc định 90 ngày; ≤ 0 = giữ mãi). Đây là nhật ký vận hành, không phải dữ liệu công / lương.
- API: `GET /api/v1/timeclock/devices/{id}/logs?page&size` (cần `TIMECLOCK_VIEW`, máy phải thuộc công ty; mới nhất trước, ≤ 100 dòng / trang). Chưa có màn hình xem (chờ duyệt ảnh bố cục — ý định: một mục "Nhật ký đồng bộ" trong thẻ máy). Xem tạm bằng API hoặc SQL: `SELECT * FROM timeclock_sync_logs WHERE device_id = ? ORDER BY at DESC`.
- Test: `TimeclockZkConnectorTest.syncLog` (thành công + lỗi + người bấm + không lộ bí mật + chặn công ty khác / thiếu quyền + dọn), `TimeclockWsConnectorTest.streamLog` (mở / nối / lỗi không lặp / đóng).


## Cấu hình máy CUSTOM qua gói AI / Excel (31/10/2026)

**"CUSTOM" nghĩa là gì.** Không có loại máy `CUSTOM` trong CSDL. Máy tuỳ chỉnh = loại chung `GENERIC` (máy tự đẩy lên, `mode = PUSH`) hoặc `HTTP_PULL` (server gọi vào máy, `mode = PULL`), với cách đọc dữ liệu (`mapping_json`) và cách gọi (`pull_json`) do công ty khai báo. JSON gửi `vendor = CUSTOM` + `mode` thì được đổi thành một trong hai loại trên.

**Luồng đầy đủ**: Xuất gói (có cấu hình đã che bí mật + schema) → AI trả JSON → xem trước (CREATE hoặc `đường.dẫn:cũ→mới`) → lưu → đọc lại ở màn Máy chấm công. Không có migration (trạng thái "chờ bí mật" suy ra từ dữ liệu).

| Thành phần | Nơi | Ghi chú |
|---|---|---|
| Cột | `TimeclockDeviceDescriptor` | `id`, `vendor`, `mode`, `serialNo`, `name`, `active`, `acceptFrom`, `mapping`, `pull`, `driverConfig` (JSON), `secretStatus`, `status` (chỉ xem) |
| Xuất / che / gộp / so sánh | `TimeclockConfigIo` (hàm thuần) | khoá cho phép phải khớp DTO (`TimeclockConfigIoTest.keySetsMatchDtos`) |
| Mô tả cho AI | `TimeclockSchemaSection` + `resources/aipack/timeclock_vi|en.md` | JSON Schema, quy tắc, ví dụ PUSH / PULL / sửa từng phần |
| Tạo / sửa không bí mật | `TimeclockService.createImportedDevice` / `updateImportedDevice` | luôn tắt; không phát mã nhận dữ liệu |

**Quy tắc bảo mật**
- Xuất: không bao giờ có mật khẩu, token, mã nhận dữ liệu (`ingest_token_hash`), `pull_secret`, `secrets_json`. Giá trị header / tham số URL **đang khoá** (`lockedHeaders` / `lockedParams`, biểu tượng khoá ở màn hình) bị thay bằng `********` — cả ở bản xuất lẫn ở dữ liệu trả cho màn hình; mặc định tên nào cũng khoá trừ danh sách tên an toàn (Accept, Content-Type, from, to, page, limit…). Giá trị chỉ gồm biến (`{from}`, `{password}`, `Bearer {token}`) không bao giờ bị che. Địa chỉ (`?k=v`) và thân yêu cầu / thân đăng nhập chưa có danh sách khoá nên vẫn đoán theo tên khoá (giới hạn còn lại). Cấu hình chỉ cho người có `TIMECLOCK_MANAGE`.
- Khoá: dòng header / tham số **đã có và đang khoá** — nhập (gói AI / Excel) không ghi đè giá trị và không đổi trạng thái khoá (giữ bản đang lưu, không báo lỗi); dòng **mới thêm** nhập bình thường (kể cả giá trị viết thẳng), tên lạ mặc định khoá từ đó (che ở lần xuất sau), trừ khi gói liệt kê `lockedHeaders` / `lockedParams` không có tên đó. Màn hình gửi lại `********` = giữ giá trị đã lưu; bỏ khoá ở màn hình thì lần xem sau hiện giá trị thật.
- Nhập: từ chối khoá bí mật (`password`, `token`, `secret(s)`, `ingestToken`, `commKey`…) và bí mật viết thẳng (`error.timeclock.import_secret_not_allowed`); khoá lạ báo lỗi (`import_unknown_key`) thay vì bị bỏ lặng lẽ; `********` = giữ giá trị đang lưu (không có giá trị cũ → `import_secret_marker`).
- Máy tạo từ JSON luôn tắt; bật khi còn thiếu bí mật → 409 `error.timeclock.secret_missing`. Đổi địa chỉ / địa chỉ đăng nhập / tên đăng nhập thì mật khẩu đã lưu không đi theo.
- Mã nhận dữ liệu của máy đẩy lên KHÔNG đi qua AI: người quản lý bấm "Tạo lại mã".

**Sửa = gộp từng phần**: khoá không gửi giữ nguyên (cả bí mật đã lưu), `null` bỏ khoá, header gộp theo tên, mảng thay cả. Nhập lại nguyên bản xuất = "không đổi" (so cây JSON đã chuẩn hoá, không tăng `config_version`).

**Tương thích**: gói cũ chỉ có hãng / serial / tên / ngày vẫn tạo máy `ZK_ADMS` luôn tắt như trước; cột mới để trống = giữ nguyên. `ZK_TCP`, `WEBSOCKET`, `MQTT` tạo được bằng JSON / Excel kèm `driverConfig` (WebSocket / MQTT cần `mapping`): máy luôn tắt, không lưu bí mật nào; WebSocket `BEARER` chưa có token là "chờ bí mật" và không bật được tới khi nhập tay. Khoá `driverConfig` bị giới hạn theo từng driver; máy TẮT được giữ cấu hình chưa đủ bí mật, kiểm nghiêm khi bật.

**Cách đọc dữ liệu mở rộng** (mọi nguồn: đẩy, gọi vào, WebSocket, MQTT, file, ô thử): `filters` (≤ 5, `EQ | NE | IN | NOT_IN | EXISTS | NOT_EXISTS`, bản ghi không thoả bị bỏ qua và không tính lỗi), `codeFallbackFields` (≤ 3), `codeStripLeadingZeros`, `codePrefix` / `codeSuffix`. Không dùng biểu thức chính quy.

**Máy đẩy lên đọc header (31/10/2026)**: trường cách đọc dạng `header:<Tên>` lấy giá trị từ header của yêu cầu đẩy (mã nhân viên, giờ, bộ lọc…); mã nhận dữ liệu gửi bằng `X-Timeclock-Token` / `Authorization: Bearer` hoặc trong địa chỉ.

**Chưa làm**: nhãn "Chưa nhập mật khẩu" + nút nhập mật khẩu ở thẻ máy (cần duyệt ảnh; API đã trả `pendingSecret`); trường tuỳ chỉnh lưu kèm lượt quẹt (hiện chỉ dùng để lọc / chọn mã); kiểm chứng trên máy thật.


## Đối chiếu tài liệu hãng (31/10/2026)

Chỉ đánh dấu một mẫu là "đã đối chiếu tài liệu" khi đã đọc tài liệu thật của hãng; `verified` (đối chiếu với **máy thật**) vẫn là `false` cho mọi mẫu.

| Mẫu | Nguồn đã đọc | Khớp tài liệu | Khác / chưa có tài liệu |
|---|---|---|---|
| `SUPREMA_BIOSTAR2` | Suprema Support: "BioStar 2 API How To Login" (24000072553) và "New Local API Quick Start Guide 5 – Retrieve log data" (24000072557) | `POST /api/login` thân `{"User":{"login_id","password"}}`; mã phiên ở header phản hồi `bs-session-id`, gửi lại bằng header cùng tên; `POST /api/events/search` thân `{"Query":{"limit","conditions":[{"column":"datetime","operator":3,"values":[từ,đến]}],"orders"}}`; giờ dạng UTC ISO-8601 `…SSS'Z'`; kết quả `EventCollection.rows[]` có `datetime` | Tài liệu **không có tham số phân trang** → đã bỏ `offset`, gọi một lần với `limit` 2000 (khuyến nghị tối đa của Suprema), sắp tăng dần theo giờ. Trường mã người dùng `user_id.user_id` có trong danh sách cột điều kiện nhưng ví dụ phản hồi không cho thấy giá trị → chưa xác minh |
| `ZKTECO_ADMS` | Bản PDF chính thức đọc được (cdn.tvc.mx) chỉ là 2 trang giới thiệu tính năng, KHÔNG có chi tiết giao thức | — | Khoá bắt tay (`Stamp`, `ATTLOGStamp`, `TransFlag`, `Realtime`…), thứ tự cột ATTLOG, phản hồi `getrequest` / `devicecmd`: **chưa có tài liệu đã đọc**. Bản đặc tả "HTTP PUSH SDK 2.0.1" nằm ở `f02.s.alicdn.com` (môi trường chưa cho truy cập). Cài đặt hiện theo các bản mã nguồn mở |
| ZKTeco PUSH 3.x | Mã nguồn ví dụ cộng đồng (không chính thức) dùng `/iclock/registry` → `/iclock/push` thay cho `/iclock/cdata` | — | **Chưa hỗ trợ** `registry` / `push` / `querydata`: chưa có tài liệu chính thức để dựng, không làm theo một mã nguồn cộng đồng duy nhất |
| `ZKBIO_TIME` | Không tìm được tài liệu API công khai | — | Chưa xác minh gì |
| `HIKVISION_ISAPI` | Tài liệu chính thức cần đăng ký đối tác + NDA; `hikvision.com` trả 403. Chỉ có thư viện cộng đồng (MIT) | `POST /ISAPI/AccessControl/AcsEvent`, Digest, `startTime` / `endTime`, trả `serialNo` `time` `major` `minor` `employeeNoString`, `responseStatusStrg` = `MORE` còn dữ liệu (theo thư viện cộng đồng, không phải tài liệu hãng) | Cộng đồng báo máy DS-K1T343MX trả `badJsonContent` khi gửi `beginSerialNo`; `searchID` / `searchResultPosition` / `maxResults` chưa kiểm chứng |

## Thử lại và hạn yêu cầu (V70, 31/10/2026)

- `pull.timeoutSeconds` (5–120, mặc định 20) và `pull.maxRetries` (0–3, mặc định 0): thử lại **tức thì** trong một lượt gọi, chỉ với lỗi tạm thời (`connect`, `timeout`, `http_429`, `http_5xx`), chờ 1 s, 2 s, 4 s và không vượt hạn 60 giây của cả lượt. Lỗi xác thực / cấu hình (401, 403, 404, dữ liệu sai) không thử lại. Màn hình cũ không gửi hai trường này thì giữ giá trị đã lưu.
- `timeclock_devices.pull_fail_count` đếm lỗi liên tiếp; sau một lần lỗi, lần gọi kế tiếp là `min(chu kỳ, 30 giây × 2^(số lần lỗi − 1))` thay vì chờ trọn một chu kỳ (`ConnectorRuntime.retryDelaySeconds`), thành công thì về 0. `claimPull` vẫn chiếm lượt nên nhiều instance không gọi trùng.
- Thử kết nối / xem trước cho máy HTTP gọi vào: `POST /timeclock/devices/test-connection` với `vendor = HTTP_PULL` (không ghi lượt quẹt; dấu che header khoá được thay bằng giá trị đã lưu, mật khẩu lấy từ máy đã lưu khi nơi gọi không đổi).

## Định dạng dữ liệu XML và TEXT (31/10/2026)

Cùng một cấu hình `mapping` (đẩy lên, gọi vào, WebSocket, MQTT, ô thử) nay đọc thêm hai định dạng, dùng chung bộ lọc, mã dự phòng, tiền / hậu tố mã, múi giờ và mẫu giờ như JSON / CSV:

- **XML** (`format = XML`): `recordsPath` là đường dẫn chấm tới phần tử lặp, **gồm cả tên phần tử gốc** (vd. `Events.Event`); trường là đường dẫn chấm tới phần tử con, `@thuộc_tính` (vd. `@pin`, `User.@id`) hoặc `#text` (chữ của phần tử vừa có thuộc tính vừa có chữ). Đọc bằng StAX với DOCTYPE, thực thể (XXE, billion laughs) và tài nguyên ngoài **bị tắt**; giới hạn độ sâu 32, 200.000 phần tử và 1 MB thân. Sai cú pháp / có DOCTYPE → 400 `error.timeclock.body_invalid`.
- **TEXT** (`format = TEXT`): `textLayout` = `KEYVALUE` (mặc định; mỗi dòng gồm các cặp `khoá=giá trị` ngăn bởi `delimiter`, `WS` = khoảng trắng / tab; khoá không phân biệt hoa thường) hoặc `FIXED` (trường là khoảng ký tự `a-b` tính từ 1, vd. mã `1-6`, giờ `8-26`; khoảng sai → `mapping_invalid|char_range`). Không dùng biểu thức chính quy do người dùng nhập (cổng nhận dữ liệu công khai).

## HYBRID — vừa đẩy lên vừa gọi vào (31/10/2026)

Máy gọi vào (`HTTP_PULL`) có thể có thêm **mã đẩy** (nút "Tạo lại mã" → `POST /devices/{id}/regenerate-token`): `POST /api/v1/public/timeclock/push[/{token}]` nhận lượt quẹt của máy đó như máy loại chung, dùng **cùng cách đọc dữ liệu** (`mapping`; định dạng QUERY không dùng được vì máy gọi vào không có). Không có cột mới: chế độ HYBRID suy ra từ "vendor = HTTP_PULL và đã có mã đẩy" (gói AI xuất `mode = HYBRID`; nhập `mode = HYBRID` tạo máy gọi vào, mã đẩy do người quản lý tạo). Không trùng lượt giữa hai đường: khoá duy nhất `(máy, mã, giờ)` và quy tắc `DUPLICATE` (< 120 giây) của `TimeclockPunchService` áp cho mọi nguồn — test `TimeclockPullTest.hybridPushAndPull` (đẩy một lượt rồi gọi vào trả cả hai lượt → chỉ áp lượt còn thiếu, một dòng công).

## Driver TCP / UDP thô và cách viết driver cho SDK của hãng (31/10/2026)

**`SOCKET` (TCP / UDP hỏi – đáp, server gọi ra).** Kết nối tới `host:port`, gửi MỘT lệnh do công ty khai báo (`request` văn bản với `\r \n \t \\ \xHH` và biến `{from} {to} {fromEpoch} {toEpoch} {username} {password}`, hoặc `requestFormat = HEX`), đọc phản hồi tới ký tự `readUntil` / khi máy đóng kết nối / hết thời gian (UDP: một gói), rồi đọc bằng `mapping` (JSON, CSV, XML, TEXT). Bí mật `password` mã hoá như các driver khác, không được có ký tự điều khiển (không chèn được lệnh thứ hai). Qua `NetGuard` (địa chỉ nội bộ chỉ khi `TIMECLOCK_PULL_ALLOW_PRIVATE`), chặn cổng thư 25 / 110 / 143 / 465 / 587 / 993 / 995. **Không có cổng nghe vào**: Vibe Host chỉ mở cổng HTTP nên server không thể ngồi chờ thiết bị kết nối TCP / UDP tới; thiết bị chỉ biết đẩy qua HTTP dùng cổng đẩy (`/api/v1/public/timeclock/push`). Giới hạn: một lần hỏi – đáp mỗi chu kỳ (chưa có bước đăng nhập nhiều lệnh), không giả định giao thức của hãng nào — người quản lý phải biết lệnh thiết bị chấp nhận. Chưa kiểm chứng với thiết bị thật.

**Viết driver cho SDK của hãng.** BossKin không đóng gói SDK nào của hãng (giấy phép, chưa kiểm chứng). Cách thêm: một lớp `@Component` implement `TimeclockDriver` (`type()` ≤ 20 ký tự, `mode()` POLLING hoặc STREAMING, `normalize` kiểm cấu hình + bí mật, `poll` / `open`, `test` không được ghi gì); mọi kết nối mạng qua `NetGuard`; trả `Incoming` chuẩn hoá để `TimeclockPunchService.ingest` ghép công (không đụng phần ghép công). Rồi: thêm mã loại vào `TimeclockDevice` (+ `POLLING_VENDORS` nếu là POLLING), `TimeclockDeviceDescriptor.CREATABLE / DRIVER_KEYS / DRIVER_TYPES`, `TimeclockService.targetOf`, schema `timeclock_vi|en.md`, nhãn FE. Mẫu tối thiểu và hợp đồng của điểm mở rộng: `DriverExtensionTest`.

## Đối chiếu tài liệu hãng — vòng hai (31/10/2026)

**Suprema BioStar 2 (tài liệu chính thức đã đọc: bài đăng nhập 24000072553, lấy nhật ký sự kiện 24000072557, cách hiểu giờ theo múi giờ thiết bị 24000090878, phân trang 24000106474).**
- `datetime` là giờ sự kiện xảy ra trên thiết bị, **UTC-0**; `server_datetime` là giờ đồng bộ về server (múi giờ cài ở BioStar) — mẫu chỉ đọc `datetime` (ISO có `Z` → đổi về giờ công ty đúng). `timezone` {hour, half, negative} cho biết múi giờ thiết bị, chưa dùng.
- Phân trang chính thức dùng **`hint`** (lấy `hint` của bản ghi cuối trang gửi kèm `limit` ở lần sau), **không có `offset`** → đã bỏ `offset`. BossKin chưa hỗ trợ `hint` nên phân trang theo thời gian: mỗi lần một trang `limit` = 1000 dòng, sắp tăng dần theo `datetime`; trang đầy = "bị cắt" và lần sau đọc tiếp từ giờ cuối đã đọc.
- `events/search` trả **mọi loại sự kiện** (cửa, thiết bị…): dòng không có `user_id.user_id` đếm là "không đọc được" (không phải lỗi hệ thống). Mốc đồng bộ nhích theo giờ của MỌI dòng đã đọc, kể cả dòng không dùng được (`SyncResult.lastAt`), nếu không một trang toàn sự kiện cửa làm mốc đứng yên và các lượt chấm công phía sau không bao giờ được đọc (test `TimeclockPullTest.timePagingWithNonUserEvents`). Khi bị cắt, mốc = giờ cuối + 30 phút (phần gối bị trừ lại) nên lần sau đọc từ ĐÚNG giờ cuối, không lùi.
- Còn chưa xác minh: tên trường mã người dùng trong phản hồi (`user_id.user_id` có trong danh sách cột điều kiện, ví dụ phản hồi của tài liệu chỉ cho thấy sự kiện không gắn người).

**ZKTeco ADMS (mã nguồn cộng đồng, KHÔNG phải tài liệu chính thức: `tanemrahman/zkteco-adms`, `Nishan487/biometric-data-receiver`, `RodrigoAWeber/example-zkteco-push-protocol-communication`).** Khớp với cài đặt hiện tại: thứ tự cột ATTLOG `PIN, giờ, trạng thái, xác minh, workcode` ngăn bởi tab / khoảng trắng; trả lời `OK: <n>` cho POST ATTLOG; `getrequest` và `devicecmd` trả `OK`; `TimeZone` theo giờ. Khác nhỏ: bắt tay của BossKin trả `ATTLOGStamp=None` / `Encrypt=None` (một triển khai khác trả số và thêm `Stamp=`, `OpStamp=`, `TransFlag` nhiều cờ, `DateTime=`, `ServerVer=`); không hỗ trợ bố cục ATTLOG kiểu cũ có SN ở đầu dòng; múi giờ nửa giờ (vd. +5:30) làm tròn xuống. **Hai triển khai độc lập có thêm luồng PUSH đời mới `/iclock/registry` → `/iclock/push`** (trả `RegistryCode=…` rồi các dòng cấu hình `ServerVersion`, `PushVersion`, `TransTables`, `RealTime`…): BossKin **chưa hỗ trợ**. Máy ZKTeco có menu "Cloud Server / ADMS" thường dùng `/iclock/cdata` (đã hỗ trợ); nếu máy thật chỉ nói `registry` thì chưa nhận được — cần kiểm tra firmware.

**ZKBio Time / BioTime (mã nguồn cộng đồng `kodlyft/biotime`, MIT, không phải tài liệu chính thức).** Hai kiểu đăng nhập: `POST /jwt-api-token-auth/` → header `Authorization: JWT <token>` (mặc định của client đó cho BioTime 8.5) và `POST /api-token-auth/` → `Authorization: Token <token>`; token ở trường `token`; giao dịch `GET /iclock/api/transactions/` với `start_time`, `end_time` (`yyyy-MM-dd HH:mm:ss`), `page`, `page_size`; danh sách ở `data` (hoặc `results`), trường `emp_code`, `punch_time`. Đã thêm mẫu `ZKBIO_TIME_JWT` cạnh `ZKBIO_TIME`; cả hai chưa kiểm chứng với máy chủ thật.

**Hikvision ISAPI.** Không có tài liệu chính thức công khai (cổng đối tác + NDA; `hikvision.com` trả 403); vẫn chỉ có thông tin từ thư viện cộng đồng.

## Gói AI — rà soát (31/10/2026)

Đã dựng gói thật có phần Máy chấm công và đọc từ đầu đến cuối như một AI: có bộ cột + ví dụ, dữ liệu máy hiện có (che bí mật, kèm `lockedHeaders` / `lockedParams`, `mode` HYBRID), JSON Schema, quy tắc, ví dụ PUSH / PULL / WebSocket / sửa một phần / **HYBRID / SOCKET / XML / TEXT**, và khối "Hỏi người dùng trước khi viết cấu hình" (serial, giao thức, tài liệu hãng; ZKTeco ADMS dùng `ZK_ADMS` chỉ cần serial; không đoán lệnh của hãng; không đưa thông tin đăng nhập vào JSON). Đã sửa: lời nhắc bước 4 còn nói "cài đặt công ty, KPI chưa hỗ trợ"; chú thích cột `vendor` / `mode` / `pull` / `driverConfig` lỗi thời; thêm chỉ dẫn "gói thiếu phần cần dùng thì tạo lại gói và tích thêm phần đó" (gốc của lần AI báo "chưa xuất được `timeclock_device`"). Test `TimeclockAiPackTest.documentedExamplesPassPreview` giữ cho mọi ví dụ trong tài liệu luôn qua xem trước. Credential trong ô văn bản của driver (`request`, `subscribeMessage`, header WebSocket) được che khi xuất và từ chối khi nhập (`TimeclockConfigIo.exportDriver` / `checkDriverLiterals` / `resolveDriverMarks`); giới hạn: lệnh dạng `LOGIN admin hunter2` không có khoá nhận dạng được nên không phát hiện — phải dùng `{username}` / `{password}`.
