#!/usr/bin/env python3
"""Chặn ô nhập dính sát thứ nằm ngay phía trên (Flutter: apps/*/lib, packages/*/lib).

Ô nhập viền có nhãn nổi: nhãn nhô lên trên khung ~8 px, nên nếu chỉ cách thứ phía trên < 12 px
thì nhãn chạm vào đường kẻ / chữ mô tả / ô trên nó. Quy ước ở CLAUDE.md, mục "Khoảng cách trong form":
dùng `FormColumn` / `FormSpacing.field` (packages/bosskin_core/lib/presentation/widgets/form_column.dart).

Kiểm tra (heuristic theo dòng, đủ để bắt lỗi hay gặp):
  A. `SizedBox(height: N)` với 0 < N < 12 đứng NGAY TRƯỚC một ô nhập;
  B. `Divider(...)` đứng NGAY TRƯỚC một ô nhập.
Chỗ cố ý (vd. ô nằm trong hàng ngang, đã có đệm khác) thì thêm `// form-spacing: ok` cuối dòng ô nhập.
Code cũ còn vi phạm ghi ở form_spacing_baseline.json (số vi phạm theo file): CI fail khi một file có NHIỀU
vi phạm hơn baseline hoặc file mới có vi phạm. Sửa bớt thì chạy --update để hạ baseline.

  python3 tools/ci/check_form_spacing.py            # kiểm tra
  python3 tools/ci/check_form_spacing.py --update   # ghi lại baseline theo hiện trạng
  python3 tools/ci/check_form_spacing.py --list     # liệt kê từng vi phạm
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
BASELINE = os.path.join(os.path.dirname(__file__), 'form_spacing_baseline.json')
MIN_GAP = 12

FIELD = re.compile(
    r'^\s*(?:_field\(\s*|Expanded\(\s*child:\s*|Flexible\(\s*child:\s*)?'
    r'(?:TextFormField|DropdownButtonFormField|AppDropdown|_DialogField|DateField|SearchableSelectField|'
    r'SearchTextField|DepartmentPickerField|ManagerDropdown|_datePicker)\b')
GAP = re.compile(r'^\s*(?:const\s+)?SizedBox\(\s*height:\s*([0-9]+(?:\.[0-9]+)?)\s*\)\s*,?\s*$')
DIVIDER = re.compile(r'^\s*(?:const\s+)?Divider\(')
OK = '// form-spacing: ok'


def files():
    pats = ['apps/*/lib/**/*.dart', 'packages/*/lib/**/*.dart']
    for p in pats:
        for f in glob.glob(os.path.join(ROOT, p), recursive=True):
            rel = os.path.relpath(f, ROOT).replace(os.sep, '/')
            if '/l10n/' in rel or rel.endswith('form_column.dart'):
                continue
            yield f, rel


def scan():
    found = {}
    for f, rel in files():
        with open(f, encoding='utf-8') as fh:
            lines = fh.read().split('\n')
        for i, line in enumerate(lines):
            if not FIELD.match(line) or OK in line:
                continue
            j = i - 1
            while j >= 0 and not lines[j].strip():
                j -= 1
            if j < 0:
                continue
            prev = lines[j]
            m = GAP.match(prev)
            why = None
            if m and 0 < float(m.group(1)) < MIN_GAP:
                why = f'SizedBox(height: {m.group(1)}) < {MIN_GAP} ngay trước ô nhập'
            elif DIVIDER.match(prev):
                why = 'Divider ngay trước ô nhập'
            if why:
                found.setdefault(rel, []).append((i + 1, why))
    return found


def main():
    found = scan()
    counts = {k: len(v) for k, v in sorted(found.items())}
    if '--list' in sys.argv:
        for k, v in sorted(found.items()):
            for ln, why in v:
                print(f'{k}:{ln}: {why}')
        return 0
    if '--update' in sys.argv:
        with open(BASELINE, 'w', encoding='utf-8') as fh:
            json.dump(counts, fh, ensure_ascii=False, indent=2, sort_keys=True)
            fh.write('\n')
        print(f'Đã ghi baseline: {sum(counts.values())} vi phạm / {len(counts)} file.')
        return 0
    base = {}
    if os.path.exists(BASELINE):
        with open(BASELINE, encoding='utf-8') as fh:
            base = json.load(fh)
    bad = []
    for k, n in counts.items():
        if n > base.get(k, 0):
            for ln, why in found[k][base.get(k, 0):]:
                bad.append(f'  {k}:{ln}: {why}')
    if bad:
        print('Ô nhập dính sát thứ phía trên (cần cách >= 12 px; dùng FormColumn / FormSpacing.field):')
        print('\n'.join(bad))
        print('Cố ý thì thêm "// form-spacing: ok" cuối dòng ô nhập. Xem CLAUDE.md, "Khoảng cách trong form".')
        return 1
    print(f'OK: {sum(counts.values())} vi phạm cũ (baseline {sum(base.values())}), không có vi phạm mới.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
