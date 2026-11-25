#!/usr/bin/env python3
"""Thử thông báo khi hàng XUỐNG dưới mức tối thiểu (loại STOCK_LOW, qua hộp thư thông báo): chỉ lúc vượt ngưỡng, không lặp, không báo khi hàng không đặt mức,
người không có WAREHOUSE_MANAGE hoặc không thấy kho thì không nhận. Dùng:  python3 tools/warehouse/smoke_stock_alert.py"""
import random
import sys

from whclient import Client

KHO, HRM = "http://127.0.0.1:8081", "http://127.0.0.1:8080"
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ") for _ in range(4))
ok = lambda m: print("OK ", m)
admin, hrm = Client(KHO), Client(HRM)


def lows(cl):
    r = cl.get("/api/v1/notifications", size=100)
    rows = r["content"] if isinstance(r, dict) else r
    return [n for n in rows if n.get("type") == "STOCK_LOW"]


def move(kind, wh, item, q, cost=None):
    d = admin.post(B + "/documents", {"docType": kind, "warehouseId": wh["id"]})
    admin.post(f"{B}/documents/{d['id']}/lines", {"lines": [{"itemId": item["id"], "quantity": q, **({"unitCost": cost} if cost is not None else {})}]})
    admin.post(f"{B}/documents/{d['id']}/post")


wa = admin.post(B + "/warehouses", {"code": "NA" + sfx, "name": "Kho NA " + sfx, "active": True})
a = admin.post(B + "/items", {"code": "NA" + sfx, "name": "Hàng báo " + sfx, "unit": "cái", "kind": "ITEM", "minStock": 10, "active": True})
b = admin.post(B + "/items", {"code": "NB" + sfx, "name": "Hàng không mức " + sfx, "unit": "cái", "kind": "ITEM", "active": True})

# Người chỉ có xem + sửa (không phải quản lý) và được gán kho: không nhận
role = hrm.post("/api/v1/roles", {"name": f"Nhân viên kho NA {sfx}", "description": "smoke", "permissions": ["WAREHOUSE_VIEW", "WAREHOUSE_EDIT"], "roleViewAllCompany": True})
email = f"na{sfx.lower()}@whdemo.local"
u = hrm.post("/api/v1/users", {"email": email, "password": "Keeper2026xTmp1", "roleIds": [role["id"]]})
k = Client(KHO, email, "Keeper2026xTmp1")
k.call("PATCH", "/api/v1/profile/password", {"currentPassword": "Keeper2026xTmp1", "newPassword": "Keeper2026x", "confirmPassword": "Keeper2026x"})
k = Client(KHO, email, "Keeper2026x")
admin.put(f"{B}/warehouses/{wa['id']}/members", {"userIds": [u["id"]]})

base = len(lows(admin))
move("RECEIPT", wa, a, 20, 5)
move("RECEIPT", wa, b, 20, 5)
assert len(lows(admin)) == base
ok("nhập hàng lên trên mức tối thiểu: không có thông báo")
move("ISSUE", wa, a, 5)                          # 20 → 15, vẫn trên 10
assert len(lows(admin)) == base
move("ISSUE", wa, a, 8)                          # 15 → 7 < 10 → báo
n = lows(admin)
assert len(n) == base + 1, (base, len(n))
body = n[0].get("body") or n[0].get("message") or str(n[0])
assert "NA" + sfx in body and "7" in body and "10" in body, body
ok(f"xuống dưới mức (15 → 7 < 10): quản trị nhận 1 thông báo: {body}")
move("ISSUE", wa, a, 2)                          # 7 → 5: đã dưới mức, không báo lại
assert len(lows(admin)) == base + 1
ok("đã dưới mức mà xuất tiếp: không báo lại")
move("ISSUE", wa, b, 19)                         # hàng không đặt mức tối thiểu
assert len(lows(admin)) == base + 1
ok("hàng không đặt mức tối thiểu: không báo")
assert lows(k) == []
ok("người chỉ có xem + sửa (không có quyền quản lý) không nhận thông báo")
move("RECEIPT", wa, a, 20, 5)                    # 5 → 25 trên mức
move("ISSUE", wa, a, 20)                         # 25 → 5 → vượt ngưỡng lần nữa
assert len(lows(admin)) == base + 2
ok("nhập lại lên trên mức rồi xuống lại: báo lần nữa")
print("XONG: thông báo hàng dưới mức tối thiểu chạy đúng")
