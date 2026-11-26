#!/usr/bin/env python3
"""Thử đầu-cuối API mẫu phiếu (tạo mẫu + trường, thêm / sắp xếp hàng, nhân bản, giới hạn). Cần chạy smoke_catalog.py trước ít nhất một lần (có hàng).
Dùng:  python3 tools/warehouse/smoke_templates.py [URL=http://127.0.0.1:8081]"""
import random
import sys

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))
ok = lambda m: print("OK ", m)
B = "/api/v1/warehouse"

items = [i for i in c.get(B + "/items", kind="ITEM", size=50)["content"] if i["active"]][:3]
assert len(items) >= 2, "cần ít nhất 2 vật tư: chạy smoke_catalog.py trước"
fields = [
    {"scope": "HEADER", "code": "ca_dem", "label": "Ca đếm", "labelEn": "Shift", "fieldType": "SELECT", "required": True, "showInPrint": True, "filterEnabled": True,
     "options": [{"value": "sang", "label": "Sáng", "labelEn": "Morning"}, {"value": "chieu", "label": "Chiều", "labelEn": "Afternoon"}], "sortOrder": 0},
    {"scope": "HEADER", "code": "giam_sat", "label": "Người giám sát", "fieldType": "TEXT", "sortOrder": 1},
    {"scope": "LINE", "code": "tinh_trang", "label": "Tình trạng", "fieldType": "SELECT", "options": [{"value": "tot", "label": "Tốt"}, {"value": "hu", "label": "Hư"}], "sortOrder": 0},
    {"scope": "LINE", "code": "vi_tri", "label": "Vị trí kệ", "fieldType": "TEXT", "sortOrder": 1},
]
t = c.post(B + "/voucher-templates", {"code": "DEM" + sfx, "name": "Đếm cuối ngày " + sfx, "docType": "COUNT", "description": "thử", "sortOrder": 1, "active": True, "fields": fields})
ok(f"mẫu {t['id']} với {len(t['fields'])} trường")
assert len(t["fields"]) == 4

c.fails("POST", B + "/voucher-templates", {"code": "X" + sfx, "name": "x", "docType": "COUNT", "fields": [fields[1], dict(fields[1])]})                       # trùng mã trường
c.fails("POST", B + "/voucher-templates", {"code": "X" + sfx, "name": "x", "docType": "COUNT", "fields": [{"scope": "LINE", "code": "BAD CODE", "label": "x", "fieldType": "TEXT"}]})
c.fails("POST", B + "/voucher-templates", {"code": "X" + sfx, "name": "x", "docType": "COUNT", "fields": [{"scope": "HEADER", "code": "s", "label": "x", "fieldType": "SELECT", "options": []}]})
ok("từ chối trùng mã / mã sai / SELECT thiếu lựa chọn")

r = c.post(f"{B}/voucher-templates/{t['id']}/items", {"itemIds": [i["id"] for i in items]})
ok(f"thêm hàng vào mẫu: {r}")
page = c.get(f"{B}/voucher-templates/{t['id']}/items", size=50)
assert page["totalElements"] == len(items), page
order = [i["itemId"] for i in reversed(page["content"])]
c.put(f"{B}/voucher-templates/{t['id']}/items/order", {"itemIds": order})
page2 = c.get(f"{B}/voucher-templates/{t['id']}/items", size=50)
assert [i["itemId"] for i in page2["content"]] == order, page2
ok("sắp lại thứ tự hàng")

bom_products = [i for i in c.get(B + "/items", kind="PRODUCT", size=50)["content"] if i.get("hasBom")]
if bom_products:
    c.fails("POST", f"{B}/voucher-templates/{t['id']}/items", {"itemIds": [bom_products[0]["id"]]})
    ok("từ chối sản phẩm có định mức trong mẫu phiếu tồn")

cl = c.post(f"{B}/voucher-templates/{t['id']}/clone")
assert cl["itemCount"] == len(items) and len(cl["fields"]) == 4, cl
ok(f"nhân bản → mẫu {cl['id']} ({cl['name']})")
c.delete(f"{B}/voucher-templates/{t['id']}/items", {"itemIds": [items[0]["id"]]})
assert c.get(f"{B}/voucher-templates/{t['id']}/items")["totalElements"] == len(items) - 1
lst = c.get(B + "/voucher-templates", docType="COUNT")
assert any(x["id"] == t["id"] for x in lst) and any(x["id"] == cl["id"] for x in lst)
c.patch(f"{B}/voucher-templates/{cl['id']}/active", {"active": False})
assert not any(x["id"] == cl["id"] for x in c.get(B + "/voucher-templates", docType="COUNT", active="true"))
c.delete(f"{B}/voucher-templates/{cl['id']}")
ok("bớt hàng, lọc, ngừng dùng, xoá")
print("XONG: mẫu phiếu chạy đúng")
