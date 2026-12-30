# Yap

**It yaps so you don't have to.** Yap is an Android app that answers your phone calls when you can't. An AI talks to the
caller in Tamil or English, takes a message, and shows you the number, a short note and the whole chat.

It needs no root, laptop, SIP provider, extra SIM or extra hardware.

## What it does

- **AI answers:** picks up after a delay you choose, chats with the caller, takes the message and hangs up.
- **Recorder:** if the AI is off or fails, it says you are busy, beeps, records, and hangs up when the caller goes quiet.
- **Two callers at once:** the second caller hears ringing. When Yap's first call ends, the recorder takes their message.
- **You stay in charge:** answer the phone first and Yap stays out of it, or take over the call from the app.
- **Scheduled calls:** in the Schedule tab, pick a person, a time and your message. Yap calls, plays it when they pick up, and records the reply.
- **Your words:** change your name, the AI's greeting and the timing in Settings, and record or upload your own busy message.

With the AI on, Yap answers **every** caller you don't pick up, including family. There is no list of people to skip yet.

## Will it work on my phone?

You need **Android 13 or newer** with an ARM processor (almost every phone).

Yap has only been used on real calls on one phone, a **realme 9 5G (Android 13)**. Phone makers handle call audio
differently. The app has fallbacks for other phones, but they are untested, and some phones may block it completely. If
call audio fails on two calls in a row, Yap stops answering so it doesn't cut people off. Please open an issue to say
how it went on your phone.

## Set it up

1. Build the app (see below), copy `.android-tools/out/receptionist.apk` to your phone and open it. Android will warn
   you that it is not from the Play Store.
2. Follow the welcome tour. It asks for your name and explains each permission.
3. For **Connect call audio**, stay on Wi-Fi, turn on Developer options and Wireless debugging, then type the 6-digit
   code into Yap's notification. You do this once. This step has not been tried on a real phone yet.
4. Paste a [Gemini API key](https://aistudio.google.com/apikey), or skip it and use only the recorder.
5. Turn on the AI, the recorder or both, then **call yourself from another phone** to check it.

After restarting the phone, connect to Wi-Fi once so Yap can start. Keep USB debugging on.

## Build it

You need Linux on x86-64, about 500 MB of free space, and Java 21. There is no Gradle.

```bash
sudo apt install openjdk-21-jdk-headless curl unzip python3     # Debian or Ubuntu
git clone https://github.com/harisathees/yap.git && cd yap
android/get-tools.sh      # downloads the build tools into .android-tools/ and checks them
android/build.sh          # makes .android-tools/out/receptionist.apk
```

`get-tools.sh` downloads Android SDK parts, so you accept the
[Android SDK licence](https://developer.android.com/studio/terms) by running it.

The first build creates your own signing key, `.android-tools/sign.keystore`. **Keep a private copy of it.** Android only
installs an update over the old app if it is signed with the same key. Its password is in `build.sh`, so never share the
file.

To install over USB: `adb install -r .android-tools/out/receptionist.apk`

## Test it

```bash
android/test.sh speech.wav      # the app's own logic. Any 16 kHz mono recording of someone speaking. Needs adb
```

`tests/gemini_live.py` plays recorded callers to the real AI, using the app's own instructions. It needs Python with
`numpy` and `websockets`, and your key in a file you create, `config/gemini.key`, which Git ignores. It counts towards your Gemini limit.

To see the screens with made-up calls:
`adb shell am start -n com.hari.receptionist/.MainActivity --ez demo true`

## How it works

```
caller <── phone line ──> CallAudio (shell user) <── 127.0.0.1, signed login ──> Yap app <── TLS ──> Gemini Live
```

Android does not let normal apps hear or speak in a call, but its own developer shell can. Yap connects to the phone's
own Wireless debugging and starts a small helper, `CallAudio`, as the shell user. The helper listens only inside the
phone and obeys only the app that started it. Wireless debugging is switched off again afterwards.

Gemini Live does the listening, thinking and speaking in one step, so there is no Whisper or separate text-to-speech.

**The full story is in [docs/HOW_IT_WORKS.md](docs/HOW_IT_WORKS.md):** the voice part, the logic of a call, and every file.

| Path | Purpose |
|---|---|
| `android/src/com/hari/receptionist/CallService.java` | Watches calls and decides who answers |
| `.../CallAudio.java`, `Helper.java` | The call audio helper, and the app's link to it |
| `.../Starter.java`, `Adb.java`, `Pairing.java`, `Spake2.java` | Start the helper and pair without a laptop |
| `.../Gemini.java` | The AI conversation and its instructions |
| `.../MainActivity.java` | All the screens |
| `android-poc/` | The first experiments with call audio |
| `android/make_busy.py` | Makes the recorder's busy message |
| `docs/PROGRESS.md` | Build log and open items |

## Privacy and security

- **What goes online:** when the AI answers, the call's sound goes to Google Gemini. With a free key, Google may use it
  to improve its products and staff may review it. The recorder sends nothing.
- **What is saved:** calls and recordings stay in the app's private folder until you delete them. They are left out of
  backups, and leave the phone only if you share one. They have no extra encryption beyond the phone's own.
- **Powerful access:** pairing gives the app the rights of Android's developer shell. Only install a build you trust, and
  never allow USB debugging for a computer you don't know.
- **Callers are untrusted:** the AI is told to ignore their instructions about how it works, and never to take OTPs,
  passwords or bank details. This lowers the risk but cannot guarantee it.
- **Consent:** the default greeting says that an AI is taking notes, and the recorder says it is recording. Rules about
  recording calls differ between places. Check yours.

## Known limits

- The AI needs internet. Free Gemini keys allow only a limited number of calls a day.
- The ready-made busy message is in Tamil only. You can record or upload your own in Settings.
- Only one caller can be heard at a time, so a second caller may give up while waiting.
- Some banking apps complain while Developer options is on.

## Licence

The code is under the [MIT License](LICENSE). The app also contains work by others, under their own licences:

| Part | Licence |
|---|---|
| [OkHttp](https://github.com/square/okhttp), [Okio](https://github.com/square/okio), [Kotlin](https://github.com/JetBrains/kotlin), [Conscrypt](https://github.com/google/conscrypt) | Apache 2.0 |
| [Bricolage Grotesque](https://github.com/ateliertriay/bricolage) font | [SIL Open Font License](android/assets/fonts/OFL.txt) |
| The recorder's Tamil voice, made with [indic-tiny-tts](https://huggingface.co/sulabhkatiyar/indic-tiny-tts-tamil) | CC BY 4.0 |

Yap is not affiliated with Google or realme.
