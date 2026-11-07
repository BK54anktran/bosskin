#!/usr/bin/env python3
"""Dựng video dọc 9:16 (Facebook Reels / TikTok / YouTube Shorts) từ một file kịch bản JSON.

  make_video.py scripts/<tên>.json [--out out] [--fake-voice] [--models m1,m2]

Mỗi cảnh: clip stock phủ kín khung + tiêu đề + (thẻ số liệu / ảnh app / lời kêu gọi) + phụ đề, chuyển cảnh chồng mờ.
Giọng đọc: Gemini TTS (GEMINI_API_KEY); mỗi cảnh một lượt gọi, lưu đệm theo nội dung nên chạy lại không tốn lượt.
--fake-voice: dùng tiếng im lặng theo độ dài chữ, để thử bố cục khi chưa có key / hết hạn mức.
Kết quả: out/<slug>/video.mp4, captions.md (caption các nền tảng + nguồn cảnh quay). Xem README.md.
"""
import argparse, hashlib, json, re, subprocess, sys, shutil
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
HERE = Path(__file__).parent; ROOT = HERE.parents[1]
sys.path.insert(0, str(HERE))
import clips, gem_tts

W, H, FPS, XF = 1080, 1920, 30, 0.5
INK, MUT, ACC, GOOD, BAD = (241, 245, 249), (203, 213, 225), (56, 189, 248), (74, 222, 128), (248, 113, 113)
FONT_DIRS = ['/usr/share/fonts/opentype/inter/', '/usr/share/fonts/truetype/dejavu/']

def font(sz, w='Bold'):
    for d in FONT_DIRS:
        for name in (f'Inter{"Display" if sz > 60 else ""}-{w}.otf', 'DejaVuSans-Bold.ttf'):
            if Path(d, name).exists(): return ImageFont.truetype(str(Path(d, name)), sz)
    return ImageFont.load_default()

def run(cmd): subprocess.run(cmd, check=True, stderr=subprocess.DEVNULL)
def dur(p): return float(subprocess.check_output(['ffprobe', '-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', str(p)]).decode())
def wrap(d, txt, f, width):
    lines, cur = [], ''
    for w in txt.split():
        t = (cur + ' ' + w).strip()
        if d.textlength(t, font=f) <= width: cur = t
        else: lines.append(cur); cur = w
    if cur: lines.append(cur)
    return lines
def shadow(d, xy, text, f, fill, anchor=None):
    d.text((xy[0] + 3, xy[1] + 4), text, font=f, fill=(0, 0, 0, 170), anchor=anchor); d.text(xy, text, font=f, fill=fill, anchor=anchor)
def blank(): return Image.new('RGBA', (W, H), (0, 0, 0, 0))
def shade():
    y = np.arange(H, dtype='float32')[:, None] * np.ones((1, W), 'float32')
    a = 55 + 150 * np.clip(1 - y / 760, 0, 1) ** 1.4 + 170 * np.clip((y - 1180) / 740, 0, 1) ** 1.2
    im = np.zeros((H, W, 4), 'uint8'); im[..., 3] = a.clip(0, 235).astype('uint8'); return Image.fromarray(im, 'RGBA')
SHADE = shade()
PANEL = (8, 14, 28, 175)

# ── thẻ nội dung giữa khung ────────────────────────────────────────────────
def card(c):
    if not c: return None
    im = blank(); d = ImageDraw.Draw(im); t = c['type']
    tone = {'good': GOOD, 'bad': BAD, 'acc': ACC, None: INK}
    if t == 'rows':
        y = 560
        for r in c['rows']:
            d.rounded_rectangle((60, y, W - 60, y + 170), 28, fill=PANEL, outline=(51, 65, 85, 255), width=2)
            d.text((100, y + 22), r['label'], font=font(34, 'SemiBold'), fill=(148, 163, 184))
            f = font(52, 'Bold'); d.text((100, y + 78), r['old'], font=f, fill=BAD); w = d.textlength(r['old'], font=f)
            d.text((130 + w, y + 78), '→', font=f, fill=(148, 163, 184)); d.text((200 + w, y + 78), r['new'], font=font(52, 'ExtraBold'), fill=GOOD)
            y += 200
    elif t == 'stat':
        d.rounded_rectangle((60, 560, W - 60, 1168), 32, fill=PANEL, outline=(51, 65, 85, 255), width=2)
        d.text((100, 600), c['heading'], font=font(34, 'SemiBold'), fill=(148, 163, 184)); y = 680
        for r in c['rows']:
            d.text((100, y + 10), r['label'], font=font(36, 'Medium'), fill=(148, 163, 184))
            d.text((W - 100, y), r['value'], font=font(56, 'ExtraBold' if r.get('tone') == 'good' else 'Bold'), fill=tone.get(r.get('tone'), INK), anchor='ra'); y += 120
        d.line((100, y + 10, W - 100, y + 10), fill=(51, 65, 85, 255), width=2)
        if c.get('big'):
            d.text((W // 2, y + 50), c['big']['label'], font=font(40, 'Medium'), fill=(148, 163, 184), anchor='ma')
            d.text((W // 2, y + 110), c['big']['value'], font=font(76, 'ExtraBold'), fill=ACC, anchor='ma')
    elif t == 'image':
        s = Image.open(ROOT / c['src']).convert('RGB')
        if c.get('crop'):                       # [x0, y0, x1, y1] theo tỉ lệ 0–1: phóng to một vùng của ảnh màn hình
            x0, y0, x1, y1 = c['crop']; s = s.crop((int(x0 * s.width), int(y0 * s.height), int(x1 * s.width), int(y1 * s.height)))
        mh = c.get('max_h', 700); w = 960 if 960 * s.height / s.width <= mh else int(mh * s.width / s.height)
        s = s.resize((w, int(w * s.height / s.width)))
        m = Image.new('L', s.size, 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, s.width, s.height), 24, fill=255); s = s.convert('RGBA'); s.putalpha(m)
        x = (W - s.width) // 2; y = 560 + (608 - s.height) // 2
        d.rounded_rectangle((x - 6, y - 6, x + s.width + 6, y + s.height + 6), 30, fill=(56, 189, 248, 90)); im.alpha_composite(s, (x, y))
    elif t == 'cta':
        d.rounded_rectangle((60, 560, W - 60, 1168), 32, fill=PANEL, outline=(51, 65, 85, 255), width=2)
        im.alpha_composite(Image.open(ROOT / 'landing/hrm/assets/logo-192.png').convert('RGBA'), ((W - 192) // 2, 600))
        d.text((W // 2, 830), c['title'], font=font(64, 'ExtraBold'), fill=INK, anchor='ma')
        d.text((W // 2, 920), c.get('sub', ''), font=font(42, 'Medium'), fill=(148, 163, 184), anchor='ma')
        d.rounded_rectangle((250, 1020, W - 250, 1120), 50, fill=ACC + (255,)); d.text((W // 2, 1042), c['button'], font=font(54, 'ExtraBold'), fill=(7, 11, 22), anchor='ma')
    else: raise SystemExit(f'Loại thẻ không biết: {t}')
    return im

def top_layer(spec, scene, tag, disclaimer):
    im = blank(); im.alpha_composite(SHADE); d = ImageDraw.Draw(im)
    f = font(30, 'Bold'); w = d.textlength(tag, font=f)
    d.rounded_rectangle((70, 150, 70 + w + 48, 206), 28, fill=(56, 189, 248, 40), outline=(56, 189, 248, 160), width=2); d.text((94, 161), tag, font=f, fill=ACC)
    f = font(78, 'ExtraBold'); y = 250
    for ln in wrap(d, scene['title'], f, 940): shadow(d, (70, y), ln, f, INK); y += 96
    if scene.get('sub'):
        for ln in wrap(d, scene['sub'], font(40, 'Medium'), 940): shadow(d, (70, y + 8), ln, font(40, 'Medium'), MUT); y += 54
    c = card(scene.get('card'))
    if c is not None: im.alpha_composite(c)
    d = ImageDraw.Draw(im); y = 1500
    for ln in wrap(d, disclaimer, font(26, 'Regular'), 940): shadow(d, (70, y), ln, font(26, 'Regular'), MUT); y += 36
    return im

def caption_img(text):
    im = blank(); d = ImageDraw.Draw(im); f = font(46, 'SemiBold'); lines = wrap(d, text, f, 900); h = len(lines) * 62 + 40
    d.rounded_rectangle((60, 1290, W - 60, 1290 + h), 28, fill=(0, 0, 0, 160))
    for i, ln in enumerate(lines): d.text((W // 2, 1312 + i * 62), ln, font=f, fill=(255, 255, 255), anchor='ma')
    return im

# ── giọng đọc ──────────────────────────────────────────────────────────────
TRIM = 'silenceremove=start_periods=1:start_threshold=-45dB,areverse,silenceremove=start_periods=1:start_threshold=-45dB,areverse'
TRIM_EXT = 'silenceremove=start_periods=1:start_threshold=-36dB,areverse,silenceremove=start_periods=1:start_threshold=-36dB,areverse'   # file giọng ngoài thường có nền ồn hơn
def pauses(p):
    out = subprocess.run(['ffmpeg', '-v', 'info', '-i', str(p), '-af', 'silencedetect=noise=-38dB:d=0.12', '-f', 'null', '-'], capture_output=True, text=True).stderr
    st = [float(x) for x in re.findall(r'silence_start: ([\d.]+)', out)]; en = [float(m) for m in re.findall(r'silence_end: ([\d.]+) \|', out)]
    return list(zip(st, en))

def voice_for_scene(text, sentences, work, key, args, models, voice):
    """Trả về danh sách file WAV, mỗi câu một file."""
    raw = work / f'{key}_raw.wav'
    if args.edge:
        cached = gem_tts.cache_path(HERE / 'cache' / 'voice', 'edge', voice, text); cached.parent.mkdir(parents=True, exist_ok=True)
        if not cached.exists(): gem_tts.edge_synth(text, cached)
        shutil.copy(cached, raw)
    elif args.fake_voice:
        run(['ffmpeg', '-y', '-v', 'error', '-f', 'lavfi', '-i', f'anullsrc=r=24000:cl=mono', '-t', f'{max(1.5, len(text) / 15):.2f}', str(raw)])
    else:
        for m in models:
            cached = gem_tts.cache_path(HERE / 'cache' / 'voice', m, voice, text)
            if cached.exists(): shutil.copy(cached, raw); break
        else:
            for m in models:
                cached = gem_tts.cache_path(HERE / 'cache' / 'voice', m, voice, text); cached.parent.mkdir(parents=True, exist_ok=True)
                try: gem_tts.synth(text, cached, voice, m); shutil.copy(cached, raw); print(f'  giọng {voice} · {m}'); break
                except gem_tts.QuotaExceeded: print(f'  hết hạn mức {m}, thử model khác…')
            else: raise SystemExit('Hết hạn mức ở mọi model — chạy lại sau hoặc dùng --fake-voice để thử bố cục.')
    return split_audio(raw, sentences, work, key)

def split_audio(src, sentences, work, key):
    """Cắt một file giọng đọc (đã cắt lặng đầu / cuối) thành từng câu theo các khoảng lặng dài nhất; trả về danh sách WAV, mỗi câu một file."""
    full = work / f'{key}_full.wav'; run(['ffmpeg', '-y', '-v', 'error', '-i', str(src), '-ar', '24000', '-ac', '1', '-af', TRIM, str(full)]); total = dur(full)
    n = len(sentences); cuts = []
    if n > 1:
        ps = sorted([(a, b) for a, b in pauses(full) if a > 0.4 and b < total - 0.3 and b - a >= 0.12], key=lambda x: x[1] - x[0], reverse=True)
        cuts = sorted((a + b) / 2 for a, b in ps[:n - 1])
        if len(cuts) < n - 1:   # không đủ chỗ ngắt: chia theo số ký tự
            print(f'  CẢNH BÁO {key}: chỉ thấy {len(cuts)} chỗ ngắt cho {n} câu, chia theo độ dài chữ (phụ đề có thể lệch). Đọc chậm và ngắt rõ ~1 giây giữa các câu.')
            lens = [len(x) for x in sentences]; acc = 0; cuts = []
            for l in lens[:-1]: acc += l; cuts.append(total * acc / sum(lens))
    print(f'  {key}: {total:.1f}s, ngắt tại {[round(c, 1) for c in cuts]}')
    edges = [0] + cuts + [total]; outs = []
    for i in range(n):
        p = work / f'{key}_{i}.wav'; run(['ffmpeg', '-y', '-v', 'error', '-i', str(full), '-af', f'atrim=start={edges[i]:.3f}:end={edges[i + 1]:.3f},asetpts=PTS-STARTPTS,{TRIM_EXT}', '-c:a', 'pcm_s16le', str(p)]); outs.append(p)
    return outs

# ── chính ──────────────────────────────────────────────────────────────────
def main():
    ap = argparse.ArgumentParser(); ap.add_argument('script'); ap.add_argument('--out', default=str(HERE / 'out'))
    ap.add_argument('--audio', help='một file giọng đọc cho CẢ video (mp3/wav/m4a), đọc đủ mọi câu theo thứ tự, ngắt ~1 giây giữa các câu'); ap.add_argument('--audio-dir', help='thư mục có s1.mp3, s2.mp3… (mỗi cảnh một file)'); ap.add_argument('--voice-text', action='store_true', help='chỉ in lời đọc để dán vào công cụ tạo giọng rồi thoát'); ap.add_argument('--fake-voice', action='store_true'); ap.add_argument('--edge', action='store_true', help='dùng giọng Microsoft (dự phòng khi hết hạn mức Gemini)'); ap.add_argument('--models', default=','.join(gem_tts.MODELS))
    args = ap.parse_args(); spec = json.loads(Path(args.script).read_text(encoding='utf-8'))
    if args.voice_text:
        print('\n\n'.join(x for s in spec['scenes'] for x in s['say'])); return
    slug = spec['slug']; out = Path(args.out) / slug; work = out / 'work'; out.mkdir(parents=True, exist_ok=True); work.mkdir(exist_ok=True)
    models = args.models.split(','); voice = spec.get('voice', 'Leda'); tag = spec.get('tag', 'BOSSKIN · TIN NHANH NHÂN SỰ')
    disclaimer = spec.get('disclaimer', '')
    scenes = []; gi = 0; gparts = None
    if args.audio: gparts = split_audio(Path(args.audio), [x for s in spec['scenes'] for x in s['say']], work, 'g')
    for k, s in enumerate(spec['scenes']):
        sid = f's{k + 1}'; say = s['say']; caps = s.get('caption') or say
        if len(caps) != len(say): raise SystemExit(f'Cảnh {sid}: số câu "caption" phải bằng số câu "say".')
        clip = clips.get(s['clip']); print(sid, s['title'])
        if gparts is not None: parts = gparts[gi:gi + len(say)]; gi += len(say)
        elif args.audio_dir:
            f = next((p for e in ('mp3', 'wav', 'm4a', 'ogg', 'aac') for p in [Path(args.audio_dir) / f'{sid}.{e}'] if p.exists()), None)
            if f is None: raise SystemExit(f'Thiếu file {args.audio_dir}/{sid}.mp3 (hoặc wav/m4a)')
            parts = split_audio(f, say, work, sid)
        else: parts = voice_for_scene(' '.join(say), say, work, sid, args, models, voice)
        ds = [dur(p) for p in parts]; gap = 0.35; L = sum(ds) + gap * len(ds) + 0.35
        ins = []; [ins.extend(['-i', str(p)]) for p in parts]; n = len(parts)
        filt = ''.join(f'[{i}:a]apad=pad_dur={gap}[a{i}];' for i in range(n)) + ''.join(f'[a{i}]' for i in range(n)) + f'concat=n={n}:v=0:a=1,apad=pad_dur=1,atrim=0:{L:.3f}[aud]'
        run(['ffmpeg', '-y', '-v', 'error'] + ins + ['-filter_complex', filt, '-map', '[aud]', '-ar', '44100', str(work / f'{sid}_aud.wav')])
        top_layer(spec, s, tag, disclaimer).save(work / f'{sid}_top.png'); t = 0.0; cl = []
        for i, c in enumerate(caps): caption_img(c).save(work / f'{sid}_cap{i}.png'); cl.append((t, t + ds[i] + gap)); t += ds[i] + gap
        scenes.append((sid, clip, L, cl))
    vids = []
    for k, (sid, clip, L, cl) in enumerate(scenes):
        Lv = L + (XF if k < len(scenes) - 1 else 0)
        ins = ['-stream_loop', '-1', '-t', f'{Lv:.3f}', '-i', str(clip), '-loop', '1', '-t', f'{Lv:.3f}', '-i', str(work / f'{sid}_top.png')]
        for i in range(len(cl)): ins += ['-loop', '1', '-t', f'{Lv:.3f}', '-i', str(work / f'{sid}_cap{i}.png')]
        f = [f'[0:v]scale={W}:{H}:force_original_aspect_ratio=increase,crop={W}:{H},fps={FPS},eq=saturation=1.05:contrast=1.03,format=rgba[c]',
             '[1:v]format=rgba,fade=t=in:st=0.15:d=0.45:alpha=1[top]', '[c][top]overlay=0:0[v0]']; prev = 'v0'
        for i, (a, b) in enumerate(cl):
            f += [f'[{2 + i}:v]format=rgba[cp{i}]', f"[{prev}][cp{i}]overlay=0:0:enable='between(t,{a:.2f},{b:.2f})'[v{i + 1}]"]; prev = f'v{i + 1}'
        f.append(f'[{prev}]format=yuv420p[vout]'); o = work / f'{sid}.mp4'
        run(['ffmpeg', '-y', '-v', 'error'] + ins + ['-filter_complex', ';'.join(f), '-map', '[vout]', '-t', f'{Lv:.3f}', '-r', str(FPS), '-an', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '18', str(o)]); vids.append(o)
    ins = []; [ins.extend(['-i', str(v)]) for v in vids]; [ins.extend(['-i', str(work / f'{s[0]}_aud.wav')]) for s in scenes]
    n = len(scenes); f = []; cum = 0.0; prev = '0:v'
    for k in range(1, n):
        cum += scenes[k - 1][2]; f.append(f'[{prev}][{k}:v]xfade=transition=fade:duration={XF}:offset={cum:.3f}[x{k}]'); prev = f'x{k}'
    total = sum(s[2] for s in scenes)
    f.append(''.join(f'[{n + i}:a]' for i in range(n)) + f'concat=n={n}:v=0:a=1,afade=t=out:st={total - 0.6:.2f}:d=0.6[aout]')
    video = out / 'video.mp4'
    run(['ffmpeg', '-y', '-v', 'error'] + ins + ['-filter_complex', ';'.join(f), '-map', f'[{prev}]' if n > 1 else '0:v', '-map', '[aout]', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '21', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '160k', '-movflags', '+faststart', str(video)])
    run(['ffmpeg', '-y', '-v', 'error', '-ss', '1.2', '-i', str(video), '-frames:v', '1', str(out / 'cover.jpg')])
    post = spec.get('post', {}); md = [f'# {spec.get("name", slug)}\n']
    for k, label in (('facebook', 'Facebook (Reels)'), ('tiktok', 'TikTok')):
        if post.get(k): md += [f'## {label}\n', post[k] + '\n']
    if post.get('youtube_title'): md += ['## YouTube Shorts\n', f'Tiêu đề: {post["youtube_title"]}\n', f'Mô tả: {post.get("youtube_desc", "")}\n']
    md += ['## Nguồn cảnh quay (Mixkit, miễn phí dùng thương mại)\n'] + [f'- https://mixkit.co/free-stock-video/{s["clip"]}/' for s in spec['scenes']]
    (out / 'captions.md').write_text('\n'.join(md) + '\n', encoding='utf-8')
    print(f'Xong: {video}  ({dur(video):.1f} giây)')
if __name__ == '__main__': main()
