# Triển khai & vận hành

Chi tiết từng thao tác vận hành ở [runbook](../runbook.md); dựng hạ tầng ở [infra/aws/README.md](../../infra/aws/README.md).
Trang này là bản đồ tổng.

## Môi trường

| Môi trường | Backend | Frontend | DB | Ghi chú |
|---|---|---|---|---|
| Dev (máy chủ dự án, Windows) | `dev\start.cmd backend` → cổng 8080, đọc `backend/.env` | `dev\start.cmd frontend` → web debug cổng 3000 | MySQL local 3306 | Script ở `dev/`; dữ liệu mẫu `dev\seed-th.cmd`. Không reset DB khi chưa được chủ dự án đồng ý |
| Test tự động | Testcontainers MySQL | `flutter test` | container tạm | CI GitHub Actions |
| Prod (AWS) | Elastic Beanstalk Java 17 (cổng 5000 sau ALB, profile `prod`) | Web tĩnh build với `API_HOST` | RDS MySQL 8 | Stack CloudFormation `infra/aws/bosskin.yaml` |

## Cấu hình

Toàn bộ qua biến môi trường (danh sách đầy đủ: [runbook](../runbook.md) mục 2).
Bắt buộc ở prod: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`. Nên có: `AWS_S3_BUCKET`,
`FIREBASE_SERVICE_ACCOUNT_JSON`. Lần đầu: `BOOTSTRAP_SYSADMIN_EMAIL/PASSWORD` (mật khẩu ≥ 12 ký tự) để tạo quản trị hệ thống đầu tiên.

Frontend chỉ cần `--dart-define=API_HOST=https://api.<tên-miền>` lúc build; bản release không cho đổi server.

## Build và phát hành

| Việc | Lệnh / workflow |
|---|---|
| Test backend | `cd backend && ./mvnw test` · CI `test.yml` khi push `main` + PR (đang tắt trên GitHub) |
| Đóng gói backend | `./mvnw -DskipTests package` → `target/*.jar` |
| Deploy backend | GitHub Actions **Deploy to Elastic Beanstalk** (`deploy.yml`, chạy tay), nhãn phiên bản = mã commit |
| Build web | `flutter build web --release --dart-define=API_HOST=…` · CI `frontend-build.yml` |
| App Android | runbook mục 10 |
| Kiểm hạ tầng | `cfn-lint infra/aws/bosskin.yaml` · CI `infra-lint.yml` |
| Trang trợ giúp | `python3 help/tools/build_help.py` → `help/*.html`, host tĩnh bất kỳ ([help/README.md](../../help/README.md)) |
| Tài liệu tự sinh | `python3 tools/docs/gen_he_thong.py [--check]` |

Migration: thêm `V<n>__mo_ta.sql`, không sửa file đã chạy. Flyway tự chạy khi app khởi động (`validate-on-migrate`, cấm `clean` ở prod).
Bản có migration mới → **snapshot RDS trước khi deploy** (runbook mục 3–4: rollback = sửa tiến hoặc khôi phục snapshot).

## Vibe Host (Mắt Bão)

Phương án thay cho AWS (11/10/2026). Hai ứng dụng Docker + MySQL 8 do Vibe Host cấp — tạo **hai website** riêng, hoặc một **cụm**
từ `docker-compose.yml` ở gốc repo (api + web, ổ `bosskin-data` cho `/data`, giới hạn 1 GB cho api):

| Ứng dụng | Thư mục build | Cổng | Ghi chú |
|---|---|---|---|
| API | `backend/` (`backend/Dockerfile`) | 8080 | Profile `prod`, health `GET /actuator/health`, chạy user thường, dữ liệu file ở `/data` |
| Web | `apps/hrm/` (`apps/hrm/Dockerfile`, Nginx) | 8080 (và 3000 — cổng Vibe Host tự chọn) | Biến môi trường **`API_HOST`** = địa chỉ công khai của API (vd `https://api.<tên-miền>`), đọc lúc chạy qua `env.js` — không cần build lại khi đổi. Image tải gói web CI build sẵn (release `web-latest` ở `bosskin-releases`); build từ mã nguồn (chạy từ gốc repo vì có gói `packages/bosskin_core`): `docker build -f apps/hrm/Dockerfile.build .` |

Biến môi trường của API (bí mật đặt ở mục biến môi trường của Vibe Host, không commit):

| Biến | Giá trị |
|---|---|
| `DB_URL` | `jdbc:mysql://<host>:<port>/<db>?sslMode=PREFERRED&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8` — DB phải là **MySQL 8**, **trống** (Flyway tự tạo 50 bảng lần đầu) |
| `DB_USERNAME`, `DB_PASSWORD` | Tài khoản DB do Vibe Host cấp |
| `JWT_SECRET` | ≥ 32 byte ngẫu nhiên (`openssl rand -base64 48`); thiếu thì app không khởi động |
| `CORS_ALLOWED_ORIGINS` | Địa chỉ bản web + trang giới thiệu, cách dấu phẩy |
| `BOOTSTRAP_SYSADMIN_EMAIL`, `BOOTSTRAP_SYSADMIN_PASSWORD` | Lần đầu (mật khẩu ≥ 12 ký tự); xoá sau khi đăng nhập `/admin` và cài 2FA |
| `DOCUMENTS_STORAGE` | `local` nếu không có kho S3 — cần gắn **ổ lưu trữ bền** vào `/data`, nếu không file mất khi deploy lại |
| `AWS_S3_ENDPOINT`, `AWS_S3_BUCKET`, `AWS_ACCESS_KEY`, `AWS_SECRET_KEY`, `AWS_REGION` | Kho tương thích S3 (MinIO / object storage) cho ảnh đại diện, file Excel lịch sử. Không có thì tải ảnh lên báo lỗi |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | Nên có (thông báo đẩy) |
| `FORWARD_HEADERS_STRATEGY`, `TRUST_FORWARDED_FOR`, `TRUSTED_PROXY_HOPS`, `APP_INSTANCE_ID` | Không — chỉ khi chạy nhiều bản API / sau cân bằng tải (IP máy gọi, tên bản): xem `docs/runbook.md` mục "Chạy nhiều bản API" |

Đang chạy (11/10/2026): API `https://api.bosskin.io.vn`, bản web `https://app.bosskin.io.vn`, trang giới thiệu + trợ giúp `https://bosskin.io.vn`
(website `landing/hrm/`, xem `landing/hrm/README.md`). Tên miền gắn ở trang quản lý Vibe Host; đổi tên miền → sửa `API_HOST` (web), `CORS_ALLOWED_ORIGINS` (API),
`appUrl` trong `landing/hrm/site-config.js`; tên miền trang giới thiệu còn ở `SITE` (`help/tools/build_help.py`, sinh canonical + `sitemap.xml`),
canonical / `og:url` của `landing/hrm/index.html` và `landing/hrm/robots.txt`. Sơ đồ trang gửi ở Google Search Console (xem `landing/hrm/README.md`). Bản web `app.bosskin.io.vn` có `<meta name="robots" content="noindex, nofollow">` (`apps/hrm/web/index.html`) để Google không lập chỉ mục màn đăng nhập, kèm `apps/hrm/web/robots.txt` chỉ `Allow: /` (chú thích viết tiếng Anh không dấu vì nginx trả `text/plain` không kèm bảng mã; không Disallow, vì chặn thu thập thì Google không đọc được `noindex`; không có file này nginx trả `index.html` cho `/robots.txt` và Search Console báo lỗi cú pháp); trang chuyên đề SEO (vd. `/cham-cong-bang-gps/`) dựng bởi `tools/landing/build_topics.py`.

Thông báo đẩy trên **bản web** (FCM Web Push): đặt cho website Web 5 biến `FIREBASE_WEB_API_KEY`, `FIREBASE_WEB_APP_ID`, `FIREBASE_WEB_SENDER_ID`,
`FIREBASE_WEB_PROJECT_ID`, `FIREBASE_WEB_VAPID_KEY` (Firebase Console → Project settings: mục Your apps → Web app; tab Cloud Messaging → Web Push
certificates). Đủ cả 5 mới bật; `docker/40-env.sh` ghi vào `env.js`, cả trang lẫn `firebase-messaging-sw.js` đọc từ đó. Đây là cấu hình công khai,
không phải bí mật. iPhone chỉ nhận khi đã thêm BossKin ra màn hình chính (iOS 16.4+). Mỗi tài khoản vẫn chỉ gắn một thiết bị nhận thông báo.
Thông báo luôn do `firebase-messaging-sw.js` hiện ngay trong sự kiện `push` (cả khi trang đang mở); trang chỉ ghi vào hộp thông báo. Đừng chuyển
việc hiện thông báo về phía trang: Safari coi lần đẩy không hiện thông báo trong sự kiện `push` là đẩy im lặng, đủ 3 lần thì huỷ đăng ký
(máy chủ vẫn ghi `SUCCESS` kèm `message_id` ở `fcm_notification_logs` nhưng máy không nhận nữa cho tới khi lưu lại cài đặt thông báo).

Lưu ý khi tạo trên Vibe Host:
- **Cập nhật API:** push `main` → chờ workflow **API jar** (`.github/workflows/api-jar.yml`, ~3 phút) cập nhật file `bosskin-api.jar` ở release `api-latest` (cả repo mã nguồn lẫn `bosskin-releases`; Dockerfile đọc bản ở `bosskin-releases`) → bấm triển khai lại. `backend/Dockerfile` chỉ tải file đó về (không chạy Maven): Vibe Host chờ bước build ~5 phút, build Maven từ đầu thường vượt mốc và báo `fetch failed` (11/10/2026, sau khi thêm biến S3). Build từ mã nguồn tại chỗ: `backend/Dockerfile.build`.
- **Cập nhật bản web:** cùng cách — push `main` → chờ workflow **Frontend build** chạy xong bước "Đăng gói web lên release web-latest" (file `bosskin-web.tar.gz`, có trước bước build APK) → bấm triển khai lại website Web. `apps/hrm/Dockerfile` chỉ tải gói đó về và chạy Nginx: cài Flutter + build web trên máy build của Vibe Host vượt mốc ~5 phút (`fetch failed` 3 lần liên tiếp, 12/10/2026).
- **Triển khai khi workflow chưa xong** → bước tải gói báo `invalid response status 404` (release đang được thay). Sau một lượt lỗi, Vibe Host
  chặn triển khai lại cùng mã nguồn (`SAME_ERROR_UNFIXED`) — cần một commit mới trên `main` (13/10/2026). Luôn chờ cả hai workflow xong rồi mới triển khai.
- **Cache bản web:** `apps/hrm/web/flutter_bootstrap.js` nạp assets qua `v<số build>/assets/…` (nginx bỏ tiền tố), `/assets/` để `no-cache` —
  font icon rút gọn trùng tên giữa các bản, trước đây cache 7 ngày làm icon mới không hiện sau khi triển khai (14/10/2026).
- **Repo mã nguồn có thể private** (22/10/2026): Dockerfile không tải từ repo mã nguồn mà từ repo công khai **`BK54anktran/bosskin-releases`** (các release `api-latest`, `web-latest`, `help-latest`, `app-latest`).
  CI (`api-jar.yml`, `frontend-build.yml`, `site-check.yml`) chép file sang đó bằng secret **`RELEASES_TOKEN`** (fine-grained, Contents: Read and write, chỉ trên `bosskin-releases`; hết hạn thì tạo lại và cập nhật secret —
  thiếu secret thì CI bỏ qua bước chép và Dockerfile sẽ lấy bản cũ). Vibe Host clone mã nguồn bằng khoá riêng (`ma-rieng`) nên không bị ảnh hưởng. Link release của repo private trả 404 khi tải ẩn danh (14/10/2026) — đó là lý do phải có repo phát hành công khai.
  Jar API đã biên dịch nằm công khai ở repo phát hành (không chứa khoá bí mật: cấu hình qua biến môi trường).
- **`DB_URL` ghi dạng `mysql://<host>:<port>/<db>?…`** (bỏ `jdbc:` — nền tảng chỉ nhận `scheme://`); image tự thêm `jdbc:` lúc khởi động.
- **CSDL: không tạo tay.** Khi tạo website API, Vibe Host quét thấy app cần MySQL, tự tạo CSDL `<tên website>-db` (MySQL 8.0, "primary") và tiêm `DB_URL` (dạng `mysql://…`), `DB_PASSWORD`, `MYSQL_*`… — app dùng luôn (`backend/docker/entrypoint.sh` thêm `jdbc:`). Đừng tạo CSDL riêng rồi đặt `DB_URL` tay: nền tảng vẫn tạo cái của nó thành hai CSDL, và xoá cái "primary" khi website đang chạy làm nó kẹt "Đang triển khai", hỏng mọi lượt deploy sau (11/10/2026 — phải xoá website tạo lại).
- Khoá tuỳ chọn trong `backend/.env.example` để dạng chú thích: nền tảng quét file này và coi khoá trống là bắt buộc.
- **RAM của API ≥ 1 GB** (mặc định 512 MB chỉ còn ~384 MB heap, dễ hết bộ nhớ khi nhập Excel / tính lương).
- **Khai `/data` là thư mục dữ liệu bền** của website API ngay sau khi tạo.
- **Repo riêng tư:** cổng agent của Vibe Host chỉ nhận repo Git công khai — hỏi Vibe Host cách nối repo riêng tư (deploy key / token),
  không chuyển repo sang công khai.

Sau khi chạy: `curl https://<api>/actuator/health` → `UP`; đăng nhập `/admin` bằng tài khoản bootstrap; tạo công ty; trỏ `appUrl` trong
`landing/hrm/site-config.js` tới bản web để hiện nút Đăng nhập. Sao lưu DB: dùng tính năng sao lưu của Vibe Host nếu có, và tải bản dump định kỳ
về nơi khác (runbook mục 5).

## SSH vào container API qua Tailscale (tuỳ chọn, mặc định tắt)
Vibe Host không cấp SSH (cổng 22 của máy chủ từ chối kết nối). Image API (`backend/Dockerfile`, `backend/docker/entrypoint.sh`) có sẵn Tailscale và chỉ bật khi đặt biến `TS_AUTHKEY`:
- Tạo auth key ở Tailscale → Settings → Keys: **Reusable tắt, Ephemeral bật, hết hạn 1 ngày, không gắn Tags** (máy thuộc tài khoản của bạn nên Tailscale SSH mặc định cho vào).
- Vibe Host → project BossKin API → biến môi trường `TS_AUTHKEY` (tự nhập, không đưa vào chat / repo), tuỳ chọn `TS_HOSTNAME` (mặc định `bosskin-api`) → triển khai lại.
- Từ máy đã đăng nhập cùng tailnet: `ssh root@bosskin-api`. Log khởi động có dòng `entrypoint: Tailscale đã nối` hoặc `KHÔNG nối được` (lỗi tunnel không làm API chết).
- Key dùng một lần: container khởi động lại cần key mới. Xong việc **bỏ `TS_AUTHKEY` và triển khai lại** để tắt hẳn; xoá máy trong Tailscale → Machines.
- Container khởi động bằng root rồi hạ xuống user `app` (`su-exec`) để chạy Java; phiên SSH vào là root trong container, nên coi như cửa vào production (có biến môi trường DB / JWT).

## Vận hành hằng ngày

Bảng dưới viết cho AWS; trên Vibe Host: sức khoẻ = healthcheck của container + `/actuator/health`, log xem ở trang Vibe Host
(hoặc công cụ đọc log của cổng agent), sao lưu = bản sao lưu CSDL của Vibe Host + dump định kỳ về nơi khác, không có cảnh báo SNS
(dùng UptimeRobot hoặc tương tự gọi `/actuator/health`).


| Việc | Ở đâu |
|---|---|
| Sức khoẻ | `GET /actuator/health`; cảnh báo SNS (CPU / dung lượng RDS, EB không ổn) |
| Log | CloudWatch (30 ngày); tra theo mã request `rid` người dùng gửi kèm lỗi |
| Sao lưu | RDS tự sao lưu 7 ngày + snapshot tay trước migration; diễn tập khôi phục `tools/ops/backup_restore_drill.sh` (runbook mục 5) |
| Việc chạy nền | Các job trong app (nhắc ca, nhắc chấm công, cộng phép, áp quá trình công tác, báo HĐ / tài liệu hết hạn…); an toàn khi chạy nhiều bản API — [kiến trúc](kien-truc.md#việc-chạy-nền) |
| Thông số luật | Thuế TNCN / BH / lương tối thiểu vùng / ngày lễ mẫu: quản trị hệ thống cập nhật ở `/admin` (runbook mục 13) |
| Khách hàng mới | Tạo công ty ở `/admin`, chuyển dữ liệu theo [chuyen-du-lieu.md](../chuyen-du-lieu.md), nghiệm thu theo [uat-kich-ban.md](../uat-kich-ban.md) |
| Tài khoản | Đặt lại mật khẩu, gỡ 2FA, xuất mật khẩu tạm: runbook mục 11, 14 |

## Máy chấm công (V59, chỉ thử trên `dev`)
- Máy họ ZKTeco / Ronald Jack có chế độ "đẩy lên server" (ADMS / Cloud): đặt địa chỉ server là `api.bosskin.io.vn`, cổng 443, bật HTTPS (nếu firmware chỉ hỗ trợ HTTP thì phải thử riêng — một số firmware không nhận chứng chỉ tự ký), bật "tên miền". Máy gọi `/iclock/cdata` (không nằm dưới `/api/v1`, không cần đăng nhập).
- Trước đó admin công ty phải khai báo máy (số serial in trên máy / trong menu thông tin máy) ở `/api/v1/timeclock/devices`; máy chưa khai báo bị bỏ qua. Máy phải đặt đúng giờ và đúng múi giờ của công ty (máy gửi giờ địa phương, không kèm múi giờ).
- Tính năng `TIMECLOCK` do system admin bật cho công ty. Thân yêu cầu ≤ 1 MB / 2000 dòng mỗi lần; máy gửi lại thì bỏ qua lượt đã có.
- Chưa kiểm chứng trên máy thật: phản hồi bắt tay (`GET /iclock/cdata?options=all`), tham số `Stamp`, định dạng dòng ngoài `PIN⇥giờ⇥trạng thái⇥xác thực`. Kết nối máy thật đầu tiên phải theo dõi log `TimeclockAdmsService` / `IclockController` và bảng `timeclock_punches`.

- V60 / V61: máy loại chung đẩy tới `https://api.bosskin.io.vn/api/v1/public/timeclock/push/<mã bí mật>` (mã hiện một lần khi tạo máy). Máy loại "server gọi vào máy" cần server tới được máy: máy ở mạng nội bộ thì server trên cloud không gọi được (dùng VPN / mở cổng, hoặc chọn cách máy đẩy lên); biến `TIMECLOCK_PULL_ALLOW_PRIVATE=true` chỉ bật khi server nằm cùng mạng với máy, `TIMECLOCK_PULL_ENABLED=false` tắt việc nền gọi máy (chạy nhiều instance thì mỗi lượt gọi chỉ một instance chiếm được).

## Giới hạn hiện tại cần biết

- Job chạy nền chạy trên mọi máy EB → trước khi tăng lên > 1 máy cần khoá phân tán.
- Cache ô bản đồ nằm trên đĩa máy app (mất khi thay máy — chỉ ảnh hưởng tốc độ).
- Một DB chung cho mọi công ty: sao lưu / khôi phục là theo toàn hệ thống, không theo từng công ty.
