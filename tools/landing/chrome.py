"""Phần khung dùng chung của trang giới thiệu (landing/hrm/index.html, /en/) và trang trợ giúp (help/): MỘT danh sách mục menu.
Sửa menu ở đây → `python3 tools/landing/build_i18n.py` (ghi lại menu trong landing/hrm/index.html + dựng /en/) và
`python3 help/tools/build_help.py` (menu đầu trang + menu trượt của trợ giúp). CI `build_i18n.py --check` báo nếu index.html lệch."""

# (neo trên trang giới thiệu, nhãn tiếng Việt, nhãn tiếng Anh); mục cuối "Trợ giúp" trỏ sang /help/
NAV = [
    ('cai-dat', 'Cài đặt', 'Install'),
    ('video', 'Video', 'Video'),
    ('tinh-nang', 'Tính năng', 'Features'),
    ('vai-tro', 'Cho ai', "Who it's for"),
    ('bang-gia', 'Bảng giá', 'Pricing'),
    ('bai-viet', 'Bài viết', 'Articles'),
    ('hoi-dap', 'Hỏi đáp', 'FAQ'),
]
HELP = ('Trợ giúp', 'Help')


def landing_nav():
    """<nav class="links"> của landing/hrm/index.html (bản tiếng Việt, nguồn)."""
    return ''.join(f'<a href="#{a}">{vi}</a>' for a, vi, _ in NAV) + f'<a href="help/">{HELP[0]}</a>'


def help_nav(lang, up='../'):
    """Liên kết đầu trang trợ giúp: mục trang giới thiệu (neo ở `up`) + "Trợ giúp" (trang hiện tại)."""
    i = 1 if lang == 'vi' else 2
    return (''.join(f'<a href="{up}#{n[0]}">{n[i]}</a>' for n in NAV)
            + f'<a class="on" href="index.html">{HELP[0 if lang == "vi" else 1]}</a>')


def help_side(lang, up='../'):
    i = 1 if lang == 'vi' else 2
    return (f'<a href="{up}">{"Trang chủ" if lang == "vi" else "Home"}</a>'
            + ''.join(f'<a href="{up}#{n[0]}">{n[i]}</a>' for n in NAV))


# Ngôn ngữ: mã, tên hiển thị (tên gốc của ngôn ngữ). ROOT_LANG nằm ở gốc (/ và /help/), các ngôn ngữ khác ở /<mã>/ và /help/<mã>/.
# Thêm ngôn ngữ mới: thêm một dòng ở đây + landing/hrm/i18n/<mã>.json + help/src-<mã>/ (xem landing/hrm/README.md).
LANGS = [('vi', 'Tiếng Việt'), ('en', 'English')]
ROOT_LANG = 'vi'


def lang_dropdown(cur, tail=''):
    """Danh sách chọn ngôn ngữ (thẻ <details>, không cần JS) trỏ tới cùng trang ở mọi ngôn ngữ.
    `cur` = ngôn ngữ của trang đang dựng, `tail` = tên file sau thư mục ngôn ngữ ('' cho trang chủ, 'bang-luong.html' cho trợ giúp)."""
    up = '' if cur == ROOT_LANG else '../'
    items = []
    for code, name in LANGS:
        href = up + ('' if code == ROOT_LANG else code + '/') + tail or './'
        on = ' class="on" aria-current="true"' if code == cur else ''
        items.append(f'<a href="{href}" hreflang="{code}" lang="{code}" data-lang="{code}"{on}>{name}</a>')
    return (f'<details class="lang-dd"><summary aria-label="Language">{cur.upper()}</summary>'
            f'<div class="lang-menu">{"".join(items)}</div></details>')


# Nút đổi giao diện sáng / tối (landing, bài chuyên đề, trợ giúp). Lưu lựa chọn ở localStorage `bk_theme`; chưa chọn thì theo hệ điều hành.
THEME_LABEL = {'vi': 'Đổi giao diện sáng / tối', 'en': 'Switch light / dark theme'}
THEME_ICONS = ('<svg class="i-moon" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M21 12.8A9 9 0 1 1 11.2 3a7 7 0 0 0 9.8 9.8z"/></svg>'
               '<svg class="i-sun" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/></svg>')


def theme_button(lang):
    t = THEME_LABEL.get(lang, THEME_LABEL['en'])
    return f'<button class="theme-btn" type="button" aria-label="{t}" title="{t}">{THEME_ICONS}</button>'


# Đặt trong <head> (chạy trước khi vẽ để không nháy sáng / tối); bắt sự kiện bấm bằng uỷ quyền nên không phụ thuộc vị trí nút.
THEME_SCRIPT = ("<script>(function(){var d=document.documentElement,t=null;try{t=localStorage.getItem('bk_theme')}catch(e){}"
                "if(t==='light'||t==='dark')d.setAttribute('data-theme',t);"
                "document.addEventListener('click',function(e){var b=e.target.closest&&e.target.closest('.theme-btn');if(!b)return;"
                "var c=d.getAttribute('data-theme')||(matchMedia('(prefers-color-scheme: dark)').matches?'dark':'light'),n=c==='dark'?'light':'dark';"
                "d.setAttribute('data-theme',n);try{localStorage.setItem('bk_theme',n)}catch(e){}});})();</script>")

# CSS của nút (dùng chung landing + bài chuyên đề; trợ giúp có bản rút gọn ở help.css)
THEME_CSS = """
  .theme-btn { width: 42px; height: 42px; margin-right: 8px; border-radius: 999px; border: 1px solid rgba(255,255,255,.28); background: transparent; color: #fff; cursor: pointer; display: inline-grid; place-items: center; padding: 0; }
  .theme-btn:hover { background: rgba(255,255,255,.1); }
  .theme-btn .i-sun { display: none; }
  :root[data-theme="dark"] .theme-btn .i-sun { display: block; } :root[data-theme="dark"] .theme-btn .i-moon { display: none; }
  @media (prefers-color-scheme: dark) { :root:not([data-theme]) .theme-btn .i-sun { display: block; } :root:not([data-theme]) .theme-btn .i-moon { display: none; } }
  @media (max-width: 440px) { .theme-btn { width: 38px; height: 38px; margin-right: 4px; } }
"""
