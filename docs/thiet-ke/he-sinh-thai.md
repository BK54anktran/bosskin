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
frontend/                app Nhân sự (giữ tên cũ để CI / triển khai hiện tại không vỡ)
apps/sales|warehouse|accounting/   app mới, mỗi app một pubspec.yaml, main.dart, router
```
App nào cũng phụ thuộc `bosskin_core` bằng `path`. Sửa `bosskin_core` thì CI build mọi app; sửa một app thì CI chỉ build app đó (`paths:`).

## Hiện trạng (đo ngày 07/11/2026)
- `frontend/lib`: core 42 file, data 67, widgets 37, screens 97, `l10n` (arb + sinh `AppLocalizations`).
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
