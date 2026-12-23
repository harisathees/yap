"""Make the recorder's Tamil busy messages and a beep, 24 kHz mono: busy.pcm says Hari, busy_any.pcm fits any owner.
usage: python android/make_busy.py [MODEL_FOLDER]   (needs numpy, onnxruntime and the voice from
https://huggingface.co/sulabhkatiyar/indic-tiny-tts-tamil, whose own Python code this runs)"""
import sys
import numpy as np
MODEL = sys.argv[1] if len(sys.argv) > 1 else "models/tiny-tamil"
sys.path.append(MODEL)
from indic_tiny_tts import TinyTTSOnnx


def resample(x, src, dst):
    n = int(len(x) * dst / src); f = np.fft.rfft(x)[: n // 2 + 1]
    return x if src == dst else np.fft.irfft(f, n) * (n / len(x))


END = "பீப் ஒலிக்குப் பிறகு உங்கள் செய்தியைச் சொல்லுங்கள். அது பதிவு செய்யப்படும்."
v = TinyTTSOnnx(MODEL, threads=4)
for name, first in (("busy", "வணக்கம். ஹரி இப்போது பிஸியாக இருக்கிறார்."), ("busy_any", "வணக்கம். நீங்கள் அழைத்தவர் இப்போது பிஸியாக இருக்கிறார்.")):
    out = []
    for t in (first, END):
        x = resample(np.asarray(v.synthesize(t, voice="female"), float), v.sample_rate, 24000); out += [x / np.abs(x).max() * 0.7, np.zeros(7200)]
    n = np.arange(12000); out.append(0.35 * np.sin(2 * np.pi * 1000 * n / 24000) * np.minimum(1, np.minimum(n, 11999 - n) / 240))
    x = np.concatenate(out); (x * 32767).astype(np.int16).tofile(f"android/assets/{name}.pcm"); print(name, round(len(x) / 24000, 1), "s")
