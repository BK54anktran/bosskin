#!/usr/bin/env python3
"""Dựng các trang chuyên đề SEO của trang giới thiệu (hiện chỉ tiếng Việt): landing/<slug>/index.html.

Nội dung bài ở tools/landing/topics/<slug>.html (đoạn HTML, không ship vào image Docker). Giao diện (CSS) lấy NGUYÊN khối <style> của
landing/index.html nên luôn khớp trang chủ; menu lấy từ chrome.NAV (cùng nguồn với trang chủ và trợ giúp).

    python3 tools/landing/build_topics.py          # dựng lại landing/<slug>/index.html
    python3 tools/landing/build_topics.py --check  # CI: báo file cũ so với nguồn, không ghi

Thêm bài: thêm một dòng vào TOPICS + file nguồn, chạy script, rồi `python3 help/tools/build_help.py` (đưa URL vào sitemap)."""
import html
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import chrome

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
LANDING = os.path.join(ROOT, 'landing')
SRC_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'topics')
SITE = 'https://bosskin.io.vn'

# slug (cũng là đường dẫn /<slug>/), tiêu đề trang, mô tả meta, h1, ngày đăng (YYYY-MM-DD), ngày sửa nội dung
TOPICS = [
    {
        'slug': 'cham-cong-bang-gps',
        'title': 'Chấm công bằng GPS: cách hoạt động, cách thiết lập | BossKin',
        'description': 'Chấm công bằng GPS hoạt động thế nào, BossKin kiểm tra gì khi check-in, cách đặt bán kính, địa điểm làm việc và những giới hạn cần biết.',
        'h1': 'Chấm công bằng GPS: cách hoạt động, cách thiết lập và giới hạn cần biết',
        'published': '2026-10-25',
        'modified': '2026-10-25',
    },
    {
        'slug': 'cham-cong-ca-dem-ca-gay-ca-linh-hoat',
        'title': 'Chấm công ca đêm, ca gãy, ca linh hoạt | BossKin',
        'description': 'Cách xếp ca và tính công cho ca đêm, ca gãy, ca linh hoạt, xoay ca và đổi ca trong BossKin, kèm những điểm cần lưu ý khi chốt công.',
        'h1': 'Chấm công ca đêm, ca gãy và ca linh hoạt: cách xếp ca và tính công đúng',
        'published': '2026-10-25',
        'modified': '2026-10-25',
    },
    {
        'slug': 'chuyen-du-lieu-cham-cong-tu-excel',
        'title': 'Chuyển dữ liệu nhân sự từ Excel sang phần mềm | BossKin',
        'description': 'Nhập nhân viên, phòng ban, ca và số dư phép từ Excel vào BossKin: dán vào bảng hoặc dùng file mẫu, luôn có bước xem trước, và các lỗi hay gặp.',
        'h1': 'Chuyển dữ liệu nhân sự từ Excel sang BossKin: các bước và lỗi hay gặp',
        'published': '2026-10-25',
        'modified': '2026-10-25',
    },
    {
        'slug': 'tinh-luong-bhxh-thue-tncn',
        'title': 'Tính lương, BHXH và thuế TNCN trong phần mềm | BossKin',
        'description': 'BossKin tính lương theo ngày, giờ, tháng, bảo hiểm và thuế TNCN luỹ tiến thế nào, công thức tự đặt, quy trình duyệt và trả lương hằng tháng.',
        'h1': 'Tính lương, bảo hiểm và thuế TNCN trong BossKin: cách hoạt động',
        'published': '2026-10-25',
        'modified': '2026-10-25',
    },
    {
        'slug': 'quan-ly-nghi-phep-va-duyet-don',
        'title': 'Quản lý nghỉ phép và duyệt đơn trên điện thoại | BossKin',
        'description': 'Quỹ phép, cộng phép tự động, duyệt đơn một hoặc hai bước và sổ trừ hoàn phép trong BossKin: lần ra từng ngày phép đã trừ hay hoàn.',
        'h1': 'Quản lý nghỉ phép: quỹ phép, duyệt đơn và sổ trừ hoàn',
        'published': '2026-10-25',
        'modified': '2026-10-25',
    },
]

EXTRA_CSS = '''
  .article { max-width: 780px; margin: 0 auto; padding: 48px 20px 72px; }
  .article h1 { font-size: clamp(28px, 4.2vw, 40px); line-height: 1.2; margin: 8px 0 18px; }
  .article h2 { font-size: 24px; margin: 40px 0 12px; scroll-margin-top: 90px; }
  .article p, .article li { font-size: 17px; line-height: 1.7; color: var(--ink-2); }
  .article ul, .article ol { padding-left: 22px; }
  .article li { margin: 8px 0; }
  .article pre { overflow-x: auto; white-space: pre-wrap; overflow-wrap: anywhere; padding: 14px 16px; border-radius: 12px; border: 1px solid var(--line); background: var(--bg-soft); font-size: 14px; line-height: 1.6; }
  .article code { font-size: .92em; overflow-wrap: anywhere; }
  .article figure { margin: 22px 0; }
  .article figure img { display: block; max-width: 100%; height: auto; border-radius: 12px; border: 1px solid var(--line); }
  .article figcaption { margin-top: 8px; font-size: 14px; color: var(--muted); }
  .article .lead { font-size: 19px; color: var(--ink); }
  .article a { color: var(--accent); text-decoration: underline; }
  .article .btn-primary { color: #fff; text-decoration: none; }
  .article details { border: 1px solid var(--line); border-radius: 12px; padding: 4px 16px; margin: 10px 0; background: var(--card); }
  .article summary { cursor: pointer; font-weight: 600; padding: 12px 0; color: var(--ink); }
  .article .crumbs { font-size: 14px; color: var(--muted); }
  .article .crumbs a { color: var(--muted); }
  .cta-box { margin-top: 48px; padding: 28px; border-radius: var(--radius); background: var(--bg-soft); border: 1px solid var(--line); }
'''


IMAGES = {
    'cham-cong-bang-gps': 'dt-cham-cong.webp',
    'cham-cong-ca-dem-ca-gay-ca-linh-hoat': 'man-xep-ca.webp',
    'chuyen-du-lieu-cham-cong-tu-excel': 'man-tong-quan.webp',
    'tinh-luong-bhxh-thue-tncn': 'dt-phieu-luong.webp',
    'quan-ly-nghi-phep-va-duyet-don': 'man-nghi-phep.webp',
}


def img(t):
    return SITE + '/assets/' + IMAGES.get(t['slug'], 'man-tong-quan.webp')


IMG_TAG = re.compile(r'\{\{img:([^|}]+)\|([^|}]+)\|([^}]+)\}\}')


def figure(m):
    """{{img:/assets/x.webp|mô tả (alt)|chú thích}} → <figure> có width / height thật (khỏi giật bố cục), ảnh lười tải."""
    src, alt, cap = m.group(1).strip(), m.group(2).strip(), m.group(3).strip()
    if src.startswith('/assets/'):
        path = os.path.join(LANDING, src[1:])
    elif src.startswith('/help/img/'):
        path = os.path.join(ROOT, src[1:])
    else:
        raise SystemExit(f'ảnh ngoài /assets/ và /help/img/: {src}')
    if not os.path.isfile(path):
        raise SystemExit(f'không có ảnh {src} ({path})')
    from PIL import Image
    w, h = Image.open(path).size
    q = lambda s: html.escape(s, quote=True)
    return (f'<figure><img loading="lazy" src="{q(src)}" width="{w}" height="{h}" alt="{q(alt)}">'
            f'<figcaption>{html.escape(cap)}</figcaption></figure>')


def landing_style():
    m = re.search(r'<style>(.*?)</style>', open(os.path.join(LANDING, 'index.html'), encoding='utf-8').read(), re.S)
    return m.group(1)


def nav():
    return ''.join(f'<a href="/#{a}">{vi}</a>' for a, vi, _ in chrome.NAV) + f'<a href="/help/">{chrome.HELP[0]}</a>'


def jsonld(t, url):
    data = {'@context': 'https://schema.org', '@graph': [
        {'@type': 'Article', 'headline': t['h1'], 'description': t['description'], 'inLanguage': 'vi', 'mainEntityOfPage': url,
         'datePublished': t['published'], 'dateModified': t['modified'],
         'author': {'@type': 'Organization', 'name': 'BossKin', 'url': SITE + '/'},
         'publisher': {'@type': 'Organization', 'name': 'BossKin', 'logo': {'@type': 'ImageObject', 'url': SITE + '/assets/logo-192.png'}},
         'image': img(t)},
        {'@type': 'BreadcrumbList', 'itemListElement': [
            {'@type': 'ListItem', 'position': 1, 'name': 'BossKin', 'item': SITE + '/'},
            {'@type': 'ListItem', 'position': 2, 'name': t['h1'], 'item': url}]},
    ]}
    return json.dumps(data, ensure_ascii=False, indent=1).replace('</', '<\\/')


def build(t):
    url = f"{SITE}/{t['slug']}/"
    body = IMG_TAG.sub(figure, open(os.path.join(SRC_DIR, t['slug'] + '.html'), encoding='utf-8').read().rstrip('\n'))
    q = lambda s: html.escape(s, quote=True)
    return f'''<!doctype html>
<html lang="vi">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{html.escape(t['title'])}</title>
<meta name="description" content="{q(t['description'])}">
<meta property="og:title" content="{q(t['title'])}">
<meta property="og:description" content="{q(t['description'])}">
<meta property="og:image" content="{img(t)}">
<meta property="og:url" content="{url}">
<meta property="og:type" content="article">
<meta property="og:locale" content="vi_VN">
<link rel="canonical" href="{url}">
<script type="application/ld+json">
{jsonld(t, url)}
</script>
<link rel="icon" href="/assets/logo-192.png">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;500;600;700;800&display=swap" rel="stylesheet" media="print" onload="this.media='all'">
<noscript><link href="https://fonts.googleapis.com/css2?family=Be+Vietnam+Pro:wght@400;500;600;700;800&display=swap" rel="stylesheet"></noscript>
<style>{landing_style()}{EXTRA_CSS}</style>
</head>
<body>
<header class="top">
  <div class="wrap">
    <a class="brand" href="/"><img src="/assets/logo-80.png" width="38" height="38" alt="">BossKin</a>
    <nav class="links">{nav()}</nav>
    <div class="actions"><a class="btn btn-primary" href="/#lien-he">Dùng thử</a></div>
  </div>
</header>
<main>
<article class="article">
  <p class="crumbs"><a href="/">BossKin</a> › {html.escape(t['h1'].split(':')[0])}</p>
  <h1>{html.escape(t['h1'])}</h1>
{body}
</article>
</main>
<footer class="site">
  <div class="foot-bottom">
    <div class="wrap"><span>© BossKin. Chấm công đúng · Tính lương nhanh · Quản lý nhẹ nhàng.</span><a href="/">Về trang chủ</a></div>
  </div>
</footer>
</body>
</html>
'''


def main():
    bad = []
    for t in TOPICS:
        out = os.path.join(LANDING, t['slug'], 'index.html')
        res = build(t)
        if '--check' in sys.argv:
            cur = open(out, encoding='utf-8').read() if os.path.isfile(out) else ''
            if cur != res:
                bad.append(os.path.relpath(out, ROOT))
        else:
            os.makedirs(os.path.dirname(out), exist_ok=True)
            open(out, 'w', encoding='utf-8', newline='\n').write(res)
            print('đã dựng', os.path.relpath(out, ROOT))
    if bad:
        sys.exit('✘ cũ so với nguồn tools/landing/topics — chạy python3 tools/landing/build_topics.py: ' + ', '.join(bad))
    if '--check' in sys.argv:
        print('✔ trang chuyên đề khớp nguồn')


if __name__ == '__main__':
    main()
