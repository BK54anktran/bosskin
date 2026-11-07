#!/usr/bin/env bash
# Đóng gói bộ công cụ dựng video (code + ảnh app) thành một file tar.gz để lịch tự làm video trên cloud tải về
# mà không cần quyền vào repo riêng tư. Cùng cấu trúc thư mục với repo: giải nén rồi chạy `python3 tools/video/make_video.py ...`.
# Dùng: tools/video/pack_kit.sh [file_ra]   (mặc định /tmp/video-kit.tar.gz)
set -euo pipefail
cd "$(dirname "$0")/../.."
OUT="${1:-/tmp/video-kit.tar.gz}"
FILES=$(mktemp)
{
  echo tools/video/make_video.py
  echo tools/video/clips.py
  echo tools/video/gem_tts.py
  echo tools/video/README.md
  echo tools/video/topics.md
  echo tools/video/scripts/_mau.json
  echo tools/video/scripts/di-tre-5-phut.json
  ls landing/hrm/assets/*.webp landing/hrm/assets/*.png 2>/dev/null
  ls help/img/*.webp 2>/dev/null
} > "$FILES"
tar -czf "$OUT" -T "$FILES"
rm -f "$FILES"
echo "Đã đóng gói: $OUT ($(du -h "$OUT" | cut -f1))"
