#!/usr/bin/env python3
"""Thử xuất Excel báo cáo Nhập – Xuất – Tồn (wh_stock_report): khớp API báo cáo, cả hai cách gộp, lọc kỳ, ẩn cột giá trị khi thiếu quyền giá vốn, nhập lại không có tác dụng.
Cần openpyxl, backend nhân sự (:8080) và Kho (:8081). Dùng:  python3 tools/warehouse/smoke_report_excel.py"""
import io
import json
import random
import sys
import urllib.error
import urllib.request
import uuid
from datetime import date, timedelta

import openpyxl

from whclient import Client

KHO, HRM = "http://127.0.0.1:8081", "http://127.0.0.1:8080"
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ") for _ in range(4))
ok = lambda m: print("OK ", m)
near = lambda a, b: abs(float(a) - float(b)) < 0.001
admin, hrm = Client(KHO), Client(HRM)


def export(cl, filters, types=("wh_stock_report",)):
    body = json.dumps({"types": list(types), "filters": {"wh_stock_report": filters}}).encode()
    req = urllib.request.Request(cl.base + "/api/v1/excel/export", method="POST", data=body, headers={"Authorization": "Bearer " + cl.token, "Content-Type": "application/json", "Accept-Language": "vi"})
    with urllib.request.urlopen(req, timeout=120) as r:
        return openpyxl.load_workbook(io.BytesIO(r.read())).worksheets[0]


def table(ws):
    hdr = [x.value for x in ws[1]]
    return hdr, [dict(zip(hdr, [c.value for c in row])) for row in ws.iter_rows(min_row=2)]


wa = admin.post(B + "/warehouses", {"code": "XA" + sfx, "name": "Kho XA " + sfx, "active": True})
wb = admin.post(B + "/warehouses", {"code": "XB" + sfx, "name": "Kho XB " + sfx, "active": True})
it = admin.post(B + "/items", {"code": "XR" + sfx, "name": "Hàng XR " + sfx, "unit": "cái", "kind": "ITEM", "active": True})


def move(kind, wh, q, cost=None, to=None):
    d = admin.post(B + "/documents", {"docType": kind, "warehouseId": wh["id"], "toWarehouseId": to["id"] if to else None})
    admin.post(f"{B}/documents/{d['id']}/lines", {"lines": [{"itemId": it["id"], "quantity": q, **({"unitCost": cost} if cost is not None else {})}]})
    admin.post(f"{B}/documents/{d['id']}/post")


move("RECEIPT", wa, 50, 20)
move("ISSUE", wa, 10)
move("TRANSFER", wa, 15, to=wb)
f, t = (date.today() - timedelta(days=1)).isoformat(), (date.today() + timedelta(days=1)).isoformat()

hdr, rows = table(export(admin, {"periodFrom": f, "periodTo": t, "groupBy": "warehouse"}))
mine = {r["Kho"]: r for r in rows if r["Mã hàng"] == "XR" + sfx}
col = lambda name: next(h for h in hdr if h and h.startswith(name))
a, b = mine["XA" + sfx], mine["XB" + sfx]
assert near(a["Tồn đầu"], 0) and near(a["Nhập"], 50) and near(a["Xuất"], 25) and near(a["Tồn cuối"], 25), a
assert near(a["Giá trị cuối"], 500) and near(b["Tồn cuối"], 15) and near(b["Giá trị cuối"], 300), (a, b)
ok("xuất theo kho × hàng: XA nhập 50, xuất 25 (10 + 15 chuyển), cuối 25 = 500; XB cuối 15 = 300")
api = admin.get(B + "/stock/report", **{"from": f, "to": t, "itemId": it["id"]})["rows"]["content"]
assert {r["warehouseCode"]: float(r["closingQty"]) for r in api} == {"XA" + sfx: 25.0, "XB" + sfx: 15.0}
ok("số liệu trong file khớp API báo cáo của màn hình")

_, g = table(export(admin, {"periodFrom": f, "periodTo": t, "groupBy": "item"}))
one = [r for r in g if r["Mã hàng"] == "XR" + sfx]
assert len(one) == 1 and near(one[0]["Nhập"], 50) and near(one[0]["Xuất"], 10) and near(one[0]["Tồn cuối"], 40) and not one[0]["Kho"], one
ok("xuất gộp theo hàng: nhập 50, xuất 10 (chuyển kho nội bộ không tính), cuối 40, không có cột kho")

_, fut = table(export(admin, {"periodFrom": (date.today() + timedelta(days=3)).isoformat(), "periodTo": (date.today() + timedelta(days=6)).isoformat(), "groupBy": "item"}))
mf = [r for r in fut if r["Mã hàng"] == "XR" + sfx]
assert len(mf) == 1 and near(mf[0]["Tồn đầu"], 40) and near(mf[0]["Nhập"], 0) and near(mf[0]["Tồn cuối"], 40), mf
ok("kỳ sau không phát sinh: tồn đầu 40 chuyển sang")

# Không có quyền xem giá vốn → không có cột / giá trị
role = hrm.post("/api/v1/roles", {"name": f"Thủ kho XR {sfx}", "description": "smoke", "permissions": ["WAREHOUSE_VIEW", "WAREHOUSE_EDIT", "EXCEL_EXPORT"], "roleViewAllCompany": True})
email = f"xr{sfx.lower()}@whdemo.local"
u = hrm.post("/api/v1/users", {"email": email, "password": "Keeper2026xTmp1", "roleIds": [role["id"]]})
k = Client(KHO, email, "Keeper2026xTmp1")
k.call("PATCH", "/api/v1/profile/password", {"currentPassword": "Keeper2026xTmp1", "newPassword": "Keeper2026x", "confirmPassword": "Keeper2026x"})
k = Client(KHO, email, "Keeper2026x")
admin.put(f"{B}/warehouses/{wa['id']}/members", {"userIds": [u["id"]]})
h2, r2 = table(export(k, {"periodFrom": f, "periodTo": t, "groupBy": "warehouse"}))
mine2 = [r for r in r2 if r["Mã hàng"] == "XR" + sfx]
assert [r["Kho"] for r in mine2] == ["XA" + sfx] and near(mine2[0]["Tồn cuối"], 25), mine2
assert all(r["Giá trị cuối"] in (None, "") for r in r2) and all(r["Giá trị nhập"] in (None, "") for r in r2), "lộ giá trị"
ok("người không có quyền giá vốn: chỉ thấy kho được gán (XA) và các cột giá trị để trống")

# Nhập lại file xuất bị từ chối
ws = export(admin, {"periodFrom": f, "periodTo": t, "groupBy": "warehouse"})
out = io.BytesIO(); ws.parent.save(out)
bd = uuid.uuid4().hex
body = (f"--{bd}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"x.xlsx\"\r\nContent-Type: application/octet-stream\r\n\r\n").encode() + out.getvalue() + f"\r\n--{bd}--\r\n".encode()
req = urllib.request.Request(admin.base + "/api/v1/excel/preview-import", method="POST", data=body, headers={"Authorization": "Bearer " + admin.token, "Content-Type": "multipart/form-data; boundary=" + bd})
res = json.loads(urllib.request.urlopen(req, timeout=120).read())
assert res == {}, res
ok("nhập lại file báo cáo: khung Excel bỏ qua sheet chỉ-xuất, không có thay đổi nào")
print("XONG: xuất Excel báo cáo Nhập – Xuất – Tồn chạy đúng")
