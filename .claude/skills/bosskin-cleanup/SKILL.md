---
name: bosskin-cleanup
description: >
  Dọn dẹp và tổ chức lại cấu trúc source Bosskin: tìm code / tệp / khoá l10n không dùng, hàm hoặc widget trùng,
  file sai tầng (core↔hrm, bosskin_core↔apps), tệp rác hoặc nhị phân bị commit, hạ baseline CI.
  Dùng khi chủ dự án nói "dọn code", "xoá code thừa", "tổ chức lại thư mục", "refactor cấu trúc", "giảm core purity".
  Mặc định chỉ AUDIT (chỉ đọc), chỉ sửa sau khi chủ dự án duyệt danh sách. Không dùng cho sửa lỗi nghiệp vụ, đổi schema / API hay giao diện.
---

# Dọn dẹp source Bosskin — audit trước, làm sau khi duyệt

Quy tắc gốc ở `CLAUDE.md` (mục 1b, 1c, 2, 3, 6, 9, 11 và phần "Cấu trúc thư mục", "Quy tắc bắt buộc — Backend"). Skill này là bản gọn; xung đột thì theo `CLAUDE.md`.

## 1. Hai chế độ

- **Audit (mặc định):** chỉ đọc, xuất bảng đề xuất (mục 5). Không sửa, không xoá, không commit.
- **Thực hiện:** chỉ khi chủ dự án đã duyệt từng mục trong bảng. Mục chưa duyệt thì không làm.

Ngoài phạm vi: đổi schema, sửa nghiệp vụ, đổi API, giao diện (dùng `bosskin-ui`), phần tách HRM (xem `docs/thiet-ke/tach-hrm.md` khi việc dọn là chuyển file core ↔ hrm).

## 2. Luật cứng

- **Không đụng `backend/*/src/main/resources/db/migration/**`**, kể cả chú thích (checksum Flyway). Lệnh sed / perl toàn repo phải loại thư mục này. Kiểm: `git diff --stat -- '*db/migration*'` phải rỗng.
- Xoá cột / bảng cần migration `V{n}` mới + chủ dự án đồng ý → không thuộc đợt dọn. Không xoá `employees.contract_salary`, `salary_histories` (đã chọn giữ).
- `backend/core` không import `hrm`; `packages/bosskin_core` không import `apps/`. Baseline CI (`tools/ci/*_baseline.json`) chỉ được **giảm** (`--update` sau khi giảm thật), không nới.
- Không dọn APK / `android/` / `file_picker`, `share_plus` bản di động khi chưa hỏi (quy tắc 9). Giữ nhánh `_io` / `_stub` / `_web`.
- Tệp sinh tự động: sinh lại, không sửa tay — xem `references/generated-files.md`.
- Không xoá / reset dữ liệu, không DROP (quy tắc 3).
- Nhánh: làm trên `dev`; lên `release` / `main` bằng cherry-pick theo quy tắc 1b, 1c. **Mỗi đợt dọn một commit riêng**, chỉ về dọn, không trộn tính năng. Commit đứng tên chủ dự án, không chữ ký Claude (quy tắc 1).
- Hỏi advisor trước khi chốt kế hoạch và trước khi báo xong (quy tắc 6).

## 3. "Trông như chết nhưng còn sống" — kiểm trước khi xoá

Graphify báo "không ai gọi" **chưa đủ**: nó không lập chỉ mục test, màn hình, l10n, SQL, `tools/`, `docs/` (xem `.graphifyignore`). Luôn `grep` thêm toàn repo (`.java .dart .arb .properties .md .sql .yml .py`).

| Loại | Vì sao còn sống | Cách kiểm |
|---|---|---|
| `FeatureModule` + `META-INF/services/*` | ServiceLoader | `grep -r "FeatureModule" backend/*/src/main/resources/META-INF` |
| Bean tiêm dạng `List<…>` (`ExcelEntityDescriptor`, `StorageCategoryResolver`, `StorageAccessPolicy`, `TimeclockDriver`, `NotifyChannel`, `DemoDataProvider`, `*Hook`, `*Usage`) | Spring quét, không ai gọi tên | tìm nơi tiêm `List<Tên>` / interface |
| `@Scheduled`, `@Component` driver, `@Order` | Chạy nền / theo thứ tự | đọc annotation trước khi kết luận |
| Khoá `error.*`, `excel.*`, `setting.*`, `aipack.*`, `push.*`, `var.desc.*` | Ghép chuỗi lúc chạy; FE / CI kiểm khớp | grep tiền tố, chạy `check_error_keys.py` |
| Endpoint chỉ FE gọi / endpoint cũ làm nguồn cho test (vd. `/employees/export`) | Không có caller Java | grep đường dẫn trong `apps/`, `packages/`, test |
| Mọi thứ trong test-jar của `hrm` (`Fixture`, `Api`, `IntegrationTest`) | Module khác dùng | grep trong `backend/*/src/test` |
| Route / màn hình Flutter | Đăng ký ở GoRouter, không import trực tiếp | grep path route |

## 4. Quy trình

1. **Quét:** `list_repositories` rồi so `commitSha` với `git rev-parse origin/main` (lệch → coi là cũ, đọc file). Dùng `graphify_callers` / `graphify_impact` / `graphify_file_neighbors`; `python3 tools/ci/check_core_purity.py`; `git ls-files` tìm tệp lớn / nhị phân; `flutter analyze` (import thừa); cảnh báo `mvn`.
2. **Lập bảng đề xuất** (mục 5) — mỗi mục có bằng chứng và rủi ro.
3. **Chủ dự án duyệt.**
4. **Làm từng đợt nhỏ, một chủ đề / commit.**
5. **Chạy check** (mục 6).
6. **Tài liệu đi cùng** (quy tắc 2): sinh lại `docs/he-thong/*`, sửa `CLAUDE.md` nếu đổi cấu trúc, hạ baseline nếu số vi phạm giảm.

## 5. Mẫu bảng gửi chủ dự án

| # | Mục (đường dẫn) | Loại | Bằng chứng (đã grep gì) | Rủi ro | Kéo theo (docs / l10n / test) | Đề xuất |
|---|---|---|---|---|---|---|

Kèm số liệu trước: số file, số dòng, các con số baseline. Gợi ý nhóm: tệp rác / nhị phân trong git → code chết → trùng lặp → sai tầng → khoá l10n thừa.

## 6. Checklist trước khi báo xong

- [ ] `git diff --stat -- '*db/migration*'` rỗng.
- [ ] Check CI xanh: `check_core_purity.py`, `check_form_spacing.py`, `check_card_spacing.py`, `check_ui_rules.py`, `check_vi_literals.py`, `check_error_keys.py`, `check_features.py`, `check_migrations.py`; `gen_he_thong.py --check`; `build_help.py` / `build_i18n.py --check` nếu đụng help / landing.
- [ ] Baseline chỉ giảm.
- [ ] Backend dựng + chạy được: `mvn -DskipTests clean package -pl app -am` (xoá jar cũ), `/actuator/health` = 200.
- [ ] Web dựng được (`flutter analyze`, `flutter test`); sửa `.arb` thì đã `merge_arb.py` + `flutter gen-l10n`.
- [ ] Đã hỏi advisor; báo cáo trước / sau gửi chủ dự án (đầu ra lệnh, không ảnh minh hoạ giả).
