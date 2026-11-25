#!/usr/bin/env python3
"""Thử đầu-cuối phiếu, ghi sổ, giá vốn, tồn âm, định mức, chuyển kho, phiếu tồn, huỷ (phiếu đảo), thẻ kho, mức dùng, tổng quan.
Tạo dữ liệu riêng (mã có hậu tố ngẫu nhiên) nên chạy lại được. Dùng:  python3 tools/warehouse/smoke_vouchers.py [URL=http://127.0.0.1:8081]"""
import random
import sys
from datetime import date

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))
ok = lambda m: print("OK ", m)
near = lambda a, b, eps=0.001: abs(float(a) - float(b)) < eps
today = date.today().isoformat()


def stock(wh, item):
    rows = c.get(B + "/stock", warehouseId=wh, itemId=item)["content"]
    return rows[0] if rows else None


def qty(wh, item):
    r = stock(wh, item)
    return float(r["quantity"]) if r else 0.0


def doc(kind, wh, to=None, tpl=None, reason=None, cp=None):
    return c.post(B + "/documents", {"docType": kind, "warehouseId": wh, "toWarehouseId": to, "templateId": tpl, "reason": reason, "counterparty": cp})


def lines(d, *rows):
    return c.post(f"{B}/documents/{d['id']}/lines", {"lines": [dict(itemId=i, quantity=q, **({"unitCost": u} if u is not None else {})) for i, q, u in rows]})


def mk_item(code, name, kind, price=None):
    return c.post(B + "/items", {"code": code + sfx, "name": name + " " + sfx, "unit": "cái", "kind": kind, "purchasePrice": price, "active": True})


wa = c.post(B + "/warehouses", {"code": "A" + sfx, "name": "Kho A " + sfx, "active": True})
wb = c.post(B + "/warehouses", {"code": "B" + sfx, "name": "Kho B " + sfx, "active": True})
go, oc, tn = mk_item("GO", "Gỗ", "ITEM"), mk_item("OC", "Ốc vít", "ITEM"), mk_item("TN", "Tay nắm", "PRODUCT", price=18000)
ban = mk_item("BAN", "Bàn", "PRODUCT")
c.put(f"{B}/items/{ban['id']}/bom", {"lines": [{"itemId": go["id"], "quantity": 1.5}, {"itemId": oc["id"], "quantity": 16}]})
ok("dữ liệu thử: 2 kho, 4 hàng (Bàn có định mức)")

# ── Nhập ──
r1 = doc("RECEIPT", wa["id"], reason="nhập đầu", cp="NCC thử")
assert r1["docNo"].startswith("PN-" + str(date.today().year)) and r1["status"] == "DRAFT"
lines(r1, (go["id"], 100, 100000), (oc["id"], 1000, 500), (tn["id"], 50, 20000))
r1 = c.post(f"{B}/documents/{r1['id']}/post")
assert r1["status"] == "POSTED"
assert near(qty(wa["id"], go["id"]), 100) and near(qty(wa["id"], oc["id"]), 1000)
r2 = doc("RECEIPT", wa["id"])
lines(r2, (go["id"], 50, 130000))
c.post(f"{B}/documents/{r2['id']}/post")
s = stock(wa["id"], go["id"])
assert near(s["quantity"], 150) and near(s["avgCost"], 110000), s
ok("nhập: tồn 150, giá vốn bình quân 110.000")
c.fails("POST", f"{B}/documents/{r1['id']}/post", status=400)                      # đã ghi sổ
c.fails("PUT", f"{B}/documents/{r1['id']}", {"reason": "x"})                        # không sửa phiếu đã ghi sổ
bad = doc("RECEIPT", wa["id"])
c.fails("POST", f"{B}/documents/{bad['id']}/lines", {"lines": [{"itemId": ban["id"], "quantity": 1}]})   # sản phẩm có BOM không nhập được
lines(bad, (go["id"], 1, None))
c.fails("POST", f"{B}/documents/{bad['id']}/post")                                  # thiếu đơn giá (go không có giá nhập mặc định)
c.delete(f"{B}/documents/{bad['id']}")
ok("từ chối: ghi sổ lại, sửa phiếu đã ghi sổ, BOM trong phiếu nhập, thiếu đơn giá; xoá nháp")

# ── Xuất: định mức + tồn âm ──
i1 = doc("ISSUE", wa["id"], reason="xưởng")
lines(i1, (ban["id"], 10, None), (tn["id"], 60, None))
ls = c.get(f"{B}/documents/{i1['id']}/lines")["content"]
bl = next(l for l in ls if l["itemId"] == ban["id"])
assert len(bl["parts"]) == 2 and any(p["itemCode"] == go["code"] and near(p["quantity"], 15) for p in bl["parts"]), bl
tl = next(l for l in ls if l["itemId"] == tn["id"])
assert tl["willBeNegative"] is True and near(tl["stock"], 50), tl
ok("xem trước: Bàn ×10 → Gỗ 15, Ốc 160; Tay nắm sẽ âm")
i1 = c.post(f"{B}/documents/{i1['id']}/post")
assert near(qty(wa["id"], go["id"]), 135) and near(qty(wa["id"], oc["id"]), 840) and near(qty(wa["id"], tn["id"]), -10)
assert c.get(B + "/stock", warehouseId=wa["id"], itemId=ban["id"])["content"] == []         # sản phẩm có BOM không có tồn riêng
ok("xuất: Gỗ 135, Ốc 840, Tay nắm −10 (không chặn thiếu tồn)")
posted = c.get(f"{B}/documents/{i1['id']}/lines")["content"]
pb = next(l for l in posted if l["itemId"] == ban["id"])
assert near(pb["unitCost"], (15 * 110000 + 160 * 500) / 10), pb
ok(f"trị giá dòng Bàn = {pb['unitCost']} / cái")
r3 = doc("RECEIPT", wa["id"])
lines(r3, (tn["id"], 30, 25000))
c.post(f"{B}/documents/{r3['id']}/post")
s = stock(wa["id"], tn["id"])
assert near(s["quantity"], 20) and near(s["avgCost"], 25000), s
ok("nhập bù khi tồn âm: giá vốn = giá nhập mới (25.000), tồn 20")

# ── Chuyển kho ──
t1 = doc("TRANSFER", wa["id"], to=wb["id"])
c.fails("POST", B + "/documents", {"docType": "TRANSFER", "warehouseId": wa["id"], "toWarehouseId": wa["id"]})
lines(t1, (oc["id"], 100, None))
c.post(f"{B}/documents/{t1['id']}/post")
assert near(qty(wa["id"], oc["id"]), 740) and near(qty(wb["id"], oc["id"]), 100) and near(stock(wb["id"], oc["id"])["avgCost"], 500)
ok("chuyển kho: A 740, B 100, giá vốn giữ 500")

# ── Phiếu tồn (đếm) ──
k1 = doc("COUNT", wa["id"], reason="đếm cuối ngày")
lines(k1, (go["id"], 130, None), (oc["id"], 740, None))
k1 = c.post(f"{B}/documents/{k1['id']}/post")
assert k1["status"] == "POSTED" and near(qty(wa["id"], go["id"]), 135)
kl = c.get(f"{B}/documents/{k1['id']}/lines")["content"]
assert near(next(l for l in kl if l["itemId"] == go["id"])["bookQuantity"], 135)
k2 = doc("COUNT", wa["id"])
lines(k2, (go["id"], 1, None))
body = c.fails("POST", f"{B}/documents/{k2['id']}/post")
assert "count_exists" in body, body
c.delete(f"{B}/documents/{k2['id']}")
c.fails("POST", B + "/documents", {"docType": "COUNT", "warehouseId": wa["id"], "docDate": "2999-01-01"})
ok("phiếu tồn: không đổi tồn, chụp tồn sổ sách 135; trùng kho × ngày bị chặn; ngày tương lai bị chặn")

# ── Huỷ = phiếu đảo ──
res = c.post(f"{B}/documents/{i1['id']}/cancel")
assert res["voucher"]["status"] == "CANCELLED" and res["reversal"]["status"] == "POSTED" and res["reversal"]["reversesId"] == i1["id"], res
assert near(qty(wa["id"], go["id"]), 150) and near(qty(wa["id"], oc["id"]), 900), (qty(wa["id"], go["id"]), qty(wa["id"], oc["id"]))
ok("huỷ phiếu xuất Bàn: Gỗ 150, Ốc 900 (trả đúng vật tư theo bản chụp)")
c.fails("POST", f"{B}/documents/{res['reversal']['id']}/cancel")
cr = c.post(f"{B}/documents/{k1['id']}/cancel")
assert cr["reversal"] is None and cr["voucher"]["status"] == "CANCELLED"
ok("huỷ phiếu tồn trực tiếp (không phiếu đảo); phiếu đảo không huỷ được")

# ── Thẻ kho, tồn gộp, tổng quan ──
led = c.get(B + "/stock/ledger", itemId=go["id"])
assert led["entries"]["totalElements"] >= 4 and near(led["closing"], 150), led["closing"]
assert all(e["balanceAfter"] is not None for e in led["entries"]["content"])
ok(f"thẻ kho Gỗ: {led['entries']['totalElements']} dòng, tồn cuối {led['closing']}")
g = c.get(B + "/stock", itemId=oc["id"], groupBy="item")["content"][0]
assert near(g["quantity"], 1000), g           # A 900 + B 100
ov = c.get(B + "/overview")
assert ov["warehouseCount"] >= 2 and any(x["itemCode"] == tn["code"] for x in ov["negative"]) is False   # Tay nắm đã dương
ok("tồn gộp theo hàng, tổng quan")

# ── Dán / nhập mã, giới hạn ──
p1 = doc("RECEIPT", wa["id"])
pv = c.post(f"{B}/documents/{p1['id']}/lines/paste-preview", {"rows": [{"code": go["code"], "quantity": 5, "unitCost": 1}, {"code": "KHONGCO" + sfx, "quantity": 1}, {"code": oc["code"], "quantity": -3}]})
st = [r["status"] for r in pv["rows"]]
assert st == ["OK", "NOT_FOUND", "INVALID"], st
ap = c.post(f"{B}/documents/{p1['id']}/lines/paste-apply", {"rows": [{"itemId": go["id"], "quantity": 5, "unitCost": 100}, {"itemId": go["id"], "quantity": 2}]})
assert ap["lineCount"] == 1, ap
ls = c.get(f"{B}/documents/{p1['id']}/lines")["content"]
assert near(ls[0]["quantity"], 7), ls
c.delete(f"{B}/documents/{p1['id']}")
ok("dán: nhận diện OK / không thấy / sai số lượng; áp dụng cộng dồn")

# ── Danh sách phiếu ──
lst = c.get(B + "/documents", type="RECEIPT", warehouseId=wa["id"])
assert lst["totalElements"] >= 3
lst = c.get(B + "/documents", status="CANCELLED", warehouseId=wa["id"])
assert lst["totalElements"] >= 2
ok("danh sách phiếu có lọc")
print("XONG: phiếu / ghi sổ / tồn chạy đúng")
