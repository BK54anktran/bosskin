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
SRC_DIR_EN = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'topics-en')   # bản tiếng Anh viết tay, cùng tên file với bản Việt
SITE = 'https://bosskin.io.vn'

# slug (cũng là đường dẫn /<slug>/), tiêu đề trang, mô tả meta, h1, ngày đăng (YYYY-MM-DD), ngày sửa nội dung
TOPICS = [
    {
        'slug': 'cham-cong-bang-gps',
        'title': 'Chấm công bằng GPS: cách hoạt động, cách thiết lập | BossKin',
        'description': 'Chấm công bằng GPS hoạt động thế nào, BossKin kiểm tra gì khi check-in, cách đặt bán kính, địa điểm làm việc và những giới hạn cần biết.',
        'h1': 'Chấm công bằng GPS: cách hoạt động, cách thiết lập và giới hạn cần biết',
        'published': '2026-10-25',
        'modified': '2026-10-30',
    },
    {
        'slug': 'cham-cong-ca-dem-ca-gay-ca-linh-hoat',
        'title': 'Chấm công ca đêm, ca gãy, ca linh hoạt | BossKin',
        'description': 'Cách xếp ca và tính công cho ca đêm, ca gãy, ca linh hoạt, xoay ca và đổi ca trong BossKin, kèm những điểm cần lưu ý khi chốt công.',
        'h1': 'Chấm công ca đêm, ca gãy và ca linh hoạt: cách xếp ca và tính công đúng',
        'published': '2026-10-25',
        'modified': '2026-10-30',
    },
    {
        'slug': 'chuyen-du-lieu-cham-cong-tu-excel',
        'title': 'Chuyển dữ liệu nhân sự từ Excel sang phần mềm | BossKin',
        'description': 'Nhập nhân viên, phòng ban, ca và số dư phép từ Excel vào BossKin: dán vào bảng hoặc dùng file mẫu, luôn có bước xem trước, và các lỗi hay gặp.',
        'h1': 'Chuyển dữ liệu nhân sự từ Excel sang BossKin: các bước và lỗi hay gặp',
        'published': '2026-10-25',
        'modified': '2026-10-30',
    },
    {
        'slug': 'tinh-luong-bhxh-thue-tncn',
        'title': 'Tính lương, BHXH và thuế TNCN trong phần mềm | BossKin',
        'description': 'BossKin tính lương theo ngày, giờ, tháng, bảo hiểm và thuế TNCN luỹ tiến thế nào, công thức tự đặt, quy trình duyệt và trả lương hằng tháng.',
        'h1': 'Tính lương, bảo hiểm và thuế TNCN trong BossKin: cách hoạt động',
        'published': '2026-10-25',
        'modified': '2026-10-30',
    },
    {
        'slug': 'quan-ly-nghi-phep-va-duyet-don',
        'title': 'Quản lý nghỉ phép và duyệt đơn trên điện thoại | BossKin',
        'description': 'Quỹ phép, cộng phép tự động, duyệt đơn một hoặc hai bước và sổ trừ hoàn phép trong BossKin: lần ra từng ngày phép đã trừ hay hoàn.',
        'h1': 'Quản lý nghỉ phép: quỹ phép, duyệt đơn và sổ trừ hoàn',
        'published': '2026-10-25',
        'modified': '2026-10-30',
    },
    {
        'slug': 'kpi-tuy-bien-tinh-luong',
        'title': 'KPI tuỳ biến và đưa điểm KPI vào lương | BossKin',
        'description': 'Công ty tự dựng bộ KPI theo tháng, quý, năm, ghi kết quả hằng ngày, tính điểm theo trọng số và đưa điểm, hệ số vào công thức lương trong BossKin.',
        'h1': 'KPI tuỳ biến: dựng bộ chỉ tiêu, tính điểm và đưa vào công thức lương',
        'published': '2026-10-31',
        'modified': '2026-10-31',
    },
    {
        'slug': 'luong-theo-san-pham',
        'title': 'Tính lương theo sản phẩm, sản lượng từng ngày | BossKin',
        'description': 'Ghi và duyệt sản lượng từng ngày, đơn giá theo mốc hiệu lực, hệ số bậc lương và các biến đưa tiền sản phẩm vào phiếu lương trong BossKin.',
        'h1': 'Lương theo sản phẩm: ghi sản lượng, duyệt và đưa vào phiếu lương',
        'published': '2026-10-31',
        'modified': '2026-10-31',
    },
    {
        'slug': 'quy-trinh-duyet-tu-tao',
        'title': 'Tự tạo mẫu đơn và quy trình duyệt nhiều bước | BossKin',
        'description': 'Công ty tự dựng mẫu đơn, chuỗi duyệt nhiều bước, yêu cầu bổ sung và bước tự đổi bậc lương, chức vụ, phòng ban sau khi duyệt trong BossKin.',
        'h1': 'Quy trình tự tạo: mẫu đơn, chuỗi duyệt và bước hành động',
        'published': '2026-10-31',
        'modified': '2026-10-31',
    },
    {
        'slug': 'ket-noi-may-cham-cong',
        'title': 'Kết nối máy chấm công vân tay, khuôn mặt | BossKin',
        'description': 'BossKin nhận lượt quẹt từ máy chấm công sẵn có: máy đẩy lên hoặc BossKin gọi vào, tự khai báo cách đọc dữ liệu, thử kết nối và xem lịch sử đồng bộ.',
        'h1': 'Kết nối máy chấm công vào BossKin: cách nhận lượt quẹt vào bảng công',
        'published': '2026-10-31',
        'modified': '2026-10-31',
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
  .article table { width: 100%; border-collapse: collapse; font-size: 15.5px; }
  .article .table-wrap { margin: 18px 0 8px; overflow-x: auto; border: 1px solid var(--line); border-radius: 12px; background: var(--card); }
  .article caption { text-align: left; padding: 12px 14px 4px; font-weight: 700; color: var(--ink); caption-side: top; }
  .article th, .article td { padding: 10px 14px; text-align: left; vertical-align: top; border-top: 1px solid var(--line); color: var(--ink-2); line-height: 1.5; }
  .article thead th { background: var(--bg-soft); color: var(--ink); font-weight: 700; border-top: 0; white-space: nowrap; }
  .article tbody th { color: var(--ink); font-weight: 600; }
  @media (max-width: 640px) {
    .article .table-wrap { overflow: visible; border: 0; background: none; }
    .article table, .article tbody, .article tr, .article th, .article td { display: block; }
    .article thead { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); }
    .article caption { display: block; padding: 0 0 6px; }
    .article tr { margin: 10px 0; padding: 4px 0; border: 1px solid var(--line); border-radius: 12px; background: var(--card); }
    .article th, .article td { border: 0; padding: 6px 14px; }
    .article td::before { content: attr(data-label); display: block; font-size: 12.5px; font-weight: 700; color: var(--muted); }
  }
  .article .updated { font-size: 14px; color: var(--muted); margin: -6px 0 18px; }
  .cta-box { margin-top: 48px; padding: 28px; border-radius: var(--radius); background: var(--bg-soft); border: 1px solid var(--line); }
'''


# Bản tiếng Anh của từng bài (khoá = slug tiếng Việt): slug riêng (đường dẫn /en/<slug>/), tiêu đề, mô tả, h1. Nội dung ở tools/landing/topics-en/<slug Việt>.html
EN = {
    'cham-cong-bang-gps': {
        'slug': 'gps-time-attendance',
        'title': 'GPS time and attendance: how it works | BossKin',
        'description': 'How GPS clock-in works in BossKin: what is checked, how to set the radius and work locations, and the limits to know before you roll it out.',
        'h1': 'GPS time and attendance: how it works, how to set it up, and its limits',
    },
    'cham-cong-ca-dem-ca-gay-ca-linh-hoat': {
        'slug': 'night-split-flexible-shift-scheduling',
        'title': 'Night, split and flexible shifts | BossKin',
        'description': 'How to schedule and calculate hours for night shifts, split shifts, flexible shifts, rotations and shift swaps in BossKin, with points to watch at period close.',
        'h1': 'Night, split and flexible shifts: how to schedule and calculate hours correctly',
    },
    'chuyen-du-lieu-cham-cong-tu-excel': {
        'slug': 'import-employee-data-from-excel',
        'title': 'Import employee data from Excel | BossKin',
        'description': 'Import employees, departments, shifts and leave balances from Excel into BossKin: paste a table or use the template, always with a preview.',
        'h1': 'Moving employee data from Excel into BossKin: steps and common errors',
    },
    'tinh-luong-bhxh-thue-tncn': {
        'slug': 'payroll-insurance-personal-income-tax',
        'title': 'Payroll, insurance and income tax in Vietnam | BossKin',
        'description': 'How BossKin calculates pay by day, hour or month, social insurance and progressive personal income tax, with your own formulas and a monthly approval workflow.',
        'h1': 'Payroll, insurance and personal income tax in BossKin: how it works',
    },
    'quan-ly-nghi-phep-va-duyet-don': {
        'slug': 'leave-management-and-approvals',
        'title': 'Leave management and approvals on your phone | BossKin',
        'description': 'Leave pools, automatic accrual, one- or two-step approval and the deduction/refund ledger in BossKin: trace every day of leave that was deducted or returned.',
        'h1': 'Leave management: pools, approvals and the deduction ledger',
    },
    'kpi-tuy-bien-tinh-luong': {
        'slug': 'custom-kpi-payroll',
        'title': 'Custom KPIs and feeding KPI scores into payroll | BossKin',
        'description': 'Build KPI sets by month, quarter or year, record results daily, score them by weight and feed the score and factor into the payroll formula in BossKin.',
        'h1': 'Custom KPIs: build targets, score them and feed payroll',
    },
    'luong-theo-san-pham': {
        'slug': 'piece-rate-payroll',
        'title': 'Piece-rate payroll from daily output | BossKin',
        'description': 'Record and approve daily output, unit prices by effective date, pay-grade multipliers and the variables that put piece pay on the payslip in BossKin.',
        'h1': 'Piece-rate pay: record output, approve it and put it on the payslip',
    },
    'quy-trinh-duyet-tu-tao': {
        'slug': 'custom-approval-workflows',
        'title': 'Custom request forms and multi-step approvals | BossKin',
        'description': 'Design your own request forms and multi-step approval chains in BossKin, with steps that change pay grade, position or department once approved.',
        'h1': 'Custom workflows: request forms, approval chains and action steps',
    },
    'ket-noi-may-cham-cong': {
        'slug': 'connect-time-clock-devices',
        'title': 'Connect fingerprint and face time clocks | BossKin',
        'description': 'BossKin receives punches from the time clocks you already have: the device pushes or BossKin calls in. How to read the data, testing and sync history.',
        'h1': 'Connecting time clocks to BossKin: how punches reach the timesheet',
    },
}

# Chuỗi giao diện của trang bài theo ngôn ngữ
STR = {
    'vi': {'lang': 'vi', 'locale': 'vi_VN', 'nav_i': 1, 'nav_prefix': '/#', 'help': '/help/', 'help_label': chrome.HELP[0], 'try': 'Dùng thử',
           'home': '/', 'home_label': 'Về trang chủ', 'updated': 'Cập nhật lần cuối', 'foot': '© BossKin. Chấm công đúng · Tính lương nhanh · Quản lý nhẹ nhàng.', 'name': 'Tiếng Việt'},
    'en': {'lang': 'en', 'locale': 'en_US', 'nav_i': 2, 'nav_prefix': '/en/#', 'help': '/help/en/', 'help_label': chrome.HELP[1], 'try': 'Free trial',
           'home': '/en/', 'home_label': 'Back to home', 'updated': 'Last updated', 'foot': '© BossKin. Accurate attendance · Fast payroll · Easy management.', 'name': 'English'},
}


MONTHS_EN = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December']


def fmt_date(iso, lang):
    """YYYY-MM-DD → 30/10/2026 (vi) | 30 October 2026 (en), lấy từ dateModified của bài."""
    y, m, d = (int(x) for x in iso.split('-'))
    return f'{d:02d}/{m:02d}/{y}' if lang == 'vi' else f'{d} {MONTHS_EN[m - 1]} {y}'


def page_url(t, lang):
    return f"{SITE}/{t['slug']}/" if lang == 'vi' else f"{SITE}/en/{EN[t['slug']]['slug']}/"


def page_path(t, lang):
    return os.path.join(LANDING, t['slug'], 'index.html') if lang == 'vi' else os.path.join(LANDING, 'en', EN[t['slug']]['slug'], 'index.html')


IMAGES = {
    'cham-cong-bang-gps': 'dt-cham-cong.webp',
    'cham-cong-ca-dem-ca-gay-ca-linh-hoat': 'man-xep-ca.webp',
    'chuyen-du-lieu-cham-cong-tu-excel': 'man-tong-quan.webp',
    'tinh-luong-bhxh-thue-tncn': 'dt-phieu-luong.webp',
    'quan-ly-nghi-phep-va-duyet-don': 'man-nghi-phep.webp',
    'kpi-tuy-bien-tinh-luong': 'man-kpi.webp',
    'luong-theo-san-pham': 'man-san-luong.webp',
    'quy-trinh-duyet-tu-tao': 'man-quy-trinh.webp',
    'ket-noi-may-cham-cong': 'man-may-cham-cong.webp',
}


def img(t):
    return SITE + '/assets/' + IMAGES.get(t['slug'], 'man-tong-quan.webp')


IMG_TAG = re.compile(r'\{\{img:([^|}]+)\|([^|}]+)\|([^}]+)\}\}')


def image_size(path):
    """Kích thước ảnh WebP đọc thẳng từ đầu file (VP8X / VP8 / VP8L) để CI không cần cài Pillow."""
    d = open(path, 'rb').read(40)
    if d[:4] != b'RIFF' or d[8:12] != b'WEBP':
        raise SystemExit(f'{path}: không phải WebP')
    kind = d[12:16]
    if kind == b'VP8X':
        return 1 + int.from_bytes(d[24:27], 'little'), 1 + int.from_bytes(d[27:30], 'little')
    if kind == b'VP8 ':
        return int.from_bytes(d[26:28], 'little') & 0x3FFF, int.from_bytes(d[28:30], 'little') & 0x3FFF
    if kind == b'VP8L':
        b = int.from_bytes(d[21:25], 'little')
        return 1 + (b & 0x3FFF), 1 + ((b >> 14) & 0x3FFF)
    raise SystemExit(f'{path}: kiểu WebP lạ {kind!r}')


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
    w, h = image_size(path)
    q = lambda s: html.escape(s, quote=True)
    return (f'<figure><img loading="lazy" src="{q(src)}" width="{w}" height="{h}" alt="{q(alt)}">'
            f'<figcaption>{html.escape(cap)}</figcaption></figure>')


def landing_style():
    m = re.search(r'<style>(.*?)</style>', open(os.path.join(LANDING, 'index.html'), encoding='utf-8').read(), re.S)
    return m.group(1)


def nav(lang):
    s = STR[lang]
    return ''.join(f'<a href="{s["nav_prefix"]}{n[0]}">{n[s["nav_i"]]}</a>' for n in chrome.NAV) + f'<a href="{s["help"]}">{s["help_label"]}</a>'


def lang_menu(t, cur):
    items = ''.join(
        f'<a href="{page_url(t, c).replace(SITE, "")}" hreflang="{c}" lang="{c}" data-lang="{c}"' + (' class="on" aria-current="true"' if c == cur else '') + f'>{STR[c]["name"]}</a>'
        for c in ('vi', 'en'))
    return f'<details class="lang-dd"><summary aria-label="Language">{cur.upper()}</summary><div class="lang-menu">{items}</div></details>'


FAQ_RE = re.compile(r'<details><summary>(.*?)</summary>\s*<p>(.*?)</p></details>', re.S)


def plain(x):
    return re.sub(r'\s+', ' ', html.unescape(re.sub(r'<[^>]+>', '', x))).strip()


def faq_items(t, lang):
    src = os.path.join(SRC_DIR if lang == 'vi' else SRC_DIR_EN, t['slug'] + '.html')
    return [{'@type': 'Question', 'name': plain(q), 'acceptedAnswer': {'@type': 'Answer', 'text': plain(a)}}
            for q, a in FAQ_RE.findall(open(src, encoding='utf-8').read())]


def jsonld(t, lang):
    s = STR[lang]
    meta = t if lang == 'vi' else {**t, **EN[t['slug']]}
    url = page_url(t, lang)
    crumb = meta['h1'].split(':')[0]
    data = {'@context': 'https://schema.org', '@graph': [
        {'@type': 'Article', 'headline': meta['h1'], 'description': meta['description'], 'inLanguage': s['lang'], 'mainEntityOfPage': url,
         'datePublished': t['published'], 'dateModified': t['modified'],
         'author': {'@type': 'Organization', 'name': 'BossKin', 'url': SITE + '/'},
         'publisher': {'@type': 'Organization', 'name': 'BossKin', 'logo': {'@type': 'ImageObject', 'url': SITE + '/assets/logo-192.png'}},
         'image': img(t)},
        {'@type': 'BreadcrumbList', 'itemListElement': [
            {'@type': 'ListItem', 'position': 1, 'name': 'BossKin', 'item': SITE + s['home']},
            {'@type': 'ListItem', 'position': 2, 'name': crumb, 'item': url}]},
    ]}
    faq = faq_items(t, lang)
    if faq:
        data['@graph'].append({'@type': 'FAQPage', 'inLanguage': s['lang'], 'mainEntity': faq})
    return json.dumps(data, ensure_ascii=False, indent=1).replace('</', '<\\/')


def build(t, lang='vi'):
    s = STR[lang]
    meta = t if lang == 'vi' else {**t, **EN[t['slug']]}
    url = page_url(t, lang)
    src = os.path.join(SRC_DIR if lang == 'vi' else SRC_DIR_EN, t['slug'] + '.html')
    body = IMG_TAG.sub(figure, open(src, encoding='utf-8').read().rstrip('\n'))
    q = lambda x: html.escape(x, quote=True)
    return f'''<!doctype html>
<html lang="{s['lang']}">
<head>
<meta charset="utf-8">
{chrome.THEME_SCRIPT}
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{html.escape(meta['title'])}</title>
<meta name="description" content="{q(meta['description'])}">
<meta property="og:title" content="{q(meta['title'])}">
<meta property="og:description" content="{q(meta['description'])}">
<meta property="og:image" content="{img(t)}">
<meta property="og:url" content="{url}">
<meta property="og:type" content="article">
<meta property="og:locale" content="{s['locale']}">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="{q(meta['title'])}">
<meta name="twitter:description" content="{q(meta['description'])}">
<meta name="twitter:image" content="{img(t)}">
<link rel="canonical" href="{url}">
<link rel="alternate" hreflang="vi" href="{page_url(t, 'vi')}">
<link rel="alternate" hreflang="en" href="{page_url(t, 'en')}">
<link rel="alternate" hreflang="x-default" href="{page_url(t, 'vi')}">
<script type="application/ld+json">
{jsonld(t, lang)}
</script>
<link rel="icon" href="/assets/logo-192.png">
<link rel="preload" as="font" type="font/woff2" href="/assets/fonts/be-vietnam-pro-400-vietnamese.woff2" crossorigin>
<link rel="preload" as="font" type="font/woff2" href="/assets/fonts/be-vietnam-pro-400-latin.woff2" crossorigin>
<link rel="stylesheet" href="/assets/fonts/fonts.css">
<style>{landing_style()}{EXTRA_CSS}</style>
<script src="https://analytics.ahrefs.com/analytics.js" data-key="QNEP5chvTHqfkFsUTFD1Fg" async></script>
</head>
<body>
<header class="top">
  <div class="wrap">
    <a class="brand" href="{s['home']}"><img src="/assets/logo-80.png" width="38" height="38" alt="BossKin">BossKin</a>
    <nav class="links">{nav(lang)}</nav>
    <div class="actions">{chrome.theme_button(lang)}{lang_menu(t, lang)}<a class="btn btn-primary" href="{s['nav_prefix']}lien-he">{s['try']}</a></div>
  </div>
</header>
<main>
<article class="article">
  <p class="crumbs"><a href="{s['home']}">BossKin</a> › {html.escape(meta['h1'].split(':')[0])}</p>
  <h1>{html.escape(meta['h1'])}</h1>
  <p class="updated">{s['updated']}: <time datetime="{t['modified']}">{fmt_date(t['modified'], lang)}</time></p>
{body}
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
    for t in TOPICS:
        for lang in ('vi', 'en'):
            out = page_path(t, lang)
            res = build(t, lang)
            if '--check' in sys.argv:
                cur = open(out, encoding='utf-8').read() if os.path.isfile(out) else ''
                if cur != res:
                    bad.append(os.path.relpath(out, ROOT))
            else:
                os.makedirs(os.path.dirname(out), exist_ok=True)
                open(out, 'w', encoding='utf-8', newline='\n').write(res)
                print('đã dựng', os.path.relpath(out, ROOT))
    if bad:
        sys.exit('✘ cũ so với nguồn tools/landing/topics / topics-en — chạy python3 tools/landing/build_topics.py: ' + ', '.join(bad))
    if '--check' in sys.argv:
        print('✔ trang chuyên đề (vi + en) khớp nguồn')


if __name__ == '__main__':
    main()
