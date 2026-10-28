#!/usr/bin/env python3
"""Ghi help/video/meta.json (thời lượng từng clip, ngày đăng) cho build_help.py: JSON-LD VideoObject + sitemap video.
Chạy lại sau khi thêm / thay clip:  python3 help/tools/video_meta.py   (cần ffprobe). Clip đã có giữ nguyên ngày đăng."""
import datetime, json, os, subprocess
V = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'video')
meta_path = os.path.join(V, 'meta.json')
old = json.load(open(meta_path)) if os.path.exists(meta_path) else {}
out = {}
for f in sorted(os.listdir(V)):
    if not f.endswith('.mp4'): continue
    k = f[:-4]
    d = float(subprocess.check_output(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', os.path.join(V, f)]))
    out[k] = {'duration': round(d), 'uploadDate': old.get(k, {}).get('uploadDate', datetime.date.today().isoformat()),
              'bytes': os.path.getsize(os.path.join(V, f))}
json.dump(out, open(meta_path, 'w'), indent=1, sort_keys=True)
print(len(out), 'clip')
