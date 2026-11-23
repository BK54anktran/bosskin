#!/usr/bin/env python3
"""Gộp chuỗi giao diện app Kho: các phần apps/warehouse/l10n_src/<phần>_{vi,en}.arb → apps/warehouse/lib/l10n/app_{vi,en}.arb (SINH RA, không sửa tay),
rồi `flutter gen-l10n` trong apps/warehouse sinh WarehouseLocalizations. Chia phần để nhiều người sửa cùng lúc không đụng nhau
(shell, items, warehouses, vouchers, stock, templates). Chuỗi dùng chung (Lưu, Huỷ, lỗi chung…) ở gói lõi (CoreLocalizations), không lặp lại ở đây.

  python3 tools/l10n/merge_warehouse_arb.py           # ghi file gộp
  python3 tools/l10n/merge_warehouse_arb.py --check   # CI: lỗi nếu file gộp cũ hơn nguồn, trùng khoá giữa các phần, hoặc vi / en lệch khoá
"""
import glob
import json
import os
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
SRC = os.path.join(ROOT, 'apps/warehouse/l10n_src')
OUT = os.path.join(ROOT, 'apps/warehouse/lib/l10n')


def parts(lang):
    return sorted(glob.glob(os.path.join(SRC, f'*_{lang}.arb')))


def merged(lang):
    out, owner, dup = {'@@locale': lang}, {}, []
    for path in parts(lang):
        with open(path, encoding='utf-8') as f:
            data = json.load(f)
        for k, v in data.items():
            if k == '@@locale':
                continue
            if k in owner:
                dup.append(f'{k} ({os.path.basename(owner[k])} và {os.path.basename(path)})')
            owner[k] = path
            out[k] = v
    return out, dup


def keys(d):
    return {k for k in d if not k.startswith('@')}


def main():
    check = '--check' in sys.argv
    bad = False
    data = {}
    for lang in ('vi', 'en'):
        d, dup = merged(lang)
        data[lang] = d
        if dup:
            print(f'Khoá trùng giữa các phần ({lang}): ' + '; '.join(dup[:10]))
            bad = True
    missing = keys(data['vi']) ^ keys(data['en'])
    if missing:
        print('Khoá lệch giữa vi và en: ' + ', '.join(sorted(missing)[:20]))
        bad = True
    for lang in ('vi', 'en'):
        path = os.path.join(OUT, f'app_{lang}.arb')
        text = json.dumps(data[lang], ensure_ascii=False, indent=2) + '\n'
        if check:
            cur = open(path, encoding='utf-8').read() if os.path.exists(path) else ''
            if cur != text:
                print(f'{os.path.relpath(path, ROOT)} lệch nguồn — chạy: python3 tools/l10n/merge_warehouse_arb.py && (cd apps/warehouse && flutter gen-l10n)')
                bad = True
        else:
            os.makedirs(OUT, exist_ok=True)
            with open(path, 'w', encoding='utf-8') as f:
                f.write(text)
            print('ghi', os.path.relpath(path, ROOT))
    if check:
        if bad:
            sys.exit(1)
        print('OK: chuỗi app Kho khớp nguồn.')
    elif bad:
        sys.exit(1)


if __name__ == '__main__':
    main()
