#!/usr/bin/env python3
"""Máy chấm công giả để thử Bosskin — chỉ dùng thư viện chuẩn của Python 3.8+, không cần cài gì.

  adms  : đóng vai máy ZKTeco (ADMS / iClock) ĐẨY lượt quẹt lên Bosskin   (máy → server)
  push  : đóng vai máy / phần mềm đẩy JSON | CSV | tham số URL qua HTTP    (máy → server, loại "chung")
  serve : đóng vai máy có API HTTP để Bosskin GỌI VÀO lấy lượt quẹt         (server → máy, loại "HTTP_PULL")

Tuỳ biến không cần sửa code (push / serve): --records-path, --code-field, --time-field, --time-format, --offset
  vd. dữ liệu kiểu Hikvision: --records-path AcsEvent.InfoList --code-field employeeNoString --time-field time
  vd. giờ epoch giây: --time-format EPOCH_S ;  giờ kiểu Việt: --time-format "%d/%m/%Y %H:%M:%S"
Ví dụ (Bosskin chạy ở http://127.0.0.1:8080):
  python3 mock_timeclock.py adms  --server http://127.0.0.1:8080 --sn ZK-DEMO-0001 --pin 1001 --count 2
  python3 mock_timeclock.py push  --url http://127.0.0.1:8080/api/v1/public/timeclock/push/<TOKEN> --format json --pin 1001
  python3 mock_timeclock.py serve --port 9100 --pins 1001,1002
Giờ quẹt mặc định = bây giờ theo múi giờ máy bạn; đổi bằng --at "2026-10-27 08:00:00" (giờ địa phương của công ty).
Lưu ý: lượt quẹt chỉ ghi vào công khi nhân viên đã có "Mã chấm công" trùng --pin, có ca hôm đó, và giờ nằm trong khung chấm công của ca.
"""
import argparse
import base64
import json
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer


def http(method, url, body=None, headers=None, timeout=15):
    req = urllib.request.Request(url, data=body.encode() if isinstance(body, str) else body, method=method, headers=headers or {})
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")
    except Exception as e:  # noqa: BLE001
        return 0, f"{type(e).__name__}: {e}"


def fmt_time(d, fmt, offset):
    """Định dạng giờ như cấu hình "Định dạng giờ" của Bosskin: ISO | EPOCH_S | EPOCH_MS | mẫu strftime (vd. %d/%m/%Y %H:%M:%S)."""
    if fmt == "ISO":
        return d.strftime("%Y-%m-%dT%H:%M:%S") + offset
    if fmt in ("EPOCH_S", "EPOCH_MS"):
        sign = 1 if offset[0] != "-" else -1
        hh, mm = int(offset[1:3]), int(offset[4:6])
        utc = d - sign * timedelta(hours=hh, minutes=mm)
        sec = int((utc - datetime(1970, 1, 1)).total_seconds())
        return str(sec * 1000 if fmt == "EPOCH_MS" else sec)
    return d.strftime(fmt)


def nest(path, items):
    """Bọc danh sách vào đường dẫn chấm: path="data.events" -> {"data": {"events": [...]}}; path trống -> danh sách trần."""
    if not path:
        return items
    out = items
    for seg in reversed(path.split(".")):
        out = {seg: out}
    return out


def add_format_options(sp):
    sp.add_argument("--records-path", default="events", help='đường dẫn chấm tới danh sách trong JSON (trống = danh sách ở gốc), mặc định "events"')
    sp.add_argument("--code-field", default="who", help='tên trường / cột mã nhân viên, mặc định "who" (CSV: "code")')
    sp.add_argument("--time-field", default="at", help='tên trường / cột giờ, mặc định "at" (CSV: "time")')
    sp.add_argument("--time-format", default="ISO", help='ISO | EPOCH_S | EPOCH_MS | mẫu strftime như "%%d/%%m/%%Y %%H:%%M:%%S"')
    sp.add_argument("--offset", default="+07:00", help="múi giờ gắn vào giờ ISO / quy đổi epoch")


def stamps(args):
    base = datetime.strptime(args.at, "%Y-%m-%d %H:%M:%S") if args.at else datetime.now().replace(microsecond=0)
    return [base + timedelta(minutes=args.gap * i) for i in range(args.count)]


# ── máy → server (ADMS) ───────────────────────────────────────────────
def cmd_adms(a):
    q = urllib.parse.urlencode({"SN": a.sn})
    s, t = http("GET", f"{a.server}/iclock/cdata?{q}&options=all&pushver=2.4.1&language=69")
    print(f"[1] Bắt tay  GET /iclock/cdata?options=all -> {s}\n{t}")
    s, t = http("GET", f"{a.server}/iclock/getrequest?{q}")
    print(f"[2] Nhịp tim GET /iclock/getrequest       -> {s} {t.strip()}")
    lines = [f"{a.pin}\t{d:%Y-%m-%d %H:%M:%S}\t0\t1\t0\t0\t0\t0\t0\t0" for d in stamps(a)]
    body = "\n".join(lines) + "\n"
    s, t = http("POST", f"{a.server}/iclock/cdata?{q}&table=ATTLOG&Stamp=9999", body, {"Content-Type": "text/plain"})
    print(f"[3] Đẩy ATTLOG POST /iclock/cdata?table=ATTLOG -> {s} {t.strip()}\n--- thân gửi đi ---\n{body}")


# ── máy / phần mềm → server (loại chung) ──────────────────────────────
def cmd_push(a):
    ts = stamps(a)
    f = lambda d: fmt_time(d, a.time_format, a.offset)  # noqa: E731
    cf, tf = (a.code_field, a.time_field)
    if a.format == "json":
        recs = [{cf: a.pin, tf: f(d)} for d in ts]
        body = json.dumps(nest(a.records_path, recs), ensure_ascii=False)
        ctype = "application/json"
        print(f'Cấu hình Bosskin: JSON · đường dẫn danh sách "{a.records_path}" · mã "{cf}" · giờ "{tf}" · {a.time_format}')
    elif a.format == "csv":
        body = f"{cf},{tf}\n" + "\n".join(f"{a.pin},{f(d)}" for d in ts) + "\n"
        ctype = "text/csv"
        print(f'Cấu hình Bosskin: CSV · dấu "," · có tiêu đề · cột mã "{cf}" · cột giờ "{tf}" · {a.time_format}')
    else:
        body, ctype = urllib.parse.urlencode({cf: a.pin, tf: f(ts[0])}), "application/x-www-form-urlencoded"
        print(f'Cấu hình Bosskin: Tham số URL · mã "{cf}" · giờ "{tf}" · {a.time_format}')
    s, t = http("POST", a.url, body, {"Content-Type": ctype})
    print(f"POST {a.url[:70]}... -> {s}\n{t}\n--- thân gửi đi ---\n{body}")


# ── server → máy (HTTP_PULL) ──────────────────────────────────────────
class Device(BaseHTTPRequestHandler):
    pins = ["1001"]
    user, pwd, token = "admin", "s3cret", "TOKEN-123"
    times = None  # danh sách giờ cố định (--at) hoặc None = sinh theo giờ hiện tại

    def log_message(self, fmt, *args):
        print(f"  <- {self.client_address[0]} {self.command} {self.path} -> {self._code}" if hasattr(self, "_code") else "", flush=True)

    def _send(self, code, obj, headers=None):
        self._code = code
        b = json.dumps(obj, ensure_ascii=False).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(b)))
        for k, v in (headers or {}).items():
            self.send_header(k, v)
        self.end_headers()
        self.wfile.write(b)

    def _events(self, page=None, size=None):
        now = datetime.now().replace(microsecond=0)
        ts = self.times or [now - timedelta(minutes=5 * i) for i in range(len(self.pins))]
        ev = [{self.cf: p, self.tf: fmt_time(ts[i % len(ts)], self.tfmt, self.offset)} for i, p in enumerate(self.pins)]
        if page:
            ev = ev[(page - 1) * size: page * size]
        return nest(self.rpath, ev)

    def do_GET(self):
        u = urllib.parse.urlparse(self.path)
        q = urllib.parse.parse_qs(u.query)
        auth = self.headers.get("Authorization", "")
        if u.path == "/events":
            return self._send(200, self._events())
        if u.path == "/basic":
            ok = auth == "Basic " + base64.b64encode(f"{self.user}:{self.pwd}".encode()).decode()
            return self._send(200 if ok else 401, self._events() if ok else {"error": "unauthorized"})
        if u.path == "/token-data":
            ok = auth == f"Token {self.token}"
            return self._send(200 if ok else 401, self._events() if ok else {"error": "unauthorized"})
        if u.path == "/paged":
            return self._send(200, self._events(int(q.get("page", ["1"])[0]), int(q.get("size", ["2"])[0])))
        return self._send(404, {"error": "not found"})

    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(n).decode() if n else ""
        if self.path == "/token-login":  # đăng nhập lấy token trong JSON
            try:
                j = json.loads(body)
            except ValueError:
                return self._send(400, {})
            ok = j.get("username") == self.user and j.get("password") == self.pwd
            return self._send(200 if ok else 401, {"token": self.token} if ok else {})
        if self.path == "/events":
            return self._send(200, self._events())
        return self._send(404, {})


def cmd_serve(a):
    Device.pins = [p.strip() for p in a.pins.split(",") if p.strip()]
    Device.offset, Device.cf, Device.tf, Device.tfmt, Device.rpath = a.offset, a.code_field, a.time_field, a.time_format, a.records_path
    if a.at:
        Device.times = [datetime.strptime(a.at, "%Y-%m-%d %H:%M:%S") + timedelta(minutes=a.gap * i) for i in range(len(Device.pins))]
    srv = ThreadingHTTPServer((a.host, a.port), Device)
    base = f"http://{a.host}:{a.port}"
    print(f"Máy giả đang lắng nghe {base}  (Ctrl+C để dừng). Bosskin phải tới được địa chỉ này;"
          f" nếu là 127.0.0.1 / mạng riêng thì bật TIMECLOCK_PULL_ALLOW_PRIVATE=true cho backend.\n")
    print(f"Cấu hình 'Server gọi vào máy → Tuỳ chỉnh' trong Bosskin (cách đọc: JSON · đường dẫn '{a.records_path}' · mã '{a.code_field}' · giờ '{a.time_field}' · {a.time_format}):")
    print(f"  1) Không xác thực      : địa chỉ {base}/events")
    print(f"  2) Basic admin/s3cret   : địa chỉ {base}/basic            · xác thực Basic · tên admin · mật khẩu s3cret")
    print(f"  3) Đăng nhập lấy token  : địa chỉ {base}/token-data        · header 'Authorization: Token {{token}}'")
    print(f"                            đăng nhập {base}/token-login   · thân {{\"username\":\"{{username}}\",\"password\":\"{{password}}\"}} · đường dẫn token 'token' · admin/s3cret")
    print(f"  4) Phân trang           : địa chỉ {base}/paged?page={{page}}&size={{pageSize}} · số bản ghi mỗi trang 2")
    try:
        srv.serve_forever()
    except KeyboardInterrupt:
        print("\nĐã dừng.")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = p.add_subparsers(dest="cmd", required=True)

    def common(sp):
        sp.add_argument("--pin", default="1001", help="mã nhân viên trên máy (khớp 'Mã chấm công' trong Bosskin)")
        sp.add_argument("--count", type=int, default=1, help="số lượt quẹt")
        sp.add_argument("--gap", type=int, default=0, help="phút giữa các lượt (>= 3 để không bị coi là quẹt lặp)")
        sp.add_argument("--at", help='giờ quẹt đầu tiên "YYYY-MM-DD HH:MM:SS" (mặc định: bây giờ)')

    a = sub.add_parser("adms", help="đẩy ATTLOG kiểu ZKTeco ADMS")
    a.add_argument("--server", default="http://127.0.0.1:8080")
    a.add_argument("--sn", required=True, help="số serial đã khai báo trong Bosskin")
    common(a)
    a.set_defaults(fn=cmd_adms)

    b = sub.add_parser("push", help="đẩy JSON / CSV / tham số tới địa chỉ nhận của máy loại chung")
    b.add_argument("--url", required=True, help="địa chỉ có mã bí mật (hộp 'Địa chỉ nhận dữ liệu')")
    b.add_argument("--format", choices=["json", "csv", "query"], default="json")
    add_format_options(b)
    common(b)
    b.set_defaults(fn=cmd_push)

    c = sub.add_parser("serve", help="máy giả có API HTTP cho Bosskin gọi vào")
    c.add_argument("--host", default="127.0.0.1")
    c.add_argument("--port", type=int, default=9100)
    c.add_argument("--pins", default="1001", help="danh sách mã, cách nhau bằng dấu phẩy")
    add_format_options(c)
    c.add_argument("--at", help='giờ quẹt cố định của mã đầu (mặc định: vài phút trước, tính từ lúc được gọi)')
    c.add_argument("--gap", type=int, default=5)
    c.set_defaults(fn=cmd_serve)

    args = p.parse_args()
    args.fn(args)


if __name__ == "__main__":
    sys.exit(main())
