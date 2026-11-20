// Quét nhanh mọi màn (và mọi tab) ở một cỡ màn hình: chụp ảnh + bắt lỗi tràn (RenderFlex overflowed) + đo cao nút.
//   NODE_PATH=$(npm root -g) VW=390 VH=844 OUT=/tmp/scan/m TAG=m ROUTES=/payroll,/employees node tools/mobile-audit/scan.js
// Đăng nhập kiểu flow.js (bấm ô, gõ từng phím). Ghi $OUT/report.json: [{route, tab, overflows[], buttons[[nhãn,rộng,cao]]}].
const { chromium } = require(process.env.NODE_PATH + '/playwright');
const fs = require('fs');
const W = +(process.env.VW || 390), H = +(process.env.VH || 844);
const OUT = process.env.OUT || '/tmp/scan'; fs.mkdirSync(OUT, { recursive: true });
const EMAIL = process.env.USER_EMAIL || 'admin@anphat.local', PW = process.env.USER_PW || 'AnPhat2026demo';
const ROUTES = (process.env.ROUTES || '/dashboard,/employees,/attendance,/attendance-requests,/payroll,/departments,/shifts,/leaves,/company-settings,/profile,/excel,/reports,/audit-logs,/org-chart,/contracts,/documents,/roles,/shift-swaps,/team-approvals,/work-locations,/kpi,/workflows,/holidays,/notifications,/quick-setup,/storage-files').split(',');
const OVER = /overflowed|RenderBox was not laid out|non-zero flex|unbounded/;
const slug = s => s.replace(/[^a-zA-Z0-9]+/g, '-').slice(0, 40);
(async () => {
  const b = await chromium.launch({ executablePath: '/opt/pw-browsers/chromium', args: ['--no-sandbox'] });
  const ctx = await b.newContext({ viewport: { width: W, height: H }, locale: 'vi-VN' });
  await ctx.route(/\/v\d+\/(assets|canvaskit|icons|fonts)\//, r => r.continue({ url: r.request().url().replace(/\/v\d+\//, '/') }));
  const page = await ctx.newPage();
  const logs = []; page.on('console', m => logs.push(m.text())); page.on('pageerror', e => logs.push('PAGEERROR ' + e.message));
  await page.goto('http://127.0.0.1:3000/', { waitUntil: 'load' });
  await page.waitForSelector('flt-glass-pane, flutter-view', { state: 'attached', timeout: 90000 });
  await page.waitForTimeout(3000);
  await page.evaluate(() => { const p = document.querySelector('flt-semantics-placeholder'); if (p) p.click(); });
  await page.waitForTimeout(1500);
  const labels = () => page.evaluate(() => Array.from(document.querySelectorAll('flt-semantics')).map(e => (e.getAttribute('aria-label') || e.textContent || '').trim()).filter(Boolean));
  const typeInto = async (sel, text) => { await page.click(sel); await page.keyboard.press('Control+A'); await page.keyboard.press('Backspace'); await page.keyboard.type(text, { delay: 25 }); };
  for (let t = 0; t < 4; t++) {
    await page.waitForSelector('input[type=password]', { timeout: 30000 });
    await typeInto('input[aria-label="Email"]', EMAIL); await typeInto('input[type=password]', PW);
    await page.keyboard.press('Enter'); await page.waitForTimeout(8000);
    if (!(await labels()).includes('Chào mừng trở lại! Vui lòng đăng nhập.')) break;
  }
  const go = async r => { await page.keyboard.press('Escape'); await page.evaluate(p => { history.pushState(null, '', p); window.dispatchEvent(new PopStateEvent('popstate', { state: null })); }, r); await page.waitForTimeout(3500); };
  const sizes = () => page.evaluate(() => Array.from(document.querySelectorAll('flt-semantics[role=button]')).map(e => { const r = e.getBoundingClientRect(); return [(e.getAttribute('aria-label') || e.textContent || '').trim().slice(0, 20), Math.round(r.width), Math.round(r.height)]; }).filter(x => x[1] > 20 && x[2] > 8 && x[2] < 80));
  const tabs = () => page.evaluate(() => Array.from(document.querySelectorAll('flt-semantics[role=tab]')).map(e => { const r = e.getBoundingClientRect(); return { l: (e.getAttribute('aria-label') || '').trim().split('\n')[0], x: r.x + r.width / 2, y: r.y + r.height / 2 }; }).filter(t => t.y > 40 && t.y < 200));
  const report = [];
  for (const route of ROUTES) {
    await go(route);
    const tt = await tabs();
    const states = [{ i: -1, l: '' }, ...tt.map((t, i) => ({ i, l: t.l }))];
    for (const st of states) {
      if (st.i >= 0) { await go(route); const cur = await tabs(); if (!cur[st.i]) continue; await page.mouse.click(cur[st.i].x, cur[st.i].y); await page.waitForTimeout(2500); }
      const n0 = logs.length;
      await page.waitForTimeout(500);
      const name = `${slug(route)}${st.i >= 0 ? '-t' + st.i : ''}`;
      await page.screenshot({ path: `${OUT}/${name}.png` });
      const ov = logs.slice(n0 - 40 < 0 ? 0 : n0 - 40).filter(l => OVER.test(l)).map(l => l.replace(/\s+/g, ' ').slice(0, 300));
      report.push({ route, tab: st.l, overflows: [...new Set(ov)], buttons: await sizes() });
      console.log(route, st.l || '-', 'overflow', new Set(ov).size);
    }
  }
  fs.writeFileSync(`${OUT}/report.json`, JSON.stringify(report, null, 1));
  fs.writeFileSync(`${OUT}/logs.txt`, logs.filter(l => OVER.test(l)).join('\n---\n'));
  await b.close();
})();
