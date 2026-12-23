"""Talk to Gemini Live as a made-up Tamil caller, using the Android app's own prompt.
usage: gemini_live.py OUT.wav CALLER1.wav [CALLER2.wav ...]   (needs config/gemini.key; caller files: mono 16-bit)"""
import asyncio, base64, json, re, sys, time, wave
import numpy as np
import websockets

JAVA = open("android/src/com/hari/receptionist/Gemini.java", encoding="utf-8").read()
PROMPT = "\n".join(re.findall(r'^        "(.*)"[,)]', JAVA.split("PROMPT =")[1].split(";\n")[0], re.M))
URL = re.search(r'"(wss://|https://)(generativelanguage[^"]+)"', JAVA).group(2)
MODEL = re.search(r'"(models/[^"]+)"', JAVA).group(1)


def caller(path):
    w = wave.open(path); x = np.frombuffer(w.readframes(w.getnframes()), np.int16).astype(float); r = w.getframerate()
    return np.interp(np.arange(0, len(x), r / 16000), np.arange(len(x)), x).astype(np.int16).tobytes()


async def main(out, files):
    key = open("config/gemini.key").read().strip()
    s = {"type": "STRING"}; got, turn, done = bytearray(), asyncio.Event(), {}
    async with websockets.connect("wss://" + URL, additional_headers={"x-goog-api-key": key}, max_size=None) as ws:
        await ws.send(json.dumps({"setup": {"model": MODEL, "generationConfig": {"responseModalities": ["AUDIO"], "speechConfig": {"voiceConfig": {"prebuiltVoiceConfig": {"voiceName": "Kore"}}}},
            "systemInstruction": {"parts": [{"text": PROMPT}]}, "inputAudioTranscription": {}, "outputAudioTranscription": {},
            "tools": [{"functionDeclarations": [{"name": "end_call", "description": "Save the message for Hari and hang up. Use only after saying goodbye.",
                "parameters": {"type": "OBJECT", "properties": {"caller": s, "message": s}, "required": ["caller", "message"]}}]}]}}))
        state = {"end": time.monotonic(), "first": None}; ready = asyncio.Event()

        async def reader():
            async for m in ws:
                m = json.loads(m); c = m.get("serverContent", {})
                if "setupComplete" in m: ready.set()
                for p in c.get("modelTurn", {}).get("parts", []):
                    if "inlineData" in p:
                        if state["first"] is None: state["first"] = time.monotonic() - state["end"]
                        got.extend(base64.b64decode(p["inlineData"]["data"]))
                for k, who in (("inputTranscription", "caller"), ("outputTranscription", "AI")):
                    if c.get(k, {}).get("text"): print(f"  [{who}] {c[k]['text'].strip()}", flush=True)
                for f in m.get("toolCall", {}).get("functionCalls", []): done.update(f["args"]); print("  end_call:", json.dumps(f["args"], ensure_ascii=False)); turn.set()
                if c.get("turnComplete"): turn.set()
        r = asyncio.create_task(reader()); await asyncio.wait_for(ready.wait(), 10); print("connected:", MODEL)
        await ws.send(json.dumps({"realtimeInput": {"text": "The call is connected. Greet the caller now."}})); state["end"] = time.monotonic()
        for i, f in enumerate([None] + files):
            if f:
                a = caller(f); state["first"] = None; turn.clear()
                for k in range(0, len(a) + 48000, 1280):
                    b = a[k:k + 1280] or bytes(1280)
                    if k < len(a): state["end"] = time.monotonic()
                    await ws.send(json.dumps({"realtimeInput": {"audio": {"mimeType": "audio/pcm;rate=16000", "data": base64.b64encode(b).decode()}}})); await asyncio.sleep(0.04)
            await asyncio.wait_for(turn.wait(), 25); print(f"turn {i}: first sound after {state['first'] or -1:.2f} s", flush=True)
            if done: break
            await asyncio.sleep(0.5)
        r.cancel()
    w = wave.open(out, "wb"); w.setnchannels(1); w.setsampwidth(2); w.setframerate(24000); w.writeframes(bytes(got)); w.close()
    print("AI spoke", round(len(got) / 48000, 1), "s; note:", "saved" if done else "none")

asyncio.run(main(sys.argv[1], sys.argv[2:]))
