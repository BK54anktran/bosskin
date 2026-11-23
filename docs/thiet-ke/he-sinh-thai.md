# Hệ sinh thái nhiều app dùng chung một tài khoản (nháp, 07/11/2026)

Mục tiêu: thêm các app khác (Bán hàng, Kho, Kế toán) dùng chung tài khoản / công ty / phân quyền với BossKin Nhân sự,
mỗi app có **mã nguồn FE độc lập** và **triển khai riêng**.

## Quyết định của chủ dự án (07/11/2026)
- Một repo (monorepo), FE tách theo app. Mỗi app build + triển khai riêng (project Vibe Host + subdomain riêng).
- Đăng nhập: **mỗi app đăng nhập riêng**, cùng một tài khoản và cùng backend (không dùng cookie chung giữa subdomain).
  Token do từng app tự lưu như hiện nay, backend không đổi cách cấp token.
- Backend giai đoạn đầu giữ MỘT Spring Boot, mỗi app là một gói code riêng + mã quyền riêng + tính năng công ty riêng
  (`CompanyFeatures`, `FeatureRoutes`). Chưa tách dịch vụ.

## Cấu trúc FE đích
```
packages/bosskin_core/   phần dùng chung (đăng nhập, API, theme, l10n, phân quyền, widget chung, utils chung)
apps/hrm/                app Nhân sự (giữ tên cũ để CI / triển khai hiện tại không vỡ)
apps/sales|warehouse|accounting/   app mới, mỗi app một pubspec.yaml, main.dart, router
```
App nào cũng phụ thuộc `bosskin_core` bằng `path`. Sửa `bosskin_core` thì CI build mọi app; sửa một app thì CI chỉ build app đó (`paths:`).

## Hiện trạng (đo ngày 07/11/2026)
- `apps/hrm/lib`: core 42 file, data 67, widgets 37, screens 97, `l10n` (arb + sinh `AppLocalizations`).
- Phân tầng sạch: `core`, `data`, `widgets`, `l10n` **không** import `screens` → tách được mà không phải gỡ vòng phụ thuộc.
- 184 file dùng import tương đối, 106 file import `package:bosskin/l10n/...` → khi chuyển phải viết lại import (làm bằng script).

## Phân loại (đề xuất, chốt khi làm bước 1)
- **Vào `bosskin_core`** (chung mọi app): `core/config`, `core/theme`, `core/localization`, `core/map`, `core/constants`,
  `core/utils` (error, dialog, text, locale, time_input, company_*, file_*, default_text, maps_link, permission_labels),
  `data/services` (api, auth, company_feature, device, notification, profile, department, position),
  `data/models` (app_user, role, department, employee rút gọn), `data/repositories` (upload, geo, notification, company_setting, universal_excel),
  `widgets` chung (app_shell, app_drawer, app_dropdown, search_text_field, pagination_bar, status_badge, empty_state, date_field,
  permission_guard, collapsible_card, searchable_select_field, editable_rows_grid, import/export dialog, ...), `l10n` chung.
- **Ở lại app Nhân sự**: models / repositories / utils / widgets đặc thù lương, chấm công, ca, hợp đồng, KPI, sản phẩm, quy trình, máy chấm công,
  mọi `screens/*` hiện có.
- Chuỗi l10n: phần chung ở `bosskin_core`, mỗi app có `.arb` riêng cho chuỗi của nó (gộp lúc chạy).
- Điều hướng: `nav_menu` / `nav_access` hiện biết menu Nhân sự → tách thành khung chung + danh sách mục do từng app khai báo.

## Các bước (mỗi bước build + test xanh mới sang bước sau; làm trên `dev`)
1. Tách `packages/bosskin_core`, app Nhân sự dùng lại, hành vi không đổi (`flutter analyze`, `flutter test`, build web).
2. App Bán hàng trống dùng `bosskin_core`: đăng nhập chung, menu theo tính năng công ty.
3. CI + gói web + project Vibe Host theo từng app (`.github/workflows` lọc `paths`).
4. Backend: gói code + quyền + tính năng cho app đầu tiên.

## Việc cần chốt sau
- Danh mục dùng chung (khách hàng, nhà cung cấp, sản phẩm) nằm ở lõi backend.
- Quy tắc CLAUDE.md (mục "Stack", "Cấu trúc thư mục", CI) cập nhật sau bước 1.

---

# Kế hoạch sửa BossKin hiện tại (07/11/2026)

Nguyên tắc: **BossKin Nhân sự chạy bình thường suốt quá trình** — người dùng thử không thấy khác gì, không đổi API, không đổi giao diện, không migration phá cột.
Làm theo kiểu "bọc dần": mỗi giai đoạn chỉ di chuyển / thêm, không viết lại; xong giai đoạn nào thì build + test xanh và dừng lại được ở đó.

## Hiện trạng cần xử lý
- FE: một app, `core`/`data`/`widgets`/`l10n` không phụ thuộc ngược vào `screens` (đã đo) → tách an toàn.
  Nhưng `nav_menu`, `nav_access`, `permission_labels`, `app_shell`, router đang biết toàn bộ menu / màn Nhân sự.
- BE: tổ chức theo **tầng** (service 159, repository 69, entity 69, controller 55, dto 39), không theo module. Không đụng vào; app mới đi theo gói riêng.
  Chỗ chặn thêm app: danh mục tính năng (`core/CompanyFeatures`, `core/FeatureRoutes`, CI `check_features.py`) và danh mục quyền / nhóm quyền đang là danh sách duy nhất cho Nhân sự.
- CI / triển khai: một workflow `frontend-build.yml`, một gói web `bosskin-web.tar.gz`, một project Vibe Host Web.

## Giai đoạn 0 — Chuẩn bị an toàn (không đổi code chạy)
- Chốt "đường cơ sở": `flutter analyze` + `flutter test` + build web của `dev` xanh; ghi lại số cảnh báo hiện có và baseline `vi_literals`.
- Bộ ảnh đối chiếu: chụp 390×844 và 1280×800 các màn chính (đăng nhập, Tổng quan, Chấm công, Lương, Phân quyền, Cài đặt) trước khi tách; sau mỗi giai đoạn chụp lại và so — phải giống hệt.
- Nhánh: tất cả ở `dev`; không đưa lên `release` / `main` cho tới khi chủ dự án thử trên `dev` và đồng ý (quy tắc 1b, 1c).
- Tiêu chí dừng: bất kỳ bước nào làm CI đỏ hoặc ảnh đối chiếu khác → quay lại commit trước, không vá chồng.

## Giai đoạn 1 — Tách `packages/bosskin_core` (FE, không đổi hành vi) — **ĐÃ LÀM 07/11/2026 trên `dev`** (63 file; xem `tools/frontend/split_core.py`; analyze = đường cơ sở, 48 test xanh, build web + ảnh đối chiếu đạt)
1. Chốt danh sách file vào lõi (xem "Phân loại"); các file lẫn (vừa chung vừa Nhân sự) chia đôi trước: ví dụ `nav_menu`/`nav_access` → khung chung + mục Nhân sự, `permission_labels` → nhãn chung + nhãn nhóm quyền Nhân sự.
2. Tạo `packages/bosskin_core/pubspec.yaml` (phụ thuộc: flutter, riverpod, go_router, dio, secure_storage, shared_preferences, intl, flutter_localizations, firebase_*…), `apps/hrm/pubspec.yaml` thêm `bosskin_core: path: ../packages/bosskin_core`.
3. Di chuyển bằng script (`git mv`, giữ lịch sử), viết lại import: `package:bosskin/...` → `package:bosskin_core/...`, import tương đối băng qua ranh giới → import package. Script chạy lại được (idempotent) và có chế độ `--check`.
4. L10n: chuỗi chung sang lõi; app Nhân sự giữ `.arb` của mình và gộp delegate lúc chạy (kiểm tra `flutter gen-l10n` ở cả hai nơi; test `error_translations_test` đổi chỗ theo).
5. CI: `frontend-build.yml` thêm `packages/**` vào `paths`; `check_vi_literals.py` quét cả `packages/`, baseline giữ nguyên.
6. Kiểm: analyze + test + build web + so ảnh. Android: tạm hoãn (quy tắc 9) — không dựng APK; chỉ giữ nguyên các cặp file `_io/_stub` để bản di động còn biên dịch được khi quay lại.
- Rủi ro chính: import hàng trăm file, `part`/`export` lẫn, file có điều kiện `_web/_io/_stub` (giữ nguyên cặp file khi chuyển), `AppLocalizations` sinh mã. Giảm rủi ro: chuyển theo từng lát (config/theme → utils → services → models → widgets), mỗi lát một commit xanh.

## Giai đoạn 2 — Khung app có thể cắm module (FE)
- Định nghĩa trong lõi một "hợp đồng module": `AppModule { id, featureCode, menu items (nhãn l10n, icon, route, quyền cần), routes }`.
  App Nhân sự đăng ký các module hiện có bằng hợp đồng này (menu / route đang viết cứng chuyển dần sang khai báo, không đổi thứ tự / hiển thị).
- `app_shell`, `app_drawer`, router của lõi nhận danh sách module từ app. Menu vẫn lọc theo `AuthUser.hasFeature` + quyền như hiện nay.
- Kiểm: `grouped_nav_test`, `nav_access_test` giữ nguyên kết quả; ảnh đối chiếu menu desktop + điện thoại giống hệt.

## Giai đoạn 3 — Backend: chuẩn bị chỗ cho app mới (không đổi hành vi Nhân sự)
- Gói code mới theo module: `com.bosskin.sales.*`, `warehouse.*`, `accounting.*` (controller/service/entity/repository/dto trong từng gói). Không di chuyển code Nhân sự.
- Danh mục tính năng / quyền: thêm tính năng `SALES`, `WAREHOUSE`, `ACCOUNTING` (mặc định TẮT cho mọi công ty) vào `CompanyFeatures`; `FeatureRoutes` thêm `/api/v1/sales/**`… ; nhãn vi / en; nhóm quyền mới. CI `check_features.py` giữ xanh.
- Migration chỉ **thêm** (bảng mới, quyền mới), số tiếp `V74+`; không đổi bảng cũ. Danh mục dùng chung (khách hàng, nhà cung cấp, sản phẩm) tạo ở lõi BE (`partners`, `products`), có `company_id`, xoá mềm, quyền riêng.
- Không có API nào của Nhân sự thay đổi → app / bản APK cũ vẫn chạy.
- Kiểm: toàn bộ test BE hiện có xanh (CI), thêm test "tính năng mới tắt → 403 `error.company.feature_disabled`".

## Giai đoạn 4 — App thứ hai (Bán hàng, bản tối thiểu) để chứng minh kiến trúc
- `apps/sales/` dùng `bosskin_core`: đăng nhập (riêng từng app, cùng tài khoản), khung menu theo module, màn đầu tiên (khách hàng / sản phẩm).
- Phạm vi: chỉ đủ để chạy qua toàn đường ống (đăng nhập → quyền → API → hiển thị) — chưa cần nghiệp vụ đầy đủ.
- UI mới → quy trình duyệt ảnh trước khi commit như mọi thay đổi giao diện (quy tắc 7).

## Giai đoạn 5 — CI & triển khai theo từng app
- Tách workflow: `frontend-build.yml` (Nhân sự) giữ tên; thêm workflow cho từng app với `paths` riêng (`apps/<tên>/**` + `packages/**`). Sửa lõi → build mọi app.
- Mỗi app một gói web đăng release riêng (`bosskin-<app>-web.tar.gz`), một Dockerfile lấy gói đó, một project Vibe Host, một subdomain; `API_HOST` chung.
- Triển khai vẫn theo CLAUDE.md quy tắc 2b/2c: từ `main`, CI xanh, buổi tối, khi chủ dự án yêu cầu. App mới triển khai lần đầu không ảnh hưởng người dùng Nhân sự.
- Cập nhật `docs/runbook.md` + `CLAUDE.md` (Stack / Cấu trúc thư mục / Vận hành).

## Mức độ rủi ro & cách quay lại
| Giai đoạn | Ảnh hưởng người dùng | Quay lại |
|---|---|---|
| 0 | Không | — |
| 1 | Không (chỉ đổi chỗ code) | `git revert` cụm commit; chưa lên `main` nên prod không dính |
| 2 | Không (menu giống hệt) | revert |
| 3 | Không (chỉ thêm, tính năng tắt) | revert; migration chỉ thêm nên không cần khôi phục DB |
| 4–5 | Chỉ app mới | tắt tính năng theo công ty / không triển khai |

## Thứ tự đề xuất & khối lượng ước tính
1 → 2 → 3 (song song được với 2) → 4 → 5. Giai đoạn 1 là nặng nhất (nhiều file, cần Flutter SDK để kiểm; máy cloud hiện không có → dựa CI `dev` hoặc chạy trên máy dev của chủ dự án).

## Việc chủ dự án cần quyết
1. Ngoài Bán hàng, thứ tự làm tiếp: Kho → Kế toán (đề xuất).
2. Tên subdomain từng app (`sales.`, `kho.`, `ketoan.`?).
3. ~~APK riêng cho từng app~~ — chủ dự án chốt 07/11/2026: **chỉ làm web**, APK/app di động để sau, chỉ làm khi chủ dự án nói rõ đến "app" (CLAUDE.md quy tắc 9).

## Đổi tên thư mục `frontend/` → `apps/hrm/` (07/11/2026, theo yêu cầu chủ dự án)
- App Nhân sự nay ở `apps/hrm/` (cùng chỗ với các app sau: `apps/sales`, `apps/warehouse`…); gói dùng chung vẫn `packages/bosskin_core`. Tên workflow `frontend-build.yml` giữ nguyên.
- **Khi đưa lên `main`/triển khai:** project Vibe Host **Web** hiện lấy mã từ thư mục `frontend/` (Dockerfile ở `frontend/Dockerfile`). Sau khi gộp phải đổi đường dẫn gốc / Dockerfile của project đó sang `apps/hrm` (làm ở bảng điều khiển Vibe Host, rồi mới redeploy); chưa đổi thì build Web sẽ không tìm thấy thư mục. Gói web CI (`bosskin-web.tar.gz`) không đổi.

## Đổi `landing/` → `landing/hrm/` (07/11/2026, theo yêu cầu chủ dự án)
- Trang giới thiệu của BossKin Nhân sự nay ở `landing/hrm/`; các trang giới thiệu app khác sau này nằm cạnh (`landing/sales/`, …), mỗi trang một Dockerfile / project Vibe Host riêng. URL công khai không đổi (nginx phục vụ nội dung của `landing/hrm/` ở gốc `bosskin.io.vn`).
- Bộ sinh trang (`tools/landing/*`, `help/tools/build_help.py`) giữ tên thư mục cũ nhưng ghi vào `landing/hrm/`; CI `site-check.yml` đã trỏ theo.
- **Khi triển khai:** project Vibe Host **Home** hiện lấy mã từ `landing/` (Dockerfile `landing/Dockerfile`) → sau khi gộp lên `main` phải đổi đường dẫn gốc / Dockerfile sang `landing/hrm`. Gói trợ giúp `help-latest` do CI đăng, không đổi.


## Tiến độ backend (07/11/2026)
- Bước 1 xong: Maven nhiều module (parent + `hrm`). Bước 2a xong (commit này): tách `backend/core` (98 file: danh tính, bảo mật, thông báo, nhật ký, i18n, Excel chung); `hrm` phụ thuộc `core`; không đổi schema, không đổi API.
- Còn lại của bước 2: chuyển `AuthService`, `CompanyService`, `RoleService`, controller người dùng / phòng ban / chức vụ sang lõi sau khi có điểm mở rộng (hook lập công ty → `DocumentService.createDefaultTypes`; đăng ký tính năng / quyền / đường dẫn theo module thay `CompanyFeatures` / `FeatureRoutes` cứng; đăng ký dọn dữ liệu cho `RetentionService`). Bước 4: tách `Employee` tối thiểu + `SalaryGrade` về `hrm`.
- **Bước 2b xong (07/11/2026, nhánh `dev`)**: thêm 3 điểm mở rộng ở lõi (`CompanyCreatedHook`, `PositionUsage`, `UserAccountSync`) và chuyển 26 file (Auth / Company / Role / Department / SystemAdmin service + controller người dùng, phòng ban, chức vụ… + DTO). Lõi nay 124 file. Kiểm chứng chạy thật: tạo công ty mới qua API → hook cấp đúng 6 loại tài liệu; "Đồng bộ từ nhân viên" qua `UserAccountSync` trả 200 (24 nhân viên); đăng nhập + 8 API khác 200. Chưa kiểm ở API: chặn xoá chức vụ đang dùng (`PositionUsage`) — chỉ kiểm bean được nạp; còn lại nhờ test tích hợp trên CI.
- Còn nợ cho "lõi sạch": đăng ký tính năng / quyền / đường dẫn theo module (thay `CompanyFeatures` / `FeatureRoutes` cứng), đăng ký dọn dữ liệu cho `RetentionService`, tách `Employee` tối thiểu + `SalaryGrade` về `hrm` (bước 4, có migration → cần chủ dự án đồng ý lúc làm).
- **Bước 2c xong (07/11/2026, nhánh `dev`)**: danh mục tính năng, bảng đường dẫn → tính năng, quy tắc mã quyền → tính năng và tương thích gói cũ chuyển thành điểm mở rộng `core/FeatureModule` (ServiceLoader). Nhân sự cài `hrm/HrmFeatureModule` (+ `CompanyModules` chuyển sang `hrm`); lõi không còn tự khai báo tính năng nào. Module mới chỉ cần một lớp `FeatureModule` + một dòng ở `META-INF/services`. Bắt được và sửa một lỗi vòng khởi tạo (`FeatureRoutes` ↔ `FeatureModules`) nhờ test `CompanyFeaturesCatalogTest`. Kiểm chứng chạy thật: 40 tính năng + 7 gói cũ vẫn trả đúng; tắt KPI → `/kpi/**` 403 `error.company.feature_disabled`, bật lại thì chỉ còn công tắc công ty (`error.kpi.disabled`); luật "cần" và luật riêng ATT_SELF vẫn báo `feature_requires` / `feature_requires_any`.
- Còn lại: đăng ký dọn dữ liệu cho `RetentionService`; tách `Employee` tối thiểu + `SalaryGrade` về `hrm` (bước 4); công tắc cũ của nhân sự trong `Company` / `User` (`kpiActive()`…) còn ở lõi.
- **Công tắc cấp module (V74, 07/11/2026, nhánh `dev`)**: system admin bật / tắt cả module (HRM, SALES, WAREHOUSE…) cho từng công ty; mặc định công ty mới và công ty cũ chưa chọn = chỉ HRM (`FeatureModule.defaultEnabled`). Lưu ở `companies.enabled_modules` (NULL = mặc định, `-` = tắt hết); module tắt ⇒ mọi tính năng của nó tắt (route 403 `error.company.feature_disabled`, quyền bị ẩn), công tắc từng tính năng giữ nguyên để bật lại module không phải chọn lại. Kiểm chứng chạy thật: công ty cũ → `appModules=[HRM]`, 40 tính năng; module lạ → 400 `module_invalid`; tắt HRM → đăng nhập trả `appModules=[]`, `features=0`, `/payrolls` + `/attendances/**` 403, `/employees` + `/roles` (lõi) vẫn 200; bật lại → khôi phục đủ 40; công ty mới → `[HRM]`. Giao diện (khối "Module" ở hộp Sửa công ty, màn "công ty chưa kích hoạt module" ở `ModuleNotActivated`, nhãn nhật ký, `AuthUser.appModules` / `hasAppModule`) đã được chủ dự án duyệt ảnh 07/11/2026 và vào `dev`; ảnh tư liệu `docs/hinh-anh/2026-11-07-cong-tac-module/`; trợ giúp `help/src/21-quan-tri-he-thong.md` (+ en). Cùng đợt sửa chữ phụ / tên nhóm tính năng bị tô trắng trên nền sáng ở hộp Sửa công ty.
- **Bản khung Kho để thử triển khai (07/11/2026)**: `backend/app` (lắp ráp jar, hrm không còn là module đóng gói), `backend/warehouse` (chỉ khai báo module `WAREHOUSE`, mặc định tắt), `apps/warehouse` (đăng nhập + một màn), workflow `warehouse-build.yml` đăng gói web lên release `web-warehouse-latest`, `apps/warehouse/Dockerfile`. Project Vibe Host riêng + subdomain do chủ dự án tạo khi triển khai.
- **Module tiếp theo: Kho (07/11/2026)** — chủ dự án chốt làm Kho trước Bán hàng / Kế toán; thiết kế ở `docs/thiet-ke/warehouse.md` (đã chốt các quyết định ở mục 9 ngày 23/11/2026 trên nhánh `warehouse-dev`: hai loại hàng sản phẩm / vật tư, BOM một cấp, phiếu nhập / xuất / chuyển / tồn, phạm vi theo kho; bước 0 tách `backend/app` đã xong).
