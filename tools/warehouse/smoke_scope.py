#!/usr/bin/env python3
"""Thử phạm vi kho + quyền xem giá vốn với tài khoản KHÔNG phải admin (vai trò chỉ có WAREHOUSE_VIEW/EDIT/POST, được gán một kho).
Cần backend nhân sự (:8080, để tạo vai trò / người dùng) và backend Kho (:8081). Dùng:  python3 tools/warehouse/smoke_scope.py [KHO=http://127.0.0.1:8081] [HRM=http://127.0.0.1:8080]"""
import random
import sys
from datetime import date, timedelta

from whclient import ApiError, Client

KHO = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081"
HRM = sys.argv[2] if len(sys.argv) > 2 else "http://127.0.0.1:8080"
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))
ok = lambda m: print("OK ", m)
near = lambda a, b, eps=0.001: abs(float(a) - float(b)) < eps
PW = "Keeper2026x"

admin, hrm = Client(KHO), Client(HRM)
wa = admin.post(B + "/warehouses", {"code": "SA" + sfx, "name": "Kho SA " + sfx, "active": True})
wb = admin.post(B + "/warehouses", {"code": "SB" + sfx, "name": "Kho SB " + sfx, "active": True})
it = admin.post(B + "/items", {"code": "S1" + sfx, "name": "Hàng S1 " + sfx, "unit": "cái", "kind": "ITEM", "active": True})
docs = {}
for w in (wa, wb):
    d = admin.post(B + "/documents", {"docType": "RECEIPT", "warehouseId": w["id"]})
    admin.post(f"{B}/documents/{d['id']}/lines", {"lines": [{"itemId": it["id"], "quantity": 100, "unitCost": 10}]})
    admin.post(f"{B}/documents/{d['id']}/post")
    docs[w["code"]] = d
cb = admin.post(B + "/documents", {"docType": "COUNT", "warehouseId": wb["id"]})
admin.post(f"{B}/documents/{cb['id']}/lines", {"lines": [{"itemId": it["id"], "quantity": 90}]})
admin.post(f"{B}/documents/{cb['id']}/post")


def make_user(name, assign):
    role = hrm.post("/api/v1/roles", {"name": f"Thủ kho {name} {sfx}", "description": "smoke", "permissions": ["WAREHOUSE_VIEW", "WAREHOUSE_EDIT", "WAREHOUSE_POST"], "roleViewAllCompany": True})
    email = f"{name}{sfx.lower()}@whdemo.local"
    u = hrm.post("/api/v1/users", {"email": email, "password": PW + "Tmp1", "roleIds": [role["id"]]})
    k = Client(KHO, email, PW + "Tmp1")
    k.call("PATCH", "/api/v1/profile/password", {"currentPassword": PW + "Tmp1", "newPassword": PW, "confirmPassword": PW})
    k = Client(KHO, email, PW)
    if assign:
        admin.put(f"{B}/warehouses/{assign['id']}/members", {"userIds": [u["id"]]})
    return k


keeper = make_user("tk", wa)
nobody = make_user("kg", None)


def forbidden(fn, label):
    try:
        fn()
    except ApiError as e:
        assert e.status == 403, f"{label}: mong 403, được {e.status} {e.body[:150]}"
        return e.body
    raise AssertionError(f"{label}: mong 403 nhưng thành công")


# Tồn: chỉ thấy kho được gán
rows = keeper.get(B + "/stock", itemId=it["id"])["content"]
assert {r["warehouseCode"] for r in rows} == {wa["code"]}, rows
ok("tồn: chỉ thấy kho được gán (SA), không thấy SB")
body = forbidden(lambda: keeper.get(B + "/stock", itemId=it["id"], warehouseId=wb["id"]), "tồn kho khác")
assert "warehouse_forbidden" in body
ok("tồn: lọc kho SB → 403 warehouse_forbidden")
assert not ({"avgCost", "value", "costKnown"} & set(rows[0])), rows[0]
ok("không có quyền xem giá vốn → tồn không trả giá vốn")

# Thẻ kho
led = keeper.get(B + "/stock/ledger", itemId=it["id"])["entries"]["content"]
assert led and all(e["warehouseCode"] == wa["code"] for e in led) and all("unitCost" not in e and "provisionalQty" not in e for e in led), led
ok("thẻ kho: chỉ dòng của SA, không có giá vốn")
forbidden(lambda: keeper.get(B + "/stock/ledger", itemId=it["id"], warehouseId=wb["id"]), "thẻ kho kho khác")
ok("thẻ kho: kho SB → 403")

# Phiếu
mine = keeper.get(B + "/documents", keyword="")["content"]
assert all(d["warehouseCode"] == wa["code"] for d in mine) and any(d["docNo"] == docs[wa["code"]]["docNo"] for d in mine), [d["warehouseCode"] for d in mine]
ok("danh sách phiếu: chỉ phiếu kho SA")
forbidden(lambda: keeper.get(f"{B}/documents/{docs[wb['code']]['id']}"), "xem phiếu kho khác")
forbidden(lambda: keeper.post(B + "/documents", {"docType": "RECEIPT", "warehouseId": wb["id"]}), "lập phiếu kho khác")
forbidden(lambda: keeper.post(B + "/documents", {"docType": "TRANSFER", "warehouseId": wa["id"], "toWarehouseId": wb["id"]}), "chuyển sang kho khác")
forbidden(lambda: keeper.post(f"{B}/documents/{docs[wb['code']]['id']}/cancel"), "huỷ phiếu kho khác")
ok("phiếu: xem / lập / chuyển tới / huỷ phiếu của kho SB đều 403")
d = keeper.post(B + "/documents", {"docType": "ISSUE", "warehouseId": wa["id"]})
keeper.post(f"{B}/documents/{d['id']}/lines", {"lines": [{"itemId": it["id"], "quantity": 5}]})
keeper.post(f"{B}/documents/{d['id']}/post")
ok("lập + ghi sổ phiếu xuất ở kho SA (được gán) chạy bình thường")

# Báo cáo / điều chỉnh
f, t = (date.today() - timedelta(days=1)).isoformat(), (date.today() + timedelta(days=1)).isoformat()
rep = keeper.get(B + "/stock/report", **{"from": f, "to": t, "itemId": it["id"]})
assert [r["warehouseCode"] for r in rep["rows"]["content"]] == [wa["code"]] and not rep["costVisible"], rep
assert all("openingValue" not in r and "closingValue" not in r for r in rep["rows"]["content"]) and "closingValue" not in rep["totals"], rep
ok("báo cáo Nhập–Xuất–Tồn: chỉ kho SA, không có giá trị")
forbidden(lambda: keeper.get(B + "/stock/cost-adjustments"), "điều chỉnh giá vốn không có quyền xem giá vốn")
forbidden(lambda: keeper.get(f"{B}/documents/{cb['id']}/adjust-preview"), "điều chỉnh tồn kho khác")
forbidden(lambda: keeper.post(f"{B}/documents/{cb['id']}/adjust", {}), "sinh điều chỉnh kho khác")
ok("điều chỉnh giá vốn (thiếu quyền giá vốn) và điều chỉnh chênh lệch kho SB → 403")

# Tổng quan
ov = keeper.get(B + "/overview")
assert ov is not None
ok("tổng quan chạy được với phạm vi kho")

# Chưa được gán kho nào: không thấy gì
assert nobody.get(B + "/stock", itemId=it["id"])["content"] == []
assert nobody.get(B + "/documents")["content"] == []
assert nobody.get(B + "/stock/report", **{"from": f, "to": t})["rows"]["content"] == []
forbidden(lambda: nobody.post(B + "/documents", {"docType": "RECEIPT", "warehouseId": wa["id"]}), "lập phiếu khi chưa gán kho")
ok("tài khoản chưa được gán kho nào: tồn / phiếu / báo cáo đều rỗng, không lập được phiếu")
print("XONG: phạm vi kho + ẩn giá vốn chạy đúng")
