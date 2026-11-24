#!/usr/bin/env python3
"""Chặn gọi FCM ngoài cổng `FcmGateway` (V108).

Mọi lượt máy chủ gửi lên FCM phải đi qua `FcmGateway.send` để được ghi vào `fcm_notification_logs`.
Mã khác gọi thẳng `FirebaseMessaging` (getInstance / send / sendEach...) là gửi mà không để lại dấu vết -> LỖI.
Chỗ cố ý ngoại lệ: thêm `// fcm-gateway: ok` cuối dòng.
"""
import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
ALLOWED = {"FcmGateway.java"}
PATTERN = re.compile(r"\bFirebaseMessaging\s*\.\s*getInstance\b|\bFirebaseMessaging\b\s+\w+\s*=")


def main() -> int:
    bad = []
    for path in ROOT.glob("backend/*/src/main/java/**/*.java"):
        if path.name in ALLOWED:
            continue
        for n, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
            if line.lstrip().startswith(("//", "*", "/*")) or "fcm-gateway: ok" in line:
                continue
            if PATTERN.search(line):
                bad.append(f"{path.relative_to(ROOT)}:{n}: {line.strip()}")
    if bad:
        print("Gọi FirebaseMessaging ngoài FcmGateway (không có nhật ký fcm_notification_logs):")
        print("\n".join(bad))
        print("-> dựng tin rồi gửi bằng FcmGateway.send(...)")
        return 1
    print("OK: chỉ FcmGateway gọi FirebaseMessaging")
    return 0


if __name__ == "__main__":
    sys.exit(main())
