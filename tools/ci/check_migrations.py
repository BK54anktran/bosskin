#!/usr/bin/env python3
"""Kiểm tra migration Flyway của MỌI module backend (backend/*/src/main/resources/db/migration, kể cả thư mục con theo module):
  - số version duy nhất trên toàn hệ thống (Flyway cũng dừng khi trùng, nhưng báo ở CI sớm hơn lúc khởi động);
  - tên file đúng dạng V<số>__<mô_tả_chữ_thường_gạch_dưới>.sql.
Số version KHÔNG bắt buộc liền nhau: out-of-order bật (application.yml) nên migration chọn từng commit lên nhánh sau vẫn chạy được.
"""
import glob
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
NAME = re.compile(r'^V(\d+)__[a-z0-9][a-z0-9_]*\.sql$')

seen = {}
errors = []
for base in sorted(glob.glob(os.path.join(ROOT, 'backend', '*', 'src', 'main', 'resources', 'db', 'migration'))):
    for d, _, files in os.walk(base):
        for f in sorted(files):
            if not f.endswith('.sql'):
                continue
            rel = os.path.relpath(os.path.join(d, f), ROOT)
            m = NAME.match(f)
            if not m:
                errors.append(f'Tên migration sai dạng V<số>__mo_ta.sql: {rel}')
                continue
            v = int(m.group(1))
            if v in seen:
                errors.append(f'Trùng số version V{v}: {rel} và {seen[v]}')
            seen[v] = rel

if errors:
    print('\n'.join(errors))
    sys.exit(1)
print(f'OK: {len(seen)} migration, version duy nhất (cao nhất V{max(seen)}).')
