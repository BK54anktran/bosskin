#!/usr/bin/env python3
"""Dò mặc định CSDL ↔ Java của các thực thể "cùng bảng" của nhân sự (HrmCompanySettings / HrmDepartmentSettings / HrmUserPrefs).

Lõi tạo dòng công ty / phòng ban / tài khoản mà KHÔNG ghi các cột này (chúng không còn trong thực thể của lõi) nên giá trị đầu tiên là DEFAULT của CSDL.
Script báo: cột NOT NULL không có DEFAULT (lõi tạo dòng sẽ lỗi) và cột có DEFAULT khác giá trị mặc định khai báo ở Java (hành vi đổi so với trước khi tách).

    MYSQL_CMD="mysql --no-defaults -uroot -S /tmp/my8.sock bosskin" python3 tools/ops/check_db_defaults.py     # DB đã chạy hết migration
"""
import os
import re
import subprocess
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
ENT = os.path.join(ROOT, 'backend/hrm/src/main/java/com/bosskin/entity/setting')
TARGETS = [('HrmCompanySettings.java', 'companies'), ('HrmDepartmentSettings.java', 'departments'), ('HrmUserPrefs.java', 'users')]
FIELD = re.compile(r'@Column\(name = "(\w+)"([^)]*)\)\s*private ([\w<>.]+) (\w+)(?: = ([^;]+))?;')


def norm(v):
    if v is None:
        return 'NULL'
    v = str(v).strip().strip("'\"")
    v = {'true': '1', 'false': '0'}.get(v, v)
    v = re.sub(r'new java\.math\.BigDecimal\("([\d.]+)"\)', r'\1', v)
    v = re.sub(r'BigDecimal\.valueOf\((\d+)\)', r'\1', v)
    v = re.sub(r'LocalTime\.of\((\d+), (\d+)\)', lambda m: '%02d:%02d:00' % (int(m.group(1)), int(m.group(2))), v)
    return v.replace('ApprovalMode.', '')


def same(a, b):
    if a == b:
        return True
    try:
        return float(a) == float(b)
    except ValueError:
        return False


def main():
    cmd = os.environ.get('MYSQL_CMD')
    if not cmd:
        print('Cần MYSQL_CMD trỏ tới DB đã migrate (xem đầu file).')
        return 2
    bad = 0
    for fname, table in TARGETS:
        src = open(os.path.join(ENT, fname), encoding='utf-8').read()
        q = ("select COLUMN_NAME, IS_NULLABLE, COLUMN_DEFAULT from information_schema.COLUMNS "
             f"where TABLE_SCHEMA = DATABASE() and TABLE_NAME = '{table}'")
        out = subprocess.run(cmd + ' -N -e "' + q + '"', shell=True, capture_output=True, text=True).stdout
        db = {}
        for line in out.strip().split('\n'):
            p = line.split('\t')
            if len(p) == 3:
                db[p[0]] = (p[1], p[2] if p[2] != 'NULL' else None)
        for col, attrs, typ, name, jdef in FIELD.findall(src):
            if col == 'id':
                continue  # khoá chính do lõi cấp
            jdef = jdef or None
            if col not in db:
                print(f'{fname}: cột {col} không có trong bảng {table}')
                bad += 1
                continue
            nullable, dd = db[col]
            if nullable == 'NO' and dd is None:
                print(f'{table}.{col}: NOT NULL không có DEFAULT — lõi tạo dòng sẽ lỗi')
                bad += 1
            j, d = norm(jdef), norm(dd)
            if not same(j, d):
                print(f'{table}.{col}: Java={j} khác DB DEFAULT={d}')
                bad += 1
    if bad:
        return 1
    print('OK: mọi cột của thực thể Hrm* có DEFAULT trong CSDL khớp mặc định Java.')
    return 0


if __name__ == '__main__':
    sys.exit(main())
