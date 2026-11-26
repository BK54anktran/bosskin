#!/usr/bin/env python3
"""Thử luồng phiếu tồn lập từ mẫu: trường bắt buộc, dòng chưa đếm bị bỏ, hai lần đếm → mức dùng thực tế + cảnh báo.
Dùng:  python3 tools/warehouse/smoke_count_flow.py [URL=http://127.0.0.1:8081]"""
import random
import sys
from datetime import date, timedelta

from whclient import Client

c = Client(sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081")
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ23456789") for _ in range(4))
ok = lambda m: print("OK ", m)
near = lambda a, b, eps=0.001: abs(float(a) - float(b)) < eps
d1, d2 = (date.today() - timedelta(days=2)).isoformat(), date.today().isoformat()

wh = c.post(B + "/warehouses", {"code": "C" + sfx, "name": "Kho đếm " + sfx, "active": True})
mk = lambda code, price=None: c.post(B + "/items", {"code": code + sfx, "name": code + " " + sfx, "unit": "kg", "kind": "ITEM", "purchasePrice": price, "active": True})
a, b, d = mk("VA", 10), mk("VB", 10), mk("VC", 10)
rc = c.post(B + "/documents", {"docType": "RECEIPT", "warehouseId": wh["id"], "docDate": d1})
c.post(f"{B}/documents/{rc['id']}/lines", {"lines": [{"itemId": i["id"], "quantity": 100} for i in (a, b, d)]})
c.post(f"{B}/documents/{rc['id']}/post")

tpl = c.post(B + "/voucher-templates", {"code": "DC" + sfx, "name": "Đếm " + sfx, "docType": "COUNT", "active": True, "fields": [
    {"scope": "HEADER", "code": "ca", "label": "Ca đếm", "fieldType": "SELECT", "required": True, "options": [{"value": "sang", "label": "Sáng"}, {"value": "toi", "label": "Tối"}]},
    {"scope": "LINE", "code": "ghi_chu_kt", "label": "Tình trạng", "fieldType": "TEXT"}]})
c.post(f"{B}/voucher-templates/{tpl['id']}/items", {"itemIds": [a["id"], b["id"], d["id"]]})


def count_day(day, values):
    k = c.post(B + "/documents", {"docType": "COUNT", "warehouseId": wh["id"], "templateId": tpl["id"], "docDate": day})
    ls = c.get(f"{B}/documents/{k['id']}/lines")["content"]
    assert [l["itemCode"] for l in ls] == [a["code"], b["code"], d["code"]] and all(l.get("quantity") is None for l in ls), ls
    assert any(f["code"] == "ca" for f in k["fields"])
    c.fails("POST", f"{B}/documents/{k['id']}/post")                                              # chưa nhập gì → phiếu rỗng
    for l in ls:
        if l["itemCode"] in values:
            c.patch(f"{B}/documents/{k['id']}/lines/{l['id']}", {"quantity": values[l["itemCode"]], "fields": {"ghi_chu_kt": "ok"}})
    body = c.fails("POST", f"{B}/documents/{k['id']}/post")
    assert "field_required" in body, body                                                      # thiếu trường đầu phiếu bắt buộc
    c.fails("PUT", f"{B}/documents/{k['id']}/fields", {"values": {"ca": "khong_co"}})            # ngoài danh sách lựa chọn
    c.put(f"{B}/documents/{k['id']}/fields", {"values": {"ca": "sang"}})
    return c.post(f"{B}/documents/{k['id']}/post")


count_day(d1, {a["code"]: 100, b["code"]: 100})                                                   # hàng VC không đếm
k2 = count_day(d2, {a["code"]: 70, b["code"]: 100, d["code"]: 90})
assert k2["lineCount"] == 3 and k2["headerValues"]["ca"] == "sang", k2
ok("phiếu tồn từ mẫu: trường bắt buộc, giá trị ngoài lựa chọn bị chặn, dòng chưa đếm bị bỏ")

iss = c.post(B + "/documents", {"docType": "ISSUE", "warehouseId": wh["id"], "docDate": d2})
c.post(f"{B}/documents/{iss['id']}/lines", {"lines": [{"itemId": a["id"], "quantity": 20}]})
c.post(f"{B}/documents/{iss['id']}/post")
us = {r["itemCode"]: r for r in c.get(B + "/stock/usage", warehouseId=wh["id"], **{"from": d1, "to": d2, "groupBy": "month"})}
ua = us[a["code"]]
assert near(ua["countOpening"], 100) and near(ua["countClosing"], 70) and near(ua["actualUsage"], 30) and near(ua["recorded"], 20) and near(ua["unrecorded"], 10), ua
assert ua["warning"] == "UNRECORDED_HIGH", ua
assert us[b["code"]].get("warning") is None and near(us[b["code"]]["actualUsage"], 0)
assert us[d["code"]]["warning"] == "NO_COUNT"
ok("mức dùng thực tế: A dùng 30, ghi nhận 20, chưa ghi nhận 10 → cảnh báo; B bình thường; C chưa đủ số đếm")
w = c.get(B + "/stock/count-warnings", warehouseId=wh["id"], **{"from": d1, "to": d2})
assert any(r["itemCode"] == a["code"] for r in w) and not any(r["itemCode"] == b["code"] for r in w)
ok("danh sách cảnh báo chỉ có dòng cảnh báo")
print("XONG: luồng phiếu tồn + mức dùng chạy đúng")
