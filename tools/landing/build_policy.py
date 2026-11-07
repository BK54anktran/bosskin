#!/usr/bin/env python3
"""Dựng trang Chính sách bảo vệ dữ liệu cá nhân và Điều khoản dịch vụ (vi + en):
  landing/hrm/chinh-sach-bao-ve-du-lieu/, landing/hrm/en/privacy-policy/, landing/hrm/dieu-khoan-dich-vu/, landing/hrm/en/terms-of-service/.

Nội dung ở tools/landing/policy/{vi,en}.html (chính sách) và terms-{vi,en}.html (điều khoản) (đoạn HTML). Khung trang / CSS / menu dùng lại của build_topics.py.
Chữ trong ngoặc vuông `[ĐIỀN: …]` / `[KIỂM TRA: …]` (en: `[FILL IN: …]` / `[VERIFY: …]`) là chỗ chủ dự án chưa điền / chưa xác nhận:
  - hiện nổi bật (<mark class="todo">) để không bị bỏ sót;
  - CÒN chữ như vậy thì trang có noindex và KHÔNG vào sitemap; điền hết thì tự bỏ noindex và vào sitemap (help/tools/build_help.py).
POLICY_VERSION / TERMS_VERSION phải khớp TRIAL_POLICY_VERSION / TRIAL_TERMS_VERSION của API (phiên bản lưu cùng bằng chứng đồng ý: form dùng thử V71, kích hoạt dùng thử V72).

    python3 tools/landing/build_policy.py          # dựng lại
    python3 tools/landing/build_policy.py --check  # CI: báo file cũ so với nguồn"""
import html
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import chrome
import build_topics as bt

ROOT = bt.ROOT
LANDING = bt.LANDING
SRC = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'policy')
SITE = bt.SITE
POLICY_VERSION = '0.1'
TERMS_VERSION = '0.1'
DOCS = ('policy', 'terms')
VERSION = {'policy': POLICY_VERSION, 'terms': TERMS_VERSION}
SLUGS = {'policy': {'vi': 'chinh-sach-bao-ve-du-lieu', 'en': 'privacy-policy'}, 'terms': {'vi': 'dieu-khoan-dich-vu', 'en': 'terms-of-service'}}
SLUG = SLUGS['policy']   # tương thích chỗ cũ
META_POLICY = {
    'vi': {'title': 'Chính sách bảo vệ dữ liệu cá nhân | BossKin',
           'description': 'BossKin thu thập, dùng, chia sẻ và bảo vệ dữ liệu cá nhân thế nào: mục đích, bên nhận dữ liệu, thời gian lưu, biện pháp bảo vệ và quyền của bạn.',
           'h1': 'Chính sách bảo vệ dữ liệu cá nhân', 'version': 'Phiên bản', 'updated': 'Cập nhật lần cuối', 'date': '03/11/2026'},
    'en': {'title': 'Personal data protection policy | BossKin',
           'description': 'How BossKin collects, uses, shares and protects personal data: purposes, recipients, retention, security measures and your rights.',
           'h1': 'Personal data protection policy', 'version': 'Version', 'updated': 'Last updated', 'date': '3 November 2026'},
}
META_TERMS = {
    'vi': {'title': 'Điều khoản dịch vụ | BossKin',
           'description': 'Điều khoản dùng thử và sử dụng dịch vụ BossKin: tài khoản, dùng thử 30 ngày, giá và thanh toán, dữ liệu khách hàng, trách nhiệm và chấm dứt.',
           'h1': 'Điều khoản dịch vụ', 'version': 'Phiên bản', 'updated': 'Cập nhật lần cuối', 'date': '03/11/2026'},
    'en': {'title': 'Terms of Service | BossKin',
           'description': 'Terms for trying and using the BossKin service: accounts, the 30-day trial, price and payment, customer data, responsibilities and termination.',
           'h1': 'Terms of Service', 'version': 'Version', 'updated': 'Last updated', 'date': '3 November 2026'},
}
META_BY_DOC = {'policy': META_POLICY, 'terms': META_TERMS}
TODO = re.compile(r'\[(?:ĐIỀN|KIỂM TRA|FILL IN|VERIFY)[^\]]*\]')


def source(lang, doc='policy'):
    name = f'{lang}.html' if doc == 'policy' else f'terms-{lang}.html'
    return open(os.path.join(SRC, name), encoding='utf-8').read().rstrip('\n')


def pending(doc=None):
    """True nếu bản vi hoặc en còn chỗ chưa điền / chưa xác nhận (doc=None: bất kỳ tài liệu nào)."""
    docs = DOCS if doc is None else (doc,)
    return any(TODO.search(source(l, d)) or TODO.search(META_BY_DOC[d][l]['date']) for d in docs for l in ('vi', 'en'))


def url(lang, doc='policy'):
    sl = SLUGS[doc]
    return f'{SITE}/{sl["vi"]}/' if lang == 'vi' else f'{SITE}/en/{sl["en"]}/'


def path(lang, doc='policy'):
    sl = SLUGS[doc]
    return os.path.join(LANDING, sl['vi'], 'index.html') if lang == 'vi' else os.path.join(LANDING, 'en', sl['en'], 'index.html')


def mark(text):
    return TODO.sub(lambda m: f'<mark class="todo">{m.group(0)}</mark>', text)


EXTRA = bt.EXTRA_CSS + '''
  .article h3 { font-size: 19px; margin: 28px 0 8px; color: var(--ink); }
  .article mark.todo { background: #fef3c7; color: #78350f; border-radius: 4px; padding: 0 3px; }
  :root[data-theme="dark"] .article mark.todo { background: #78350f; color: #fef3c7; }
'''


def lang_menu(cur, doc="policy"):
    items = ''.join(
        f'<a href="{url(c, doc).replace(SITE, "")}" hreflang="{c}" lang="{c}" data-lang="{c}"' + (' class="on" aria-current="true"' if c == cur else '') + f'>{bt.STR[c]["name"]}</a>'
        for c in ('vi', 'en'))
    return f'<details class="lang-dd"><summary aria-label="Language">{cur.upper()}</summary><div class="lang-menu">{items}</div></details>'


def build(lang, doc='policy'):
    s = bt.STR[lang]
    m = META_BY_DOC[doc][lang]
    q = lambda x: html.escape(x, quote=True)
    robots = '<meta name="robots" content="noindex, nofollow">\n' if pending(doc) else ''
    ld = json.dumps({'@context': 'https://schema.org', '@type': 'WebPage', 'name': m['h1'], 'description': m['description'],
                     'inLanguage': s['lang'], 'url': url(lang, doc),
                     'isPartOf': {'@type': 'WebSite', 'name': 'BossKin', 'url': SITE + '/'}}, ensure_ascii=False, indent=1).replace('</', '<\\/')
    return f'''<!doctype html>
<html lang="{s['lang']}">
<head>
<meta charset="utf-8">
{chrome.THEME_SCRIPT}
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{html.escape(m['title'])}</title>
<meta name="description" content="{q(m['description'])}">
{robots}<meta property="og:title" content="{q(m['title'])}">
<meta property="og:description" content="{q(m['description'])}">
<meta property="og:url" content="{url(lang, doc)}">
<meta property="og:type" content="website">
<meta property="og:locale" content="{s['locale']}">
<link rel="canonical" href="{url(lang, doc)}">
<link rel="alternate" hreflang="vi" href="{url('vi', doc)}">
<link rel="alternate" hreflang="en" href="{url('en', doc)}">
<link rel="alternate" hreflang="x-default" href="{url('vi', doc)}">
<script type="application/ld+json">
{ld}
</script>
<link rel="icon" href="/assets/logo-192.png">
<link rel="preload" as="font" type="font/woff2" href="/assets/fonts/be-vietnam-pro-400-vietnamese.woff2" crossorigin>
<link rel="preload" as="font" type="font/woff2" href="/assets/fonts/be-vietnam-pro-400-latin.woff2" crossorigin>
<link rel="stylesheet" href="/assets/fonts/fonts.css">
<style>{bt.landing_style()}{EXTRA}</style>
</head>
<body>
<header class="top">
  <div class="wrap">
    <a class="brand" href="{s['home']}"><img src="/assets/logo-80.png" width="38" height="38" alt="BossKin">BossKin</a>
    <nav class="links">{bt.nav(lang)}</nav>
    <div class="actions">{chrome.theme_button(lang)}{lang_menu(lang, doc)}<a class="btn btn-primary" href="{s['nav_prefix']}lien-he">{s['try']}</a></div>
  </div>
</header>
<main>
<article class="article">
  <p class="crumbs"><a href="{s['home']}">BossKin</a> › {html.escape(m['h1'])}</p>
  <h1>{html.escape(m['h1'])}</h1>
  <p class="updated">{m['updated']}: {mark(m['date'])} · {m['version']}: {VERSION[doc]}</p>
{mark(source(lang, doc))}
</article>
</main>
<footer class="site">
  <div class="foot-bottom">
    <div class="wrap"><span>{s['foot']}</span><a href="{s['home']}">{s['home_label']}</a></div>
  </div>
</footer>
</body>
</html>
'''


def main():
    bad = []
    for doc in DOCS:
        for lang in ('vi', 'en'):
            out, res = path(lang, doc), build(lang, doc)
            if '--check' in sys.argv:
                cur = open(out, encoding='utf-8').read() if os.path.isfile(out) else ''
                if cur != res:
                    bad.append(os.path.relpath(out, ROOT))
            else:
                os.makedirs(os.path.dirname(out), exist_ok=True)
                open(out, 'w', encoding='utf-8', newline='\n').write(res)
                print('đã dựng', os.path.relpath(out, ROOT), '(noindex: còn chỗ chưa điền)' if pending(doc) else '')
    if bad:
        sys.exit('✘ cũ so với nguồn tools/landing/policy — chạy python3 tools/landing/build_policy.py: ' + ', '.join(bad))
    if '--check' in sys.argv:
        print('✔ trang chính sách + điều khoản (vi + en) khớp nguồn')


if __name__ == '__main__':
    main()
