#!/usr/bin/env python3
"""Gộp chuỗi giao diện cho app Nhân sự: lõi (packages/bosskin_core/lib/l10n/app_{vi,en}.arb) + riêng của nhân sự
(apps/hrm/l10n_src/hrm_{vi,en}.arb) → apps/hrm/lib/l10n/app_{vi,en}.arb (SINH RA, không sửa tay), rồi `flutter gen-l10n` trong apps/hrm
sinh lớp AppLocalizations (đủ khoá lõi + nhân sự để mã nhân sự chỉ cần đổi import). Lõi tự sinh CoreLocalizations chỉ từ arb của nó.

  python3 tools/l10n/merge_arb.py           # ghi file gộp
  python3 tools/l10n/merge_arb.py --check   # CI: báo lỗi nếu file gộp cũ hơn nguồn, hoặc một khoá nằm ở cả hai nguồn
"""
import json
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
CORE = os.path.join(ROOT, 'packages/bosskin_core/lib/l10n')
SRC = os.path.join(ROOT, 'apps/hrm/l10n_src')
OUT = os.path.join(ROOT, 'apps/hrm/lib/l10n')


def load(path):
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def merged(lang):
    core = load(os.path.join(CORE, f'app_{lang}.arb'))
    hrm = load(os.path.join(SRC, f'hrm_{lang}.arb'))
    dup = sorted(k for k in hrm if k != '@@locale' and k in core)
    out = {}
    for k, v in core.items():
        out[k] = v
    for k, v in hrm.items():
        if k != '@@locale':
            out[k] = v
    return out, dup


def render(d):
    return json.dumps(d, ensure_ascii=False, indent=2) + '\n'


def main():
    check = '--check' in sys.argv
    bad = False
    for lang in ('vi', 'en'):
        d, dup = merged(lang)
        if dup:
            print(f'Khoá nằm ở cả lõi và nhân sự ({lang}): {", ".join(dup[:10])}')
            bad = True
        path = os.path.join(OUT, f'app_{lang}.arb')
        text = render(d)
        if check:
            cur = open(path, encoding='utf-8').read() if os.path.exists(path) else ''
            if cur != text:
                print(f'{os.path.relpath(path, ROOT)} lệch nguồn — chạy: python3 tools/l10n/merge_arb.py && (cd apps/hrm && flutter gen-l10n)')
                bad = True
        else:
            os.makedirs(OUT, exist_ok=True)
            with open(path, 'w', encoding='utf-8') as f:
                f.write(text)
            print('ghi', os.path.relpath(path, ROOT))
    if bad:
        return 1
    if check:
        print('OK: arb gộp của nhân sự khớp nguồn (lõi + hrm_*.arb), không trùng khoá.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
