import os, subprocess, sys
exec(open('/tmp/tncn/scenes_def.py', encoding='utf-8').read())
from PIL import Image, ImageDraw
import numpy as np
CLIPS = {'s1': 'accountant-working-at-her-desk-with-a-calculator-47415', 's2': 'hands-of-a-girl-working-on-a-computer-4938',
         's3': 'calculating-expenses-and-profit-47007', 's4': 'busy-office-space-918',
         's5': 'hands-of-a-person-typing-on-a-cell-phone-4915', 's6': 'a-waiter-serves-coffee-to-a-customer-205'}
def run(c): subprocess.run(c, check=True, stderr=subprocess.DEVNULL)
def dur(p): return float(subprocess.check_output(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', p]).decode())
def shade():
    y = np.arange(H, dtype='float32')[:, None] * np.ones((1, W), 'float32')
    a = 55 + 150 * np.clip(1 - y / 760, 0, 1) ** 1.4 + 170 * np.clip((y - 1180) / 740, 0, 1) ** 1.2
    im = np.zeros((H, W, 4), 'uint8'); im[..., 3] = a.clip(0, 235).astype('uint8'); return Image.fromarray(im, 'RGBA')
SHADE = shade()
def shadow_text(d, xy, text, font, fill, anchor=None):
    x, y = xy
    d.text((x + 3, y + 4), text, font=font, fill=(0, 0, 0, 170), anchor=anchor)
    d.text((x, y), text, font=font, fill=fill, anchor=anchor)
def top_layer(title, sub, card):
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); im.alpha_composite(SHADE)
    d = ImageDraw.Draw(im); pill(d, 'BOSSKIN · TIN NHANH NHÂN SỰ', 70, 150)
    f = F(78, 'ExtraBold'); y = 250
    for ln in wrap(d, title, f, 940): shadow_text(d, (70, y), ln, f, INK); y += 96
    if sub:
        for ln in wrap(d, sub, F(40, 'Medium'), 940): shadow_text(d, (70, y + 8), ln, F(40, 'Medium'), (203, 213, 225)); y += 54
    if card is not None: im.alpha_composite(card)
    d = ImageDraw.Draw(im); fd = F(26, 'Regular'); y = 1500
    for ln in wrap(d, 'Theo Luật Thuế TNCN 109/2025/QH15 và NQ 110/2025/UBTVQH15. Ví dụ minh hoạ, vui lòng đối chiếu văn bản gốc.', fd, 940):
        shadow_text(d, (70, y), ln, fd, (203, 213, 225)); y += 36
    return im
def cap2(text):
    im = Image.new('RGBA', (W, H), (0, 0, 0, 0)); d = ImageDraw.Draw(im); f = F(46, 'SemiBold')
    lines = wrap(d, text, f, 900); h = len(lines) * 62 + 40; y0 = 1290
    d.rounded_rectangle((60, y0, W - 60, y0 + h), 28, fill=(0, 0, 0, 160))
    for i, ln in enumerate(lines): d.text((W // 2, y0 + 22 + i * 62), ln, font=f, fill=(255, 255, 255), anchor='ma')
    return im
os.makedirs('work2', exist_ok=True)
scenes = []
for s in SC:
    parts = [f'work2/{s["id"]}_{i}.wav' for i in range(len(s['vo']))]
    ds = [dur(p) for p in parts]; gap = 0.25; L = sum(ds) + gap * len(ds) + 0.35
    n = len(parts); filt = ''.join(f'[{i}:a]apad=pad_dur={gap}[a{i}];' for i in range(n)) + ''.join(f'[a{i}]' for i in range(n)) + f'concat=n={n}:v=0:a=1,apad=pad_dur=1,atrim=0:{L:.3f}[aud]'
    ins = []
    for p in parts: ins += ['-i', p]
    run(['ffmpeg', '-y', '-v', 'error'] + ins + ['-filter_complex', filt, '-map', '[aud]', '-ar', '44100', f'work2/{s["id"]}.wav'])
    top_layer(*s['head'], s.get('card')).save(f'work2/{s["id"]}_top.png')
    caps, t = [], 0.0
    for i, c in enumerate(s['cap']):
        cap2(c).save(f'work2/{s["id"]}_cap{i}.png'); caps.append((t, t + ds[i] + gap)); t += ds[i] + gap
    scenes.append((s, L, caps))
D = 0.5; vids = []
for k, (s, L, caps) in enumerate(scenes):
    Lv = L + (D if k < len(scenes) - 1 else 0)
    ins = ['-stream_loop', '-1', '-t', f'{Lv:.3f}', '-i', f'clips/{CLIPS[s["id"]]}.mp4', '-loop', '1', '-t', f'{Lv:.3f}', '-i', f'work2/{s["id"]}_top.png']
    for i in range(len(caps)): ins += ['-loop', '1', '-t', f'{Lv:.3f}', '-i', f'work2/{s["id"]}_cap{i}.png']
    f = ['[0:v]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,fps=30,eq=saturation=1.05:contrast=1.03,format=rgba[c]',
         '[1:v]format=rgba,fade=t=in:st=0.15:d=0.45:alpha=1[top]', '[c][top]overlay=0:0[v0]']
    prev = 'v0'
    for i, (a, b) in enumerate(caps):
        f.append(f'[{2 + i}:v]format=rgba[cp{i}]'); f.append(f"[{prev}][cp{i}]overlay=0:0:enable='between(t,{a:.2f},{b:.2f})'[v{i + 1}]"); prev = f'v{i + 1}'
    f.append(f'[{prev}]format=yuv420p[vout]')
    out = f'work2/{s["id"]}.mp4'
    run(['ffmpeg', '-y', '-v', 'error'] + ins + ['-filter_complex', ';'.join(f), '-map', '[vout]', '-t', f'{Lv:.3f}', '-r', '30', '-an', '-c:v', 'libx264', '-preset', 'medium', '-crf', '17', out])
    vids.append(out); print(s['id'], round(L, 1), 's', flush=True)
# xfade chain + audio
ins = []; 
for v in vids: ins += ['-i', v]
for s, L, c in scenes: ins += ['-i', f'work2/{s["id"]}.wav']
f = []; cum = 0.0; prev = '0:v'
for k in range(1, len(vids)):
    cum += scenes[k - 1][1]
    f.append(f'[{prev}][{k}:v]xfade=transition=fade:duration={D}:offset={cum:.3f}[x{k}]'); prev = f'x{k}'
n = len(scenes)
f.append(''.join(f'[{n + i}:a]' for i in range(n)) + f'concat=n={n}:v=0:a=1,afade=t=out:st={sum(L for _, L, _ in scenes) - 0.6:.2f}:d=0.6[aout]')
run(['ffmpeg', '-y', '-v', 'error'] + ins + ['-filter_complex', ';'.join(f), '-map', f'[{prev}]', '-map', '[aout]', '-c:v', 'libx264', '-preset', 'medium', '-crf', '20', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '160k', '-movflags', '+faststart', 'thue-tncn-2026-full.mp4'])
print('total', round(dur('thue-tncn-2026-full.mp4'), 1))
