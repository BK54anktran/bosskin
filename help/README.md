# Trang trợ giúp BossKin

Hướng dẫn sử dụng cho người dùng cuối (web desktop), chia theo vai trò, mỗi chức năng có các bước kèm ảnh chụp màn hình đánh dấu.
Là HTML tĩnh, đăng cùng trang giới thiệu ở `/help/`: image Docker của website (`landing/hrm/Dockerfile`, Vibe Host) lấy `help/*.html` và `help/img/`
từ nhánh `main` lúc build — sửa xong, push `main` rồi triển khai lại website trên Vibe Host. Muốn host riêng thì đưa các file đó lên host tĩnh bất kỳ.

```
help/
  index.html, <trang>.html   ← kết quả dựng (commit cùng nguồn để host thẳng từ repo)
  img/<id>.webp              ← ảnh chụp đã đánh dấu (WebP, 1440×900 @1.5x)
  src/NN-<trang>.md          ← nội dung, sửa ở đây
  tools/                     ← dựng trang, seed dữ liệu mẫu, chụp ảnh
```

## Bản tiếng Anh (17/10/2026)
`help/src-en/NN-<trang>.md` (cùng tên file với `src/`, `group:` = Getting started | Employee | Manager | HR | Accounting | Administration | Support,
hộp lưu ý `Note:` / `Tip:` / `Important:`) → `help/en/*.html` (https://bosskin.io.vn/help/en/…, canonical + hreflang vi / en, nút VI / EN ở đầu trang).
`build_help.py` dựng cả hai ngôn ngữ; chữ khung trang dịch bằng bảng `EN_CHROME` trong script. Neo liên kết trong trang Anh = slug của **tiêu đề tiếng Anh**.
Sửa trang tiếng Việt → sửa luôn bản `src-en` cùng tên (CI `check_sitemap.py` báo lệch tên file). Ảnh chụp giao diện tiếng Anh nằm ở `help/img-en/` (cùng id với `img/`); trang EN dùng ảnh `img-en` nếu có, không thì ảnh `img` tiếng Việt
(hiện còn `admin-tab-1…6` của cổng /admin, cần 2FA nên chưa chụp). Chụp lại: `HELP_LANG=en python3 help/tools/capture.py <chương>` (môi trường thử như mục "Chụp lại ảnh";
nhãn tiếng Việt trong `capture.py` tự đổi sang tiếng Anh qua `app_vi/en.arb` + `help/tools/en_labels.json` khi tên không khớp; cần `tesseract-ocr`, Chromium: `HELP_CHROMIUM`).

## Sửa nội dung

1. Sửa / thêm `help/src/NN-<trang>.md`. Phần đầu file:

   ```
   ---
   title: Tiêu đề trang
   group: Bắt đầu | Nhân viên | Quản lý | Nhân sự | Kế toán | Quản trị | Hỗ trợ
   who: Ai dùng
   summary: Một câu mô tả (hiện ở trang chủ và kết quả tìm kiếm)
   ---
   ```

   Số `NN` quyết định thứ tự; tên trang (`slug`) là phần sau, dùng để liên kết (`[xem](nghi-phep-ca-nhan.html#muc)`).
   Ảnh: `![Chú thích](img:<id>)`. Video: `![Video: chú thích](video:<id>)` (file `help/video/<id>.mp4` + `<id>.jpg` ảnh bìa; chỉ bản tiếng Việt). Thêm / thay clip → `python3 help/tools/video_meta.py` (ghi `meta.json`: thời lượng, ngày đăng) rồi dựng lại. SEO video: `build_help.py` tự gắn JSON-LD `VideoObject` vào `<head>` trang và `<video:video>` vào `landing/hrm/sitemap.xml` (CI `check_sitemap.py` kiểm file, tiêu đề, mô tả, nhúng đủ). Hộp lưu ý: `> **Lưu ý:** …` (hoặc `Mẹo:`, `Quan trọng:`).
2. `python3 help/tools/build_help.py` (cần `pip install markdown`) — sinh lại toàn bộ HTML + chỉ mục tìm kiếm, gắn `<link rel="canonical">`
   (`https://bosskin.io.vn/help/<slug>.html`, trang chủ trợ giúp `/help/`) và sinh lại `landing/hrm/sitemap.xml` (`<lastmod>` = commit gần nhất
   của file nguồn, file đang sửa = hôm nay). Commit cả `landing/hrm/sitemap.xml`; CI `site-check.yml` chạy `tools/ci/check_sitemap.py`.
3. Mở `help/index.html` kiểm tra.

Khi đổi giao diện / luồng của một màn, sửa trang trợ giúp tương ứng và chụp lại ảnh trong cùng commit.

## Chụp lại ảnh

Chỉ chạy trên **môi trường thử riêng** (DB riêng, ví dụ MySQL trong Docker) — các script tạo công ty mẫu và dữ liệu thật qua API.
Không chạy vào DB dev hay prod.

1. Dựng backend trên DB trống (bật `BOOTSTRAP_SYSADMIN_*`, `DOCUMENTS_STORAGE=local`) và bản web (`flutter build web`, phục vụ cổng 3000).
2. Dữ liệu mẫu — công ty hư cấu "Nội thất An Phát" (dùng chung với video giới thiệu):

   ```bash
   python3 landing/hrm/video/seed_demo.py http://localhost:8080 <email sysadmin> <mật khẩu sysadmin>
   python3 landing/hrm/video/prep_scenes.py            # nếu cần cảnh như video
   DEMO_API=http://localhost:8080 python3 help/tools/seed_help_extra.py
   ```

3. Chụp (Playwright + Chromium; OCR dự phòng cần `tesseract-ocr` + gói `vie`, `pytesseract`, `Pillow`):

   ```bash
   cd help/tools
   python3 capture.py all                 # hoặc tên chương: ca_nhan cham_cong luong …
   python3 montage.py /tmp/xem.png payroll-list payslip   # ghép ảnh để duyệt nhanh
   ```

   Biến môi trường: `HELP_WEB` (mặc định `http://localhost:3000`), `HELP_PW` (mật khẩu tài khoản mẫu), `HELP_IMG` (thư mục ảnh ra).
   Ảnh thô và bản dump semantics ở `tools/.raw/` (không commit). `explore.py <email> <route…>` in nhãn semantics của một màn để viết
   bước chụp mới.

Ảnh dùng giờ máy lúc chụp; dữ liệu mẫu tính theo "hôm nay" nên chụp lại sẽ ra ngày mới, nội dung giữ nguyên.
