#!/usr/bin/env python3
"""Máy ZKTeco giả qua TCP 4370 (chỉ đọc) để thử máy loại ZK_TCP của Bosskin. Không cần gói ngoài.
Ví dụ: python3 zk_tcp_mock.py --port 4370 --pins 1001,1002 --password 123456 [--plain] [--fault hang|badmagic|attlog_error|drop]
Chỉ lắng nghe 127.0.0.1 (đổi bằng --bind trong mạng tin cậy). Mô phỏng theo mô tả giao thức; CHƯA đối chiếu với máy thật."""
import argparse, socketserver, struct, time, datetime

M1, M2, U = 0x5050, 0x7D82, 65535

def checksum(b):
    s = 0
    for i in range(0, len(b) - 1, 2):
        s += b[i] | (b[i + 1] << 8)
        if s > U: s -= U
    if len(b) % 2: s += b[-1]
    while s > U: s -= U
    c = -s - 1
    while c < 0: c += U
    return c

def pack(cmd, sess, reply, payload=b""):
    h = struct.pack("<4H", cmd, 0, sess, reply) + payload
    ck = checksum(h)
    inner = struct.pack("<4H", cmd, ck, sess, (reply + 1) % U) + payload
    return struct.pack("<HHI", M1, M2, len(inner)) + inner

def comm_key(key, sess, ticks=50):
    k = int("{:032b}".format(key)[::-1], 2)
    k = (k + sess) & 0xFFFFFFFF
    b = list(struct.pack("<I", k))
    b = [b[0] ^ ord("Z"), b[1] ^ ord("K"), b[2] ^ ord("S"), b[3] ^ ord("O")]
    b = [b[2], b[3], b[0], b[1]]
    t = ticks & 0xFF
    return bytes([b[0] ^ t, b[1] ^ t, t, b[3] ^ t])

def enc(d):
    return ((d.year % 100) * 12 * 31 + (d.month - 1) * 31 + d.day - 1) * 86400 + (d.hour * 60 + d.minute) * 60 + d.second

class H(socketserver.BaseRequestHandler):
    def data(self):
        o = self.server.opts
        now = o.base  # cố định từ lúc khởi động: gọi nhiều lần vẫn ra đúng các lượt cũ (kiểm tra chống trùng)
        recs = b""
        for i, pin in enumerate(o.pins.split(",")):
            t = enc(now - datetime.timedelta(minutes=10 * (i + 1)))
            recs += struct.pack("<H24sBIB", 7, pin.encode(), 1, t, 0) + b"\0" * 8
        return struct.pack("<I", len(recs)) + b"\xff255\0\0\0\0\0" + recs, len(recs) // 40

    def rd(self, n):
        b = b""
        while len(b) < n:
            c = self.request.recv(n - len(b))
            if not c: raise ConnectionError
            b += c
        return b

    def handle(self):
        o = self.server.opts
        authed = not o.password
        sess = 0x2A2A
        try:
            while True:
                head = self.rd(8)
                n = struct.unpack("<I", head[4:])[0]
                inner = self.rd(n)
                cmd, _, _, reply = struct.unpack("<4H", inner[:8])
                pl = inner[8:]
                snd = self.request.sendall
                if cmd == 1000:
                    if o.fault == "hang": time.sleep(60); return
                    if o.fault == "badmagic": snd(b"\1" * 12); return
                    snd(pack(2000 if authed else 2005, sess, reply))
                elif cmd == 1102:
                    authed = bool(o.password) and pl == comm_key(int(o.password), sess)
                    snd(pack(2000 if authed else 2005, sess, reply))
                elif cmd == 50:
                    d, c = self.data()
                    snd(pack(2000, sess, reply, b"\0" * 32 + struct.pack("<I", c) + b"\0" * 44) if authed else pack(2005, sess, reply))
                elif cmd == 1503:
                    d, c = self.data()
                    snd(pack(2001, sess, reply) if o.plain else pack(2000, sess, reply, b"\0" + struct.pack("<I", len(d))))
                elif cmd == 1504:
                    d, c = self.data()
                    s, z = struct.unpack("<II", pl)
                    self.stream(sess, reply, d[s:s + z])
                elif cmd == 1502:
                    snd(pack(2000, sess, reply))
                elif cmd == 13:
                    if o.fault == "attlog_error": snd(pack(2001, sess, reply)); continue
                    d, c = self.data()
                    self.stream(sess, reply, d, o.fault == "drop")
                elif cmd == 1001:
                    snd(pack(2000, sess, reply)); return
                else:
                    snd(pack(2001, sess, reply))
        except (ConnectionError, OSError):
            pass

    def stream(self, sess, reply, d, drop=False):
        snd = self.request.sendall
        snd(pack(1500, sess, reply, struct.pack("<I", len(d))))
        h = max(1, len(d) // 2)
        snd(pack(1501, sess, reply, d[:h]))
        if drop: self.request.close(); return
        if h < len(d): snd(pack(1501, sess, reply, d[h:]))
        snd(pack(2000, sess, reply))

if __name__ == "__main__":
    a = argparse.ArgumentParser()
    a.add_argument("--port", type=int, default=4370); a.add_argument("--bind", default="127.0.0.1")
    a.add_argument("--pins", default="1001,1002"); a.add_argument("--password", default="")
    a.add_argument("--plain", action="store_true", help="từ chối đọc có bộ đệm (máy đời cũ)")
    a.add_argument("--fault", default="", choices=["", "hang", "badmagic", "attlog_error", "drop"])
    o = a.parse_args()
    o.base = datetime.datetime.now().replace(microsecond=0)
    socketserver.ThreadingTCPServer.allow_reuse_address = True
    s = socketserver.ThreadingTCPServer((o.bind, o.port), H); s.opts = o
    print(f"ZK giả tại {o.bind}:{o.port} pins={o.pins} mật khẩu={'có' if o.password else 'không'}"); s.serve_forever()
