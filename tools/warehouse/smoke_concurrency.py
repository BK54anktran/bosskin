#!/usr/bin/env python3
"""Thử ghi sổ ĐỒNG THỜI trên cùng một hàng: 24 phiếu (xuất + nhập xen kẽ) ghi sổ song song bằng nhiều luồng.
Kiểm: không lỗi 5xx / khoá chết, tồn = tổng biến động, `balance_after` của dòng sổ cuối = tồn, các `balance_after` liên tiếp khớp nhau (mỗi dòng = dòng trước + biến động),
(số dư có thể trùng nhau hợp lệ, vd. nhập 5 rồi xuất 5). Dùng:  python3 tools/warehouse/smoke_concurrency.py [URL]"""
import random
import sys
from concurrent.futures import ThreadPoolExecutor

from whclient import ApiError, Client

URL = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8081"
c = Client(URL)
B = "/api/v1/warehouse"
sfx = "".join(random.choice("ABCDEFGHJKLMNPQRSTUVWXYZ") for _ in range(4))
ok = lambda m: print("OK ", m)

wh = c.post(B + "/warehouses", {"code": "CC" + sfx, "name": "Kho đồng thời " + sfx, "active": True})
it = c.post(B + "/items", {"code": "CC" + sfx, "name": "Hàng đồng thời " + sfx, "unit": "cái", "kind": "ITEM", "active": True})
r0 = c.post(B + "/documents", {"docType": "RECEIPT", "warehouseId": wh["id"]})
c.post(f"{B}/documents/{r0['id']}/lines", {"lines": [{"itemId": it["id"], "quantity": 100, "unitCost": 10}]})
c.post(f"{B}/documents/{r0['id']}/post")

plan = []
for n in range(24):
    kind = "ISSUE" if n % 3 else "RECEIPT"
    q = random.randint(1, 9)
    d = c.post(B + "/documents", {"docType": kind, "warehouseId": wh["id"]})
    c.post(f"{B}/documents/{d['id']}/lines", {"lines": [{"itemId": it["id"], "quantity": q, **({"unitCost": 10 + n} if kind == "RECEIPT" else {})}]})
    plan.append((d["id"], kind, q))
expect = 100 + sum(q if k == "RECEIPT" else -q for _, k, q in plan)


def post(p):
    cl = Client(URL)   # mỗi luồng một phiên
    try:
        cl.post(f"{B}/documents/{p[0]}/post")
        return None
    except ApiError as e:
        return f"{e.status} {e.body[:120]}"


with ThreadPoolExecutor(max_workers=8) as ex:
    errs = [e for e in ex.map(post, plan) if e]
assert not errs, errs
ok("24 phiếu ghi sổ song song, không lỗi")

stock = c.get(B + "/stock", warehouseId=wh["id"], itemId=it["id"])["content"][0]
assert abs(float(stock["quantity"]) - expect) < 0.001, (stock["quantity"], expect)
ok(f"tồn cuối {stock['quantity']} = 100 + Σ nhập − Σ xuất ({expect})")

led = c.get(B + "/stock/ledger", itemId=it["id"], warehouseId=wh["id"], size=200)["entries"]["content"]
assert len(led) == 25, len(led)
prev = 0.0
for e in led:
    delta = float(e.get("inQty") or 0) - float(e.get("outQty") or 0)
    bal = float(e["balanceAfter"])
    assert abs(prev + delta - bal) < 0.001, (prev, delta, bal)
    prev = bal
assert abs(prev - expect) < 0.001
ok("25 dòng sổ nối tiếp nhau đúng: mỗi số dư = số dư trước + biến động")

# Ca 2: phiếu nhiều mặt hàng, thứ tự dòng ngẫu nhiên, trùng hàng giữa các phiếu → thứ tự khoá (kho, hàng) phải tránh khoá chết
pool = [c.post(B + "/items", {"code": f"CM{k}{sfx}", "name": f"Hàng chung {k} {sfx}", "unit": "cái", "kind": "ITEM", "active": True})["id"] for k in range(4)]
r1 = c.post(B + "/documents", {"docType": "RECEIPT", "warehouseId": wh["id"]})
c.post(f"{B}/documents/{r1['id']}/lines", {"lines": [{"itemId": i, "quantity": 1000, "unitCost": 5} for i in pool]})
c.post(f"{B}/documents/{r1['id']}/post")
multi = []
for n in range(20):
    picks = random.sample(pool, 3)
    d = c.post(B + "/documents", {"docType": "ISSUE", "warehouseId": wh["id"]})
    c.post(f"{B}/documents/{d['id']}/lines", {"lines": [{"itemId": i, "quantity": 2} for i in picks]})
    multi.append((d["id"], "ISSUE", 2, picks))
with ThreadPoolExecutor(max_workers=10) as ex:
    errs = [e for e in ex.map(lambda p: post(p), multi) if e]
assert not errs, errs
for i in pool:
    used = sum(2 for m in multi if i in m[3])
    q = float(c.get(B + "/stock", warehouseId=wh["id"], itemId=i)["content"][0]["quantity"])
    assert abs(q - (1000 - used)) < 0.001, (i, q, used)
ok("20 phiếu xuất nhiều mặt hàng (thứ tự ngẫu nhiên) ghi sổ song song: không khoá chết, tồn từng hàng đúng")

# Ca 3: cùng một phiếu ghi sổ / huỷ từ nhiều luồng → đúng MỘT lần có hiệu lực, các lần khác bị từ chối rõ ràng (không 5xx, không ghi đôi)
def once(doc_id, action):
    cl = Client(URL)
    try:
        cl.post(f"{B}/documents/{doc_id}/{action}")
        return "ok"
    except ApiError as e:
        return e.status


one = c.post(B + "/documents", {"docType": "ISSUE", "warehouseId": wh["id"]})
c.post(f"{B}/documents/{one['id']}/lines", {"lines": [{"itemId": pool[0], "quantity": 7}]})
before = float(c.get(B + "/stock", warehouseId=wh["id"], itemId=pool[0])["content"][0]["quantity"])
with ThreadPoolExecutor(max_workers=6) as ex:
    res = list(ex.map(lambda _: once(one["id"], "post"), range(6)))
assert res.count("ok") == 1 and all(r in ("ok", 400) for r in res), res
after = float(c.get(B + "/stock", warehouseId=wh["id"], itemId=pool[0])["content"][0]["quantity"])
assert abs(before - after - 7) < 0.001, (before, after)
ok("ghi sổ cùng một phiếu từ 6 luồng: đúng 1 lần thành công, tồn giảm đúng 7")
with ThreadPoolExecutor(max_workers=6) as ex:
    res = list(ex.map(lambda _: once(one["id"], "cancel"), range(6)))
assert res.count("ok") == 1 and all(r in ("ok", 400) for r in res), res
back = float(c.get(B + "/stock", warehouseId=wh["id"], itemId=pool[0])["content"][0]["quantity"])
assert abs(back - before) < 0.001, (back, before)
ok("huỷ cùng một phiếu từ 6 luồng: đúng 1 phiếu đảo, tồn trở lại như trước")

# Ca 4: nhiều người cùng bấm "điều chỉnh chênh lệch" trên một phiếu tồn → mỗi hàng chỉ được điều chỉnh MỘT lần
cnt = c.post(B + "/documents", {"docType": "COUNT", "warehouseId": wh["id"]})
c.post(f"{B}/documents/{cnt['id']}/lines", {"lines": [{"itemId": pool[1], "quantity": 990}, {"itemId": pool[2], "quantity": 1100}]})
c.post(f"{B}/documents/{cnt['id']}/post")


def adjust(_):
    cl = Client(URL)
    try:
        r = cl.post(f"{B}/documents/{cnt['id']}/adjust", {})
        return (r["receipt"] is not None) + (r["issue"] is not None)
    except ApiError as e:
        return f"{e.status}"


pv = c.get(f"{B}/documents/{cnt['id']}/adjust-preview")["lines"]
expected = len({1 if float(l["variance"]) > 0 else -1 for l in pv if float(l["variance"]) != 0})   # một phiếu nhập và / hoặc một phiếu xuất
with ThreadPoolExecutor(max_workers=5) as ex:
    made = list(ex.map(adjust, range(5)))
assert all(isinstance(m, int) for m in made) and sum(made) == expected, (made, expected)
after = c.get(f"{B}/documents/{cnt['id']}/adjust-preview")["lines"]
assert all(l["alreadyAdjusted"] for l in after if float(l["variance"]) != 0), after
ok(f"5 luồng cùng điều chỉnh một phiếu tồn: tạo đúng {expected} phiếu nháp, mọi hàng chênh lệch đều đã được điều chỉnh đúng một lần")
print("XONG: ghi sổ đồng thời đúng")
