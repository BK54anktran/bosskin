#!/usr/bin/env python3
"""Lưu ảnh chụp màn hình làm tư liệu (tài liệu / video sau này): nén webp, đặt đúng chỗ, ghi vào mục lục.

Dùng:  python3 tools/docs/luu_anh.py <chu-de> <màn hình> "<mô tả>" <ảnh.png> [<ảnh.png> ...]
  vd:  python3 tools/docs/luu_anh.py cai-dat-iphone "Đăng nhập (iPhone)" "Thanh cài đặt, nút Mở Chia sẻ" /tmp/a.png /tmp/b.png
Tên ảnh nên gợi cỡ: có "desktop" hoặc "phone" trong tên file thì mục lục ghi đúng cỡ.
Ảnh nằm ở docs/hinh-anh/<yyyy-mm-dd>-<chu-de>/, mục lục docs/hinh-anh/README.md (thêm một dòng mỗi ảnh).
"""
import datetime
import pathlib
import sys

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2] / "docs" / "hinh-anh"


def main(argv):
    if len(argv) < 5:
        sys.exit(__doc__)
    topic, screen, desc, *files = argv[1:]
    day = datetime.date.today().isoformat()
    out_dir = ROOT / f"{day}-{topic}"
    out_dir.mkdir(parents=True, exist_ok=True)
    index = ROOT / "README.md"
    lines = index.read_text(encoding="utf-8").splitlines() if index.exists() else []
    for f in files:
        src = pathlib.Path(f)
        img = Image.open(src).convert("RGB")
        stem = src.stem.lower()
        size = "desktop" if "desktop" in stem else "phone" if "phone" in stem or img.width < 900 else "desktop"
        name = f"{src.stem}.webp"
        img.save(out_dir / name, "WEBP", quality=82, method=6)
        rel = f"{out_dir.name}/{name}"
        row = f"| {day} | {topic} | {screen} | {size} {img.width}×{img.height} | {desc} | [{name}]({rel}) |"
        if not any(rel in l for l in lines):
            lines.append(row)
        print(rel, f"{(out_dir / name).stat().st_size // 1024} KB")
    index.write_text("\n".join(lines) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main(sys.argv)
