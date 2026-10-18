"""Giọng đọc Gemini TTS (Google AI Studio). Key lấy từ biến môi trường GEMINI_API_KEY (hoặc GKEY) — KHÔNG ghi vào file / repo."""
import base64, hashlib, json, os, ssl, time, urllib.error, urllib.request, wave
from pathlib import Path

MODELS = ['gemini-3.1-flash-tts-preview', 'gemini-2.5-flash-preview-tts', 'gemini-3.8-flash-tts']

class QuotaExceeded(Exception): pass

def _key():
    k = os.environ.get('GEMINI_API_KEY') or os.environ.get('GKEY')
    if not k: raise SystemExit('Thiếu biến môi trường GEMINI_API_KEY (tạo key ở https://aistudio.google.com).')
    return k

def _ctx():
    cafile = os.environ.get('SSL_CERT_FILE') or ('/root/.ccr/ca-bundle.crt' if os.path.exists('/root/.ccr/ca-bundle.crt') else None)
    return ssl.create_default_context(cafile=cafile)

def synth(text, out, voice='Leda', model=MODELS[0]):
    """Ghi file WAV 24 kHz mono. Ném QuotaExceeded khi hết hạn mức (429)."""
    body = {'contents': [{'parts': [{'text': text}]}],
            'generationConfig': {'responseModalities': ['AUDIO'],
                                 'speechConfig': {'voiceConfig': {'prebuiltVoiceConfig': {'voiceName': voice}}}}}
    req = urllib.request.Request(f'https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent',
                                 data=json.dumps(body).encode(),
                                 headers={'Content-Type': 'application/json', 'X-goog-api-key': _key()})
    for attempt in range(3):
        try:
            with urllib.request.urlopen(req, timeout=120, context=_ctx()) as r: d = json.load(r)
            part = d['candidates'][0]['content']['parts'][0]['inlineData']
            break
        except urllib.error.HTTPError as e:
            if e.code == 429: raise QuotaExceeded(model)
            if attempt == 2: raise
            time.sleep(5 * (attempt + 1))
        except (KeyError, IndexError):      # đôi khi model trả về không có âm thanh: thử lại
            if attempt == 2: raise RuntimeError('model không trả về âm thanh')
            time.sleep(5)
    data = base64.b64decode(part['data'])
    if data[:4] == b'RIFF':                 # một số model trả sẵn WAV
        Path(out).write_bytes(data); return
    with wave.open(str(out), 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(24000); w.writeframes(data)

def cache_path(cache_dir, model, voice, text):
    h = hashlib.sha1(f'{model}|{voice}|{text}'.encode()).hexdigest()[:16]
    return Path(cache_dir) / f'{h}.wav'


def edge_synth(text, out, voice='vi-VN-HoaiMyNeural', rate='-3%'):
    """Giọng dự phòng (Microsoft Edge TTS, miễn phí không giới hạn, nghe máy hơn Gemini). Cần: pip install edge-tts."""
    import asyncio, edge_tts, edge_tts.communicate as C
    C._SSL_CTX = _ctx()
    mp3 = str(out) + '.mp3'
    asyncio.run(edge_tts.Communicate(text, voice, rate=rate).save(mp3))
    import subprocess
    subprocess.run(['ffmpeg', '-y', '-v', 'error', '-i', mp3, '-ar', '24000', '-ac', '1', str(out)], check=True)
    Path(mp3).unlink()
