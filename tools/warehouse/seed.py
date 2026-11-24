#!/usr/bin/env python3
"""Dữ liệu mẫu cho Kho (công ty WHDEMO): loại kho, 2 kho, vật tư + thành phẩm có định mức, nhập kho, mẫu phiếu tồn, một phiếu xuất nháp.
Chạy lại không tạo trùng (thấy mã GO-SOI là bỏ qua). Dùng:  python3 tools/warehouse/seed.py [URL=http://127.0.0.1:8081]"""
import sys
from datetime import date, timedelta

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
B = "/api/v1/warehouse"
if c.get(B + "/items", keyword="GO-SOI").get("content"):
    print("Đã có dữ liệu mẫu, bỏ qua"); raise SystemExit(0)

vt = c.post(B + "/warehouse-types", {"code": "VATTU", "name": "Kho vật tư", "active": True})
tp = c.post(B + "/warehouse-types", {"code": "THANHPHAM", "name": "Kho thành phẩm", "active": True})
k1 = c.post(B + "/warehouses", {"code": "KHO-VT", "name": "Kho vật tư xưởng A", "address": "Xưởng A", "typeId": vt["id"], "active": True})
k2 = c.post(B + "/warehouses", {"code": "KHO-TP", "name": "Kho thành phẩm", "address": "Showroom", "typeId": tp["id"], "active": True})
users = c.get(B + "/warehouses/user-options")
for k in (k1, k2):
    c.put(f"{B}/warehouses/{k['id']}/members", {"userIds": [u["id"] for u in users]})

def item(code, name, unit, kind, group, price=None, min_stock=None):
    return c.post(B + "/items", {"code": code, "name": name, "unit": unit, "kind": kind, "itemGroup": group, "purchasePrice": price, "minStock": min_stock, "active": True})

go = item("GO-SOI", "Gỗ sồi tấm", "m²", "ITEM", "Nguyên liệu", 185000, 20)
oc = item("OC-4CM", "Ốc vít 4cm", "cái", "ITEM", "Phụ kiện", 300, 500)
son = item("SON-PU", "Sơn PU", "lít", "ITEM", "Phụ kiện", 95000, 10)
ban = item("BAN-AN", "Bàn ăn gỗ sồi", "cái", "PRODUCT", "Nội thất")
ghe = item("GHE-AN", "Ghế ăn gỗ sồi", "cái", "PRODUCT", "Nội thất")
c.put(f"{B}/items/{oc['id']}/codes", {"codes": [{"codeType": "BARCODE", "code": "8935000000017"}]})
c.put(f"{B}/items/{ban['id']}/bom", {"lines": [{"itemId": go["id"], "quantity": 4.5}, {"itemId": oc["id"], "quantity": 48}, {"itemId": son["id"], "quantity": 1.2}]})
c.put(f"{B}/items/{ghe['id']}/bom", {"lines": [{"itemId": go["id"], "quantity": 0.8}, {"itemId": oc["id"], "quantity": 16}]})

d1 = (date.today() - timedelta(days=3)).isoformat()
rc = c.post(B + "/documents", {"docType": "RECEIPT", "warehouseId": k1["id"], "docDate": d1, "counterparty": "Công ty Gỗ Việt"})
c.post(f"{B}/documents/{rc['id']}/lines", {"lines": [{"itemId": go["id"], "quantity": 120, "unitCost": 185000}, {"itemId": oc["id"], "quantity": 5000, "unitCost": 300}, {"itemId": son["id"], "quantity": 30, "unitCost": 95000}]})
c.post(f"{B}/documents/{rc['id']}/post")

c.post(B + "/voucher-templates", {"name": "Đếm cuối ngày", "docType": "COUNT", "active": True, "fields": [
    {"scope": "HEADER", "code": "nguoi_dem", "label": "Người đếm", "labelEn": "Counted by", "fieldType": "TEXT", "required": True},
    {"scope": "LINE", "code": "tinh_trang", "label": "Tình trạng", "labelEn": "Condition", "fieldType": "SELECT", "options": [{"value": "tot", "label": "Tốt"}, {"value": "hong", "label": "Hỏng"}]}]})
tpl = c.get(B + "/voucher-templates")[0]
c.post(f"{B}/voucher-templates/{tpl['id']}/items", {"itemIds": [go["id"], oc["id"], son["id"]]})

dr = c.post(B + "/documents", {"docType": "ISSUE", "warehouseId": k1["id"], "docDate": date.today().isoformat(), "reason": "Sản xuất lô bàn ghế"})
c.post(f"{B}/documents/{dr['id']}/lines", {"lines": [{"itemId": ban["id"], "quantity": 2}, {"itemId": ghe["id"], "quantity": 8}]})
print("Đã tạo dữ liệu mẫu: 2 kho, 5 hàng (2 thành phẩm có định mức), 1 phiếu nhập đã ghi sổ, 1 mẫu đếm, 1 phiếu xuất nháp")
