#!/usr/bin/env python3
"""Thử điều chỉnh chênh lệch tồn từ phiếu tồn: xem trước, sinh phiếu nhập (thừa) / xuất (thiếu) nháp, ghi sổ thì tồn khớp số đếm,
không điều chỉnh hai lần, huỷ rồi điều chỉnh lại. Dùng:  python3 tools/warehouse/smoke_adjust.py [URL=http://127.0.0.1:8081]"""
import random
import sys

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))
ok = lambda m: print("OK ", m)
near = lambda a, b, eps=0.001: abs(float(a) - float(b)) < eps

wh = c.post(B + "/warehouses", {"code": "J" + sfx, "name": "Kho đếm lệch " + sfx, "active": True})
mk = lambda code, price=None: c.post(B + "/items", {"code": code + sfx, "name": code + " " + sfx, "unit": "cái", "kind": "ITEM", "purchasePrice": price, "active": True})
a, b, cc, d = mk("JA", 9), mk("JB", 9), mk("JC", 5), mk("JD", 9)
rc = c.post(B + "/documents", {"docType": "RECEIPT", "warehouseId": wh["id"]})
c.post(f"{B}/documents/{rc['id']}/lines", {"lines": [{"itemId": i["id"], "quantity": 100, "unitCost": 10} for i in (a, b, d)]})
c.post(f"{B}/documents/{rc['id']}/post")


def qty(item):
    r = c.get(B + "/stock", warehouseId=wh["id"], itemId=item["id"])["content"]
    return float(r[0]["quantity"]) if r else 0.0


cnt = c.post(B + "/documents", {"docType": "COUNT", "warehouseId": wh["id"]})
body = c.fails("GET", f"{B}/documents/{cnt['id']}/adjust-preview")
assert "doc_not_posted" in body, body
ok("phiếu tồn chưa ghi sổ → không điều chỉnh được")
c.post(f"{B}/documents/{cnt['id']}/lines", {"lines": [{"itemId": a["id"], "quantity": 70}, {"itemId": b["id"], "quantity": 100}, {"itemId": cc["id"], "quantity": 4}, {"itemId": d["id"], "quantity": 120}]})
c.post(f"{B}/documents/{cnt['id']}/post")
body = c.fails("GET", f"{B}/documents/{rc['id']}/adjust-preview")
assert "not_a_count" in body, body
ok("phiếu không phải phiếu tồn → 400 not_a_count")

pv = c.get(f"{B}/documents/{cnt['id']}/adjust-preview")
by = {l["itemCode"]: l for l in pv["lines"]}
assert near(by["JA" + sfx]["variance"], -30) and near(by["JB" + sfx]["variance"], 0) and near(by["JC" + sfx]["variance"], 4) and near(by["JD" + sfx]["variance"], 20), by
assert near(by["JA" + sfx]["currentBook"], 100) and near(by["JA" + sfx]["unitCost"], 10) and near(by["JA" + sfx]["value"], -300), by["JA" + sfx]
assert not any(l["alreadyAdjusted"] for l in pv["lines"])
ok("xem trước: A −30 (−300), B 0, C +4, D +20")

r = c.post(f"{B}/documents/{cnt['id']}/adjust", {})
assert r["receipt"]["status"] == "DRAFT" and r["issue"]["status"] == "DRAFT" and r["skipped"] == 1, r
assert r["receipt"]["docType"] == "RECEIPT" and r["issue"]["docType"] == "ISSUE", r
rl = {l["itemCode"]: l for l in c.get(f"{B}/documents/{r['receipt']['id']}/lines")["content"]}
assert near(rl["JC" + sfx]["quantity"], 4) and near(rl["JC" + sfx]["unitCost"], 5) and near(rl["JD" + sfx]["quantity"], 20) and near(rl["JD" + sfx]["unitCost"], 10), rl
il = c.get(f"{B}/documents/{r['issue']['id']}/lines")["content"]
assert len(il) == 1 and near(il[0]["quantity"], 30), il
ok("sinh phiếu nhập nháp (C 4 @5, D 20 @10) và phiếu xuất nháp (A 30); tồn chưa đổi")
assert near(qty(a), 100) and near(qty(d), 100)

c.post(f"{B}/documents/{r['receipt']['id']}/post")
c.post(f"{B}/documents/{r['issue']['id']}/post")
assert near(qty(a), 70) and near(qty(b), 100) and near(qty(cc), 4) and near(qty(d), 120)
ok("ghi sổ hai phiếu → tồn khớp số đếm: A 70, B 100, C 4, D 120")

pv2 = c.get(f"{B}/documents/{cnt['id']}/adjust-preview")
assert all(near(l["variance"], 0) for l in pv2["lines"]) and sum(1 for l in pv2["lines"] if l["alreadyAdjusted"]) == 3, pv2
r2 = c.post(f"{B}/documents/{cnt['id']}/adjust", {})
assert r2["receipt"] is None and r2["issue"] is None and r2["skipped"] == 4, r2
ok("điều chỉnh lần hai: không còn chênh lệch, không tạo phiếu")

# Huỷ phiếu xuất điều chỉnh → A lại thiếu 30 và được điều chỉnh lại; chọn riêng hàng
c.post(f"{B}/documents/{r['issue']['id']}/cancel")
assert near(qty(a), 100)
pv3 = {l["itemCode"]: l for l in c.get(f"{B}/documents/{cnt['id']}/adjust-preview")["lines"]}
assert near(pv3["JA" + sfx]["variance"], -30) and not pv3["JA" + sfx]["alreadyAdjusted"] and pv3["JD" + sfx]["alreadyAdjusted"], pv3
r3 = c.post(f"{B}/documents/{cnt['id']}/adjust", {"itemIds": [a["id"]]})
assert r3["receipt"] is None and r3["issue"]["status"] == "DRAFT", r3
ok("huỷ phiếu xuất điều chỉnh → hàng A điều chỉnh lại được; chọn riêng hàng")
# Phiếu nháp bị xoá thì cũng không còn chặn
c.delete(f"{B}/documents/{r3['issue']['id']}")
r4 = c.post(f"{B}/documents/{cnt['id']}/adjust", {"itemIds": [a["id"]]})
assert r4["issue"] is not None, r4
ok("xoá phiếu nháp điều chỉnh → tạo lại được")
print("XONG: điều chỉnh chênh lệch tồn chạy đúng")
