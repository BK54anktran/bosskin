---
name: bosskin-structure
description: >
  Tổ chức cấu trúc file / thư mục source Bosskin: file nằm đúng thư mục và đúng tầng chưa (core↔hrm, bosskin_core↔apps),
  đặt tên đúng quy ước chưa, thư mục nào quá đông cần chia nhóm, tài liệu nằm đúng chỗ chưa.
  Dùng khi chủ dự án nói "tổ chức lại thư mục", "sắp xếp file", "chia nhóm", "đổi tên cho đúng quy ước", "file này để đâu".
  Mặc định chỉ AUDIT (chỉ đọc), chỉ di chuyển / đổi tên sau khi chủ dự án duyệt danh sách.
  Không dùng để xoá dữ liệu / khoá l10n / tệp nhị phân, sửa nghiệp vụ, đổi schema / API hay giao diện.
---

# Tổ chức cấu trúc source Bosskin — audit trước, di chuyển sau khi duyệt

Quy tắc gốc ở `CLAUDE.md` (mục 1b, 1c, 2, 6, 9, 11; phần "Cấu trúc thư mục", "Quy tắc đặt tên — Frontend / Backend", "Quy tắc bắt buộc — Backend"). Skill này là bản gọn; xung đột thì theo `CLAUDE.md`.

## 1. Phạm vi

Làm: vị trí file, tên file / thư mục, gom nhóm thư mục quá đông, ranh giới tầng, nơi đặt tài liệu.
**Không làm:** dọn / xoá dữ liệu (seed, khoá l10n, nhị phân, video, APK), sửa nghiệp vụ, đổi schema / API, giao diện (dùng `bosskin-ui`). Thấy việc như vậy chỉ ghi nhận cho chủ dự án, không đưa vào bảng đề xuất.

Hai chế độ: **Audit (mặc định)** chỉ đọc + xuất bảng (mục 5); **Thực hiện** chỉ khi chủ dự án duyệt từng mục.

## 2. Luật cứng

- **Không đụng `backend/*/src/main/resources/db/migration/**`** (di chuyển, đổi tên, sửa chú thích đều làm lệch checksum Flyway). Lệnh sed / perl toàn repo phải loại thư mục này. Kiểm: `git diff --stat -- '*db/migration*'` rỗng.
- Tệp sinh tự động: sinh lại, không di chuyển / sửa tay — xem `references/generated-files.md`.
- `backend/core` không import `hrm`; `packages/bosskin_core` không import `apps/`. Chuyển file sang lõi phải qua `python3 tools/ci/check_core_purity.py` (baseline chỉ giảm).
- Giữ nhánh `_io` / `_stub` / `_web`; không di chuyển `android/` hay đóng gói app di động (quy tắc 9).
- Java: đổi `package` khi di chuyển file; Spring quét theo `com.bosskin.*` nên đổi tên gói con không làm mất bean, nhưng `META-INF/services/*`, `FeatureModule`, tên lớp trong cấu hình thì phải sửa theo.
- Dart: dùng `package:bosskin_core/<đường dẫn>` / import tương đối; sau khi di chuyển chạy `flutter analyze`.
- Nhánh: làm trên `dev`, lên `release` / `main` bằng cherry-pick (1b, 1c). **Mỗi đợt một commit, chỉ về cấu trúc**, không trộn tính năng. Commit đứng tên chủ dự án, không chữ ký Claude (quy tắc 1).
- Hỏi advisor trước khi chốt kế hoạch và trước khi báo xong (quy tắc 6).

## 3. Quy ước hiện có (đừng coi là lỗi)

- Backend `hrm`: tách theo **lớp** (`controller/ service/ repository/ entity/ dto/`).
- Backend `core`: tính năng mới nằm gọn trong **gói theo tính năng** (`audit/ billing/ print/ aipack/…`: Controller + Service + Repository cạnh nhau). Hai kiểu cùng tồn tại có chủ ý.
- Dart: `*_screen.dart`, `*_tab.dart`, `*_dialog.dart`, `*_utils.dart`…; chung nhiều app → `packages/bosskin_core`, đặc thù nhân sự → `apps/hrm/lib` (CLAUDE.md "Cấu trúc thư mục").
- Bảng module mới: tiền tố riêng (`wh_`…); mã lỗi / khoá chuỗi riêng module theo tiền tố của module.

## 4. Quy trình

1. **Quét (chỉ đọc):** đếm file mỗi thư mục (`git ls-files … | xargs -n1 dirname | sort | uniq -c | sort -rn`); đối chiếu tên với quy ước đặt tên trong `CLAUDE.md`; file sai tầng (`check_core_purity.py`, `graphify_file_neighbors`); tài liệu lẻ ở gốc `docs/`. Graphify chỉ có code đã lên `main` (so `commitSha` với `git rev-parse origin/main`), không có test / màn hình / l10n.
2. **Lập bảng** (mục 5). Nêu rõ thứ kéo theo.
3. **Chủ dự án duyệt.**
4. **Trước khi di chuyển / đổi tên mỗi file: `git grep` đường dẫn và tên cũ trong** `docs/`, `CLAUDE.md`, `.github/workflows/`, `tools/`, `.graphifyignore`, `help/`, `landing/`, `README.md`, test, `META-INF/`. Sửa mọi chỗ tham chiếu trong cùng commit.
5. **Làm bằng `git mv`** (giữ lịch sử), từng đợt nhỏ một chủ đề.
6. **Chạy check** (mục 6).
7. **Tài liệu đi cùng** (quy tắc 2): sửa mục "Cấu trúc thư mục" trong `CLAUDE.md` nếu đổi cấu trúc, sinh lại `docs/he-thong/*`, cập nhật `.graphifyignore` nếu đường dẫn đổi.

## 5. Mẫu bảng gửi chủ dự án

| # | Hiện tại | Đề xuất | Lý do (quy ước / số file) | Nơi tham chiếu phải sửa | Rủi ro |
|---|---|---|---|---|---|

Kèm số liệu trước: số file mỗi thư mục liên quan. Gợi ý nhóm: sai tầng → sai tên → thư mục quá đông → tài liệu lẻ.

## 6. Checklist trước khi báo xong

- [ ] `git diff --stat -- '*db/migration*'` rỗng.
- [ ] Không còn đường dẫn cũ: `git grep` tên cũ trên toàn repo ra 0 kết quả (ngoài lịch sử / changelog).
- [ ] Check CI xanh: `check_core_purity.py`, `check_form_spacing.py`, `check_card_spacing.py`, `check_ui_rules.py`, `check_vi_literals.py`, `check_error_keys.py`, `check_features.py`, `check_migrations.py`; `gen_he_thong.py --check`; `build_help.py` / `build_i18n.py --check` nếu đụng help / landing.
- [ ] Backend dựng được: `mvn -DskipTests clean package -pl app -am`, khởi động, `/actuator/health` = 200 (đổi gói Java / ServiceLoader dễ hỏng ở đây).
- [ ] Web dựng được: `flutter analyze`, `flutter test`.
- [ ] Đã hỏi advisor; báo cáo trước / sau (số file mỗi thư mục, đầu ra lệnh).
