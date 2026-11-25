#!/usr/bin/env python3
"""Thử đầu-cuối API danh mục Kho (loại kho, kho, hàng, mã phụ, định mức, tìm kiếm). Chạy lại được: dùng mã có hậu tố ngẫu nhiên.
Dùng:  python3 tools/warehouse/smoke_catalog.py [URL=http://127.0.0.1:8081]"""
import random
import sys

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))
ok = lambda m: print("OK ", m)

wt = c.post("/api/v1/warehouse/warehouse-types", {"code": "VT" + sfx, "name": "Kho vật tư " + sfx, "active": True})
ok(f"loại kho {wt['code']}")
c.fails("POST", "/api/v1/warehouse/warehouse-types", {"code": "VT" + sfx, "name": "trùng"})
wh = c.post("/api/v1/warehouse/warehouses", {"code": "K" + sfx, "name": "Kho chính " + sfx, "address": "Xưởng A", "typeId": wt["id"], "note": "thử", "active": True})
ok(f"kho {wh['code']} loại {wh.get('typeName')}")
c.fails("POST", "/api/v1/warehouse/warehouses", {"code": "K" + sfx, "name": "trùng"})
opts = c.get("/api/v1/warehouse/warehouses/user-options")
ok(f"{len(opts)} tài khoản để gán kho")
mem = c.put(f"/api/v1/warehouse/warehouses/{wh['id']}/members", {"userIds": [o["id"] for o in opts[:1]]})
ok(f"gán {len(mem)} người vào kho")

vat = c.post("/api/v1/warehouse/items", {"code": "GO" + sfx, "name": "Gỗ sồi tấm", "unit": "m²", "kind": "ITEM", "itemGroup": "Nguyên liệu", "minStock": 10, "purchasePrice": 185000, "active": True})
oc = c.post("/api/v1/warehouse/items", {"code": "OC" + sfx, "name": "Ốc vít 4cm", "unit": "cái", "kind": "ITEM", "itemGroup": "Phụ kiện", "active": True})
sp = c.post("/api/v1/warehouse/items", {"code": "BAN" + sfx, "name": "Bàn ăn gỗ sồi", "unit": "cái", "kind": "PRODUCT", "itemGroup": "Nội thất", "active": True})
ok(f"hàng {vat['code']}, {oc['code']}, {sp['code']}")
c.fails("POST", "/api/v1/warehouse/items", {"code": "GO" + sfx, "name": "trùng", "unit": "cái", "kind": "ITEM"})

codes = c.put(f"/api/v1/warehouse/items/{oc['id']}/codes", {"codes": [
    {"codeType": "BARCODE", "code": "89350" + sfx + "1"}, {"codeType": "SUPPLIER", "code": "BM-" + sfx, "supplier": "Gỗ Bình Minh"}]})
ok(f"{len(codes)} mã phụ")
c.fails("PUT", f"/api/v1/warehouse/items/{vat['id']}/codes", {"codes": [{"codeType": "BARCODE", "code": "89350" + sfx + "1"}]})
c.fails("PUT", f"/api/v1/warehouse/items/{vat['id']}/codes", {"codes": [{"codeType": "SUPPLIER", "code": "X1"}]})

bom = c.put(f"/api/v1/warehouse/items/{sp['id']}/bom", {"lines": [{"itemId": vat["id"], "quantity": 1.5}, {"itemId": oc["id"], "quantity": 16}]})
ok(f"định mức {len(bom)} dòng")
c.fails("PUT", f"/api/v1/warehouse/items/{vat['id']}/bom", {"lines": [{"itemId": oc["id"], "quantity": 1}]})            # vật tư không có BOM
c.fails("PUT", f"/api/v1/warehouse/items/{sp['id']}/bom", {"lines": [{"itemId": sp["id"], "quantity": 1}]})              # thành phần phải là vật tư
c.fails("PUT", f"/api/v1/warehouse/items/{sp['id']}/bom", {"lines": [{"itemId": vat["id"], "quantity": 1}, {"itemId": vat["id"], "quantity": 2}]})
assert c.get(f"/api/v1/warehouse/items/{sp['id']}")["hasBom"] is True
ok("hasBom = true")

hits = c.get("/api/v1/warehouse/items/search", q="oc vit")                      # không dấu
assert any(h["id"] == oc["id"] for h in hits), hits
ok("tìm 'oc vit' ra Ốc vít")
hits = c.get("/api/v1/warehouse/items/search", q="BM-" + sfx)                   # mã nhà cung cấp
assert any(h["id"] == oc["id"] and h.get("matchedType") == "SUPPLIER" for h in hits), hits
ok("tìm theo mã nhà cung cấp")
hits = c.get("/api/v1/warehouse/items/by-code", code="89350" + sfx + "1")
assert [h["id"] for h in hits] == [oc["id"]], hits
ok("tra mã vạch")
page = c.get("/api/v1/warehouse/items", kind="PRODUCT", keyword="ban an")
assert any(i["id"] == sp["id"] for i in page["content"]), page
ok(f"danh sách sản phẩm lọc 'ban an': {page['totalElements']}")
assert "Nội thất" in c.get("/api/v1/warehouse/items/groups")
c.fails("PUT", f"/api/v1/warehouse/items/{sp['id']}", {"code": "BAN" + sfx, "name": "Bàn", "unit": "cái", "kind": "ITEM"})   # đổi loại khi có BOM
c.patch(f"/api/v1/warehouse/items/{oc['id']}/active", {"active": False})
assert c.get(f"/api/v1/warehouse/items/{oc['id']}")["active"] is False
c.patch(f"/api/v1/warehouse/items/{oc['id']}/active", {"active": True})
ok("ngừng dùng / dùng lại")
print("XONG: danh mục chạy đúng")
