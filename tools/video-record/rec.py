"""Bộ quay video có phụ đề, khoanh đỏ, mũi tên, con trỏ giả trên app Flutter web (:3000)."""
import asyncio, json, os, subprocess, glob, shutil
from playwright.async_api import async_playwright

WEB = 'http://127.0.0.1:3000'; W, H = 1280, 800
EMAIL, PW = 'admin@anphat.local', 'AnPhat2026demo'

OVERLAY_JS = r"""
(() => {
  if (window.__ov) return; window.__ov = true;
  const css = document.createElement('style'); css.textContent = `
  #ov-root{position:fixed;inset:0;pointer-events:none;z-index:2147483647;font-family:Roboto,Arial,sans-serif}
  .ov-cap{position:absolute;left:50%;bottom:34px;transform:translateX(-50%);max-width:1080px;background:rgba(15,23,42,.88);color:#fff;
    font-size:25px;line-height:1.35;padding:12px 26px;border-radius:12px;text-align:center;box-shadow:0 4px 18px rgba(0,0,0,.35);transition:opacity .25s}
  .ov-ring{position:absolute;border:4px solid #ef4444;border-radius:12px;box-shadow:0 0 0 3px rgba(239,68,68,.25),0 0 18px rgba(239,68,68,.55);animation:ovp 1s ease-in-out infinite}
  @keyframes ovp{50%{box-shadow:0 0 0 7px rgba(239,68,68,.18),0 0 26px rgba(239,68,68,.75)}}
  .ov-arrow{position:absolute;width:64px;height:64px;animation:ovb .7s ease-in-out infinite alternate}
  @keyframes ovb{to{transform:translate(var(--dx),var(--dy))}}
  .ov-cur{position:absolute;width:26px;height:26px;border-radius:50%;background:rgba(250,204,21,.85);border:3px solid #fff;box-shadow:0 0 8px rgba(0,0,0,.5);
    transition:left .55s ease,top .55s ease;left:640px;top:400px;margin:-13px 0 0 -13px}
  .ov-cur.click{animation:ovc .35s}
  @keyframes ovc{50%{transform:scale(1.8);background:rgba(239,68,68,.8)}}
  .ov-card{position:absolute;inset:0;background:linear-gradient(135deg,#1e3a8a,#2563eb);color:#fff;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;padding:40px}
  .ov-card h1{font-size:52px;margin:0 0 16px}.ov-card p{font-size:28px;margin:0;opacity:.9;white-space:pre-line;line-height:1.5}
  `; document.head.appendChild(css);
  const root = document.createElement('div'); root.id = 'ov-root'; document.body.appendChild(root);
  const cur = document.createElement('div'); cur.className = 'ov-cur'; root.appendChild(cur);
  window.ov = {
    cap(t,top){ let c = root.querySelector('.ov-cap'); if(!t){ if(c) c.remove(); return; }
      if(!c){ c = document.createElement('div'); c.className='ov-cap'; root.appendChild(c); } c.textContent = t; c.style.bottom = top ? 'auto' : '34px'; c.style.top = top ? '70px' : 'auto'; },
    ring(x,y,w,h,pad=6){ const d=document.createElement('div'); d.className='ov-ring'; d.style.cssText=`left:${x-pad}px;top:${y-pad}px;width:${w+2*pad}px;height:${h+2*pad}px`; root.appendChild(d); },
    arrow(x,y,dir){ // mũi tên chỉ vào điểm (x,y); dir: 'down' (mũi tên ở trên chỉ xuống), 'up', 'left', 'right'
      const rot = {down:0,left:90,up:180,right:270}[dir]||0; const off={down:[-32,-70,0,12],up:[-32,6,0,-12],left:[6,-32,-12,0],right:[-70,-32,12,0]}[dir]||[0,0,0,0];
      const d=document.createElement('div'); d.className='ov-arrow'; d.style.left=(x+off[0])+'px'; d.style.top=(y+off[1])+'px'; d.style.setProperty('--dx',off[2]+'px'); d.style.setProperty('--dy',(dir=='down'?12:dir=='up'?-12:0)+'px');
      d.innerHTML=`<svg viewBox="0 0 64 64" width="64" height="64" style="transform:rotate(${rot}deg)"><path d="M32 60 L12 30 H26 V4 H38 V30 H52 Z" fill="#ef4444" stroke="#fff" stroke-width="3" stroke-linejoin="round"/></svg>`;
      root.appendChild(d); },
    clear(){ root.querySelectorAll('.ov-ring,.ov-arrow').forEach(e=>e.remove()); },
    move(x,y){ cur.style.left=x+'px'; cur.style.top=y+'px'; },
    click(){ cur.classList.remove('click'); void cur.offsetWidth; cur.classList.add('click'); },
    card(t,s){ let c=root.querySelector('.ov-card'); if(!t){ if(c) c.remove(); return; }
      if(!c){ c=document.createElement('div'); c.className='ov-card'; root.appendChild(c);} c.innerHTML='<h1></h1><p></p>'; c.children[0].textContent=t; c.children[1].textContent=s||''; },
  };
})();
"""

FIND_JS = r"""
(t0) => { const t = t0.replace(/\s*\n\s*/g,' | '); const els = Array.from(document.querySelectorAll('flt-semantics,input,textarea'));
  const m = els.map(e => ({e, l:(e.getAttribute('aria-label')||e.textContent||'').trim().replace(/\s*\n\s*/g,' | '), r:e.getBoundingClientRect()}))
    .filter(o => o.l && o.r.width>2 && o.r.height>2 && o.r.right>0 && o.r.bottom>0 && o.r.left<1280 && o.r.top<800);
  const exact = m.filter(o => o.l===t || o.l.split(' | ')[0]===t); const part = m.filter(o => o.l.includes(t)).sort((a,b) => a.r.width*a.r.height - b.r.width*b.r.height);
  const pick = (window.__last ? (exact[exact.length-1]||part[part.length-1]) : (exact[0]||part[0])); if(!pick) return null; const r=pick.r; return {x:r.left,y:r.top,w:r.width,h:r.height}; }
"""

import re
ROUTE_RE = re.compile(r'/v\d+/(assets|canvaskit|icons|fonts)/')
async def route_fix(route):
    await route.continue_(url=re.sub(r'/v\d+/', '/', route.request.url))

class Rec:
    def __init__(self, name, email=None, pw=None):
        self.email = email or EMAIL; self.pw = pw or PW; self.name = name; self.dir = f'/tmp/vid_{name}'; shutil.rmtree(self.dir, ignore_errors=True); os.makedirs(self.dir)
    async def start(self, p, start_path='/dashboard'):
        self.b = await p.chromium.launch(executable_path='/opt/pw-browsers/chromium', args=['--no-sandbox', '--hide-scrollbars'])
        # đăng nhập ở phiên không quay, rồi dùng lại trạng thái đăng nhập cho phiên quay
        c1 = await self.b.new_context(viewport={'width': W, 'height': H}, locale='vi-VN')
        await c1.route(ROUTE_RE, route_fix)
        pg = await c1.new_page(); await pg.goto(WEB + '/', wait_until='load')
        await pg.wait_for_selector('flt-glass-pane, flutter-view', state='attached', timeout=90000); await pg.wait_for_timeout(3000)
        await pg.evaluate("() => { const p = document.querySelector('flt-semantics-placeholder'); if (p) p.click(); }"); await pg.wait_for_timeout(1500)
        for _ in range(4):
            await pg.wait_for_selector('input[type=password]', timeout=30000)
            for sel, txt in (('input[aria-label="Email"]', self.email), ('input[type=password]', self.pw)):
                await pg.click(sel); await pg.keyboard.press('Control+A'); await pg.keyboard.press('Backspace'); await pg.keyboard.type(txt, delay=20)
            await pg.keyboard.press('Enter'); await pg.wait_for_timeout(7000)
            if not await pg.query_selector('input[type=password]'): break
        self.state = await c1.storage_state(); await c1.close()
        self.ctx = await self.b.new_context(viewport={'width': W, 'height': H}, locale='vi-VN', storage_state=self.state,
                                            record_video_dir=self.dir, record_video_size={'width': W, 'height': H})
        await self.ctx.route(ROUTE_RE, route_fix)
        self.page = await self.ctx.new_page()
        await self.page.goto(WEB + start_path, wait_until='load')
        await self.page.wait_for_selector('flt-glass-pane, flutter-view', state='attached', timeout=90000); await self.page.wait_for_timeout(2500)
        await self.page.evaluate("() => { const p = document.querySelector('flt-semantics-placeholder'); if (p) p.click(); }"); await self.page.wait_for_timeout(1500)
        await self.page.evaluate(OVERLAY_JS)
        self.frames = []; self.cdp = await self.ctx.new_cdp_session(self.page)
        async def on_frame(ev):
            import base64
            i = len(self.frames); fn = f'{self.dir}/f{i:06d}.jpg'
            open(fn, 'wb').write(base64.b64decode(ev['data'])); self.frames.append((ev['metadata']['timestamp'], fn))
            try: await self.cdp.send('Page.screencastFrameAck', {'sessionId': ev['sessionId']})
            except Exception: pass
        self.cdp.on('Page.screencastFrame', lambda ev: asyncio.ensure_future(on_frame(ev)))
        await self.cdp.send('Page.startScreencast', {'format': 'jpeg', 'quality': 85, 'maxWidth': W, 'maxHeight': H, 'everyNthFrame': 1})
    # ---- thao tác ----
    async def wait(self, s): await self.page.wait_for_timeout(int(s * 1000))
    async def cap(self, t, top=False): await self.page.evaluate('([t,top]) => ov.cap(t,top)', [t, top])
    async def card(self, t, s='', secs=3): await self.page.evaluate('([t,s]) => ov.card(t,s)', [t, s]); await self.wait(secs)
    async def uncard(self): await self.page.evaluate('() => ov.card(null)')
    async def clear(self): await self.page.evaluate('() => ov.clear()')
    async def box(self, label):
        for _ in range(8):
            r = await self.page.evaluate(FIND_JS, label)
            if r: return r
            await self.wait(0.4)
        return None
    async def ring(self, label=None, rect=None, arrow=None, pad=6):
        r = rect or await self.box(label)
        if not r: print('  !! không thấy', label); return None
        x, y, w, h = r['x'], r['y'], r['w'], r['h']
        if not rect and h > 70: h = 52   # nhóm đang mở: chỉ khoanh dòng tiêu đề
        await self.page.evaluate('([x,y,w,h,p]) => ov.ring(x,y,w,h,p)', [x, y, w, h, pad])
        if arrow:
            ax, ay = {'down': (x + w / 2, y - pad - 4), 'up': (x + w / 2, y + h + pad + 4), 'left': (x + w + pad + 4, y + h / 2), 'right': (x - pad - 4, y + h / 2)}[arrow]
            await self.page.evaluate('([x,y,d]) => ov.arrow(x,y,d)', [ax, ay, arrow])
        return r
    async def goto(self, path, wait=2.5):
        await self.page.evaluate("p => { history.pushState(null,'',p); window.dispatchEvent(new PopStateEvent('popstate',{state:null})); }", path)
        await self.wait(wait); await self.page.evaluate(OVERLAY_JS)
    async def click_xy(self, x, y, wait=1.2):
        await self.page.evaluate('([x,y]) => ov.move(x,y)', [x, y]); await self.wait(0.7)
        await self.page.evaluate('() => ov.click()'); await self.page.mouse.click(x, y); await self.wait(wait)
    async def click(self, label, wait=1.5, silent=False):
        r = await self.box(label) if not silent else await self.page.evaluate(FIND_JS, label)
        if not r:
            if not silent: print('  !! không bấm được', label)
            return False
        cy = r['y'] + (24 if r['h'] > 70 else r['h'] / 2)   # nhóm đang mở: bấm vào dòng tiêu đề
        await self.click_xy(r['x'] + r['w'] / 2, cy, wait); return True
    async def type(self, text, delay=60):
        await self.page.keyboard.type(text, delay=delay); await self.wait(0.5)
    async def scroll(self, dy, x=700, y=450, wait=1.0):
        await self.page.mouse.move(x, y); await self.page.mouse.wheel(0, dy); await self.wait(wait)
    async def show(self, text, label=None, rect=None, arrow='down', secs=3.5, pad=6, top=None):
        """Phụ đề + khoanh đỏ (và mũi tên) rồi giữ secs giây."""
        await self.clear()
        r = rect or (await self.box(label) if label else None)
        await self.cap(text, top=(top if top is not None else bool(r and r['y'] + min(r['h'], 52) > 540)))
        if label or rect: await self.ring(label, rect, arrow, pad)
        await self.wait(secs); await self.clear()
    async def finish(self, out):
        await self.cap(None); await self.wait(0.5)
        await self.cdp.send('Page.stopScreencast'); await self.ctx.close(); await self.b.close()
        fr = self.frames; lst = f'{self.dir}/list.txt'
        with open(lst, 'w') as f:
            for i, (t, fn) in enumerate(fr):
                d = (fr[i + 1][0] - t) if i + 1 < len(fr) else 0.5
                f.write(f"file '{fn}'\nduration {max(d, 0.01):.4f}\n")
            f.write(f"file '{fr[-1][1]}'\n")
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', lst, '-vf', 'fps=25,format=yuv420p', '-c:v', 'libx264', '-crf', '20', '-movflags', '+faststart', out], check=True)
        print('video', out, os.path.getsize(out) // 1024, 'KB', len(fr), 'frames')

SB_TOP = {'Tổng quan': 82, 'Check-in / Check-out': 164, 'Phiếu lương của tôi': 206, 'Thông báo': 248, 'Thông tin cá nhân': 290,
          'Yêu cầu chấm công': 372, 'Nghỉ phép': 414, 'Đổi ca': 456, 'Quy trình': 498, 'Yêu cầu chỉnh sửa': 540,
          'Nhân viên': 622, 'Sơ đồ tổ chức': 664, 'Phòng ban': 706, 'Hợp đồng lao động': 748, 'KPI': 790}
SB_BOT = {'Hợp đồng lao động': 102, 'KPI': 144, 'Tài liệu nhân sự': 186, 'Ca làm': 268, 'Chấm công': 310, 'Máy chấm công': 352,
          'Bảng lương': 434, 'Báo cáo': 476, 'Import / Export': 518, 'Thiết lập nhanh': 600, 'Cài đặt công ty': 642,
          'Mẫu đơn & quy trình': 684, 'Phân quyền': 726, 'Nhật ký thao tác': 768}

async def nav(r, name, caption, secs=2.2):
    """Chỉ vào mục menu bên trái (khoanh đỏ + mũi tên), bấm vào, rồi chờ trang tải."""
    bottom = name in SB_BOT and name not in ('Hợp đồng lao động', 'KPI') or (name in ('Hợp đồng lao động', 'KPI') and False)
    await r.page.mouse.move(100, 500); await r.page.mouse.wheel(0, 3000 if bottom else -3000); await r.wait(0.7)
    y = (SB_BOT if bottom else SB_TOP)[name]
    await r.clear(); await r.cap(caption)
    await r.ring(rect={'x': 8, 'y': y - 19, 'w': 204, 'h': 38}, arrow='left', pad=3)
    await r.wait(secs)
    await r.clear()
    await r.click_xy(110, y, wait=2.8)
    await r.page.evaluate(OVERLAY_JS)

async def fill(r, label, text, wait=0.4, xy=None):
    """Bấm vào ô (theo nhãn; xy = toạ độ dự phòng) rồi gõ chữ."""
    b = await r.box(label)
    if not b and xy: b = {'x': xy[0], 'y': xy[1], 'w': 2, 'h': 2}
    if not b: print('  !! không thấy ô', label); return False
    await r.click_xy(b['x'] + min(b['w'] / 2, 200), b['y'] + b['h'] / 2, wait=0.5)
    await r.page.keyboard.press('Control+A'); await r.page.keyboard.press('Backspace')
    await r.type(text, delay=45); await r.wait(wait); return True

async def pick(r, label, option, wait=1.2):
    """Mở hộp chọn (theo nhãn) rồi bấm một lựa chọn."""
    if not await r.click(label, wait=1.6): return False
    ok = await r.click(option, wait=wait)
    return ok

async def fill_time(r, label, h, m):
    """Ô giờ: mở bảng chọn giờ, chuyển sang nhập chữ rồi nhập giờ / phút."""
    if not await r.click(label, wait=1.2): return False
    await r.click('Chuyển sang chế độ nhập văn bản', wait=0.9)
    await fill(r, 'Giờ', h); await fill(r, 'Phút', m)
    await r.click('OK', wait=1.0); return True

SB_EMP = {'Check-in / Check-out': 122, 'Phiếu lương của tôi': 164, 'Thông báo': 206, 'Thông tin cá nhân': 248,
          'Yêu cầu chấm công': 330, 'Nghỉ phép': 372, 'Đổi ca': 414, 'Quy trình': 456, 'KPI': 538, 'Chấm công': 620}

async def nav_emp(r, name, caption, secs=2.2):
    """Menu của tài khoản nhân viên (ít mục, không cuộn)."""
    y = SB_EMP[name]
    await r.clear(); await r.cap(caption)
    await r.ring(rect={'x': 8, 'y': y - 19, 'w': 204, 'h': 38}, arrow='left', pad=3)
    await r.wait(secs); await r.clear()
    await r.click_xy(110, y, wait=2.8)
    await r.page.evaluate(OVERLAY_JS)

async def pick_date(r, field_label, day_label):
    """Ô ngày: mở lịch, chọn một ngày theo nhãn trợ năng (vd. '30, Thứ Sáu, 30 tháng 10, 2026'), bấm OK."""
    if not await r.click(field_label, wait=1.6): return False
    await r.click(day_label, wait=1.0)
    await r.click('OK', wait=1.2); return True

SB_MGR = {'Duyệt cho nhóm': 498}
async def nav_mgr(r, name, caption, secs=2.2):
    y = SB_MGR[name]
    await r.clear(); await r.cap(caption)
    await r.ring(rect={'x': 8, 'y': y - 19, 'w': 204, 'h': 38}, arrow='left', pad=3)
    await r.wait(secs); await r.clear()
    await r.click_xy(110, y, wait=2.8)
    await r.page.evaluate(OVERLAY_JS)

async def click_last(r, label, wait=1.5):
    """Bấm phần tử cuối cùng khớp nhãn (nút của hộp thoại nằm trên cùng)."""
    await r.page.evaluate('() => { window.__last = true; }')
    try:
        return await r.click(label, wait=wait)
    finally:
        await r.page.evaluate('() => { window.__last = false; }')
