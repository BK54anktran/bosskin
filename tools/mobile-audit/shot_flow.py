#!/usr/bin/env python3
"""Chụp một luồng màn hình Flutter web (cổng 3000, bản dựng web release hoặc debug) bằng Playwright.

Dùng:  python3 tools/mobile-audit/shot_flow.py EMAIL MẬT_KHẨU [--size 1280x800] [--out /tmp/shots] [--click "Nhãn" ...]
- Đăng nhập, chụp màn đầu (a0), rồi lần lượt bấm từng nhãn --click (khớp NGUYÊN nhãn trợ năng) và chụp a1, a2, …
- Flutter web vẽ bằng canvas: phải bật lớp trợ năng (flt-semantics-placeholder) thì mới tìm được nút / ô nhập theo nhãn.
- Tải font / canvaskit qua đường dẫn không có phiên bản (route bên dưới) vì máy cloud không ra được gstatic.
"""
import argparse, asyncio, os, re
from playwright.async_api import async_playwright


async def click_label(page, text):
    return await page.evaluate(
        """t=>{const e=Array.from(document.querySelectorAll('flt-semantics')).find(
            e=>(e.getAttribute('aria-label')||e.textContent||'').trim()===t);
            if(!e) return false; e.click(); return true}""", text)


async def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('email'); ap.add_argument('password')
    ap.add_argument('--url', default='http://127.0.0.1:3000/')
    ap.add_argument('--size', default='1280x800')
    ap.add_argument('--out', default='/tmp/shots')
    ap.add_argument('--click', action='append', default=[])
    a = ap.parse_args()
    w, h = map(int, a.size.split('x'))
    os.makedirs(a.out, exist_ok=True)
    async with async_playwright() as p:
        b = await p.chromium.launch(executable_path='/opt/pw-browsers/chromium', args=['--no-sandbox'])
        ctx = await b.new_context(viewport={'width': w, 'height': h}, locale='vi-VN')
        await ctx.route(re.compile(r'/v\d+/(assets|canvaskit|icons|fonts)/'),
                        lambda r: r.continue_(url=re.sub(r'/v\d+/', '/', r.request.url)))
        page = await ctx.new_page()
        await page.goto(a.url, wait_until='load')
        await page.wait_for_selector('flt-glass-pane, flutter-view', state='attached', timeout=90000)
        await page.wait_for_timeout(3000)
        await page.evaluate("()=>{const p=document.querySelector('flt-semantics-placeholder');if(p)p.click()}")
        await page.wait_for_timeout(1500)
        await page.fill('input[aria-label="Email"]', a.email)
        await page.fill('input[type=password]', a.password)
        await page.keyboard.press('Enter')
        await page.wait_for_timeout(5000)
        await page.screenshot(path=f'{a.out}/a0.png')
        for i, label in enumerate(a.click, 1):
            ok = await click_label(page, label)
            print(i, label, 'ok' if ok else 'KHÔNG THẤY NHÃN')
            await page.wait_for_timeout(2000)
            await page.screenshot(path=f'{a.out}/a{i}.png')
        await b.close()

asyncio.run(main())
