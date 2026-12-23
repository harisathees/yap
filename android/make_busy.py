"""Make the recorder's Tamil busy messages (voice A) and a beep, 24 kHz mono: busy.pcm says Hari, busy_any.pcm fits any owner."""
import sys; sys.path.insert(0, ".")
import numpy as np
from receptionist.speech import TinyVoice, resample
END = "பீப் ஒலிக்குப் பிறகு உங்கள் செய்தியைச் சொல்லுங்கள். அது பதிவு செய்யப்படும்."
v = TinyVoice()
for name, first in (("busy", "வணக்கம். ஹரி இப்போது பிஸியாக இருக்கிறார்."), ("busy_any", "வணக்கம். நீங்கள் அழைத்தவர் இப்போது பிஸியாக இருக்கிறார்.")):
    out = []
    for t in (first, END):
        x = resample(np.asarray(v.t.synthesize(t, voice="female"), float), v.t.sample_rate, 24000); out += [x / np.abs(x).max() * 0.7, np.zeros(7200)]
    n = np.arange(12000); out.append(0.35 * np.sin(2 * np.pi * 1000 * n / 24000) * np.minimum(1, np.minimum(n, 11999 - n) / 240))
    x = np.concatenate(out); (x * 32767).astype(np.int16).tofile(f"android/assets/{name}.pcm"); print(name, round(len(x) / 24000, 1), "s")
