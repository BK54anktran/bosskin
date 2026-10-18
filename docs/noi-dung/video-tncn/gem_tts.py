import base64, json, os, sys, urllib.request, wave, ssl
KEY = os.environ['GKEY']
CTX = ssl.create_default_context(cafile='/root/.ccr/ca-bundle.crt')
def tts(text, out, voice='Kore', model='gemini-2.5-flash-preview-tts', style=''):
    body = {'contents': [{'parts': [{'text': style + text}]}],
            'generationConfig': {'responseModalities': ['AUDIO'],
                                 'speechConfig': {'voiceConfig': {'prebuiltVoiceConfig': {'voiceName': voice}}}}}
    req = urllib.request.Request(f'https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent',
        data=json.dumps(body).encode(), headers={'Content-Type': 'application/json', 'X-goog-api-key': KEY})
    with urllib.request.urlopen(req, timeout=120, context=CTX) as r: d = json.load(r)
    part = d['candidates'][0]['content']['parts'][0]['inlineData']
    pcm = base64.b64decode(part['data'])
    if pcm[:4] == b'RIFF':           # một số model trả sẵn file WAV
        open(out, 'wb').write(pcm); return
    with wave.open(out, 'wb') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(24000); w.writeframes(pcm)
if __name__ == '__main__':
    tts(sys.argv[1], sys.argv[2], *(sys.argv[3:5]))
