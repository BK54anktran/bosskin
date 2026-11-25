"""Máy khách API Kho tối giản (chỉ thư viện chuẩn) dùng cho script thử / dữ liệu mẫu."""
import json
import urllib.error
import urllib.parse
import urllib.request


class ApiError(Exception):
    def __init__(self, method, path, status, body):
        super().__init__(f"{method} {path} -> {status} {body[:300]}")
        self.status, self.body = status, body


class Client:
    def __init__(self, base="http://127.0.0.1:8081", email="admin@whdemo.local", password="WhDemo2026x"):
        self.base = base.rstrip("/")
        self.token = None
        r = self.call("POST", "/api/v1/auth/login", {"email": email, "password": password, "deviceId": "wh-script"}, auth=False)
        self.token = r["accessToken"]

    def call(self, method, path, body=None, query=None, auth=True, expect=None):
        url = self.base + path
        if query:
            q = {k: v for k, v in query.items() if v is not None and v != ""}
            url += "?" + urllib.parse.urlencode(q, doseq=True)
        req = urllib.request.Request(url, method=method, data=json.dumps(body).encode() if body is not None else None)
        req.add_header("Content-Type", "application/json")
        req.add_header("Accept-Language", "vi")
        if auth and self.token:
            req.add_header("Authorization", "Bearer " + self.token)
        try:
            with urllib.request.urlopen(req, timeout=120) as r:
                raw = r.read()
                return json.loads(raw) if raw else None
        except urllib.error.HTTPError as e:
            text = e.read().decode()
            if expect is not None and e.code == expect:
                return json.loads(text) if text else None
            raise ApiError(method, path, e.code, text)

    def get(self, path, **q): return self.call("GET", path, query=q)
    def post(self, path, body=None, **q): return self.call("POST", path, body, query=q)
    def put(self, path, body=None): return self.call("PUT", path, body)
    def patch(self, path, body=None): return self.call("PATCH", path, body)
    def delete(self, path, body=None): return self.call("DELETE", path, body)

    def fails(self, method, path, body=None, status=400):
        """Gọi và mong server từ chối với mã `status`; trả nội dung lỗi."""
        try:
            self.call(method, path, body)
        except ApiError as e:
            assert e.status == status, f"{method} {path}: mong {status}, được {e.status} {e.body[:200]}"
            return e.body
        raise AssertionError(f"{method} {path}: mong lỗi {status} nhưng thành công")
