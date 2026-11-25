#!/usr/bin/env python3
"""Đo hiệu năng ở quy mô thiết kế: N mã hàng, phiếu nhập / xuất nhiều dòng (tới 5.000), ghi sổ, tồn, thẻ kho, báo cáo Nhập–Xuất–Tồn.
Tạo dữ liệu riêng (kho + mã có hậu tố ngẫu nhiên), không xoá gì. Dùng:  python3 tools/warehouse/perf.py [N_ITEMS=3000] [URL]"""
import random
import sys
import time
from datetime import date, timedelta

from whclient import Client

N = int(sys.argv[1]) if len(sys.argv) > 1 else 3000
c = Client(sys.argv[2] if len(sys.argv) > 2 else "http://127.0.0.1:8081")
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ") for _ in range(4))
T = {}


def timed(name, fn):
    t = time.time()
    r = fn()
    T[name] = time.time() - t
    print(f"{name:<44}{T[name] * 1000:9.0f} ms")
    return r


wh = c.post(B + "/warehouses", {"code": "PF" + sfx, "name": "Kho đo hiệu năng " + sfx, "active": True})
t0 = time.time()
ids = []
for i in range(N):
    ids.append(c.post(B + "/items", {"code": f"P{sfx}{i:05d}", "name": f"Hàng đo {i}", "unit": "cái", "kind": "ITEM", "active": True})["id"])
print(f"tạo {N} mã hàng: {time.time() - t0:.1f}s")

lines = min(N, 5000)
d = c.post(B + "/documents", {"docType": "RECEIPT", "warehouseId": wh["id"]})
timed(f"thêm {lines} dòng vào phiếu nhập", lambda: [c.post(f"{B}/documents/{d['id']}/lines", {"lines": [{"itemId": i, "quantity": 100, "unitCost": 10 + (i % 7)} for i in ids[k:k + 500]]}) for k in range(0, lines, 500)])
timed(f"ghi sổ phiếu nhập {lines} dòng", lambda: c.post(f"{B}/documents/{d['id']}/post"))
x = c.post(B + "/documents", {"docType": "ISSUE", "warehouseId": wh["id"]})
timed(f"thêm {lines} dòng vào phiếu xuất", lambda: [c.post(f"{B}/documents/{x['id']}/lines", {"lines": [{"itemId": i, "quantity": 30} for i in ids[k:k + 500]]}) for k in range(0, lines, 500)])
timed(f"ghi sổ phiếu xuất {lines} dòng", lambda: c.post(f"{B}/documents/{x['id']}/post"))
timed("danh sách tồn (trang 50, kho này)", lambda: c.get(B + "/stock", warehouseId=wh["id"], size=50))
timed("danh sách tồn gộp theo hàng (toàn công ty)", lambda: c.get(B + "/stock", groupBy="item", size=50))
timed("tìm hàng theo từ khoá", lambda: c.get(B + "/stock", keyword=f"P{sfx}0123", warehouseId=wh["id"]))
timed("thẻ kho một hàng", lambda: c.get(B + "/stock/ledger", itemId=ids[10], warehouseId=wh["id"]))
f, t = (date.today() - timedelta(days=1)).isoformat(), (date.today() + timedelta(days=1)).isoformat()
timed("báo cáo Nhập–Xuất–Tồn theo kho (kho này)", lambda: c.get(B + "/stock/report", **{"from": f, "to": t, "warehouseId": wh["id"], "size": 50}))
timed("báo cáo Nhập–Xuất–Tồn gộp theo hàng (cả công ty)", lambda: c.get(B + "/stock/report", **{"from": f, "to": t, "groupBy": "item", "size": 50}))
timed("danh sách phiếu", lambda: c.get(B + "/documents", size=50))
timed(f"huỷ phiếu xuất {lines} dòng (phiếu đảo)", lambda: c.post(f"{B}/documents/{x['id']}/cancel"))
rep = c.get(B + "/stock/report", **{"from": f, "to": t, "warehouseId": wh["id"], "size": 1})
print("tổng sau huỷ:", rep["totals"].get("closingQty"), "(mong", 100 * lines, ")")
