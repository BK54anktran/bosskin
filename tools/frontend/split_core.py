#!/usr/bin/env python3
"""Chuyển các file dùng chung của frontend/lib sang packages/bosskin_core/lib và viết lại import.
Chạy một lần từ gốc repo:  python3 tools/frontend/split_core.py <danh-sach-file.txt>
Danh sách = đường dẫn tương đối so với frontend/lib (mỗi dòng một file). Giữ nguyên đường dẫn con trong package."""
import os, re, subprocess, sys
APP = 'frontend'; PKG = 'packages/bosskin_core'
core = set(l.strip() for l in open(sys.argv[1], encoding='utf8') if l.strip())
RX = re.compile(r"'((?:package:bosskin/[^']*|[^':]*)\.dart)'")   # package:bosskin/... hoặc đường dẫn tương đối (kể cả tên file trần)
LINE = re.compile(r"^\s*(?:import|export|part)\b|^\s*if\s*\(dart\.library")

def old_path(root, rel):  # đường dẫn gốc của file (trước khi chuyển), tính theo lib
    return rel

def rewrite(text, orig_rel, is_core_side, in_test):
    base = os.path.dirname(orig_rel)
    def sub(m):
        t = m.group(1)
        if t.startswith('package:bosskin/'):
            tgt = t[len('package:bosskin/'):]
        else:
            tgt = os.path.normpath(os.path.join(base, t))
            while tgt.startswith('..' + os.sep): tgt = tgt[3:]   # URI package: kẹp ở gốc package (api_service dùng ../../../core)
        tgt_core = tgt in core
        if is_core_side:
            if not tgt_core:
                raise SystemExit(f'LỖI: file lõi {orig_rel} import file ngoài lõi {tgt}')
            if t.startswith('package:bosskin/'):
                return f"'package:bosskin_core/{tgt}'"
            return m.group(0)           # tương đối trong lõi: giữ
        if tgt_core:
            return f"'package:bosskin_core/{tgt}'"
        if t.startswith('package:bosskin/'):
            return m.group(0)
        return m.group(0)               # tương đối trong app: giữ
    return '\n'.join(RX.sub(sub, ln) if LINE.match(ln) else ln for ln in text.split('\n'))

os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
# 1) viết lại nội dung (trước khi di chuyển) cho mọi file Dart của app + test
plans = []
for sub, in_test in (('lib', False), ('test', True)):
    for r, _, fs in os.walk(os.path.join(APP, sub)):
        for f in fs:
            if not f.endswith('.dart'): continue
            full = os.path.join(r, f)
            rel = os.path.relpath(full, os.path.join(APP, sub))
            orig_rel = rel if not in_test else os.path.join('..', 'test', rel)
            is_core = (not in_test) and rel in core
            txt = open(full, encoding='utf8').read()
            new = rewrite(txt, orig_rel if not in_test else os.path.join('__test__', rel), is_core, in_test) if not in_test else None
            if in_test:
                # test: chỉ package:bosskin/... → xét theo tên; không có import tương đối vào lib
                def sub2(m):
                    t = m.group(1)
                    if t.startswith('package:bosskin/'):
                        tgt = t[len('package:bosskin/'):]
                        if tgt in core: return f"'package:bosskin_core/{tgt}'"
                    return m.group(0)
                new = '\n'.join(RX.sub(sub2, ln) if LINE.match(ln) else ln for ln in txt.split('\n'))
            if new != txt: open(full, 'w', encoding='utf8').write(new)
            if is_core: plans.append(rel)
# 2) di chuyển
for rel in sorted(plans):
    src = os.path.join(APP, 'lib', rel); dst = os.path.join(PKG, 'lib', rel)
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    subprocess.check_call(['git', 'mv', src, dst])
for f in ('app_vi.arb', 'app_en.arb'):
    dst = os.path.join(PKG, 'lib', 'l10n', f)
    subprocess.check_call(['git', 'mv', os.path.join(APP, 'lib', 'l10n', f), dst])
subprocess.check_call(['git', 'mv', os.path.join(APP, 'l10n.yaml'), os.path.join(PKG, 'l10n.yaml')])
print('đã chuyển', len(plans), 'file')
