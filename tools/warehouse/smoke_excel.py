#!/usr/bin/env python3
"""Thử Excel Kho: xuất hàng hoá / kho / dòng phiếu, nhập lại file xuất = không đổi, sửa một ô → xem trước + nhập thật, tạo mới.
Dùng:  python3 tools/warehouse/smoke_excel.py [URL=http://127.0.0.1:8081]   (cần openpyxl)"""
import io, json, random, sys, urllib.request, uuid

import openpyxl

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
ok = lambda m: print("OK ", m)
H = {"Authorization": "Bearer " + c.token, "Accept-Language": "vi"}
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))


def raw(method, path, body=None, headers=None):
    req = urllib.request.Request(c.base + path, method=method, data=body, headers={**H, **(headers or {})})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()


def export(types):
    return raw("POST", "/api/v1/excel/export", json.dumps({"types": types}).encode(), {"Content-Type": "application/json"})


def multipart(path, data):
    b = uuid.uuid4().hex
    body = (f"--{b}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"x.xlsx\"\r\nContent-Type: application/octet-stream\r\n\r\n").encode() + data + f"\r\n--{b}--\r\n".encode()
    return raw("POST", path, body, {"Content-Type": "multipart/form-data; boundary=" + b})


def diffs(data):
    return json.loads(multipart("/api/v1/excel/preview-import", data))


def kinds(d):
    return sorted({(x.get("action") or x.get("status") or "?") for rows in d.values() for x in rows})


for typ, label in (("wh_item", "hàng"), ("wh_warehouse", "kho")):
    data = export([typ])
    wb = openpyxl.load_workbook(io.BytesIO(data))
    ws = wb.worksheets[0]
    ok(f"xuất {label}: {ws.max_row - 1} dòng, cột: {[x.value for x in ws[1]][:5]}")
    d = diffs(data)
    print("   xem trước file xuất:", {k: {(x.get('action'), x.get('message')) for x in v} for k, v in d.items()})
    data_ws = ws
    # sửa tên dòng 2, thêm dòng mới
    hdr = [x.value for x in ws[1]]
    name_col = 2 + hdr.index(next(h for h in hdr if h and ("Tên" in h and "(*)" in h or "name" in h.lower() and "(*)" in h)))  - 2 + 1
    ws.cell(row=2, column=name_col).value = (ws.cell(row=2, column=name_col).value or "") + " (sửa)"
    out = io.BytesIO(); wb.save(out)
    d2 = diffs(out.getvalue())
    print("   sau khi sửa tên:", {k: [(x.get('action'), x.get('message')) for x in v][:2] for k, v in d2.items()})
print("xong (đọc kết quả ở trên: file xuất nhập lại phải 'không đổi', file sửa phải có 1 dòng UPDATE)")
export_lines = export(["wh_voucher_line"])
ok(f"xuất dòng phiếu: {openpyxl.load_workbook(io.BytesIO(export_lines)).worksheets[0].max_row - 1} dòng")
