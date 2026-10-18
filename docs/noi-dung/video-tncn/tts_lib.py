import asyncio, ssl, os, sys
import edge_tts, edge_tts.communicate as C
C._SSL_CTX = ssl.create_default_context(cafile='/root/.ccr/ca-bundle.crt')
_orig = C.aiohttp.ClientSession
class S(_orig):
    def __init__(self,*a,**k):
        k.setdefault('trust_env',True); super().__init__(*a,**k)
C.aiohttp.ClientSession = S
async def say(text, out, voice='vi-VN-HoaiMyNeural', rate='+0%', pitch='+0Hz'):
    await edge_tts.Communicate(text, voice, rate=rate, pitch=pitch).save(out)
if __name__=='__main__':
    asyncio.run(say(sys.argv[1], sys.argv[2], *(sys.argv[3:])))
