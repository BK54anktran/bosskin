#!/usr/bin/env python3
"""Kiểm "lõi không biết nhân sự": đếm số dòng chứa khái niệm nhân sự trong backend/core và packages/bosskin_core.

Mục tiêu dài hạn (tách HRM thành module độc lập, core dùng chung): số này về 0. Hiện có baseline (tools/ci/core_purity_baseline.json):
  - file mới chứa từ khoá nhân sự → LỖI;
  - file cũ có nhiều dòng hơn baseline → LỖI (không được dính thêm);
  - giảm thì chạy `--update` để ghi baseline mới (chỉ cho phép giảm; muốn tăng phải `--force` kèm lý do trong commit).
Phạm vi: Java (main) + resources của backend/core; Dart của packages/bosskin_core (bỏ lib/l10n — mã sinh + .arb tách ở giai đoạn l10n riêng).
"""
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
BASELINE = os.path.join(os.path.dirname(__file__), 'core_purity_baseline.json')

# Khái niệm nhân sự (không phân biệt hoa thường, khớp trong định danh camelCase / snake_case)
TERMS = ['employee', 'salary', 'payroll', 'attendance', 'timeclock', 'time_band', 'timeband', 'workflow', 'kpi', 'piece',
         'shift', 'contract', 'check_in', 'checkin', 'checkout', 'check_out', 'rounding', 'overtime', 'holiday',
         'dependent', 'jobhistory', 'job_history', 'work_calendar', 'workcalendar', 'worklocation', 'work_location']
LEAVE = re.compile(r'(?<![a-z])leave(?!r)', re.I)   # "leave" nhưng không tính "leaver"…
PATTERN = re.compile('|'.join(TERMS) + r'|(?<!if)absent', re.I)   # "absent" nhưng không tính computeIfAbsent / putIfAbsent

ROOTS = [
    ('backend/core/src/main', ('.java', '.properties', '.yml', '.xml', '.sql')),
    ('packages/bosskin_core/lib', ('.dart',)),
]
SKIP_DIRS = {os.path.join(ROOT, 'packages/bosskin_core/lib/l10n')}


def count_file(path):
    n = 0
    try:
        with open(path, encoding='utf-8') as f:
            for line in f:
                if 'purity-ok' in line:
                    continue
                if PATTERN.search(line) or LEAVE.search(line):
                    n += 1
    except UnicodeDecodeError:
        pass
    return n


def scan():
    out = {}
    for base, exts in ROOTS:
        for d, dirs, files in os.walk(os.path.join(ROOT, base)):
            dirs[:] = [x for x in dirs if os.path.join(d, x) not in SKIP_DIRS]
            for f in files:
                if not f.endswith(exts):
                    continue
                p = os.path.join(d, f)
                n = count_file(p)
                if n:
                    out[os.path.relpath(p, ROOT)] = n
    return out


def main():
    cur = scan()
    total = sum(cur.values())
    if '--update' in sys.argv or '--force' in sys.argv:
        old = json.load(open(BASELINE, encoding='utf-8')) if os.path.exists(BASELINE) else {}
        if '--force' not in sys.argv:
            worse = {k: (old.get(k, 0), v) for k, v in cur.items() if v > old.get(k, 0)}
            if old and worse:
                print('Không được tăng baseline (dùng --force kèm lý do):', worse)
                sys.exit(1)
        json.dump(dict(sorted(cur.items())), open(BASELINE, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
        print(f'Đã ghi baseline: {len(cur)} file, {total} dòng.')
        return
    base = json.load(open(BASELINE, encoding='utf-8')) if os.path.exists(BASELINE) else {}
    errors = []
    for k, v in sorted(cur.items()):
        b = base.get(k)
        if b is None:
            errors.append(f'File mới dính khái niệm nhân sự ({v} dòng): {k}')
        elif v > b:
            errors.append(f'Dính thêm khái niệm nhân sự: {k} {b} → {v} dòng')
    if errors:
        print('\n'.join(errors))
        print('Lõi (backend/core, packages/bosskin_core) không được biết nhân sự: đưa phần đó sang hrm / apps/hrm qua điểm mở rộng.')
        sys.exit(1)
    lower = sum(base.get(k, 0) - cur.get(k, 0) for k in base if cur.get(k, 0) < base[k])
    hint = f' (đã giảm {lower} dòng so với baseline — chạy --update để ghi)' if lower else ''
    print(f'OK: lõi còn {len(cur)} file / {total} dòng dính khái niệm nhân sự, không tăng so với baseline{hint}.')


if __name__ == '__main__':
    main()
