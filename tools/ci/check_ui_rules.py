#!/usr/bin/env python3
"""Chặn các lỗi giao diện Flutter hay lặp lại (apps/*/lib, packages/*/lib; bỏ qua l10n và app_theme.dart).

1. `hardcoded-color` — màu viết cứng. Màu nền / chữ / viền phải lấy từ `AppTheme` (background, surface, surfaceAlt, textPrimary,
   textSecondary, textMuted, border, tint(màu)) để giao diện tối đúng. Bị chặn: `Colors.grey` / `Colors.blueGrey`, nền "-50 / -100"
   (`Colors.xxx.shade50`, `Colors.xxx[100]`), literal `Color(0x…)`, và `Colors.white` đặt làm backgroundColor / fillColor / surfaceTintColor.
   Được phép: màu thương hiệu / trạng thái (`AppTheme.primary`, `error`…), chữ / biểu tượng trắng trên nền màu (`color: Colors.white`),
   `Colors.black` cho bóng / lớp phủ, `Colors.transparent`.
2. `radio-in-wrap` — `RadioListTile` nằm trong 12 dòng sau một `Wrap(` (phép đoán thô, có thể báo nhầm — khi đó thêm `// ui: ok`): mục cuối rớt dòng lẻ trên điện thoại. Nhóm 2–4 lựa chọn dùng một hàng
   `SegmentedButton` / `AppDropdown` (CLAUDE.md, quy tắc 8).

3. `font-off-scale` — `fontSize` là số ngoài thang chữ (11 / 12 / 13 / 14 / 15 / 16 / 18 / 22 / 24 / 28 / 36, CLAUDE.md quy tắc 1d).
4. `button-size` — `minimumSize` / `fixedSize` / `maximumSize` tự đặt trong màn hình: kích thước nút do theme quyết định
   (`AppTheme.controlHeight`); nút to có chủ ý (màn Check-in…) thì thêm `// ui: ok`.

Chỗ cố ý (màu của dữ liệu như bảng màu địa điểm / biểu đồ, màu bắt buộc của thư viện…) thì thêm `// ui: ok` cuối dòng đó.
Code cũ còn vi phạm ghi ở ui_rules_baseline.json (số vi phạm theo `quy-tắc|file`): CI fail khi một mục có NHIỀU vi phạm hơn baseline
hoặc mục mới có vi phạm. Sửa bớt thì chạy --update để hạ baseline.

  python3 tools/ci/check_ui_rules.py            # kiểm tra
  python3 tools/ci/check_ui_rules.py --update   # ghi lại baseline theo hiện trạng
  python3 tools/ci/check_ui_rules.py --list     # liệt kê từng vi phạm
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
BASELINE = os.path.join(os.path.dirname(__file__), 'ui_rules_baseline.json')
OK = '// ui: ok'

COLOR_PATTERNS = [
    (re.compile(r'Colors\.(grey|blueGrey)\b'), 'Colors.grey / blueGrey'),
    (re.compile(r'Colors\.\w+\.shade(50|100)\b|Colors\.\w+\[(50|100)\]'), 'nền -50 / -100'),
    (re.compile(r'(?<![A-Za-z_])Color\(0x[0-9A-Fa-f]+\)'), 'literal Color(0x…)'),
    (re.compile(r'(backgroundColor|fillColor|surfaceTintColor):\s*Colors\.white\b'), 'Colors.white làm màu nền'),
]
WRAP = re.compile(r'(?<![A-Za-z_])Wrap\(')
RADIO_LOOKBACK = 12
FONT = re.compile(r'fontSize:\s*([^,)\n]+)')
NUM = re.compile(r'(?<![\w.])\d+(?:\.\d+)?(?![\w.])')
FONT_SCALE = {'11', '12', '13', '14', '15', '16', '18', '22', '24', '28', '36'}
BTN_SIZE = re.compile(r'\b(minimumSize|fixedSize|maximumSize):')
MESSAGES = {
    'font-off-scale': 'cỡ chữ ngoài thang 11 / 12 / 13 / 14 / 15 / 16 / 18 / 22 / 24 / 28 / 36 (quy tắc 1d)',
    'button-size': 'minimumSize / fixedSize tự đặt — để theme quyết định kích thước nút (AppTheme.controlHeight)',
    'hardcoded-color': 'màu viết cứng — dùng AppTheme (background / surface / surfaceAlt / textPrimary / textSecondary / textMuted / border / tint)',
    'radio-in-wrap': 'RadioListTile trong Wrap — dùng SegmentedButton / AppDropdown một hàng',
}


def files():
    for p in ['apps/*/lib/**/*.dart', 'packages/*/lib/**/*.dart']:
        for f in glob.glob(os.path.join(ROOT, p), recursive=True):
            rel = os.path.relpath(f, ROOT).replace(os.sep, '/')
            if '/l10n/' in rel or rel.endswith('app_theme.dart'):
                continue
            yield f, rel


def scan():
    found = {}  # 'quy-tắc|file' -> [dòng]
    for f, rel in files():
        with open(f, encoding='utf-8') as fh:
            lines = fh.read().split('\n')
        for i, line in enumerate(lines):
            if OK in line or line.lstrip().startswith('//'):
                continue
            if any(p.search(line) for p, _ in COLOR_PATTERNS):
                found.setdefault(f'hardcoded-color|{rel}', []).append(i + 1)
            fm = FONT.search(line)
            if fm and any(n not in FONT_SCALE for n in NUM.findall(fm.group(1))):
                found.setdefault(f'font-off-scale|{rel}', []).append(i + 1)
            if BTN_SIZE.search(line):
                found.setdefault(f'button-size|{rel}', []).append(i + 1)
            if 'RadioListTile' in line and WRAP.search('\n'.join(lines[max(0, i - RADIO_LOOKBACK):i + 1])):
                found.setdefault(f'radio-in-wrap|{rel}', []).append(i + 1)
    return found


def main():
    found = scan()
    counts = {k: len(v) for k, v in sorted(found.items())}
    if '--list' in sys.argv:
        for k, v in sorted(found.items()):
            rule, rel = k.split('|', 1)
            for ln in v:
                print(f'{rel}:{ln}: [{rule}] {MESSAGES[rule]}')
        return 0
    if '--update' in sys.argv:
        with open(BASELINE, 'w', encoding='utf-8') as fh:
            json.dump(counts, fh, ensure_ascii=False, indent=2, sort_keys=True)
            fh.write('\n')
        print(f'Đã ghi baseline: {sum(counts.values())} vi phạm / {len(counts)} mục.')
        return 0
    base = {}
    if os.path.exists(BASELINE):
        with open(BASELINE, encoding='utf-8') as fh:
            base = json.load(fh)
    bad = []
    for k, n in counts.items():
        if n > base.get(k, 0):
            rule, rel = k.split('|', 1)
            for ln in found[k][base.get(k, 0):]:
                bad.append(f'  {rel}:{ln}: [{rule}] {MESSAGES[rule]}')
    if bad:
        print('Vi phạm quy tắc giao diện:')
        print('\n'.join(bad))
        print('Cố ý thì thêm "// ui: ok" cuối dòng đó. Xem skill bosskin-ui và CLAUDE.md (quy tắc 8, "Màu & giao diện tối").')
        return 1
    print(f'OK: {sum(counts.values())} vi phạm cũ (baseline {sum(base.values())}), không có vi phạm mới.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
