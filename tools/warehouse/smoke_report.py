#!/usr/bin/env python3
"""Thử báo cáo Nhập – Xuất – Tồn theo kỳ (GET /stock/report). Chạy lại được (mã có hậu tố ngẫu nhiên).
Dùng:  python3 tools/warehouse/smoke_report.py [URL=http://127.0.0.1:8081]"""
import random
import sys
from datetime import date, timedelta

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))
ok = lambda m: print("OK ", m)
near = lambda a, b, eps=0.01: abs(float(a) - float(b)) < eps
today = date.today()


def move(kind, wh, item, q, cost=None, to=None):
    d = c.post(B + "/documents", {"docType": kind, "warehouseId": wh, "toWarehouseId": to})
    c.post(f"{B}/documents/{d['id']}/lines", {"lines": [dict(itemId=item, quantity=q, **({"unitCost": cost} if cost is not None else {}))]})
    c.post(f"{B}/documents/{d['id']}/post")


def rep(**q):
    return c.get(B + "/stock/report", **q)


wa = c.post(B + "/warehouses", {"code": "RA" + sfx, "name": "Kho RA " + sfx, "active": True})
wb = c.post(B + "/warehouses", {"code": "RB" + sfx, "name": "Kho RB " + sfx, "active": True})
it = c.post(B + "/items", {"code": "R1" + sfx, "name": "Hàng R1 " + sfx, "unit": "cái", "kind": "ITEM", "active": True})
i = it["id"]
move("RECEIPT", wa["id"], i, 10, 100)      # tồn 10 @100
move("RECEIPT", wa["id"], i, 10, 200)      # tồn 20 @150
move("ISSUE", wa["id"], i, 4)              # tồn 16 @150, xuất 4 giá 150
move("TRANSFER", wa["id"], i, 6, to=wb["id"])   # A: 10 @150, B: 6 @150

f, t = (today - timedelta(days=1)).isoformat(), (today + timedelta(days=1)).isoformat()
r = rep(**{"from": f, "to": t, "itemId": i, "groupBy": "warehouse"})
rows = {x["warehouseCode"]: x for x in r["rows"]["content"]}
a, b = rows["RA" + sfx], rows["RB" + sfx]
assert near(a["openingQty"], 0) and near(a["inQty"], 20) and near(a["outQty"], 10) and near(a["closingQty"], 10), a
assert near(a["inValue"], 3000) and near(a["outValue"], 1500) and near(a["closingValue"], 1500), a
ok("kho A: đầu 0, nhập 20 (3.000), xuất 10 (1.500: 4 bán + 6 chuyển), cuối 10 = 1.500")
assert near(b["inQty"], 6) and near(b["inValue"], 900) and near(b["closingQty"], 6) and near(b["closingValue"], 900), b
ok("kho B nhận chuyển 6 @150 = 900")

g = rep(**{"from": f, "to": t, "itemId": i, "groupBy": "item"})["rows"]["content"]
assert len(g) == 1 and near(g[0]["inQty"], 20) and near(g[0]["outQty"], 4) and near(g[0]["closingQty"], 16) and near(g[0]["closingValue"], 2400), g
ok("gộp theo hàng: nhập 20, xuất 4 (chuyển kho nội bộ không tính), cuối 16 = 2.400")
tot = rep(**{"from": f, "to": t, "itemId": i})["totals"]
assert near(tot["closingQty"], 16), tot
ok("dòng tổng cộng toàn bộ kết quả lọc")

# Kỳ trong tương lai: tồn đầu = tồn cuối của kỳ trước, không phát sinh
fut = (today + timedelta(days=5)).isoformat()
r2 = rep(**{"from": fut, "to": (today + timedelta(days=9)).isoformat(), "itemId": i, "warehouseId": wa["id"]})["rows"]["content"]
assert len(r2) == 1 and near(r2[0]["openingQty"], 10) and near(r2[0]["inQty"], 0) and near(r2[0]["closingQty"], 10) and near(r2[0]["openingValue"], 1500), r2
ok("kỳ sau không phát sinh: đầu kỳ 10 = 1.500 chuyển sang, cuối kỳ 10")

# Kỳ trước khi có sổ: không có dòng
old = rep(**{"from": "2020-01-01", "to": "2020-12-31", "itemId": i})["rows"]
assert old["totalElements"] == 0 if "totalElements" in old else len(old["content"]) == 0
ok("kỳ trước khi có sổ → không có dòng")

body = c.fails("GET", B + "/stock/report?from=2026-02-01&to=2026-01-01")
assert "report_range_invalid" in body, body
ok("khoảng ngày ngược → 400 error.warehouse.report_range_invalid")
print("XONG: báo cáo Nhập – Xuất – Tồn chạy đúng")
