# Trang giới thiệu + video BossKin

Trang tĩnh (`index.html` + `assets/`), không cần build. Máy dev Windows: `dev\start.cmd landing` (hoặc `dev\start.cmd` chạy tất cả)
→ http://localhost:8099. Máy khác: `python3 -m http.server -d landing 8099`.

## Cấu hình trước khi đăng
Sửa `window.BOSSKIN` trong `site-config.js` (dùng chung cho trang giới thiệu và trang trợ giúp `/help/`):

| Khoá | Ý nghĩa |
|---|---|
| `appUrl` | Link nút "Đăng nhập" tới app web. Để trống thì ẩn nút (khi app chưa lên mạng) |
| `apiUrl` | Backend BossKin nhận form dùng thử (vd `https://api.ten-mien.vn`, phải có trong `CORS_ALLOWED_ORIGINS`). Ưu tiên cao nhất |
| `supabaseUrl`, `supabaseKey` | Khi chưa có `apiUrl`: form ghi vào bảng `trial_requests` trên Supabase (khoá publishable, RLS chỉ cho THÊM). Phải có `apiUrl` hoặc Supabase, không thì form báo lỗi |
| `contactEmail` | Email liên hệ hiện ở mục dùng thử (tuỳ chọn) |
| `contactPhone` | Số điện thoại / Zalo hiện ở mục dùng thử và chân trang (để trống thì ẩn) |
| `facebookUrl`, `tiktokUrl`, `youtubeUrl` | Link trang mạng xã hội, hiện thành biểu tượng ở chân trang (để trống thì ẩn) |

Số liệu trên trang lấy từ hệ thống thật: duyệt công 300 NV × 22 ngày đo được 47–50 giây (`docs/pilot-2026-10.md`),
8 báo cáo Excel, BHXH 8% / BHYT 1,5% / BHTN 1% + thuế TNCN luỹ tiến. Đổi tính năng thì sửa trang theo (quy tắc 2).

## Yêu cầu dùng thử trên Supabase (đang dùng, 10/2026)
- Project Supabase `bosskin` (`apcppqwwnoyliwlhqtyx`), bảng `public.trial_requests` — cấu trúc ở `supabase/001_trial_requests.sql`.
- Trang chỉ được thêm dòng (RLS + quyền theo cột); trigger chuẩn hoá số điện thoại, bỏ qua trùng số trong 10 phút, tối đa 5 lượt/IP/giờ.
- Xem / xử lý: app BossKin `/admin` → tab **Yêu cầu dùng thử** (backend đọc Supabase khi `backend/.env` có `SUPABASE_URL` + `SUPABASE_SECRET_KEY`),
  hoặc Supabase Dashboard → **Table Editor → trial_requests**.
- `apiUrl` để trống: mọi nơi (kể cả `localhost:8099`) đều ghi vào Supabase — một nguồn duy nhất.
- **Thông báo khi có yêu cầu mới (từ 29/10/2026): do backend BossKin gửi**, Supabase không còn gửi email (đã gỡ trigger `trial_requests_notify` + Edge Function `notify-trial-request`, xem `supabase/005_drop_trial_requests_notify.sql`). Đội nhận email + Discord (`NOTIFY_EMAIL_TO`, `NOTIFY_DISCORD_WEBHOOK_URL`), khách nhận thư cảm ơn — cần `apiUrl` đặt trong `site-config.js` (form gửi qua API; để trống thì form ghi thẳng vào Supabase và **sẽ không có thông báo nào**).

**Đăng ký dùng thử tự động (V57):** form gửi `language` + bắt buộc email; backend gửi email có liên kết tới `kich-hoat.html` (trang kích hoạt: đọc `?t=<token>&lang=`, gọi
`/api/v1/public/trial-signups/preview|activate` qua `apiUrl`, khách tự đặt mật khẩu → tạo công ty dùng thử 30 ngày). Cần `apiUrl` (không để Supabase trực tiếp), CORS, SMTP và `TRIAL_AUTO_SIGNUP=true` (xem `docs/runbook.md`).
Chưa bật thì form vẫn chạy như cũ (chỉ lưu yêu cầu để gọi lại) nhưng ghi chú "thông tin tài khoản gửi qua email" trên form chưa đúng — chỉ đăng trang lên khi đã bật.

Khi backend lên mạng: đặt `apiUrl` (và `appUrl`) trong `site-config.js`, thêm tên miền trang vào `CORS_ALLOWED_ORIGINS` — form chuyển sang lưu vào BossKin.

## File cài Android trên trang (nút "Tải cho Android", 11/10/2026)

- Nút ở mục **Cài đặt** tải `apkUrl` trong `site-config.js` = file `bosskin.apk` của release **`app-latest`** ở repo công khai `BK54anktran/bosskin-releases` (CI chép sang từ repo mã nguồn). `apkUrl` trống → nút
  chuyển sang hướng dẫn thêm lối tắt trình duyệt. iPhone luôn là hướng dẫn "Thêm vào MH chính" (Apple không cho trang web tự cài; bảng chia sẻ mở từ JavaScript `navigator.share` KHÔNG có mục này — thử trên iPhone thật 23/10/2026): nút "Mở BossKin" mở app kèm `?cai-dat=1` → thanh "Xem hướng dẫn" → hướng dẫn từng bước của thư viện add-to-homescreen (tự lưu ở `frontend/web/add-to-homescreen/`, xem README ở đó).
- **Tạm ẩn file cài (23/10/2026):** `apkUrl` đang để trống vì app còn sửa nhiều, không để người dùng tải file liên tục — cần mở lại thì điền lại URL ghi trong chú thích ở `site-config.js`.
  Khi trống, nút Android mở hộp "Cài BossKin trên Android" → nút **Cài đặt** mở `app.bosskin.io.vn/login?cai-dat=1`; `frontend/web/index.html` bắt `beforeinstallprompt` và hiện thanh
  "Cài đặt" một chạm (Chrome tự hỏi xác nhận). Chỉ hiện khi có `?cai-dat` và chưa chạy dạng ứng dụng; trình duyệt không hỗ trợ (Firefox…) dùng hướng dẫn thủ công trong hộp thoại.
- **Khoá ký phát hành** nằm trên máy dev, KHÔNG có trong repo: `frontend/android/app/release.jks` + `frontend/android/key.properties`
  (mật khẩu). Mất hai file này thì mọi người dùng phải gỡ app cài lại mới cập nhật được → sao lưu ra nơi an toàn.
  Bản sao của khoá nằm ở GitHub Secrets `ANDROID_KEYSTORE_BASE64` / `_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` (đưa lên bằng API, 11/10/2026).
- Ra bản mới: tăng `version` trong `frontend/pubspec.yaml`, push `main`, rồi chạy tay workflow **Frontend build** (Run workflow, tích ô **apk**) — build, ký và thay `bosskin.apk` ở release `app-latest`
  (số build = số lần chạy workflow nên Android luôn coi là bản mới hơn). Build tay trên máy dev vẫn được: `flutter build apk --release --dart-define=API_HOST=https://api.bosskin.io.vn`.

## Đa ngôn ngữ vi / en (17/10/2026)
- `landing/index.html` là bản tiếng Việt (nguồn). Bản tiếng Anh `landing/en/index.html` (https://bosskin.io.vn/en/) **sinh tự động**, không sửa tay:
  `python3 tools/landing/build_i18n.py` (từ `index.html` + bảng `landing/i18n/en.json`: câu tiếng Việt → câu tiếng Anh, khoá gộp khoảng trắng).
  Sửa chữ trong `index.html` → thêm / sửa dòng cùng khoá trong `en.json` rồi chạy lại; chữ Việt chưa có bản dịch thì script báo lỗi. CI `site-check.yml` chạy `--check`.
- Menu đầu trang (Cài đặt, Video, … Trợ giúp) khai báo **một chỗ** ở `tools/landing/chrome.py` (`NAV`), dùng cho cả trang giới thiệu (`build_i18n.py` ghi lại `<nav class="links">` trong `index.html`)
  và trang trợ giúp (`build_help.py`): thêm / đổi mục menu ở đó rồi chạy cả hai script. CSS đầu trang vẫn là hai bản (`index.html`, `help/tools/help.css`) — đổi kiểu thì sửa cả hai.
- Chuỗi trong JS (lỗi form, "Đang gửi…", dòng liên hệ) nằm trong `TXT` / `ERR` của `index.html`, chọn theo `<html lang>`; form gửi `Accept-Language` theo trang.
- Chọn ngôn ngữ bằng danh sách thả xuống (`<details class="lang-dd">`, không cần JS) ở thanh trên cả trang giới thiệu và trợ giúp; danh sách ngôn ngữ nằm ở `LANGS` trong `tools/landing/chrome.py`.
  **Thêm ngôn ngữ mới** (vd. `ja`): thêm `('ja', '日本語')` vào `LANGS`, tạo `landing/i18n/ja.json` (khoá tiếng Việt → câu mới, copy từ `en.json`) và `help/src-ja/`, rồi mở rộng `build_i18n.py` / `build_help.py` (hiện đang cố định `en`: tham số hoá theo `LANGS`), `check_sitemap.py`, Dockerfile (`help/ja`).
- Lựa chọn ngôn ngữ; nhớ trong `localStorage` (`bk_lang`), trang tiếng Việt chỉ tự chuyển sang `/<mã>/` khi người dùng đã chọn English (không dò ngôn ngữ trình duyệt để khỏi ảnh hưởng SEO).
  Cả hai trang có canonical riêng + `hreflang` vi / en / x-default; `/en/` có trong sitemap.
- Trang trợ giúp `/help/`, ảnh chụp màn hình và video vẫn tiếng Việt (chưa có bản Anh).

## SEO: sitemap.xml, robots.txt, Google Search Console (12/10/2026)

- `sitemap.xml` **sinh tự động** bởi `python3 help/tools/build_help.py` (trang chủ + `/help/` + 22 trang trợ giúp, URL đúng bằng canonical
  của từng trang) — không sửa tay. `robots.txt` viết tay: cho phép toàn trang + dòng `Sitemap:`. `404.html` có `noindex`.
  Ứng dụng (`app.`) và API (`api.`) là tên miền riêng, không nằm trong sitemap này. Kiểm: `python3 tools/ci/check_sitemap.py` (CI `site-check.yml`).
- Nginx trả `sitemap.xml` kiểu `application/xml`.
- Sau khi deploy: `curl -sI https://bosskin.io.vn/sitemap.xml` (200, `application/xml`), `curl -s https://bosskin.io.vn/robots.txt`.
  Search Console (thuộc tính `bosskin.io.vn`) → Lập chỉ mục → Sơ đồ trang web → gửi `https://bosskin.io.vn/sitemap.xml`;
  Kiểm tra URL → Yêu cầu lập chỉ mục cho `/` và `/help/`. Google tự quyết định có lập chỉ mục và khi nào; xem báo cáo Trang để biết lý do bị loại.

## Host trên Vibe Host (host duy nhất từ 12/10/2026, đã gỡ Netlify)

Website Docker từ thư mục `landing/` (`landing/Dockerfile` + `nginx.conf`): Nginx phục vụ trang giới thiệu, trang trợ giúp được lấy từ
`help/` trên nhánh `main` của GitHub lúc build và đặt ở `/help/`. Không chép `video/`, `supabase/`, `social/`, `README.md` (`.dockerignore`).
Sửa `help/` → triển khai lại website này để cập nhật. Form dùng thử ghi Supabase.

## Video đầy đủ `assets/bosskin-gioi-thieu.mp4` (~90 giây, 1080p, giọng Hoài My, phụ đề in sẵn; trang dẫn link phụ)
Dựng lại toàn bộ bằng các script trong `video/` (chạy trên môi trường thử riêng, **không** chạy vào DB dev/prod):

1. Backend + bản web (`flutter build web`, phục vụ ở `localhost:3000`) trên DB thử trống hoặc DB thử riêng.
2. `python3 video/seed_demo.py http://localhost:8080 <email system admin> <mật khẩu>` — tạo công ty hư cấu
   "Nội thất An Phát" (24 NV, ca, phép, công tháng trước đã chốt, lương đã trả). Khoá 2FA system admin lưu ở `video/.demo-totp` (không commit).
3. `python3 video/prep_scenes.py` — mẫu xoay ca, đơn đổi ca, ca hôm nay cho cảnh chấm công điện thoại (chạy ngay trước bước 4).
4. Chụp màn hình: `capture_phone.py <thư mục ảnh>`, rồi `capture_desktop.py <thư mục ảnh> views|leave|payroll|profile`,
   cuối cùng `capture_desktop.py <thư mục ảnh> approve` (bước này duyệt công thật trên DB thử).
5. Lồng tiếng: sửa lời ở `video/script.json`, chạy `python3 video/tts.py video/script.json <thư mục giọng>` (cần `pip install edge-tts`).
6. `python3 video/make_video.py <thư mục ảnh> <thư mục giọng> landing/assets/bosskin-gioi-thieu.mp4` — dựng chuyển động,
   con trỏ, phụ đề, nhạc nền tổng hợp (không bản quyền). Xem trước vài khung: thêm `--frames 5,20,40`.

Đổi giao diện app thì chụp lại (bước 4) — toạ độ bấm trong `capture_*.py` và `make_video.py` là toạ độ CSS của bản web hiện tại.
Poster video: `ffmpeg -ss 9.6 -i assets/bosskin-gioi-thieu.mp4 -frames:v 1 assets/video-poster.jpg`.

## Video chính trên trang `assets/bosskin-reel.mp4` (~51 giây, 16:9, nền tối, nhạc + giọng nam Nam Minh; poster `reel-poster.jpg`)
Cùng bộ ảnh chụp ở trên. Lời đọc ở `video/script_reel.json`:
`python3 video/tts.py video/script_reel.json <thư mục giọng>` rồi
`python3 video/make_reel.py <thư mục ảnh> <thư mục giọng> landing/assets/bosskin-reel.mp4` (xem trước: thêm `--frames 5,20`).
Bản dọc 9:16 cho Reels / TikTok / Shorts (cùng giọng, nhạc, cảnh; không đưa lên trang): `python3 video/make_reel_vertical.py <thư mục ảnh> <thư mục giọng> <file .mp4>`
(chừa vùng an toàn trên ~220 px, dưới ~380 px cho chữ/nút của app). Bản đã dựng để đăng mạng xã hội lưu ngoài repo (`marketing/facebook/`).
Đổi lời / dựng lại thì tạo lại phụ đề `assets/bosskin-reel.vi.vtt` (thời điểm = đầu cảnh + 0,35 s, dài bằng file giọng — cùng cách tính độ dài cảnh trong `make_reel.py`).

## Màu chữ, khả năng tiếp cận, tốc độ
- Chữ nhấn dùng token `--accent` (sáng `#1d4ed8`, tối `#8ab4ff`), không dùng `--blue` cho chữ — `--blue` chỉ làm nền nút. Chữ phụ `--muted` đạt ≥ 4,5:1 trên cả `--bg` và `--bg-soft` ở hai chế độ màu.
- Nội dung chính nằm trong `<main>`; video có phụ đề `<track kind="captions">`.
- Ảnh chụp màn hình có bản nhỏ `*-w800.webp` / `*-w360.webp` (srcset), ảnh dưới màn hình đầu `loading="lazy"`, poster video dạng webp, font Google tải không chặn hiển thị. Thay ảnh thì tạo lại bản nhỏ cùng tên.


## Bài đăng hằng ngày (Facebook + TikTok qua Metricool)
- `video/make_post.py <spec.json> <thư mục ra>` → ảnh `.jpg` + video ngắn `.mp4` 9:16 (mô tả spec ở đầu file;
  ảnh giao diện lấy từ `video/shots/*.webp` — d_* màn hình máy tính, p_* điện thoại; lồng tiếng tuỳ chọn bằng edge-tts `vi-VN-NamMinhNeural`).
- Media đăng lên bucket công khai `social` của Supabase `bosskin` (`supabase/003_social.sql`): task trên cloud tải lên bằng khoá publishable vào
  thư mục bí mật `auto-…/<ngày>/` (chỉ thêm mới, jpg/mp4). Nhật ký bài: bảng `public.social_posts`.
- Một scheduled task của Claude chạy mỗi sáng: chọn chủ đề (tính năng BossKin hoặc tin/quy định nhân sự – lương Việt Nam có nguồn),
  dựng bài, upload, rồi hẹn giờ đăng qua Metricool (brand BossKin: Trang Facebook + TikTok `bosskin_hrm`). Không cần bật máy tính.
- Chạy hoàn toàn trên cloud: `video/tts_edge.py "<lời>" vo.mp3` lồng tiếng chỉ bằng thư viện chuẩn Python (không cần pip edge-tts).
  Bộ dựng đóng gói sẵn ở `https://bosskin.io.vn/social/kit.tar.gz` (giải nén ra đúng cấu trúc repo). Sửa script/ảnh thì đóng gói lại:
  `tar czf landing/social/kit.tar.gz landing/video/{make_post.py,make_reel_vertical.py,make_reel.py,script_reel.json,tts_edge.py,shots} frontend/assets/images/bosskin_icons/round_512x512.png`

## SEO (25/10/2026)
- `<title>` / mô tả meta nhắm cụm "chấm công bằng GPS"; JSON-LD ở `<head>`: `Organization` + `SoftwareApplication` (viết tay trong `index.html`) và `FAQPage` **sinh tự động** từ mục Hỏi đáp
  giữa hai dấu `<!--ld-faq-->…<!--/ld-faq-->` (do `tools/landing/build_i18n.py` đồng bộ; CI `--check` báo lệch). Thêm / sửa câu hỏi ở `index.html` rồi thêm bản dịch vào `i18n/en.json` và chạy lại script.
  Bản `/en/` dịch cả JSON-LD qua `en.json` (đặt `inLanguage`, `url` về `/en/`).
- Thêm trang công khai mới → thêm vào `write_sitemap` ở `help/tools/build_help.py` (xem `tools/ci/check_sitemap.py`).
- Trang chuyên đề SEO (chỉ tiếng Việt, tự dựng): nội dung ở `tools/landing/topics/<slug>.html`, danh sách `TOPICS` + dựng bằng `python3 tools/landing/build_topics.py` → `landing/<slug>/index.html`
  (CSS lấy nguyên khối `<style>` của trang chủ, menu từ `chrome.NAV`, JSON-LD `Article` + `BreadcrumbList`); URL tự vào sitemap (`build_help.py`), CI `site-check.yml` chạy `--check`.
  Chỉ nêu tính năng đang có thật; không viết số liệu / so sánh đối thủ không kiểm chứng được.
- Các bài chuyên đề hiện có (tools/landing/topics/): `cham-cong-bang-gps`, `cham-cong-ca-dem-ca-gay-ca-linh-hoat`, `chuyen-du-lieu-cham-cong-tu-excel`, `tinh-luong-bhxh-thue-tncn`, `quan-ly-nghi-phep-va-duyet-don`.
  Mỗi bài dẫn tới nhau ở mục liên quan và được trang chủ liên kết ở khối tính năng tương ứng. Viết bài mới: chỉ nêu điều đối chiếu được với trợ giúp / mã nguồn, không số liệu khách hàng hay so sánh đối thủ; không tạo nhiều trang mỏng.
- Ảnh trong bài: viết `{{img:/assets/x.webp|mô tả (alt)|chú thích}}` trong file nguồn; `build_topics.py` tự đọc kích thước thật (width / height, ảnh lười tải) và báo lỗi nếu thiếu file. Chỉ dùng ảnh trong `landing/assets/` hoặc `help/img/` (dữ liệu hư cấu "Nội thất An Phát", không dùng ảnh có dữ liệu thật).
- Bản tiếng Anh của bài: `tools/landing/topics-en/<slug Việt>.html` (viết tay, cùng tên file), metadata + slug tiếng Anh ở dict `EN` trong `build_topics.py` → `landing/en/<slug-en>/index.html`
  (canonical riêng, `hreflang` vi / en / x-default hai chiều, menu đổi ngôn ngữ, JSON-LD `inLanguage: en`). Sửa bài Việt thì sửa luôn bản Anh. Trang chủ có mục "Bài viết" (`#bai-viet`, 5 thẻ) và mục menu
  "Bài viết / Articles" (`chrome.NAV`); `build_i18n.py` đổi liên kết bài ở trang `/en/` sang bản tiếng Anh. Sitemap có cả hai ngôn ngữ (`build_help.py`).


## Trang corporate (công ty) — 30/10/2026, nhánh `dev`
- Trang giới thiệu CÔNG TY (không chỉ HRM): `landing/corporate/index.html` (vi, `/corporate/`) + `landing/corporate/en/index.html` (`/corporate/en/`), kiểu đơn sắc lấy nhịp bố cục từ linear.app
  (chữ lớn, đường kẻ mảnh, nhãn `FIG`, mega menu, tab hệ sinh thái). Màu chỉ trắng / đen / xám (biến `:root` ở `corporate.css`), không xanh / tím / gradient màu.
- **Sinh tự động, không sửa tay file HTML**: nội dung vi + en nằm ở `tools/landing/build_corporate.py` (bảng `C['vi']` / `C['en']`), kiểu ở `landing/corporate/corporate.css`, hành vi ở `corporate.js`.
  `python3 tools/landing/build_corporate.py` dựng lại; CI `site-check.yml` chạy `--check`.
- Trung thực nội dung: chỉ HRM, Workflow (module trong HRM) và App được ghi là đã có; ERP, POS, Finance, BI ghi **Lộ trình · chưa phát hành**, không có trang chi tiết. Thêm năng lực mới → sửa bảng nội dung cùng lúc.
  Ảnh sản phẩm là ảnh app thật hiển thị đơn sắc bằng CSS; hình ngành là line-art (chưa có ảnh chụp thực tế được phép công bố). Mục Đội ngũ / Tuyển dụng chưa có tên người, chưa có vị trí tuyển.
- Đang `noindex` và KHÔNG có trong sitemap: trang chủ `/` vẫn là trang bán HRM. Khi chủ dự án duyệt thay trang chủ: chuyển trang HRM sang đường dẫn riêng (cập nhật `build_i18n.py`, `chrome.py`, `build_topics.py`, `build_help.py`, `check_sitemap.py`, canonical / hreflang),
  đặt corporate làm `/`, bỏ `noindex`, thêm vào `write_sitemap` + `check_sitemap.py`. Liên kết "BossKin HRM" ở trang corporate trỏ `/` (`hrm_url` trong bảng nội dung) — đổi theo.
- Xem thử: `python3 -m http.server -d landing 8123` → http://localhost:8123/corporate/.
