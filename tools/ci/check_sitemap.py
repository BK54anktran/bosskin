#!/usr/bin/env python3
"""Kiểm landing/hrm/sitemap.xml + robots.txt (sinh bởi help/tools/build_help.py).

- XML hợp lệ, đúng namespace sitemaps.org, ≤ 50.000 URL, <lastmod> dạng YYYY-MM-DD, không trùng URL;
- mỗi URL https://bosskin.io.vn/… ứng với một file có thật (landing/hrm/ hoặc help/), file đó có canonical đúng bằng URL
  và không có noindex;
- đủ mọi trang trợ giúp trong help/src (thêm trang mà quên dựng lại → báo);
- robots.txt trỏ tới sitemap, không chặn toàn trang; 404.html có noindex.
    python3 tools/ci/check_sitemap.py
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'landing'))
import build_topics
import build_policy

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
SITE = 'https://bosskin.io.vn'
NS = '{http://www.sitemaps.org/schemas/sitemap/0.9}'
VNS = '{http://www.google.com/schemas/sitemap-video/1.1}'
errors = []


def read(path):
    return open(os.path.join(ROOT, path), encoding='utf-8').read()


def url_to_file(url):
    path = url[len(SITE):]
    if path == '/':
        return 'landing/hrm/index.html'
    if path == '/en/':
        return 'landing/hrm/en/index.html'
    if path == '/help/':
        return 'help/index.html'
    if path == '/help/en/':
        return 'help/en/index.html'
    for sl in build_policy.SLUGS.values():
        if path == '/' + sl['vi'] + '/':
            return f'landing/hrm/{sl["vi"]}/index.html'
        if path == '/en/' + sl['en'] + '/':
            return f'landing/hrm/en/{sl["en"]}/index.html'
    m = re.fullmatch(r'/([\w-]+)/', path)
    if m and m.group(1) in {tp['slug'] for tp in build_topics.TOPICS}:
        return f'landing/hrm/{m.group(1)}/index.html'
    m = re.fullmatch(r'/en/([\w-]+)/', path)
    if m and m.group(1) in {build_topics.EN[tp['slug']]['slug'] for tp in build_topics.TOPICS}:
        return f'landing/hrm/en/{m.group(1)}/index.html'
    m = re.fullmatch(r'/help/(en/)?([\w-]+\.html)', path)
    return f'help/{m.group(1) or ""}{m.group(2)}' if m else None


def main():
    try:
        root = ET.fromstring(read('landing/hrm/sitemap.xml').encode('utf-8'))
    except (ET.ParseError, FileNotFoundError) as e:
        sys.exit(f'sitemap.xml không đọc được: {e}')
    if root.tag != NS + 'urlset':
        errors.append(f'phần tử gốc phải là <urlset> namespace sitemaps.org, đang là {root.tag}')
    urls = []
    for u in root:
        loc = u.find(NS + 'loc')
        mod = u.find(NS + 'lastmod')
        if u.tag != NS + 'url' or loc is None or not (loc.text or '').strip():
            errors.append(f'<url> thiếu <loc>: {ET.tostring(u)[:80]!r}')
            continue
        url = loc.text.strip()
        urls.append(url)
        if mod is not None and not re.fullmatch(r'\d{4}-\d{2}-\d{2}', mod.text or ''):
            errors.append(f'{url}: lastmod sai định dạng {mod.text!r}')
        if not url.startswith(SITE + '/'):
            errors.append(f'{url}: không thuộc {SITE}')
            continue
        f = url_to_file(url)
        if not f or not os.path.isfile(os.path.join(ROOT, f)):
            errors.append(f'{url}: không có file tương ứng (sẽ 404)')
            continue
        html = read(f)
        canon = re.search(r'<link rel="canonical" href="([^"]+)"', html)
        if not canon or canon.group(1) != url:
            errors.append(f'{url}: canonical của {f} là {canon.group(1) if canon else "(không có)"}')
        if re.search(r'<meta[^>]+name="robots"[^>]+noindex', html, re.I):
            errors.append(f'{url}: {f} có noindex')
        # sitemap video (Google): mỗi <video:video> đủ thumbnail / tiêu đề / mô tả / content_loc, file thật, có trong trang (JSON-LD + thẻ <video>)
        for v in u.findall(VNS + 'video'):
            g = lambda t: (v.findtext(VNS + t) or '').strip()
            for t in ('thumbnail_loc', 'title', 'description', 'content_loc'):
                if not g(t): errors.append(f'{url}: <video:{t}> trống')
            if len(g('title')) > 100: errors.append(f'{url}: video title > 100 ký tự')
            if len(g('description')) > 2048: errors.append(f'{url}: video description > 2048 ký tự')
            if g('duration') and not (1 <= int(g('duration')) <= 28800): errors.append(f'{url}: video duration ngoài 1–28800')
            for t in ('thumbnail_loc', 'content_loc'):
                loc_v = g(t)
                if not loc_v.startswith(SITE + '/help/video/') or not os.path.isfile(os.path.join(ROOT, 'help', 'video', loc_v.rsplit('/', 1)[1])):
                    errors.append(f'{url}: {loc_v} không có file trong help/video/')
            if g('content_loc') and g('content_loc') not in html:
                errors.append(f'{url}: video {g("content_loc")} có trong sitemap nhưng không có trong trang (JSON-LD)')
            if g('content_loc') and 'src="video/' + g('content_loc').rsplit('/', 1)[1] + '"' not in html:
                errors.append(f'{url}: video {g("content_loc")} không được nhúng bằng thẻ <video> trong trang')
    if len(urls) != len(set(urls)):
        errors.append('sitemap có URL trùng')
    if len(urls) > 50000:
        errors.append(f'{len(urls)} URL > 50.000: cần chia sitemap + sitemap index')

    slugs = {re.sub(r'^\d+-', '', f[:-3]) for f in os.listdir(os.path.join(ROOT, 'help', 'src')) if f.endswith('.md')}
    en_slugs = {re.sub(r'^\d+-', '', f[:-3]) for f in os.listdir(os.path.join(ROOT, 'help', 'src-en')) if f.endswith('.md')}
    if en_slugs != slugs:
        errors.append(f'help/src-en lệch help/src: thiếu {sorted(slugs - en_slugs)}, thừa {sorted(en_slugs - slugs)}')
    expected = ({SITE + '/', SITE + '/en/', SITE + '/help/', SITE + '/help/en/'} | {u for tp in build_topics.TOPICS for u in (build_topics.page_url(tp, 'vi'), build_topics.page_url(tp, 'en'))}
                | {f'{SITE}/help/{s}.html' for s in slugs}
                | {f'{SITE}/help/en/{s}.html' for s in slugs}
                | {build_policy.url(l, d) for d in build_policy.DOCS if not build_policy.pending(d) for l in ('vi', 'en')})
    if set(urls) != expected:
        errors.append(f'thiếu: {sorted(expected - set(urls))}; thừa: {sorted(set(urls) - expected)} '
                      '(chạy lại python3 help/tools/build_help.py)')

    robots = read('landing/hrm/robots.txt')
    if f'Sitemap: {SITE}/sitemap.xml' not in robots.splitlines():
        errors.append('robots.txt thiếu dòng Sitemap')
    if re.search(r'^Disallow:\s*/\s*$', robots, re.M):
        errors.append('robots.txt chặn toàn trang (Disallow: /)')
    if 'noindex' not in read('landing/hrm/404.html'):
        errors.append('404.html thiếu noindex')

    if errors:
        print('\n'.join('✘ ' + e for e in errors))
        sys.exit(1)
    print(f'✔ sitemap.xml: {len(urls)} URL hợp lệ, khớp canonical; robots.txt trỏ đúng sitemap')


if __name__ == '__main__':
    main()
