import asyncio, os, re, subprocess, sys
from PIL import Image, ImageDraw, ImageFont
sys.path.insert(0, '/tmp/tncn')
import tts_lib
FD = '/usr/share/fonts/opentype/inter/'
A = '/home/user/bosskin/landing/assets/'
W, H = 1080, 1920
VOICE, RATE = 'vi-VN-HoaiMyNeural', '-3%'
ACC = (56, 189, 248); INK = (241, 245, 249); MUT = (148, 163, 184); GRN = (74, 222, 128); RED = (248, 113, 113)
def F(sz, w='Bold'): return ImageFont.truetype(f'{FD}Inter{"Display" if sz > 60 else ""}-{w}.otf', sz)
def wrap(d, txt, font, width):
    lines, cur = [], ''
    for w in txt.split():
        t = (cur + ' ' + w).strip()
        if d.textlength(t, font=font) <= width: cur = t
        else: lines.append(cur); cur = w
    if cur: lines.append(cur)
    return lines
def bg():
    import numpy as np
    y, x = np.mgrid[0:H, 0:W].astype('float32')
    b = np.zeros((H, W, 3), 'float32') + [7, 11, 22]
    b += np.exp(-(((x - 850) / 600) ** 2 + ((y - 1150) / 650) ** 2))[..., None] * [28, 60, 150]
    b += np.exp(-(((x - 100) / 500) ** 2 + ((y - 250) / 420) ** 2))[..., None] * [10, 40, 70]
    return Image.fromarray(b.clip(0, 255).astype('uint8'))
def layer(): return Image.new('RGBA', (W, H), (0, 0, 0, 0))
def pill(d, text, x, y):
    f = F(30, 'Bold'); w = d.textlength(text, font=f)
    d.rounded_rectangle((x, y, x + w + 48, y + 56), 28, fill=(56, 189, 248, 40), outline=(56, 189, 248, 160), width=2)
    d.text((x + 24, y + 11), text, font=f, fill=ACC)
def headline(text, sub=None):
    im = layer(); d = ImageDraw.Draw(im)
    pill(d, 'BOSSKIN · TIN NHANH NHÂN SỰ', 70, 150)
    f = F(78, 'ExtraBold'); y = 250
    for ln in wrap(d, text, f, 940): d.text((70, y), ln, font=f, fill=INK); y += 96
    if sub:
        for ln in wrap(d, sub, F(40, 'Medium'), 940): d.text((70, y + 8), ln, font=F(40, 'Medium'), fill=MUT); y += 54
    return im
def disclaimer(im):
    d = ImageDraw.Draw(im)
    f = F(26, 'Regular'); y = 1580
    for ln in wrap(d, 'Theo Luật Thuế TNCN 109/2025/QH15 và NQ 110/2025/UBTVQH15. Ví dụ minh hoạ, vui lòng đối chiếu văn bản gốc.', f, 940):
        d.text((70, y), ln, font=f, fill=MUT); y += 36
def caption(text):
    im = layer(); d = ImageDraw.Draw(im); f = F(46, 'SemiBold')
    lines = wrap(d, text, f, 900); h = len(lines) * 62 + 40; y0 = 1240
    d.rounded_rectangle((60, y0, W - 60, y0 + h), 28, fill=(0, 0, 0, 150))
    for i, ln in enumerate(lines):
        d.text((W // 2, y0 + 22 + i * 62), ln, font=f, fill=(255, 255, 255), anchor='ma')
    return im
def rr(im, r):
    m = Image.new('L', im.size, 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, im.width, im.height), r, fill=255)
    out = im.convert('RGBA'); out.putalpha(m); return out
def card_rows(rows):
    im = layer(); d = ImageDraw.Draw(im); y = 560
    for lab, old, new in rows:
        d.rounded_rectangle((60, y, W - 60, y + 170), 28, fill=(15, 23, 42, 235), outline=(51, 65, 85, 255), width=2)
        d.text((100, y + 22), lab, font=F(34, 'SemiBold'), fill=MUT)
        d.text((100, y + 78), old, font=F(52, 'Bold'), fill=RED)
        w = d.textlength(old, font=F(52, 'Bold'))
        d.text((100 + w + 30, y + 78), '→', font=F(52, 'Bold'), fill=MUT)
        d.text((100 + w + 100, y + 78), new, font=F(52, 'ExtraBold'), fill=GRN)
        y += 200
    return im
def example_card():
    im = layer(); d = ImageDraw.Draw(im)
    d.rounded_rectangle((60, 560, W - 60, 1168), 32, fill=(15, 23, 42, 240), outline=(51, 65, 85, 255), width=2)
    d.text((100, 600), 'Lương 35.000.000đ · chưa có người phụ thuộc', font=F(34, 'SemiBold'), fill=MUT)
    d.text((100, 680), 'Thuế theo cách cũ', font=F(36, 'Medium'), fill=MUT)
    d.text((W - 100, 670), '≈ 2.415.000đ', font=F(56, 'Bold'), fill=RED, anchor='ra')
    d.text((100, 800), 'Thuế từ 2026', font=F(36, 'Medium'), fill=MUT)
    d.text((W - 100, 790), '≈ 1.082.500đ', font=F(56, 'ExtraBold'), fill=GRN, anchor='ra')
    d.line((100, 920, W - 100, 920), fill=(51, 65, 85, 255), width=2)
    d.text((W // 2, 960), 'Giảm khoảng', font=F(40, 'Medium'), fill=MUT, anchor='ma')
    d.text((W // 2, 1020), '1.332.500đ / tháng', font=F(76, 'ExtraBold'), fill=ACC, anchor='ma')
    return im
def app_card():
    im = layer(); s = Image.open(A + 'man-bang-luong.webp').convert('RGB'); s = s.resize((960, int(960 * s.height / s.width)))
    s = rr(s, 24); x = (W - s.width) // 2; y = 560 + (608 - s.height) // 2
    d = ImageDraw.Draw(im); d.rounded_rectangle((x - 6, y - 6, x + s.width + 6, y + s.height + 6), 30, fill=(56, 189, 248, 90))
    im.alpha_composite(s, (x, y)); return im
def cta_card():
    im = layer(); d = ImageDraw.Draw(im)
    d.rounded_rectangle((60, 560, W - 60, 1168), 32, fill=(15, 23, 42, 240), outline=(51, 65, 85, 255), width=2)
    lg = Image.open(A + 'logo-192.png').convert('RGBA'); im.alpha_composite(lg, ((W - 192) // 2, 600))
    d.text((W // 2, 830), 'Dùng thử miễn phí 1 tháng', font=F(64, 'ExtraBold'), fill=INK, anchor='ma')
    d.text((W // 2, 920), 'với dữ liệu thật của bạn', font=F(42, 'Medium'), fill=MUT, anchor='ma')
    d.rounded_rectangle((250, 1020, W - 250, 1120), 50, fill=(56, 189, 248, 255))
    d.text((W // 2, 1042), 'bosskin.io.vn', font=F(54, 'ExtraBold'), fill=(7, 11, 22), anchor='ma')
    return im

SC = [
 dict(id='s1', clip='accountant-working-at-her-desk-with-a-calculator-47415', head=('Từ 2026, lương nhân viên bị trừ thuế khác đi', None),
      vo=['Từ năm hai nghìn không trăm hai mươi sáu, tiền thuế thu nhập cá nhân trên lương của nhân viên bạn đã thay đổi.'],
      cap=['Từ 2026, thuế TNCN trên lương của nhân viên đã thay đổi.']),
 dict(id='s2', card=card_rows([('Giảm trừ bản thân / tháng', '11 triệu', '15,5 triệu'), ('Mỗi người phụ thuộc / tháng', '4,4 triệu', '6,2 triệu'), ('Biểu thuế lũy tiến', '7 bậc', '5 bậc')]),
      head=('Ba điều thay đổi chính', None),
      vo=['Giảm trừ bản thân tăng lên mười lăm phẩy năm triệu một tháng.', 'Mỗi người phụ thuộc là sáu phẩy hai triệu.', 'Và biểu thuế chỉ còn năm bậc.'],
      cap=['Giảm trừ bản thân tăng lên 15,5 triệu/tháng.', 'Mỗi người phụ thuộc: 6,2 triệu.', 'Biểu thuế chỉ còn 5 bậc.']),
 dict(id='s3', card=example_card(), head=('Ví dụ: lương 35 triệu', None),
      vo=['Ví dụ lương ba mươi lăm triệu, chưa có người phụ thuộc.', 'Thuế còn khoảng một triệu không trăm tám mươi hai nghìn, thay vì hai triệu bốn trăm mười lăm nghìn.', 'Giảm hơn một triệu ba mỗi tháng.'],
      cap=['Lương 35 triệu, chưa có người phụ thuộc.', 'Thuế còn ≈ 1.082.500đ, thay vì ≈ 2.415.000đ.', 'Giảm hơn 1,3 triệu mỗi tháng.']),
 dict(id='s4', clip='busy-office-space-918', head=('Bảng lương còn công thức cũ?', None),
      vo=['Nhưng nếu bảng lương vẫn dùng công thức cũ, nhân viên bị trừ sai, còn kế toán phải tính lại vào cuối năm.'],
      cap=['Công thức cũ: nhân viên bị trừ sai, kế toán tính lại cuối năm.']),
 dict(id='s5', card=app_card(), head=('BossKin tự tính đúng', 'Giảm trừ và biểu thuế theo ngày hiệu lực'),
      vo=['BossKin lưu mức giảm trừ và biểu thuế theo ngày hiệu lực.', 'Luật đổi, chỉ cần cập nhật thông số, bảng lương tự tính đúng.'],
      cap=['BossKin lưu giảm trừ và biểu thuế theo ngày hiệu lực.', 'Luật đổi, chỉ cần cập nhật thông số — bảng lương tự tính đúng.']),
 dict(id='s6', card=cta_card(), head=('Thử với dữ liệu thật', None),
      vo=['Dùng thử BossKin miễn phí một tháng, với dữ liệu thật của bạn.', 'Đăng ký ngay, link ở phần mô tả.'],
      cap=['Dùng thử BossKin miễn phí 1 tháng với dữ liệu thật.', 'Đăng ký ngay — link ở phần mô tả.']),
]
def run(c): subprocess.run(c, check=True, stderr=subprocess.DEVNULL)
def dur(p): return float(subprocess.check_output(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', p]).decode())
os.makedirs('work', exist_ok=True); bg().save('work/bg.png')
async def voices():
    for s in SC:
        parts = []
        for i, t in enumerate(s['vo']):
            p = f'work/{s["id"]}_{i}.mp3'
            if not os.path.exists(p): await tts_lib.say(t, p, VOICE, RATE)
            parts.append(p)
        s['parts'] = parts
asyncio.run(voices())
outs = []
for s in SC:
    ds = [dur(p) for p in s['parts']]; gap = 0.25
    total = sum(ds) + gap * len(ds) + 0.4
    # ghép audio
    lst = []
    for p in s['parts']:
        lst += ['-i', p]
    n = len(s['parts'])
    filt = ''.join(f'[{i}:a]apad=pad_dur={gap}[a{i}];' for i in range(n)) + ''.join(f'[a{i}]' for i in range(n)) + f'concat=n={n}:v=0:a=1[aud]'
    run(['ffmpeg', '-y', '-v', 'error'] + lst + ['-filter_complex', filt, '-map', '[aud]', f'work/{s["id"]}.m4a'])
    # lớp chữ
    base = layer(); base.alpha_composite(headline(*s['head'])); disclaimer(base); base.save(f'work/{s["id"]}_top.png')
    caps, t = [], 0.0
    for i, c in enumerate(s['cap']):
        caption(c).save(f'work/{s["id"]}_cap{i}.png'); caps.append((t, t + ds[i] + gap)); t += ds[i] + gap
    inputs = ['-loop', '1', '-t', f'{total}', '-i', 'work/bg.png']
    if 'clip' in s: inputs += ['-stream_loop', '-1', '-t', f'{total}', '-i', f'clips/{s["clip"]}.mp4']
    else:
        s['card'].save(f'work/{s["id"]}_card.png'); inputs += ['-loop', '1', '-t', f'{total}', '-i', f'work/{s["id"]}_card.png']
    inputs += ['-loop', '1', '-t', f'{total}', '-i', f'work/{s["id"]}_top.png']
    for i in range(len(caps)): inputs += ['-loop', '1', '-t', f'{total}', '-i', f'work/{s["id"]}_cap{i}.png']
    inputs += ['-i', f'work/{s["id"]}.m4a']
    f = ['[0:v]format=rgba[b0]']
    if 'clip' in s:
        f.append('[1:v]scale=1080:608:force_original_aspect_ratio=increase,crop=1080:608,fps=30,format=rgba[c]')
        f.append('[b0][c]overlay=0:560[b1]')
    else:
        f.append('[1:v]format=rgba,fade=t=in:st=0.1:d=0.5:alpha=1[c]'); f.append('[b0][c]overlay=0:0[b1]')
    f.append('[2:v]format=rgba,fade=t=in:st=0:d=0.4:alpha=1[top]'); f.append('[b1][top]overlay=0:0[v0]')
    prev = 'v0'
    for i, (a, b) in enumerate(caps):
        f.append(f'[{3 + i}:v]format=rgba[cp{i}]'); f.append(f'[{prev}][cp{i}]overlay=0:0:enable=\'between(t,{a:.2f},{b:.2f})\'[v{i + 1}]'); prev = f'v{i + 1}'
    f.append(f'[{prev}]fade=t=out:st={total - 0.25:.2f}:d=0.25,format=yuv420p[vout]')
    out = f'work/{s["id"]}.mp4'
    run(['ffmpeg', '-y', '-v', 'error'] + inputs + ['-filter_complex', ';'.join(f), '-map', '[vout]', '-map', f'{3 + len(caps)}:a', '-t', f'{total}', '-r', '30',
         '-c:v', 'libx264', '-preset', 'medium', '-crf', '20', '-c:a', 'aac', '-b:a', '160k', '-ar', '44100', out])
    outs.append(out); print(s['id'], round(total, 1), 's')
open('work/list.txt', 'w').write(''.join(f"file '{os.path.abspath(o)}'\n" for o in outs))
run(['ffmpeg', '-y', '-v', 'error', '-f', 'concat', '-safe', '0', '-i', 'work/list.txt', '-c', 'copy', 'thue-tncn-2026-9x16.mp4'])
print('total', round(dur('thue-tncn-2026-9x16.mp4'), 1))
