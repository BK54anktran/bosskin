# Tệp sinh tự động — không sửa tay

Sửa nguồn rồi chạy lại lệnh sinh. Đổi cấu trúc thì sinh lại trên nhánh đích sau khi cherry-pick (quy tắc 1c).

| Tệp sinh | Nguồn | Lệnh sinh | Kiểm |
|---|---|---|---|
| `apps/hrm/lib/l10n/app_vi.arb`, `app_en.arb` | `apps/hrm/l10n_src/hrm_*.arb` | `python3 tools/l10n/merge_arb.py` rồi `flutter gen-l10n` (trong `apps/hrm`) | CI frontend |
| `packages/bosskin_core/lib/l10n/*` (`CoreLocalizations`) | `.arb` của gói | `flutter gen-l10n` trong `packages/bosskin_core` | CI frontend |
| `docs/he-thong/api.md`, `csdl.md`, `quyen.md` | controller, migration, bảng `permissions` | `python3 tools/docs/gen_he_thong.py` (cần MySQL thử) | `gen_he_thong.py --check` |
| `help/*.html`, `help/en/` | `help/src/*.md`, `help/src-en/` | `python3 help/tools/build_help.py` | CI site-check |
| `landing/hrm/en/index.html` | `landing/hrm/index.html` + `landing/hrm/i18n/en.json` | `python3 tools/landing/build_i18n.py` | `--check` |
| Bài chuyên đề SEO | `tools/landing/topics/*.html` | `python3 tools/landing/build_topics.py` | `--check` |
| Trang chính sách / điều khoản | `tools/landing/policy/*.html` | `python3 tools/landing/build_policy.py` | `--check` |
| `landing/hrm/sitemap.xml` | trang công khai | `build_help.py` (`write_sitemap`) | `tools/ci/check_sitemap.py` |
| `tools/ci/*_baseline.json` | số vi phạm hiện tại | `<check>.py --update` (chỉ khi số **giảm**) | CI |

Không bao giờ sinh lại / sửa: `backend/*/src/main/resources/db/migration/**` (file đã có).
