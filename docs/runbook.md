# BossKin — Runbook vận hành

Tài liệu cho người deploy và trực sự cố. Cập nhật cùng code (quy tắc 2 trong CLAUDE.md): đổi biến môi trường,
cách deploy, health check hay migration thì sửa file này trong cùng commit.

## 1. Thành phần

| Thành phần | Dịch vụ | Ghi chú |
|---|---|---|
| Backend | Elastic Beanstalk, nền tảng Java SE (Corretto 17) | Gói deploy: `bosskin-1.0.0.jar` + `Procfile` + `.ebextensions/` |
| CSDL | RDS MySQL 8 | Flyway tự chạy migration khi app khởi động (`V1`…`V9`, chỉ tiến) |
| File | S3 | Ảnh đại diện, tài liệu, lịch sử Excel |
| Thông báo đẩy | Firebase Cloud Messaging | Khoá service account qua biến môi trường |
| Web / app | Flutter | Build với `--dart-define=API_HOST=https://api.<tên-miền>` |

## 2. Biến môi trường (Environment properties trên EB, giá trị bí mật để trong SSM)

| Biến | Bắt buộc | Ví dụ / ghi chú |
|---|---|---|
| `DB_URL` | ✔ | `jdbc:mysql://<rds-endpoint>:3306/bosskin?sslMode=REQUIRED&serverTimezone=Asia/Ho_Chi_Minh` |
| `DB_USERNAME`, `DB_PASSWORD` | ✔ | Tài khoản riêng cho app, không dùng master |
| `JWT_SECRET` | ✔ | ≥ 32 byte ngẫu nhiên: `openssl rand -base64 48`. Thiếu → app không khởi động |
| `CORS_ALLOWED_ORIGINS` | ✔ (bản web) | `https://app.<tên-miền>,https://<tên-miền trang giới thiệu>` (nhiều giá trị cách dấu phẩy; trang giới thiệu gửi form dùng thử vào API) |
| `TRIAL_MAX_PER_IP_HOUR` | Không | Số yêu cầu dùng thử tối đa mỗi IP mỗi giờ, mặc định 5 |
| `TRIAL_POLICY_VERSION` | Không | Phiên bản chính sách bảo vệ dữ liệu đang đăng (mặc định `0.2`, bản 0.2 thêm dữ liệu khuôn mặt và ảnh chấm công); lưu cùng thời điểm khách tích đồng ý ở form dùng thử (V71). Đổi khi đăng bản mới |
| `TRIAL_TERMS_VERSION` | Không | Phiên bản Điều khoản dịch vụ đang đăng (mặc định `0.1`); lưu cùng thời điểm khách tích đồng ý khi kích hoạt tài khoản dùng thử (V72, `trial_signups.terms_accepted_at` / `terms_version`). Đổi khi đăng bản mới; khớp `TERMS_VERSION` ở `tools/landing/build_policy.py` |
| `RETENTION_ENABLED` | Không | `true` → bật việc tự xoá dữ liệu theo thời hạn lưu (V73, `RetentionService`, hằng ngày 03:40 giờ VN). **Xoá cứng, không hoàn tác** nên mặc định `false`. Xoá: công ty dùng thử hết hạn quá `RETENTION_TRIAL_GRACE_DAYS` (90) ngày, công ty bị vô hiệu hoá quá `RETENTION_DEACTIVATED_MONTHS` (6) tháng, yêu cầu dùng thử không thành khách (NEW / CONTACTED / REJECTED) quá `RETENTION_TRIAL_REQUEST_MONTHS` (6) tháng. Khuyến nghị: bật cùng `RETENTION_DRY_RUN=true`, xem `GET /admin/retention/preview` + log vài ngày rồi mới tắt dry-run, và sao lưu DB trước lần xoá thật đầu tiên |
| `RETENTION_DRY_RUN` | Không | Mặc định `true`: bật việc xoá nhưng chỉ ghi log danh sách sẽ bị xoá. Đặt `false` để xoá thật |
| `RETENTION_MAX_COMPANIES_PER_RUN`, `RETENTION_PROTECT_CODES`, `RETENTION_CRON` | Không | Tối đa công ty xoá mỗi lượt (3); mã công ty không bao giờ bị xoá, cách nhau dấu phẩy (vd công ty demo / của chính mình); lịch chạy (cron 6 trường, mặc định `0 40 3 * * *`) |
| `TRIAL_AUTO_SIGNUP` | Không | `true` → bật đăng ký dùng thử tự động (V57): form trang giới thiệu → email xác nhận → khách tự đặt mật khẩu → công ty dùng thử 30 ngày. Cần SMTP bên dưới + `apiUrl` ở `landing/hrm/site-config.js` + `CORS_ALLOWED_ORIGINS` có tên miền trang giới thiệu. Mặc định `false` (chỉ lưu yêu cầu) |
| `TIMECLOCK_LOG_RETENTION_DAYS` | Không | Số ngày giữ nhật ký đồng bộ máy chấm công (`timeclock_sync_logs`, V63); mặc định 90, ≤ 0 = giữ mãi |
| `TIMECLOCK_PULL_ENABLED`, `TIMECLOCK_PULL_ALLOW_PRIVATE` | Không | Việc nền của máy chấm công do server chủ động kết nối (V61, V62: HTTP, ZK TCP, WebSocket, MQTT): `ENABLED` (mặc định `true`) bật việc gọi máy mỗi 30 giây và quản lý kết nối giữ liên tục mỗi 15 giây; `ALLOW_PRIVATE` (mặc định `false`) cho phép gọi vào địa chỉ nội bộ (loopback / mạng riêng) — chỉ bật khi server cùng mạng với máy, vì đây là rủi ro SSRF. Mật khẩu gọi vào máy mã hoá bằng khoá từ `JWT_SECRET` |
| `LOG_FILE` | Không | Đường dẫn file log của máy chủ (profile prod). Mặc định `/data/logs/bosskin.log`; thư mục phải ghi được bởi user `app` (Dockerfile đã tạo `/data/logs`). Không ghi được thì log vẫn ra console. Xem mục 6 |
| `APP_SECURITY_LOGIN_MAX_FAILURES`, `APP_SECURITY_LOGIN_WINDOW_MINUTES`, `APP_SECURITY_LOGIN_LOCK_MINUTES` | Không (mặc định 5 / 15 / 15) | Chống dò mật khẩu: sai bấy nhiêu lần trong cửa sổ bấy nhiêu phút thì khoá bấy nhiêu phút. Prod (Vibe Host) đặt `MAX_FAILURES=10` (25/10/2026). Cần khởi động lại API để có hiệu lực |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true`, `SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true`, `SMTP_FROM` | Khi bật dùng thử tự động | SMTP gửi email xác nhận / chào mừng (vd Gmail: `smtp.gmail.com`, 587, mật khẩu ứng dụng; hoặc SES / Brevo). Không đặt host + `SMTP_FROM` thì tính năng tự tắt |
| `NOTIFY_DISCORD_WEBHOOK_URL` | Không | Địa chỉ webhook của một kênh Discord để nhận thông báo cho quản trị (hiện: có yêu cầu dùng thử mới). **Bí mật** (ai có địa chỉ là gửi được): chỉ để ở biến môi trường, không commit / không gửi vào chat. Lấy ở Discord: Cài đặt kênh → Tích hợp → Webhook → Sao chép URL. Chỉ nhận địa chỉ `https://discord.com/api/webhooks/…`. Bỏ trống = tắt kênh Discord |
| `NOTIFY_DISCORD_WEBHOOK_TRIAL_EXPIRING` | Không | Webhook Discord **riêng** cho thông báo nhắc lịch dùng thử gửi đội (công ty còn 20 / 10 / 3 / 1 ngày). **Bí mật** như webhook ở trên. Trống = dùng `NOTIFY_DISCORD_WEBHOOK_URL`. Định tuyến chủ đề này mặc định chỉ Discord (`NOTIFY_ROUTES_TRIAL_EXPIRING`) |
| `NOTIFY_DISCORD_WEBHOOK_BILLING_DUE` | Không | Webhook Discord **riêng** cho nhắc thu tiền (đề nghị thanh toán còn 3 ngày / đúng hạn / quá hạn 1, 7, 14 ngày; gói công ty còn 7 ngày / hết kỳ). **Bí mật**. Trống = dùng `NOTIFY_DISCORD_WEBHOOK_URL`. Định tuyến mặc định chỉ Discord (`NOTIFY_ROUTES_BILLING_DUE`). Nội dung có tên khách → kênh riêng của đội |
| `BILLING_ISSUER_NAME`, `BILLING_ISSUER_TAX_CODE`, `BILLING_ISSUER_ADDRESS`, `BILLING_WEBSITE` | Không | Thông tin "Đơn vị cung cấp" in trên phiếu đề nghị thanh toán (mặc định `BossKin` / `bosskin.io.vn`, MST + địa chỉ trống = không in). Số điện thoại lấy từ `TRIAL_CONTACT_PHONE` |
| `BILLING_PAYMENT_INFO` | Không | Thông tin nhận tiền in ở mục "Thông tin thanh toán" của phiếu chưa thu (chủ tài khoản, số tài khoản, ngân hàng; có thể nhiều dòng). Trống = không in mục này |
| `BILLING_REMINDER_CRON` | Không | Lịch nhắc thu tiền, mặc định mỗi giờ từ 10h đến 20h giờ VN (`0 5 10-20 * * *`) |
| `NOTIFY_DISCORD_WEBHOOK_SYSTEM` | Không | Webhook Discord kênh **"Lỗi hệ thống"**: lỗi 500 chưa xử lý ở API (`system-error`) và việc nền `@Scheduled` ném lỗi (`job-failed`). **Bí mật** — chỉ đặt ở biến môi trường, không commit. Trống = không báo |
| `NOTIFY_DISCORD_WEBHOOK_OPS` | Không | Webhook Discord kênh **"Lỗi vận hành"**: sức khoẻ DB / ổ đĩa đổi trạng thái (`ops-health`) và máy chấm công mất kết nối / kết nối lại (`timeclock-offline`). **Bí mật** như trên |
| `ALERT_ENV_LABEL` | Không | Nhãn đầu tiêu đề tin cảnh báo (mặc định `dev`); **đặt `prod` trên Vibe Host** để phân biệt với tin từ máy dev |
| `ALERTS_ENABLED` / `ALERT_WATCHDOG_ENABLED` | Không | Mặc định `true`. Tắt hết cảnh báo vận hành / chỉ tắt việc nền 60 giây (sức khoẻ + máy chấm công). Chống spam: lỗi 500 gộp theo (loại lỗi, đường dẫn) 5 phút, việc nền 1 tin / giờ / việc, sức khoẻ DOWN hai lần liên tiếp mới báo |
| `NOTIFY_EMAIL_TO` | Không | Một hoặc nhiều email nhận thông báo cho quản trị, cách nhau bằng dấu phẩy, chấm phẩy hoặc khoảng trắng (vd `a@x.com,b@y.vn`); địa chỉ sai định dạng bị bỏ. Cần SMTP ở dòng trên. Bỏ trống = tắt kênh email. Thư báo yêu cầu dùng thử cho đội gửi tới các địa chỉ này (Supabase không còn gửi thư nào; thư cảm ơn cho khách do chính API gửi, cần SMTP và `TRIAL_CONTACT_PHONE` cho số hỗ trợ) |
| `NOTIFY_DEFAULT_CHANNELS`, `NOTIFY_ROUTES_<CHỦ_ĐỀ>`, `NOTIFY_ADMIN_URL` | Không | Chọn kênh: mặc định `email,discord` (kênh chưa cấu hình tự bị bỏ qua); ghi đè theo chủ đề, vd `NOTIFY_ROUTES_TRIAL_REQUEST=discord`. `NOTIFY_ADMIN_URL` = liên kết đặt trong thông báo (mặc định `https://app.bosskin.io.vn/admin`) |
| `TRIAL_ACTIVATE_URL`, `TRIAL_APP_URL`, `TRIAL_MAX_PER_DAY`, `TRIAL_CONTACT_PHONE` | Không | Trang kích hoạt (`https://bosskin.io.vn/kich-hoat.html`), trang đăng nhập app, trần đăng ký tự động mỗi 24 giờ (mặc định 100), số liên hệ trong email |
| `TRIAL_CONTACT_EMAIL`, `ACTIVE_REMINDER_CRON` (nhắc công ty đang sử dụng còn 3 ngày đến hạn `active_until`, mặc định `0 5 10 * * *`; dùng chung `TRIAL_CONTACT_*`), `TRIAL_REMINDER_CRON`, `TRIAL_REMINDER_CATCHUP` | Không | Nhắc lịch dùng thử (mốc 20 / 10 / 3 / 1 ngày): email liên hệ ghi trong thông báo (mặc định `bosskinhrm@gmail.com`; số điện thoại lấy từ `TRIAL_CONTACT_PHONE`), giờ chạy (mặc định `0 0 10 * * *` = 10:00 giờ VN), chạy bù lúc khởi động sau 10:00 (mặc định `true`). Email nhắc gửi qua SMTP tới email đã đăng ký dùng thử; thông báo trong app tới tài khoản quản trị công ty |
| `TRIAL_REQUEST_STORE` | Không | Nơi lưu yêu cầu dùng thử: `jpa` (MySQL của BossKin, **mặc định**) hoặc `supabase`. Từ 03/11/2026 mặc định là MySQL dù máy chủ còn biến `SUPABASE_*` |
| `SUPABASE_URL`, `SUPABASE_SECRET_KEY` | Không | Chỉ dùng khi `TRIAL_REQUEST_STORE=supabase`: yêu cầu dùng thử đọc/ghi bảng `trial_requests` trên Supabase. Khoá bí mật lấy ở Supabase → Project Settings → API Keys (`sb_secret_…`), chỉ để ở biến môi trường. Bình thường KHÔNG cần |
| `BOOTSTRAP_SYSADMIN_EMAIL`, `BOOTSTRAP_SYSADMIN_PASSWORD` | Lần đầu | Chỉ dùng khi DB chưa có system admin. Xoá sau khi đăng nhập được |
| `BOOTSTRAP_ADD_SYSADMIN_EMAIL`, `BOOTSTRAP_ADD_SYSADMIN_PASSWORD` | Không | Thêm một system admin lúc khởi động nếu email chưa có (không sửa tài khoản đang có). Dùng khi không vào được /admin; xoá sau khi đăng nhập được |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | Nên có | Nội dung JSON hoặc base64. Không đặt → tắt push |
| `AWS_S3_BUCKET`, `AWS_REGION` | Nên có | Trên EB dùng IAM role của instance, không cần `AWS_ACCESS_KEY` |
| `DOCUMENTS_STORAGE`, `DOCUMENTS_LOCAL_DIR`, `DOCUMENTS_LINK_TTL_SECONDS` | Không | Tài liệu nhân sự (bước N): `s3` / `local`, trống = `s3` khi có bucket. Object trên S3 không công khai, chỉ cấp presigned GET (mặc định 300 giây). Bản web tải file qua presigned URL nên bucket cần CORS cho phép `GET` từ origin của app. `local` chỉ dùng cho dev (mặc định `~/.bosskin/documents`) |
| `APP_PRINT_CACHE_DAYS` | Không | Bộ nhớ đệm PDF (phiếu thanh toán, phiếu lương, hợp đồng, bảng công): tệp đệm lưu cùng kho với tài liệu (`documents/<công ty>/print/…`) và bị dọn hằng ngày 04:10 giờ VN khi quá số ngày này (mặc định 30). Dùng chung `DOCUMENTS_STORAGE` / bucket ở trên (S3: bản web tải PDF bằng presigned URL nên bucket cần CORS `GET`; local: link trỏ về chính backend). Tệp tên theo mã băm nội dung nên đổi dữ liệu là ra tệp mới, không cần xoá tay |
| `REQUIRE_SYSADMIN_2FA` | Không | Mặc định `true`: system admin phải cài 2FA ở lần đăng nhập đầu. Chỉ đặt `false` khi khẩn cấp (mục 11) |
| `JWT_EXPIRATION_MS` | Không | Mặc định 1800000 (30 phút) |
| `LOG_LEVEL_APP` | Không | Mặc định `INFO` ở prod |
| `DB_POOL_SIZE` | Không | Mặc định 10 (`spring.datasource.hikari.maximum-pool-size`). Chạy N bản API thì MySQL phải chịu ≥ N × giá trị này kết nối (xem mục "Chạy nhiều bản API") |
| `FORWARD_HEADERS_STRATEGY` | Không | `none` \| `native` \| `framework` (`server.forward-headers-strategy`). Mặc định giữ như cũ: prod `native`, dev `none` |
| `TRUST_FORWARDED_FOR`, `TRUSTED_PROXY_HOPS` | Không | App có TỰ đọc `X-Forwarded-For` để lấy IP máy gọi không (`core/util/ClientIp`, MỘT hàm cho giới hạn tần suất, nhật ký, máy chấm công). Mặc định `false`. **Chỉ có tác dụng khi `FORWARD_HEADERS_STRATEGY=none`**: với `native` (mặc định prod) Tomcat đã lấy IP thật ra `getRemoteAddr()` — chỉ khi proxy gọi vào có IP nội bộ (10/8, 172.16/12, 192.168/16, 100.64/10…) — và để lại trong header phần client tự khai, nên app không đọc lại (đọc lại = lấy IP giả; `ClientIpConfig` bỏ qua biến này và ghi cảnh báo lúc khởi động). **Không dùng `framework`**: Spring lấy phần tử ĐẦU của header (client tự khai, giả được). `TRUSTED_PROXY_HOPS` (mặc định 1) = số lớp proxy của mình; lấy IP ở vị trí đó tính từ PHẢI của header — client tự khai được phần bên trái. Kiểm sau khi đổi: dòng log `IP máy gọi: …` lúc khởi động, rồi đăng nhập và xem cột IP ở Nhật ký đăng nhập có đúng IP của mình không (ra IP của proxy = `native` không nhận proxy đó là nội bộ → dùng `none` + `TRUST_FORWARDED_FOR=true`) |
| `APP_INSTANCE_ID` | Không | Tên bản API (vd. `api-1`). Đặt khi chạy nhiều bản: thêm vào khoá S3 lưu log (`system-logs/<env>/<id>/<tệp>`) để log các bản không ghi đè nhau. Trống = một bản, khoá cũ |
| `PORT` | Không | Đặt sẵn 5000 trong `.ebextensions` |

## 3. Deploy

1. Push code lên `main` → workflow **Backend tests** chạy toàn bộ test (Testcontainers). Phải xanh.
2. Nếu bản này có migration mới (`backend/hrm/src/main/resources/db/migration/V*.sql` khác bản đang chạy):
   **tạo snapshot RDS thủ công** trước (mục 5) và ghi tên snapshot vào ghi chú phát hành.
3. GitHub → Actions → **Deploy to Elastic Beanstalk** → *Run workflow* (nhánh `main`).
   Workflow chạy lại test, đóng gói và deploy với nhãn phiên bản = mã commit.
4. Kiểm tra sau deploy (≤ 5 phút):
   - `curl https://api.<tên-miền>/actuator/health` → `{"status":"UP"}`
   - EB console: Health = Ok, không có instance Degraded.
   - Đăng nhập bản web bằng một tài khoản thử, mở Chấm công và Bảng lương.
   - Log EB không có `ERROR` mới (tìm theo mã request nếu có lỗi).

## 4. Rollback

- **Chỉ đổi code, không có migration mới:** EB console → Application versions → chọn nhãn (mã commit) trước đó → Deploy.
- **Có migration mới:** Flyway chỉ chạy tiến, bản cũ có thể không chạy được trên schema mới.
  1. Ưu tiên sửa tiến: viết migration `V{n+1}` sửa lỗi rồi deploy lại.
  2. Nếu dữ liệu hỏng: khôi phục snapshot đã tạo ở bước 3.2 thành instance mới (mục 5), đổi `DB_URL` sang instance đó,
     rồi deploy lại phiên bản cũ. Dữ liệu phát sinh sau thời điểm snapshot sẽ mất — báo người dùng nhập lại.
- Sau rollback: ghi lại nguyên nhân, mã request lỗi, thời điểm vào nhật ký sự cố.

## 5. Sao lưu và khôi phục DB

- **Tự động:** RDS automated backup, giữ 14 ngày, có point-in-time recovery (PITR).
- **Thủ công:** trước mỗi deploy có migration, và trước khi khoá kỳ lương: RDS → Snapshots → Take snapshot,
  đặt tên `bosskin-<yyyymmdd>-<lý do>`.
- **Khôi phục:** RDS → Restore to point in time (hoặc Restore snapshot) → **luôn ra instance mới**, không ghi đè
  instance đang chạy → kiểm tra dữ liệu → đổi `DB_URL` trên EB → EB tự khởi động lại app.
- **Bản xuất ra ngoài AWS (hằng tuần):**
  ```bash
  mysqldump --single-transaction --routines --set-gtid-purged=OFF \
    -h <rds-endpoint> -u <user> -p bosskin | gzip > bosskin-$(date +%F).sql.gz
  ```
  Khôi phục thử mỗi tháng một lần vào DB tạm để chắc bản sao lưu dùng được — dùng script diễn tập:
  ```bash
  DB_HOST=<rds-endpoint> DB_USER=<user> DB_PASS=… SRC_DB=bosskin tools/ops/backup_restore_drill.sh
  ```
  Script chỉ đọc DB nguồn, sao lưu ra `.sql.gz`, khôi phục vào DB **mới** `bosskin_restore_test` (đã có thì dừng, không xoá),
  so số dòng từng bảng + lịch sử Flyway, mã thoát ≠ 0 nếu lệch. Sau đó chạy thử app trỏ `DB_URL` vào DB tạm
  (Flyway phải báo "up to date", đăng nhập được) rồi xoá DB tạm bằng tay.
  Diễn tập 10/10/2026 (MySQL 8 thử, 50 bảng + lịch sử Flyway V1–V19): khớp 100 %, app khởi động trên bản khôi phục, đăng nhập và
  tạo NV mới (mã nối tiếp đúng) bình thường.
- Không bao giờ chạy `flyway clean` hay xoá bảng trên prod (`spring.flyway.clean-disabled` luôn bật ở prod).

## 6. Theo dõi và tra lỗi

- **Health:** `GET /actuator/health` (mở công khai, không lộ chi tiết). Có thêm `/actuator/health/liveness` và
  `/actuator/health/readiness`. Các endpoint actuator khác bị chặn.
- **Mã request:** mỗi response có header `X-Request-ID`; body lỗi có `requestId`. Mọi dòng log có `[mã]` ngay sau mức log.
  Người dùng báo lỗi → hỏi mã request (hoặc giờ + tài khoản) → tìm trong log EB (`eb logs` hoặc CloudWatch).
- **Nhật ký thao tác:** bảng `audit_logs`, xem trên app (menu *Nhật ký thao tác*, quyền `AUDIT_VIEW`) hoặc
  `GET /admin/audit-logs` (system admin). Ghi: duyệt/sửa/xoá công, nhập công từ Excel, duyệt đơn sửa giờ,
  khoá/mở kỳ, tạo/sửa/duyệt/trả/xoá lương, đổi vai trò và quyền, khoá tài khoản, gỡ thiết bị, impersonate,
  tạo/sửa công ty. Chỉ ghi thêm, không có API sửa/xoá.
- **Log máy chủ (30/10/2026):** Vibe Host chỉ cho đọc ~111 dòng cuối của log nên app tự ghi log ra file
  `/data/logs/bosskin.log` (biến `LOG_FILE`, đổi được; thư mục `/data` được giữ lại qua mỗi lần triển khai). Xoay vòng
  10 MB / tệp và theo ngày, **không tự xoá tệp cũ**. Tệp đã xoay vòng được `LogArchiveService` đưa lên S3 (khoá
  `system-logs/<ALERT_ENV_LABEL>/<tên tệp>`, cần `AWS_S3_BUCKET` + khoá truy cập; thư mục này nằm ngoài chỗ bucket mở công khai) mỗi 30 phút;
  gửi lỗi thì lần sau thử lại, bản trên máy giữ nguyên. Xem / tải: app → trang quản trị `/admin` → tab **Nhật ký máy chủ**
  (tìm theo mã request, tải từng tệp) hoặc `GET /admin/logs?q=&entries=` / `GET /admin/logs/files` / `GET /admin/logs/download?name=` (chỉ system admin).
  Lỗi 500 có thêm một dòng gọn `LOI500 rid=… <loại lỗi> <thông điệp> <- 6 khung mã bosskin đầu` để tra nhanh.
- **Số liệu truy cập web:** từ 03/11/2026 trang công khai KHÔNG còn nhúng công cụ thống kê nào (đã gỡ Ahrefs Web Analytics; nên không có cookie theo dõi và không cần biểu ngữ cookie). CSP ở `landing/hrm/nginx.conf` chỉ cho script / kết nối của chính trang và `api.bosskin.io.vn`; thêm công cụ thống kê mới thì phải xin đồng ý trước khi nạp và sửa CSP.

## 7. Sự cố thường gặp

| Hiện tượng | Nguyên nhân hay gặp | Cách xử lý |
|---|---|---|
| Health `DOWN`, EB Degraded | App không kết nối được DB | Kiểm `DB_URL`, security group RDS cho phép EB, RDS còn chạy |
| App không khởi động, log `Thiếu JWT_SECRET` | Chưa đặt hoặc quá ngắn | Đặt `JWT_SECRET` ≥ 32 byte |
| Log `Validate failed: Migrations have failed validation` | Migration đã chạy bị sửa sau khi deploy | Không sửa file migration cũ; trả file về như cũ, thêm migration mới |
| Bản web báo lỗi CORS | Thiếu origin | Thêm vào `CORS_ALLOWED_ORIGINS` |
| Không nhận thông báo đẩy | Thiếu/sai khoá Firebase | Đặt `FIREBASE_SERVICE_ACCOUNT_JSON`, xem log `FcmConfig` |
| Người dùng bị đăng xuất liên tục | Đồng hồ máy chủ lệch, hoặc `JWT_SECRET` đổi giữa các instance | Đồng bộ thời gian; mọi instance cùng một secret |

## 8. Lần đầu dựng môi trường mới

Trên AWS: dựng bằng stack CloudFormation `infra/aws/bosskin.yaml` (EB + RDS + S3 + IAM + Secrets Manager + cảnh báo),
hướng dẫn từng bước ở `infra/aws/README.md`; stack đặt sẵn các biến mục 2 và tạo DB trống, nên bỏ qua bước 1–2 dưới đây.
Nhập dữ liệu công ty thật: `docs/chuyen-du-lieu.md`. Thử trên điện thoại trước khi phát app: `docs/thu-dien-thoai.md`.

1. Tạo DB trống `bosskin` (utf8mb4) và user cho app.
2. Đặt biến môi trường mục 2, kèm `BOOTSTRAP_SYSADMIN_*`.
3. Chạy workflow deploy. Flyway tạo toàn bộ schema từ `V1`.
4. Đăng nhập `/admin` bằng system admin — lần đầu phải quét QR cài 2FA và cất mã dự phòng — rồi tạo công ty đầu tiên. Admin công ty phải đổi mật khẩu ở lần đăng nhập đầu.
5. Xoá `BOOTSTRAP_SYSADMIN_PASSWORD` khỏi biến môi trường.

## 9. Môi trường dev (máy chủ dự án)

Xem CLAUDE.md, mục *Chạy & quản lý server dev*: `dev\runner.cmd`, `dev\start.cmd`, seed công ty mẫu `dev\seed-th.cmd`.

## 10. Phát hành web và app Android (Bước B)

Workflow **Frontend build** (`.github/workflows/frontend-build.yml`) chạy cho mỗi push đụng `apps/hrm/**`
(hoặc chạy tay), gồm job **check** (`flutter analyze` — lỗi mới chặn, chuỗi tiếng Việt viết cứng, `flutter test`) rồi **web**.
Job **apk** (khoảng 8 phút) **không chạy theo push**: chỉ chạy tay — GitHub → Actions → Frontend build → *Run workflow* → tích ô **apk**
(APK lỗi không chặn gói web; triển khai web chỉ cần job web xanh).
Gói web của nhánh `main` nằm ở release `web-latest` (Docker build lấy từ đó), không lưu artifact; nhánh khác / PR có artifact `bosskin-web-<số>` (giữ 3 ngày). APK: Actions → lần chạy → *Artifacts* `bosskin-apk-<số>` hoặc release `app-latest`.
Cảnh báo: artifact chiếm hạn mức lưu trữ của GitHub — hết hạn mức thì bước upload artifact đỏ (job web đỏ dù gói đã đăng release); đừng tăng `retention-days`.
Số build = số lần chạy workflow (versionCode luôn tăng, cài đè được lên bản cũ).

**Biến repo** (Settings → Secrets and variables → Actions → *Variables*):
`API_HOST` = địa chỉ backend mà bản web/app gọi, vd. `https://api.<tên-miền>`.

**Khoá ký APK — chủ dự án tự tạo một lần, giữ suốt đời app.** Mất khoá hoặc mật khẩu thì không phát hành
được bản cập nhật cho máy đã cài (phải gỡ app, cài lại).

1. Tạo khoá (máy có JDK; trên Windows dùng `keytool` trong thư mục JDK `bin`):
   ```
   keytool -genkeypair -v -keystore bosskin-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias bosskin
   ```
   Nhập mật khẩu kho khoá, thông tin đơn vị; mật khẩu khoá có thể trùng mật khẩu kho.
2. Lấy nội dung base64 của file (PowerShell):
   ```
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("bosskin-release.jks")) | Set-Clipboard
   ```
3. GitHub → Settings → Secrets and variables → Actions → *New repository secret*:
   `ANDROID_KEYSTORE_BASE64` (dán nội dung bước 2), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (= `bosskin`),
   `ANDROID_KEY_PASSWORD`.
4. Cất file `.jks` + hai mật khẩu ở **hai nơi an toàn** (trình quản lý mật khẩu + bản sao ngoại tuyến).
   **Không** đưa file vào git (đã chặn trong `apps/hrm/android/.gitignore`).

Chưa có secrets → APK vẫn build nhưng ký bằng khoá debug (chỉ để thử nội bộ, workflow báo cảnh báo).
Build máy cá nhân: tạo `apps/hrm/android/key.properties` (`storeFile=`, `storePassword=`, `keyAlias=`, `keyPassword=`)
rồi `flutter build apk --release --dart-define=API_HOST=...`.

## 11. Xác thực 2 lớp (2FA, Bước C)

- **System admin**: luôn bắt buộc. Lần đăng nhập đầu hiện mã QR → quét bằng Google/Microsoft Authenticator → nhập mã → nhận 8 mã dự phòng (mỗi mã dùng 1 lần, chỉ hiện một lần).
- **Admin công ty**: tự bật trong Hồ sơ. System admin có thể bắt buộc theo công ty (nút khiên trên thẻ công ty ở `/admin`):
  người có quyền `ROLE_MANAGE` chưa cài sẽ phải cài ở lần đăng nhập tới và không tự tắt được.
- **Nhân viên mất điện thoại**: đăng nhập bằng một mã dự phòng, hoặc người có quyền `USER_MANAGE` gỡ 2FA ở Phân quyền → Người dùng (biểu tượng khoá cạnh công tắc). Ghi nhật ký `2FA_RESET`.
- **Thêm / khoá system admin**: `/admin` → tab "Quản trị viên". Mật khẩu sinh tự động, chỉ hiện một lần — gửi riêng cho người đó;
  họ phải cài 2FA ở lần đăng nhập đầu. Một admin mất điện thoại: admin khác gỡ 2FA cho họ ở tab này.
- **System admin mất điện thoại và hết mã dự phòng, và không còn admin nào khác**: tạm đặt `REQUIRE_SYSADMIN_2FA=false` không giúp được vì tài khoản đã bật 2FA.
  Cách nhanh: đặt `BOOTSTRAP_ADD_SYSADMIN_EMAIL/PASSWORD` cho một email mới, khởi động lại, đăng nhập rồi gỡ 2FA tài khoản cũ ở tab "Quản trị viên".
  Hoặc gỡ trực tiếp trong DB (cần người có quyền DB, ghi lại lý do):
  `UPDATE system_admins SET totp_enabled=0, totp_secret=NULL, totp_recovery_codes=NULL WHERE email='<email>';`
  rồi đăng nhập lại và cài 2FA mới.
- Đồng hồ máy chủ phải đúng (NTP): mã chấp nhận lệch ±30 giây.
- Seed dev (`dev\seed-th.cmd`): script tự cài 2FA cho system admin ở lần đầu, ghi khoá vào `backend\.env` (`SEED_SYSADMIN_TOTP_SECRET`)
  và in khoá/mã dự phòng để thêm vào app xác thực.

## 12. Trang giới thiệu và yêu cầu dùng thử

- Nguồn dữ liệu (từ 03/11/2026): bảng MySQL `trial_requests` (V12) của BossKin. Trang giới thiệu gửi vào `POST /api/v1/public/trial-requests`; app đọc / xử lý ở `/admin` → tab "Yêu cầu dùng thử".
  Supabase `bosskin` không còn dùng cho form (`landing/hrm/supabase/*.sql` giữ làm lịch sử); muốn dùng lại: `TRIAL_REQUEST_STORE=supabase` + `SUPABASE_URL` + `SUPABASE_SECRET_KEY`.
- Chống spam: ô bẫy bot `website`, trùng số điện thoại trong 10 phút bỏ qua, giới hạn theo IP của API (`TRIAL_MAX_PER_IP_HOUR`).
- Đây là dữ liệu cá nhân của khách: chỉ system admin xem; form có ô đồng ý liên hệ. Không đưa khoá bí mật vào trang hay vào git.

## 13. Thông số thuế TNCN và bảo hiểm (bước I)

- Bảng `tax_policies` (V13) giữ giảm trừ bản thân / người phụ thuộc, biểu thuế lũy tiến, mức tham chiếu (trần BHXH/BHYT = hệ số × mức
  tham chiếu) và lương tối thiểu 4 vùng (trần BHTN = hệ số × lương tối thiểu vùng). Dùng chung mọi công ty; mỗi công ty chọn vùng ở
  Cài đặt công ty → Lương.
- Kỳ lương dùng chính sách có ngày hiệu lực gần nhất **trước hoặc bằng ngày cuối kỳ**. Phiếu đã duyệt / đã trả không đổi; phiếu nháp
  đổi khi bấm Tính lại.
- Khi luật đổi (lương cơ sở, lương tối thiểu vùng, mức giảm trừ, biểu thuế): system admin vào /admin → tab "Thuế & BH" → "Thêm chính
  sách" với ngày hiệu lực mới (form điền sẵn từ chính sách gần nhất), ghi căn cứ pháp lý vào ô ghi chú. Không sửa chính sách cũ đã dùng
  cho kỳ đã chốt. Mọi thao tác ghi nhật ký `TAX_POLICY_CREATE/UPDATE/DELETE`.
- Dữ liệu có sẵn khi migrate: 01/07/2024 (11 triệu / 4,4 triệu, 7 bậc, mức tham chiếu 2.340.000), 01/01/2026 (15,5 / 6,2 triệu, 5 bậc,
  lương tối thiểu vùng NĐ 293/2025), 01/07/2026 (mức tham chiếu 2.530.000). Đối chiếu văn bản gốc trước khi chạy lương thật.
- Không có chính sách nào hiệu lực cho kỳ → tạo lương báo `error.tax_policy.not_found`.

## 14. Mật khẩu tài khoản nhân viên

- Tài khoản tạo từ Excel (nhập NV / nhập dữ liệu ban đầu) để trống cột mật khẩu → mật khẩu **ngẫu nhiên**, bắt đổi ở lần đăng nhập đầu
  (không còn mật khẩu mặc định chung).
- Phát tài khoản: Phân quyền → Người dùng → **Xuất mật khẩu tạm** (`POST /api/v1/users/initial-passwords`, quyền `USER_MANAGE`, theo phạm vi):
  cấp mật khẩu tạm mới cho mọi tài khoản đang bật và còn chờ đổi mật khẩu lần đầu, trả file Excel. Mật khẩu tạm cấp trước đó hết hiệu lực.
  Nhật ký `USER_ISSUE_INITIAL_PASSWORDS`.
- Quên mật khẩu: biểu tượng chìa khoá cạnh người dùng (`POST /api/v1/users/{id}/reset-password`) → mật khẩu tạm 10 ký tự hiện một lần,
  thu hồi mọi phiên, bắt đổi khi đăng nhập. Không tự đặt lại cho chính mình (dùng Đổi mật khẩu ở Hồ sơ). Nhật ký `USER_RESET_PASSWORD`.
- File mật khẩu tạm là dữ liệu nhạy cảm: phát xong thì xoá.

## Chấm công bằng khuôn mặt (V89–V90, 19/11/2026 — nhánh `feature/cham-cong-khuon-mat`)
- Khoá mã hoá mẫu khuôn mặt (dữ liệu sinh trắc học) là **biến riêng `FACE_SECRET`** (≥ 32 ký tự ngẫu nhiên, KHÔNG trùng `JWT_SECRET`; tạo: `openssl rand -base64 48`). Thiếu thì không bật được tính năng (409 `error.face.not_configured`). **Sao lưu `FACE_SECRET` tách khỏi sao lưu DB**: mất khoá = mọi người đăng ký lại.
- Xoay khoá: đặt `FACE_SECRET` mới + `FACE_KEY_ID` mới (mặc định `1`), giữ khoá cũ ở `FACE_SECRET_OLD` + `FACE_KEY_ID_OLD` (mặc định `0`); mẫu cũ tự mã hoá lại bằng khoá mới khi nhân viên chấm công khớp. Khi mọi người đã chấm ít nhất một lần thì bỏ `FACE_SECRET_OLD`.
- `FACE_MODEL_VERSION` (mặc định `faceapi-128-v1`) phải khớp `web/face/face_bridge.js`; đổi mô hình thì đổi cả hai và mọi người phải đăng ký lại (409 `error.face.model_changed`).
- Ảnh chụp lúc chấm công (V91, công tắc công ty `punch_photo_enabled`, giữ `punch_photo_days` ngày, mặc định 90): lưu ở kho tệp riêng tư (S3 / thư mục local) loại `ATT_PHOTO`, tự xoá bởi `PunchPhotoCleanup` 03:50 giờ VN (đổi giờ: `APP_PUNCH_PHOTO_CLEANUP_CRON`). Xem ảnh cần quyền `FACE_MANAGE` + phạm vi phòng ban; link ký 5 phút mở ảnh thẳng trong thẻ trình duyệt (ảnh JPEG / PNG / WebP / GIF dùng `Content-Disposition: inline`). Bucket S3 phải cho phép CORS GET từ miền app như các tệp tài liệu.
- Thư viện nhận diện face-api.js (MIT) và mô hình (~7 MB) tự host ở `apps/hrm/web/face/`, chỉ nạp khi mở camera; máy chủ chỉ lưu và so khớp vector, không chạy mô hình. Container Nginx của app không đặt `Permissions-Policy` chặn camera (trang giới thiệu `landing/hrm` có `camera=()` — chỉ áp cho trang đó).

## Cảnh báo Discord cho đội vận hành (29/10/2026)

- Khung: `NotifyService` + `AlertService` (`service/notify/`). Lỗi 500: `ApiExceptionHandler.handleOther`; việc nền lỗi: `config/SchedulingAlertConfig` (bộ lập lịch có error handler); sức khoẻ + máy chấm công: `service/OpsWatchdog` (60 giây, chỉ báo khi **đổi trạng thái**, lượt chạy đầu sau khởi động không báo dồn máy vốn đã offline).
- Nội dung tin chỉ gồm loại lỗi, vị trí trong code, đường dẫn (không query), mã request — **không** có thông điệp lỗi hay dữ liệu khách. Tra chi tiết theo mã request ở log (`get_runtime_logs`).
- Hạn chế: không phát hiện được "cả ứng dụng chết" (watchdog chạy trong chính app) — cần giám sát ngoài (UptimeRobot / Better Stack) gọi `https://api.bosskin.io.vn/actuator/health` và bắn webhook Discord kênh vận hành. Log runtime của Vibe Host chỉ giữ rất ít dòng nên lỗi cũ không tra lại được; muốn lưu lâu cần bảng lỗi hoặc dịch vụ log ngoài (chưa làm).

## Chạy nhiều bản API (cân bằng tải, 11/2026)

Mặc định chỉ chạy 1 bản. Chạy N bản sau cân bằng tải thì **bắt buộc**:

1. **Cùng `JWT_SECRET`** (đăng nhập stateless; cũng là khoá giải mã mật khẩu gọi vào máy chấm công và ký link tài liệu) và cùng `DB_URL`.
2. **Tài liệu nhân sự ở S3**: `DOCUMENTS_STORAGE=s3` + `AWS_S3_BUCKET` (+ khoá). `local` ghi vào đĩa của TỪNG bản nên bản kia không thấy file. Hiện chưa xác nhận prod đang để `s3` hay `local` — kiểm trước khi nhân bản (biến môi trường trên Vibe Host).
3. **MySQL đủ kết nối**: mỗi bản giữ tối đa `DB_POOL_SIZE` (mặc định 10) kết nối + vài kết nối cho việc nền → `max_connections` ≥ N × `DB_POOL_SIZE` + dự phòng; hoặc hạ `DB_POOL_SIZE` (9 bản × 10 = 90 đã gần mức mặc định 151 của MySQL).
4. **Proxy đặt `X-Forwarded-For`** (nối IP máy gọi vào cuối) và CHỌN MỘT cách lấy IP: `FORWARD_HEADERS_STRATEGY=native` (máy chủ web tự xử lý, chỉ tin proxy có IP nội bộ) HOẶC `FORWARD_HEADERS_STRATEGY=none` + `TRUST_FORWARDED_FOR=true` + `TRUSTED_PROXY_HOPS` (app tự đọc) — không bật cả hai (xem bảng biến). Không đặt đúng thì mọi người cùng một IP (IP của proxy) → giới hạn tần suất / khoá đăng nhập của một người ảnh hưởng tất cả. Cổng `/iclock/**` và `/api/v1/public/timeclock/push` của máy chấm công cũng đi qua cân bằng tải: máy chỉ cần tới được một bản bất kỳ.
5. Tuỳ chọn: `APP_INSTANCE_ID` khác nhau cho mỗi bản (khoá log S3, xem bảng biến); `ALERT_ENV_LABEL` giống nhau.
6. **Triển khai**: migration Flyway tự khoá nên bản khởi động trước chạy, bản sau đợi; nên cuốn chiếu từng bản (bản mới và cũ cùng chạy một lúc được vì migration chỉ THÊM, quy tắc ở CLAUDE.md).

**Việc nền đã an toàn khi chạy trùng** (mỗi lượt chỉ một bản làm, hoặc làm hai lần cũng không sai): nhắc ca / check-in / check-out (`UPDATE … WHERE *_sent_at IS NULL`), báo vắng / quên check-out, nhắc dùng thử, máy chấm công (`claimPull`, `stream_owner`), cộng phép (khoá dòng công ty), cảnh báo hợp đồng / tài liệu hết hạn, báo máy chấm công mất kết nối, xoá dữ liệu theo thời hạn lưu — dùng bảng `job_run_claims` (V76, `JobClaimService.tryClaim(việc, khoá)` = `INSERT IGNORE`; dọn dòng cũ 60 ngày). Thêm việc nền mới có thể làm hai lần → chiếm lượt theo mẫu trên. Kết luận từng việc nền: bảng "Việc chạy nền" ở `docs/he-thong/kien-truc.md`.

**Bộ đếm chống lạm dụng đã dùng chung qua CSDL (V77)**: đếm đăng nhập sai và khoá tạm (`LoginAttemptService` → `login_attempts`, cập nhật nguyên tử, mỗi bản đều thấy khoá), chống spam form dùng thử và giới hạn link bản đồ (`RateLimiter` → `rate_limit_hits`, cửa sổ trượt; khi hai bản tranh nhau có thể vượt ngưỡng tối đa bằng số bản đang chạy). Dòng cũ được dọn lúc 03:55 / 03:58.

**Còn theo từng bản (bộ nhớ, cố ý không chuyển)**: giới hạn ô bản đồ + bộ nhớ đệm trên đĩa (`MapTileService`, tần suất quá cao để ghi CSDL từng ô; với N bản giới hạn lỏng đi ~N lần, chỉ tốn thêm băng thông), giới hạn cảnh báo (`AlertThrottle`; nhiều bản cùng lỗi có thể báo trùng). Cảnh báo lỗi 500 / việc nền lỗi gửi từ bản gặp lỗi; `OpsWatchdog` báo sức khoẻ của chính bản đó.

### Bộ cân bằng tải nginx (`infra/lb/`, chuẩn bị sẵn — CHƯA triển khai)

Vibe Host mỗi project là một container và chọn project theo tên miền (Host), không có số bản (replica) cho một website. Muốn nhiều bản API: tạo thêm project API (cùng repo, cùng biến môi trường), rồi đặt một project nginx nhỏ phía trước. Mã đã dựng và thử sẵn ở `infra/lb/` (Dockerfile + `lb-gen.sh` + `lb-watch.sh`).

- **Hiện tại (1 bản API): không đổi gì.** `api.bosskin.io.vn` vẫn trỏ thẳng vào project BossKin API; project nginx chưa tạo. Bộ cân bằng tải này chỉ dùng khi có bản thứ hai.
- **Khi cần mở rộng:**
  1. Tạo project API thứ hai (nguồn như project API hiện có; **cùng** `JWT_SECRET`, `DB_*`, `DOCUMENTS_STORAGE=s3` + S3, `ALERT_ENV_LABEL`; đặt `APP_INSTANCE_ID` khác nhau). Chờ `/actuator/health` = 200.
  2. Tạo project nginx: nguồn là repo này, Dockerfile `infra/lb/Dockerfile`, thư mục gốc `infra/lb`, biến `UPSTREAMS=<url-api-1>,<url-api-2>` (tên miền `….tinhgon.xyz` của hai project, cách nhau dấu phẩy; có thể chỉ một địa chỉ — chạy như proxy trong suốt). Cổng container 8080. Kiểm: `https://<url-nginx>/lb-status` liệt kê các bản đang nhận tải, `/lb-health` luôn 200.
  3. Đổi tên miền `api.bosskin.io.vn` từ project API sang project nginx (gỡ ở API, gắn vào nginx). Đặt `FORWARD_HEADERS_STRATEGY=none` + `TRUST_FORWARDED_FOR=true` + `TRUSTED_PROXY_HOPS=2` cho cả hai bản API (nginx nối IP khách, ingress Vibe Host nối IP của nginx; `native` không dùng được ở đây vì nginx đi vòng qua ingress bằng IP ngoài; **số lớp chưa kiểm chứng trên Vibe Host** — nếu ingress đầu cũng nối IP thì header là `khách, ingress, nginx` và cần `3`) rồi kiểm IP ở Nhật ký đăng nhập và theo mục "Chạy nhiều bản API".
  4. Thêm bản thứ ba: tạo project, thêm địa chỉ vào `UPSTREAMS`, triển khai lại project nginx.
  5. Quay về một bản: gắn lại `api.bosskin.io.vn` vào project API gốc, bỏ ba biến trên (về mặc định `native`).
- **Cách chạy:** `lb-watch.sh` gọi `GET <HEALTH_PATH>` (mặc định `/actuator/health`) từng bản mỗi `CHECK_INTERVAL` (5) giây; bản nào không trả `"UP"` bị loại khỏi vòng chia tải và đưa lại khi sống lại (nginx reload, không gián đoạn). Tất cả đều hỏng → vẫn dùng đủ danh sách. Chia khách ngẫu nhiên đều theo `request_id`; mỗi bản có Host riêng (ingress cần). Khi kết nối tới bản vừa chết (502) mà chưa kịp loại: GET/HEAD/OPTIONS tự thử bản kế; **POST/PUT/DELETE không thử lại** (tránh làm hai lần) nên có thể trả 502 trong tối đa ~5 giây.
- **Đã thử** (Docker local, hai backend giả): một bản = proxy trong suốt (đúng Host, `X-Forwarded-For` nối IP khách); hai bản chia 10/10; bản chết bị loại sau ≤ 5 giây và đưa lại khi sống; GET qua bản chết vẫn 200. **Chưa thử** trên Vibe Host thật (TLS tới `…tinhgon.xyz`, ingress, độ trễ) — thử trên project nginx tạm trước khi chuyển tên miền.
- **Thử trên máy (N bản API thật + MySQL + nginx):** `cd backend && mvn -q -DskipTests package` rồi `tools/lb-local/run.sh up`, `tools/lb-local/run.sh test`, `tools/lb-local/run.sh down` (cần Docker + Java 17; MySQL riêng trong container, không đụng DB dev; trên Windows chạy bằng Git Bash). Mặc định 2 bản; đặt `N` để thử nhiều hơn (2–9, mọi lệnh phải cùng N), ví dụ `N=4 tools/lb-local/run.sh up`. Mỗi bản Java cần ~0,7 GB RAM. `test` kiểm: chia tải đều cho cả N bản, token đăng nhập ở bản này dùng được ở mọi bản, khoá đăng nhập sai có hiệu lực ở mọi bản, 100 yêu cầu song song đều 200, tắt dần từng bản tới khi còn một bản vẫn 200, bật lại thì cả N bản nhận tải, số kết nối MySQL đã dùng. Phản hồi qua nginx có header `X-LB-Upstream` cho biết bản nào xử lý. Đã thử 2, 4 và 8 bản đều đạt; đo được MySQL dùng ≈ 10 kết nối mỗi bản (4 bản = 41, 8 bản = 81 trên giới hạn 151) → MySQL mặc định (151) chịu được tối đa khoảng 14 bản với `DB_POOL_SIZE=10`.
- Hạn chế: bản thân nginx là một điểm đơn (giá rẻ 0,25 CPU / 64 MB); WebSocket chưa cấu hình (API hiện không dùng); tải tệp lớn tối đa 20 MB (`client_max_body_size`).

## Thêm một app web vào hệ sinh thái (ví dụ app Kho, 07/11/2026)

Mỗi app web có CODE riêng (`apps/<tên>`), gói web riêng do CI đăng, project Vibe Host riêng và subdomain riêng; tất cả dùng CHUNG một API (`api.bosskin.io.vn`) và một tài khoản. Quy tắc triển khai vẫn như mục 3: từ `main`, CI xanh, buổi tối (từ 18:00), khi chủ dự án yêu cầu.

Các bước cho app Kho (`apps/warehouse`):
1. Gộp code lên `main` (theo quy tắc `dev → release → main`), chờ workflow **Warehouse build** xanh — nó đăng gói web lên release `web-warehouse-latest` (repo nguồn + bản sao `bosskin-releases` nếu có secret `RELEASES_TOKEN`).
2. Tạo project Vibe Host mới: nguồn là repo này, **Dockerfile `apps/warehouse/Dockerfile`**, thư mục gốc `apps/warehouse`; biến môi trường `API_HOST=https://api.bosskin.io.vn`; gắn tên miền (đề xuất `warehouse.bosskin.io.vn`).
3. Kiểm tra API có cho nguồn `warehouse.bosskin.io.vn` gọi vào không (cấu hình CORS) trước khi mở cho người dùng.
4. Backend phải đã chạy bản có module `WAREHOUSE` (V74 `enabled_modules`); đăng nhập `/admin` → Công ty → Sửa công ty → tích **Kho** cho công ty thử. Công ty chưa tích sẽ thấy màn "Công ty chưa kích hoạt module này".
5. Mở `https://warehouse.bosskin.io.vn` → đăng nhập bằng tài khoản công ty thử → thấy tên công ty + tài khoản. Công ty có 2FA bắt buộc thì nhập mã như app Nhân sự.

Build thử tại chỗ: `cd apps/warehouse && flutter build web --release --dart-define=API_HOST=…`. Chạy thử khi phát triển: `flutter run -d web-server --web-port=3001 --dart-define=API_HOST=http://127.0.0.1:8080` (backend `tools/mobile-audit/run.sh up`).

## iOS / TestFlight (19/11/2026 — nhánh `dev`; workflow `.github/workflows/deploy_testflight.yml`)
- Chủ dự án yêu cầu rõ app iOS nên ngoại lệ quy tắc 9 ("web trước"). Khung iOS nằm ở `apps/hrm/ios/` (sinh bằng `flutter create --platforms=ios`; bundle id `com.bosskin.app` — trùng Android; `Info.plist` có mô tả quyền vị trí / camera / ảnh, `ITSAppUsesNonExemptEncryption=false`). **Chưa chạy thử trên Mac / runner thật** — lần chạy đầu cần theo dõi và có thể phải chỉnh.
- Chạy khi push `main` đụng `apps/hrm/**`, `packages/**` hoặc chính workflow, hoặc chạy tay (Actions → Deploy TestFlight → Run workflow). Thiếu secret → push `main` chỉ cảnh báo và bỏ qua, chạy tay thì báo lỗi nêu secret thiếu. Số build = số lần chạy workflow; tên phiên bản theo `pubspec.yaml`.
- Chuẩn bị ở Apple Developer / App Store Connect (làm một lần): (1) tạo App ID `com.bosskin.app` + bản ghi ứng dụng trong App Store Connect; (2) tạo chứng chỉ **Apple Distribution**, xuất cả khoá riêng ra `.p12` (Keychain Access → Export); (3) tạo Provisioning Profile loại **App Store** cho App ID đó, tải `.mobileprovision`; (4) App Store Connect → Users and Access → Integrations → tạo **API Key** (quyền App Manager), tải `AuthKey_<KEYID>.p8` (chỉ tải được một lần), ghi Key ID + Issuer ID.
- Secrets (Settings → Secrets and variables → Actions): `IOS_DISTRIBUTION_CERT_BASE64` (`base64 -i cert.p12 | pbcopy`), `IOS_DISTRIBUTION_CERT_PASSWORD`, `IOS_PROVISIONING_PROFILE_BASE64` (`base64 -i profile.mobileprovision | pbcopy`), `IOS_TEAM_ID`, `APP_STORE_CONNECT_API_KEY_ID`, `APP_STORE_CONNECT_ISSUER_ID`, `APP_STORE_CONNECT_API_KEY_CONTENT` (dán nguyên nội dung `.p8`, hoặc base64). Biến repo: `API_HOST` (đã có cho bản web, bắt buộc), `IOS_BUNDLE_ID` (tuỳ chọn, mặc định `com.bosskin.app`).
- Cách ký: keychain tạm của lượt build (xoá ở cuối, kể cả khi lỗi) + profile đặt vào `~/Library/MobileDevice/Provisioning Profiles`; workflow kiểm Team ID / bundle id / loại profile (App Store, không phải Development) rồi ghi `CODE_SIGN_STYLE=Manual`, `DEVELOPMENT_TEAM`, `PROVISIONING_PROFILE_SPECIFIER` vào `ios/Flutter/Release.xcconfig` (chỉ target Runner, không commit) và điền `ios/ExportOptions.plist` (phương thức `app-store`; trong repo giữ chỗ `__TEAM_ID__` / `__PROFILE_NAME__`). Upload bằng `xcrun altool --upload-app` với API Key. IPA cũng được lưu artifact 7 ngày. Chứng chỉ Distribution hết hạn sau 1 năm, profile cũng vậy — hết hạn thì tạo lại và cập nhật secret.
- Chưa làm: thông báo đẩy trên iOS (cần `GoogleService-Info.plist` thêm vào target Runner, APNs key trong Firebase và quyền Push; hiện app vẫn chạy, `Firebase.initializeApp` lỗi thì bỏ qua), icon iOS riêng (đang dùng icon mặc định của Flutter — cần ảnh 1024×1024 không alpha; workflow chỉ tự bỏ kênh alpha), TestFlight beta groups / "What to Test", fastlane.
