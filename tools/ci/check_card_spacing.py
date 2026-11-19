#!/usr/bin/env python3
"""Chặn `Card(` không đặt lề (Flutter: apps/*/lib, packages/*/lib).

`Card` mặc định có lề 4 dp mỗi phía nên hai thẻ xếp dọc cách nhau 8 dp CỘNG thêm khoảng cách tự thêm (SizedBox / Padding) —
mỗi chỗ một kiểu nên khoảng cách giữa các khối lệch nhau (chỗ 16, chỗ 24, chỗ 34). Quy ước ở CLAUDE.md, mục
"Khoảng cách giữa các khối": thẻ xếp dọc dùng `SpacedCard` (packages/bosskin_core/lib/presentation/widgets/spaced_card.dart,
lề 0 + `CardSpacing.gap` = 16 phía dưới) hoặc `Card(margin: EdgeInsets.zero, …)` và tự đặt `CardSpacing.gap` giữa các thẻ.

Kiểm tra: dòng chứa `Card(` (không phải `SpacedCard(` / `ChoiceCard(`…) mà 3 dòng đầu tính từ đó không có `margin:`.
Chỗ cố ý (thẻ đứng riêng, đã nằm trong ô có đệm) thì thêm `// card-spacing: ok` cuối dòng `Card(`.
Code cũ còn vi phạm ghi ở card_spacing_baseline.json (số vi phạm theo file): CI fail khi một file có NHIỀU vi phạm hơn
baseline hoặc file mới có vi phạm. Sửa bớt thì chạy --update để hạ baseline.

  python3 tools/ci/check_card_spacing.py            # kiểm tra
  python3 tools/ci/check_card_spacing.py --update   # ghi lại baseline theo hiện trạng
  python3 tools/ci/check_card_spacing.py --list     # liệt kê từng vi phạm
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
BASELINE = os.path.join(os.path.dirname(__file__), 'card_spacing_baseline.json')
CARD = re.compile(r'(?<![A-Za-z_])Card\(')
OK = '// card-spacing: ok'


def files():
    for p in ['apps/*/lib/**/*.dart', 'packages/*/lib/**/*.dart']:
        for f in glob.glob(os.path.join(ROOT, p), recursive=True):
            rel = os.path.relpath(f, ROOT).replace(os.sep, '/')
            if '/l10n/' in rel or rel.endswith('spaced_card.dart'):
                continue
            yield f, rel


def scan():
    found = {}
    for f, rel in files():
        with open(f, encoding='utf-8') as fh:
            lines = fh.read().split('\n')
        for i, line in enumerate(lines):
            if not CARD.search(line) or OK in line:
                continue
            if 'margin:' in '\n'.join(lines[i:i + 3]):
                continue
            found.setdefault(rel, []).append(i + 1)
    return found


def main():
    found = scan()
    counts = {k: len(v) for k, v in sorted(found.items())}
    if '--list' in sys.argv:
        for k, v in sorted(found.items()):
            for ln in v:
                print(f'{k}:{ln}: Card( không đặt margin')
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
            for ln in found[k][base.get(k, 0):]:
                bad.append(f'  {k}:{ln}: Card( không đặt margin')
    if bad:
        print('Card( không đặt lề (lề mặc định 4 dp làm khoảng cách giữa các khối lệch nhau; dùng SpacedCard hoặc margin: EdgeInsets.zero):')
        print('\n'.join(bad))
        print('Cố ý thì thêm "// card-spacing: ok" cuối dòng Card(. Xem CLAUDE.md, "Khoảng cách giữa các khối".')
        return 1
    print(f'OK: {sum(counts.values())} vi phạm cũ (baseline {sum(base.values())}), không có vi phạm mới.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
