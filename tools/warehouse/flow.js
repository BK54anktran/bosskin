const { chromium } = require('playwright');
// Bản của app Kho: cổng 3100 (BASE=…), tài khoản admin@whdemo.local (xem tools/warehouse/README.md). Cách dùng giống tools/mobile-audit/flow.js.
// Chụp một luồng màn hình trên app đang chạy ở :3000 (run.sh up). Dùng:
//   NODE_PATH=$(npm root -g) SIZE=390x844 OUT=/tmp/shots node tools/mobile-audit/flow.js goto:/payroll "Bậc lương" "Thêm bậc lương" shot:a
// Bước: `goto:/đường-dẫn` (điều hướng trong app, KHÔNG tải lại trang vì tải lại hay mất phiên), `Nhãn` (bấm theo nhãn trợ năng),
//   `fill:Nhãn ô=giá trị`, `wait:ms`, `scroll:px` (cuộn nội dung xuống), `hscroll:px` (cuộn bảng sang phải), `click:x,y` (bấm theo toạ độ khi mục không có nhãn trợ năng), `labels` (in các nhãn đang có), `sizes` (in [nhãn, rộng, cao] của mọi nút đang hiện), `shot:tên` (chụp $OUT/tên.png).
// Biến: SIZE (mặc định 1280x800; điện thoại 390x844), OUT, USER_EMAIL, USER_PW.
//   Camera giả (chấm công khuôn mặt): CHROME_ARGS="--use-fake-device-for-media-stream --use-fake-ui-for-media-stream --use-file-for-fake-video-capture=/đường/dẫn/mặt.y4m" PERMS=camera
const OUT = process.env.OUT || '/tmp/shots';
require('fs').mkdirSync(OUT, { recursive: true });
const [VW, VH] = (process.env.SIZE || '1280x800').split('x').map(Number);
const EMAIL = process.env.USER_EMAIL || 'admin@whdemo.local', PW = process.env.USER_PW || 'WhDemo2026x';
const labels = (page) => page.evaluate(() => Array.from(document.querySelectorAll('flt-semantics')).map(e => (e.getAttribute('aria-label') || e.textContent || '').trim()).filter(x => x && x.length < 60));
(async () => {
  const b = await chromium.launch({ executablePath: '/opt/pw-browsers/chromium', args: ['--no-sandbox', ...(process.env.CHROME_ARGS || '').split(' ').filter(Boolean)] });
  const ctx = await b.newContext({ viewport: { width: VW, height: VH }, locale: 'vi-VN', permissions: (process.env.PERMS || '').split(',').filter(Boolean) });
  await ctx.route(/\/v\d+\/(assets|canvaskit|icons|fonts)\//, r => r.continue({ url: r.request().url().replace(/\/v\d+\//, '/') }));
  ctx.on('page', p => p.waitForTimeout(2500).then(async () => { console.log('thẻ mới:', p.url().replace(/\?.*$/, '?…')); await p.screenshot({ path: `${OUT}/the-moi.png` }); }).catch(() => {}));
  const page = await ctx.newPage();
  if (process.env.LOG_CONSOLE) page.on('console', m => console.log('console:', m.text().slice(0, 300)));
  await page.goto((process.env.BASE || 'http://127.0.0.1:3100') + '/', { waitUntil: 'load' });
  await page.waitForSelector('flt-glass-pane, flutter-view', { state: 'attached', timeout: 90000 });
  await page.waitForTimeout(3000);
  await page.evaluate(() => { const p = document.querySelector('flt-semantics-placeholder'); if (p) p.click(); });
  await page.waitForTimeout(1500);
  // Đăng nhập: Flutter web chỉ nhận chữ khi ô đã được focus bằng chuột và gõ bằng bàn phím thật; page.fill() ngay sau khi tải
  // thường làm ô mật khẩu trống (màn đăng nhập hiện lại). Nên: bật trợ năng, chờ ổn định, bấm ô, gõ từng phím, kiểm tra, thử lại.
  const typeInto = async (sel, text) => {
    await page.click(sel); await page.keyboard.press('Control+A'); await page.keyboard.press('Backspace');
    await page.keyboard.type(text, { delay: 25 });
  };
  for (let t = 0; t < 4; t++) {
    await page.waitForSelector('input[type=password]', { timeout: 30000 });
    await typeInto('input[aria-label="Email"]', EMAIL);
    await typeInto('input[type=password]', PW);
    await page.waitForTimeout(500);
    await page.keyboard.press('Enter'); await page.waitForTimeout(8000);
    if (!(await labels(page)).includes('Chào mừng trở lại! Vui lòng đăng nhập.')) break;
    console.log('đăng nhập lại', t + 1);
  }
  for (const step of process.argv.slice(2)) {
    if (step.startsWith('shot:')) { await page.screenshot({ path: `${OUT}/${step.slice(5)}.png` }); console.log('shot', step.slice(5)); }
    else if (step === 'sizes') console.log('sizes', JSON.stringify(await page.evaluate(() => Array.from(document.querySelectorAll('flt-semantics[role=button]')).map(e => { const r = e.getBoundingClientRect(); return [(e.getAttribute('aria-label') || e.textContent || '').trim().slice(0, 24), Math.round(r.width), Math.round(r.height)]; }).filter(x => x[1] > 0 && x[2] > 0))));
    else if (step === 'labels') console.log(JSON.stringify(await labels(page)));
    else if (step.startsWith('fill:')) { const [l, v] = step.slice(5).split('=');
      const ok = await page.evaluate(([l]) => { const e = Array.from(document.querySelectorAll('input,textarea')).find(i => (i.getAttribute('aria-label') || '').trim() === l); if (!e) return false; e.focus(); return true; }, [l]);
      if (ok) { await page.keyboard.press('Control+A'); await page.keyboard.type(v, { delay: 25 }); } console.log('fill', l, ok); await page.waitForTimeout(500); }
    else if (step.startsWith('goto:')) { await page.evaluate(p => { history.pushState(null, '', p); window.dispatchEvent(new PopStateEvent('popstate', { state: null })); }, step.slice(5)); await page.waitForTimeout(4000); }
    else if (step.startsWith('wait:')) await page.waitForTimeout(+step.slice(5));
    else if (step.startsWith('click:')) { const [x, y] = step.slice(6).split(',').map(Number); await page.mouse.click(x, y); await page.waitForTimeout(1200); }
    else if (step.startsWith('drag:')) { const [x1, y1, x2, y2] = step.slice(5).split(',').map(Number); await page.mouse.move(x1, y1); await page.mouse.down(); await page.mouse.move(x2, y2, { steps: 8 }); await page.mouse.up(); await page.waitForTimeout(800); }
    else if (step.startsWith('hscroll:')) { await page.mouse.move(VW / 2, VH / 2 + 100); await page.mouse.wheel(+step.slice(8), 0); await page.waitForTimeout(1000); }
    else if (step.startsWith('scroll:')) { await page.mouse.move(VW / 2 + 100, VH / 2); await page.mouse.wheel(0, +step.slice(7)); await page.waitForTimeout(1000); }
    else { const ok = await page.evaluate(t => { const e = Array.from(document.querySelectorAll('flt-semantics')).find(e => (e.getAttribute('aria-label') || e.textContent || '').trim() === t); if (!e) return false; e.click(); return true; }, step);
      console.log('click', step, ok); await page.waitForTimeout(2000); }
  }
  await b.close();
})();
