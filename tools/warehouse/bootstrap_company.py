#!/usr/bin/env python3
"""Tạo công ty thử "Xưởng Gỗ An Phát" (mã WHDEMO) có bật module WAREHOUSE và tài khoản admin; chạy lại không tạo trùng.
Dùng:  python3 tools/warehouse/bootstrap_company.py [HRM_API=http://127.0.0.1:8080] [SYS_EMAIL] [SYS_PASSWORD]
Tài khoản: admin@whdemo.local / WhDemo2026x. Cần backend nhân sự (cổng 8080) đã chạy với REQUIRE_SYSADMIN_2FA=false."""
import json, sys, urllib.request, urllib.error

API = (sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8080").rstrip("/")
SYS_EMAIL = sys.argv[2] if len(sys.argv) > 2 else "sys@bosskin.local"
SYS_PW = sys.argv[3] if len(sys.argv) > 3 else "SysAudit2026x"
CODE, EMAIL, PW, TMP = "WHDEMO", "admin@whdemo.local", "WhDemo2026x", "WhDemo2026xTmp1"


def call(method, path, token=None, body=None):
    req = urllib.request.Request(API + path, method=method, data=json.dumps(body).encode() if body is not None else None)
    req.add_header("Content-Type", "application/json")
    req.add_header("Accept-Language", "vi")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            raw = r.read()
            return json.loads(raw) if raw else None
    except urllib.error.HTTPError as e:
        raise SystemExit(f"{method} {path} -> {e.code} {e.read().decode()[:300]}")


def items(r):
    return r["content"] if isinstance(r, dict) and "content" in r else r


sys_tok = call("POST", "/admin/auth/login", body={"email": SYS_EMAIL, "password": SYS_PW}).get("accessToken")
if not sys_tok:
    raise SystemExit("System admin đang bắt 2FA: chạy backend nhân sự với REQUIRE_SYSADMIN_2FA=false")
company = next((c for c in items(call("GET", "/admin/companies", sys_tok)) if c.get("code") == CODE), None)
if company is None:
    call("POST", "/admin/companies", sys_tok, {
        "name": "Xưởng Gỗ An Phát", "code": CODE, "domain": "whdemo.local", "address": "Xưởng A, KCN Tân Bình, TP.HCM",
        "phone": "02873009999", "companyEmail": "kho@whdemo.local", "adminEmail": EMAIL, "adminPassword": TMP,
        "adminFullName": "Quản trị Kho Demo"})
    company = next(c for c in items(call("GET", "/admin/companies", sys_tok)) if c.get("code") == CODE)
    t = call("POST", "/api/v1/auth/login", body={"email": EMAIL, "password": TMP, "deviceId": "wh-bootstrap"})["accessToken"]
    call("PATCH", "/api/v1/profile/password", t, {"currentPassword": TMP, "newPassword": PW, "confirmPassword": PW})
    print("Đã tạo công ty", CODE)
call("PUT", f"/admin/companies/{company['id']}", sys_tok, {"appModules": ["HRM", "WAREHOUSE"]})
print(f"OK: công ty {CODE} (id {company['id']}) đã bật module WAREHOUSE. Đăng nhập: {EMAIL} / {PW}")
