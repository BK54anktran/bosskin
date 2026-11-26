#!/usr/bin/env python3
"""Thử đầu-cuối công tắc "Có tồn riêng" của sản phẩm có định mức (BOM): nhập / đếm / chuyển được; xuất lấy tồn riêng trước, thiếu thì trừ vật tư;
huỷ phiếu hoàn đúng phần đã tách; tắt công tắc khi còn tồn bị chặn. Tạo dữ liệu riêng (mã có hậu tố ngẫu nhiên) nên chạy lại được.
Dùng:  python3 tools/warehouse/smoke_own_stock.py [URL=http://127.0.0.1:8081]"""
import random
import sys

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))
ok = lambda m: print("OK ", m)
near = lambda a, b, eps=0.001: abs(float(a) - float(b)) < eps


def qty(wh, item):
    rows = c.get(B + "/stock", warehouseId=wh, itemId=item)["content"]
    return float(rows[0]["quantity"]) if rows else 0.0


def doc(kind, wh, to=None):
    return c.post(B + "/documents", {"docType": kind, "warehouseId": wh, "toWarehouseId": to})


def lines(d, *rows):
    return c.post(f"{B}/documents/{d['id']}/lines", {"lines": [dict(itemId=i, quantity=q, **({"unitCost": u} if u is not None else {})) for i, q, u in rows]})


def post(d): return c.post(f"{B}/documents/{d['id']}/post")


def item(code, name, kind, price=None, own=None):
    body = {"code": code + sfx, "name": name + " " + sfx, "unit": "cái", "kind": kind, "purchasePrice": price, "active": True}
    if own is not None:
        body["ownStock"] = own
    return c.post(B + "/items", body)


wa = c.post(B + "/warehouses", {"code": "A" + sfx, "name": "Kho A " + sfx, "active": True})
wb = c.post(B + "/warehouses", {"code": "B" + sfx, "name": "Kho B " + sfx, "active": True})
chan, mat = item("CH", "Chân", "ITEM"), item("MT", "Mặt", "ITEM")
ban = item("BAN", "Bàn", "PRODUCT", own=True)           # có tồn riêng
tu = item("TU", "Tủ", "PRODUCT")                        # không có tồn riêng (như cũ)
for p in (ban, tu):
    c.put(f"{B}/items/{p['id']}/bom", {"lines": [{"itemId": chan["id"], "quantity": 4}, {"itemId": mat["id"], "quantity": 1}]})
assert c.get(f"{B}/items/{ban['id']}")["ownStock"] is True and c.get(f"{B}/items/{tu['id']}")["ownStock"] is False
ok("dữ liệu thử: Bàn (có BOM, có tồn riêng), Tủ (có BOM, không tồn riêng)")

# ── Nhập vật tư + nhập sản phẩm có tồn riêng ──
r = doc("RECEIPT", wa["id"])
lines(r, (chan["id"], 100, 1000), (mat["id"], 50, 10000), (ban["id"], 3, 70000))
post(r)
assert near(qty(wa["id"], ban["id"]), 3) and near(qty(wa["id"], chan["id"]), 100)
ok("nhập Bàn ×3 (có tồn riêng) được; Chân 100, Mặt 50")

# Sản phẩm KHÔNG bật tồn riêng vẫn bị chặn
bad = doc("RECEIPT", wa["id"])
c.fails("POST", f"{B}/documents/{bad['id']}/lines", {"lines": [{"itemId": tu["id"], "quantity": 1, "unitCost": 1}]})
c.delete(f"{B}/documents/{bad['id']}")
ok("Tủ (không tồn riêng) vẫn bị chặn khi nhập")

# ── Xuất 2 (đủ tồn riêng): chỉ trừ Bàn ──
i1 = doc("ISSUE", wa["id"])
lines(i1, (ban["id"], 2, None))
ln = next(l for l in c.get(f"{B}/documents/{i1['id']}/lines")["content"] if l["itemId"] == ban["id"])
assert ln["ownStock"] is True and near(ln["stock"], 3) and ln["parts"] == [], ln
post(i1)
assert near(qty(wa["id"], ban["id"]), 1) and near(qty(wa["id"], chan["id"]), 100) and near(qty(wa["id"], mat["id"]), 50)
ok("xuất Bàn ×2: tồn Bàn 3 → 1, vật tư không đổi")

# ── Xuất 5 (tồn riêng 1): 1 từ tồn, 4 theo BOM ──
i2 = doc("ISSUE", wa["id"])
lines(i2, (ban["id"], 5, None))
ln = next(l for l in c.get(f"{B}/documents/{i2['id']}/lines")["content"] if l["itemId"] == ban["id"])
pm = {p["itemCode"]: p["quantity"] for p in ln["parts"]}
assert near(pm[chan["code"]], 16) and near(pm[mat["code"]], 4), ln["parts"]
i2 = post(i2)
assert near(qty(wa["id"], ban["id"]), 0) and near(qty(wa["id"], chan["id"]), 84) and near(qty(wa["id"], mat["id"]), 46)
pl = next(l for l in c.get(f"{B}/documents/{i2['id']}/lines")["content"] if l["itemId"] == ban["id"])
exp = (1 * 70000 + 16 * 1000 + 4 * 10000) / 5
assert near(pl["unitCost"], exp), (pl["unitCost"], exp)
ok(f"xuất Bàn ×5 (tồn 1): Bàn → 0, Chân 100→84, Mặt 50→46; giá vốn dòng = {pl['unitCost']}")

# ── Tồn riêng = 0 vẫn xuất được: toàn bộ theo BOM (kể cả khi tồn âm không phát sinh) ──
i3 = doc("ISSUE", wa["id"])
lines(i3, (ban["id"], 2, None))
post(i3)
assert near(qty(wa["id"], ban["id"]), 0) and near(qty(wa["id"], chan["id"]), 76) and near(qty(wa["id"], mat["id"]), 44)
ok("xuất Bàn ×2 khi tồn riêng = 0: toàn bộ theo BOM (Chân 76, Mặt 44), tồn Bàn vẫn 0")

# ── Huỷ phiếu xuất 5: hoàn đúng phần đã tách ──
c.post(f"{B}/documents/{i2['id']}/cancel")
assert near(qty(wa["id"], ban["id"]), 1) and near(qty(wa["id"], chan["id"]), 92) and near(qty(wa["id"], mat["id"]), 48)
ok("huỷ phiếu xuất ×5: Bàn +1, Chân +16, Mặt +4")

# ── Chuyển kho + đếm ──
t = doc("TRANSFER", wa["id"], to=wb["id"])
lines(t, (ban["id"], 1, None))
post(t)
assert near(qty(wa["id"], ban["id"]), 0) and near(qty(wb["id"], ban["id"]), 1)
k = doc("COUNT", wb["id"])
lines(k, (ban["id"], 1, None))
assert post(k)["status"] == "POSTED"
ok("chuyển kho Bàn ×1 và phiếu tồn (đếm) Bàn đều được")

# ── Bật / tắt công tắc ──
c.fails("PUT", f"{B}/items/{ban['id']}", {"name": ban["name"], "unit": "cái", "kind": "PRODUCT", "ownStock": False})   # còn tồn ở kho B
ok("tắt 'Có tồn riêng' khi còn tồn: bị chặn")
c.put(f"{B}/items/{tu['id']}", {"name": tu["name"], "unit": "cái", "kind": "PRODUCT", "ownStock": True})
assert c.get(f"{B}/items/{tu['id']}")["ownStock"] is True
ok("bật 'Có tồn riêng' cho Tủ được")
print("TẤT CẢ ĐẠT")
