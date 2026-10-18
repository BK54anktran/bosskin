#!/usr/bin/env python3
"""Tìm / tải clip stock miễn phí từ Mixkit (giấy phép Mixkit: dùng thương mại, không cần ghi nguồn, không bán lại nguyên clip).

  clips.py search <từ khoá>      liệt kê tên clip (slug) trong trang chủ đề, vd: cafe, office, factory, calculator, smartphone
  clips.py get <slug>            tải về cache/clips/<slug>.mp4
"""
import os, re, ssl, sys, urllib.request
from pathlib import Path
CACHE = Path(__file__).parent / 'cache' / 'clips'

def _open(url):
    cafile = os.environ.get('SSL_CERT_FILE') or ('/root/.ccr/ca-bundle.crt' if os.path.exists('/root/.ccr/ca-bundle.crt') else None)
    req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'})
    return urllib.request.urlopen(req, timeout=120, context=ssl.create_default_context(cafile=cafile))

def search(topic):
    """Chỉ liệt kê clip tải được: Mixkit có clip mới (số hiệu lớn) chỉ cho tải qua trình duyệt, công cụ không lấy được."""
    html = _open(f'https://mixkit.co/free-stock-video/{topic}/').read().decode('utf-8', 'ignore')
    ok = set(re.findall(r'assets\.mixkit\.co/videos/(\d+)/', html))
    return sorted(s for s in set(re.findall(r'href="/free-stock-video/([^"/]+-\d+)/"', html)) if s.rsplit('-', 1)[1] in ok)

def get(slug):
    # Clip của riêng bạn (vd. tạo bằng công cụ AI khác): "local:ten-file" → tools/video/clips_local/ten-file.mp4, hoặc đường dẫn file có sẵn
    if slug.startswith('local:'):
        p = Path(__file__).parent / 'clips_local' / (slug[6:] if slug.endswith('.mp4') else slug[6:] + '.mp4')
        if not p.exists(): raise SystemExit(f'Không thấy {p}')
        return p
    if os.path.exists(slug): return Path(slug)
    CACHE.mkdir(parents=True, exist_ok=True)
    out = CACHE / f'{slug}.mp4'
    if out.exists() and out.stat().st_size > 10000: return out
    html = _open(f'https://mixkit.co/free-stock-video/{slug}/').read().decode('utf-8', 'ignore')
    urls = re.findall(r'https://assets\.mixkit\.co/[^"\']+?\.mp4', html)
    if not urls: raise SystemExit(f'Không tải được clip {slug} (clip mới của Mixkit chỉ tải qua trình duyệt). Chọn clip khác từ: clips.py search <chủ đề>')
    best = sorted(urls, key=lambda u: (('1080' in u) * 3 + ('720' in u) * 2 + ('480' in u)), reverse=True)[0]
    out.write_bytes(_open(best).read())
    return out

if __name__ == '__main__':
    if len(sys.argv) < 3: raise SystemExit(__doc__)
    if sys.argv[1] == 'search': print('\n'.join(search(sys.argv[2])))
    elif sys.argv[1] == 'get': print(get(sys.argv[2]))
    else: raise SystemExit(__doc__)
