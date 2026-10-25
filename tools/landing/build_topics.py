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
    # Trang thông tin chung (kind='page'): dòng pháp lý / liên hệ chỉ hiện khi site-config.js có giá trị (data-cfg), thiếu thì ẩn
    {
        'slug': 'gioi-thieu', 'kind': 'page', 'schema': 'AboutPage', 'crumb': 'Giới thiệu',
        'title': 'Giới thiệu BossKin — phần mềm chấm công, xếp ca và tính lương',
        'description': 'BossKin là ứng dụng chấm công, xếp ca, nghỉ phép và tính lương cho doanh nghiệp vừa và nhỏ ở Việt Nam, dùng trên điện thoại và trình duyệt.',
        'h1': 'Giới thiệu BossKin', 'modified': '2026-10-25',
    },
    {
        'slug': 'lien-he', 'kind': 'page', 'schema': 'ContactPage', 'crumb': 'Liên hệ',
        'title': 'Liên hệ BossKin — hỗ trợ và đăng ký dùng thử',
        'description': 'Cách liên hệ BossKin để được tư vấn, hỗ trợ cài đặt và đăng ký dùng thử cho công ty của bạn.',
        'h1': 'Liên hệ BossKin', 'modified': '2026-10-25',
    },
    {
        'slug': 'chinh-sach-bao-mat', 'kind': 'page', 'schema': 'WebPage', 'crumb': 'Chính sách bảo mật',
        'title': 'Chính sách bảo mật — BossKin',
        'description': 'BossKin thu thập, sử dụng và bảo vệ những dữ liệu nào: dữ liệu dùng thử, dữ liệu nhân sự, vị trí lúc chấm công, bên xử lý và quyền của bạn.',
        'h1': 'Chính sách bảo mật', 'modified': '2026-10-25',
    },
    {
        'slug': 'dieu-khoan', 'kind': 'page', 'schema': 'WebPage', 'crumb': 'Điều khoản sử dụng',
        'title': 'Điều khoản sử dụng — BossKin',
        'description': 'Điều khoản sử dụng dịch vụ BossKin: tài khoản, dùng thử và phí, trách nhiệm về dữ liệu, giới hạn trách nhiệm và chấm dứt dịch vụ.',
        'h1': 'Điều khoản sử dụng', 'modified': '2026-10-25',
    },
]

CFG_JS = '''<script src="/site-config.js"></script>
<script>
(function () {
  var c = window.BOSSKIN || {};
  var any = false;
  document.querySelectorAll('[data-cfg]').forEach(function (el) {
    var v = c[el.getAttribute('data-cfg')];
    if (!v) return;
    var out = el.querySelector('.v') || el, d = String(v).replace(/[^0-9+]/g, ''), kind = el.getAttribute('data-link');
    if (kind) {
      var a = document.createElement('a');
      a.textContent = v;
      a.href = kind === 'mailto' ? 'mailto:' + v : kind === 'zalo' ? 'https://zalo.me/' + d : 'tel:' + d;
      if (kind === 'zalo') { a.target = '_blank'; a.rel = 'noopener'; }
      out.textContent = ''; out.appendChild(a);
    } else { out.textContent = v; }
    el.hidden = false; any = true;
  });
  document.querySelectorAll('[data-cfg-group]').forEach(function (g) { g.hidden = !g.querySelector('[data-cfg]:not([hidden])'); });
  document.querySelectorAll('[data-cfg-none]').forEach(function (n) { n.hidden = any; });
})();
</script>'''

EXTRA_CSS = '''
  .article { max-width: 780px; margin: 0 auto; padding: 48px 20px 72px; }
  .article h1 { font-size: clamp(28px, 4.2vw, 40px); line-height: 1.2; margin: 8px 0 18px; }
  .article h2 { font-size: 24px; margin: 40px 0 12px; scroll-margin-top: 90px; }
  .article p, .article li { font-size: 17px; line-height: 1.7; color: var(--ink-2); }
  .article ul, .article ol { padding-left: 22px; }
  .article li { margin: 8px 0; }
  .article .lead { font-size: 19px; color: var(--ink); }
  .article a { color: var(--accent); text-decoration: underline; }
  .article .btn-primary { color: #fff; text-decoration: none; }
  .article details { border: 1px solid var(--line); border-radius: 12px; padding: 4px 16px; margin: 10px 0; background: var(--card); }
  .article summary { cursor: pointer; font-weight: 600; padding: 12px 0; color: var(--ink); }
  .article .crumbs { font-size: 14px; color: var(--muted); }
  .article .crumbs a { color: var(--muted); }
  .legal-block { margin: 24px 0; padding: 18px 22px; border-radius: 12px; border: 1px solid var(--line); background: var(--card); }
  .legal-block h2 { margin-top: 0; font-size: 20px; }
  .legal-block ul { list-style: none; padding: 0; margin: 0; }
  .foot-legal { display: flex; flex-wrap: wrap; gap: 6px 18px; }
  .foot-legal a { color: rgba(255,255,255,.75); }
  .cta-box { margin-top: 48px; padding: 28px; border-radius: var(--radius); background: var(--bg-soft); border: 1px solid var(--line); }
'''


def landing_style():
    m = re.search(r'<style>(.*?)</style>', open(os.path.join(LANDING, 'index.html'), encoding='utf-8').read(), re.S)
    return m.group(1)


def nav():
    return ''.join(f'<a href="/#{a}">{vi}</a>' for a, vi, _ in chrome.NAV) + f'<a href="/help/">{chrome.HELP[0]}</a>'


def jsonld(t, url):
    crumb = t.get('crumb') or t['h1']
    if t.get('kind') == 'page':
        main = {'@type': t.get('schema', 'WebPage'), 'name': t['h1'], 'description': t['description'], 'inLanguage': 'vi', 'url': url,
                'isPartOf': {'@type': 'WebSite', 'name': 'BossKin', 'url': SITE + '/'}, 'dateModified': t['modified']}
    else:
        main = {'@type': 'Article', 'headline': t['h1'], 'description': t['description'], 'inLanguage': 'vi', 'mainEntityOfPage': url,
                'datePublished': t['published'], 'dateModified': t['modified'],
                'author': {'@type': 'Organization', 'name': 'BossKin', 'url': SITE + '/'},
                'publisher': {'@type': 'Organization', 'name': 'BossKin', 'logo': {'@type': 'ImageObject', 'url': SITE + '/assets/logo-192.png'}},
                'image': SITE + '/assets/dt-cham-cong.webp'}
    data = {'@context': 'https://schema.org', '@graph': [
        main,
        {'@type': 'BreadcrumbList', 'itemListElement': [
            {'@type': 'ListItem', 'position': 1, 'name': 'BossKin', 'item': SITE + '/'},
            {'@type': 'ListItem', 'position': 2, 'name': crumb, 'item': url}]},
    ]}
    return json.dumps(data, ensure_ascii=False, indent=1).replace('</', '<\\/')


def legal_links():
    pages = [x for x in TOPICS if x.get('kind') == 'page']
    return '<span class="foot-legal">' + ''.join(f'<a href="/{x["slug"]}/">{html.escape(x["crumb"])}</a>' for x in pages) + '<a href="/">Về trang chủ</a></span>'


def build(t):
    url = f"{SITE}/{t['slug']}/"
    body = open(os.path.join(SRC_DIR, t['slug'] + '.html'), encoding='utf-8').read().rstrip('\n')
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
<meta property="og:image" content="{SITE}/assets/dt-cham-cong.webp">
<meta property="og:url" content="{url}">
<meta property="og:type" content="{'website' if t.get('kind') == 'page' else 'article'}">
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
  <p class="crumbs"><a href="/">BossKin</a> › {html.escape(t.get('crumb') or t['h1'].split(':')[0])}</p>
  <h1>{html.escape(t['h1'])}</h1>
{body}
</article>
</main>
<footer class="site">
  <div class="foot-bottom">
    <div class="wrap"><span>© BossKin. Chấm công đúng · Tính lương nhanh · Quản lý nhẹ nhàng.</span>{legal_links()}</div>
  </div>
</footer>
{CFG_JS}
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
