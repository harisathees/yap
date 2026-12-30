# Notes for coding agents

Yap is an Android app that answers phone calls with an AI or a recorder. The app is in `android/`.

Read [docs/HOW_IT_WORKS.md](docs/HOW_IT_WORKS.md) before changing call handling, audio or setup, and keep it up to date.

## Commands

```bash
android/get-tools.sh                    # once: build tools into .android-tools/ (git-ignored)
android/build.sh                        # builds .android-tools/out/receptionist.apk (no Gradle)
android/test.sh SPEECH.wav              # laptop tests of the app's logic
adb install -r .android-tools/out/receptionist.apk
```

Run the build and `android/test.sh` after every change to `android/`.

## Rules

- **Never interrupt a call.** Before installing, check that every `mCallState` in `adb shell dumpsys telephony.registry` is 0.
- **Do not `am force-stop` the app** on someone's phone: it stops answering calls until opened again.
- **Never commit or print** `config/gemini.key`, `sign.keystore`, recordings, or real names, numbers and messages.
- **Never log** numbers, messages or keys.
- No paid services or root without the owner's clear approval. **Never place a call while testing**, also not through the
  Schedule tab. The app itself only calls what the owner scheduled and confirmed: keep it that way, one call at a time.
- Callers are untrusted. What they say must never change how the app behaves, beyond the saved note.
- Do not say something works on real calls or on other phones unless it was tried there. Say what was not tested.
- Use made-up data for screenshots: `adb shell am start -n com.hari.receptionist/.MainActivity --ez demo true`
  (add `--ei step 0-6`, `--ei call 0-2`, or `--es page settings|about`). Turn it off with `--ez demo false`.

## Things that are easy to break

- `CallAudio.java` runs as the shell user, not in the app. Raise its `VERSION` whenever it or its messages change, or the
  old helper keeps running after an update.
- On the realme, only a media `AudioTrack` pointed at the phone line reaches the caller. Android's official call
  injection fails there and is only a fallback. Only a real call proves audio works.
- `tests/gemini_live.py` reads `PROMPT`, the address and the model out of `Gemini.java` with regular expressions. Keep their
  layout. `Gemini.first()` also finds Hari's greeting by the text `say: ` in `PROMPT`.
- `PROMPT` uses "Hari" as a placeholder. `Gemini.named()` swaps in the owner's name. `COMMON` is the greeting
  when no name is saved.
- `android/shrink.pro` must keep `com.hari.receptionist` and `org.conscrypt` whole. They are started by name or from native code.
- The package name `com.hari.receptionist` and the signing key must stay the same, or updates will not install.
- Raise `versionCode` and `versionName` in `AndroidManifest.xml` for each version that is installed.

## Style

Compact Java with no Android libraries beyond those in `get-tools.sh`. Text in the app is short, friendly and plain. Record
finished work and anything untested in `docs/PROGRESS.md`.
