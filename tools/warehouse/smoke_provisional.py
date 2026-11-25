#!/usr/bin/env python3
"""Thử giá vốn tạm của phần xuất vượt tồn + điều chỉnh khi nhập bù (docs/thiet-ke/warehouse.md mục 12).
Chạy lại được (mã có hậu tố ngẫu nhiên). Dùng:  python3 tools/warehouse/smoke_provisional.py [URL=http://127.0.0.1:8081]"""
import random
import sys

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))
ok = lambda m: print("OK ", m)
near = lambda a, b, eps=0.005: abs(float(a) - float(b)) < eps


def doc(kind, wh, to=None):
    return c.post(B + "/documents", {"docType": kind, "warehouseId": wh, "toWarehouseId": to})


def lines(d, *rows):
    return c.post(f"{B}/documents/{d['id']}/lines", {"lines": [dict(itemId=i, quantity=q, **({"unitCost": u} if u is not None else {})) for i, q, u in rows]})


def post(d): return c.post(f"{B}/documents/{d['id']}/post")


def move(kind, wh, item, q, cost=None, to=None):
    d = doc(kind, wh, to)
    lines(d, (item, q, cost))
    post(d)
    return d


def adjustments(item, wh=None):
    return c.get(B + "/stock/cost-adjustments", itemId=item, warehouseId=wh)["content"]


def stock(wh, item):
    r = c.get(B + "/stock", warehouseId=wh, itemId=item)["content"]
    return r[0]


wa = c.post(B + "/warehouses", {"code": "A" + sfx, "name": "Kho A " + sfx, "active": True})
wb = c.post(B + "/warehouses", {"code": "B" + sfx, "name": "Kho B " + sfx, "active": True})
mk = lambda code, price=None: c.post(B + "/items", {"code": code + sfx, "name": code + " " + sfx, "unit": "cái", "kind": "ITEM", "purchasePrice": price, "active": True})

# 1) Hàng chưa từng nhập, giá nhập mặc định 50: xuất 5 → tồn -5 giá tạm 50; nhập 8 giá 70 → điều chỉnh (70-50)×5 = 100
i1 = mk("P1", 50)
move("ISSUE", wa["id"], i1["id"], 5)
assert near(stock(wa["id"], i1["id"])["quantity"], -5); ok("xuất vượt tồn: tồn -5")
led = c.get(B + "/stock/ledger", itemId=i1["id"], warehouseId=wa["id"])["entries"]["content"]
assert near(led[0]["provisionalQty"], 5) and near(led[0]["unitCost"], 50); ok("thẻ kho đánh dấu giá tạm 5 × 50")
assert adjustments(i1["id"]) == []
r1 = move("RECEIPT", wa["id"], i1["id"], 8, 70)
adj = adjustments(i1["id"])
assert len(adj) == 1 and adj[0]["kind"] == "SETTLE" and near(adj[0]["quantity"], 5) and near(adj[0]["deltaValue"], 100), adj; ok("nhập bù 8 giá 70 → điều chỉnh +100 (5 × 20)")
s = stock(wa["id"], i1["id"])
assert near(s["quantity"], 3) and near(s["avgCost"], 70); ok("tồn 3 giá vốn 70")
move("RECEIPT", wa["id"], i1["id"], 4, 80)
assert len(adjustments(i1["id"])) == 1; ok("nhập tiếp khi không còn lớp tạm → không sinh điều chỉnh")

# 2) Hai lần xuất tạm giá khác nhau, nhập bù một lần: dùng lớp cũ trước
i2 = mk("P2")
move("RECEIPT", wa["id"], i2["id"], 2, 40)           # tồn 2 giá 40
move("ISSUE", wa["id"], i2["id"], 5)                 # vượt 3 giá tạm 40
move("RECEIPT", wa["id"], i2["id"], 1, 100)          # bù 1 (tồn -3 → -2): lớp 3 → dùng 1, điều chỉnh (100-40)×1=60
move("ISSUE", wa["id"], i2["id"], 1)                 # tồn -3, giá tạm = giá bình quân hiện tại 100
move("RECEIPT", wa["id"], i2["id"], 10, 90)          # bù 3 + ... lớp còn: 2@40 và 1@100
adj = adjustments(i2["id"])
tot = sum(float(a["deltaValue"]) for a in adj)
assert near(tot, 60 + (90 - 40) * 2 + (90 - 100) * 1), (tot, adj); ok(f"nhiều lớp: tổng điều chỉnh {tot:.2f} = 60 + 100 − 10")

# 3) Chuyển kho: nguồn có giá thật → kho đích tất toán lớp tạm bằng giá nguồn
i3 = mk("P3", 10)
move("ISSUE", wb["id"], i3["id"], 2)                 # kho B: tạm 10 × 2
move("RECEIPT", wa["id"], i3["id"], 5, 30)           # kho A có hàng giá 30
move("TRANSFER", wa["id"], i3["id"], 3, to=wb["id"])  # chuyển A → B 3 @30
adj = adjustments(i3["id"], wb["id"])
assert len(adj) == 1 and near(adj[0]["deltaValue"], 40), adj; ok("chuyển kho từ giá đã biết → tất toán kho đích (30−10)×2 = 40")

# 4) Huỷ phiếu xuất đã tất toán: nhập lại theo giá hiệu lực, đảo điều chỉnh
i4 = mk("P4", 50)
x = move("ISSUE", wa["id"], i4["id"], 4)             # tạm 4 @50
move("RECEIPT", wa["id"], i4["id"], 6, 70)           # điều chỉnh +80, tồn 2 @70
assert near(sum(float(a["deltaValue"]) for a in adjustments(i4["id"])), 80)
c.post(f"{B}/documents/{x['id']}/cancel")
adj = adjustments(i4["id"])
assert near(sum(float(a["deltaValue"]) for a in adj), 0) and any(a["kind"] == "REVERSAL" for a in adj), adj; ok("huỷ phiếu xuất đã tất toán → điều chỉnh đảo, tổng 0")
s = stock(wa["id"], i4["id"])
assert near(s["quantity"], 6) and near(s["avgCost"], 70), s; ok("tồn khôi phục 6 giá 70 (giá hiệu lực 70, không phải giá tạm 50)")

# 5) Huỷ phiếu xuất CHƯA tất toán: không điều chỉnh
i5 = mk("P5", 20)
y = move("ISSUE", wa["id"], i5["id"], 3)
c.post(f"{B}/documents/{y['id']}/cancel")
assert adjustments(i5["id"]) == [] and near(stock(wa["id"], i5["id"])["quantity"], 0); ok("huỷ phiếu xuất tạm chưa tất toán → tồn 0, không điều chỉnh")
move("RECEIPT", wa["id"], i5["id"], 4, 99)
assert adjustments(i5["id"]) == []; ok("nhập sau đó không tất toán lớp đã được đảo")

print("XONG: giá vốn tạm + điều chỉnh chạy đúng")
