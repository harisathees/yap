# Progress (updated 2026-12-23)

## Update 2026-12-23: Android app (no laptop, no Bluetooth, no root)
- [x] `android-poc/`: real calls showed the Realme can hear the caller and speak to them; only a media track sent to the phone line works
- [x] `android/`: app using Shizuku + Gemini Live. Test version answered, talked, took a note and hung up by itself on a real call
- [x] `tests/gemini_live.py`: Tamil conversation, trick caller and OTP refusal with made-up speech (first sound after about 1 s)
- [x] Version 1.0 built: AI switch (any caller), recorder switch, call history with transcript, recordings, take over, start after reboot
- [x] Recorder silence detection: `android/test/EndpointerTest.java`, 7 cases with two voice samples
- [ ] Not yet seen on a real call: version 1.0, the recorder, playback, take over, screen locked and unplugged, phone restart
- User decision: any caller can be answered. The key is still a free one; the app shows a one-time notice that Google may review free-plan calls

## Update 2026-12-23: version 1.1, no Shizuku
- [x] User tested version 1.0 (AI and recorder) on real calls and reports it works
- [x] Own adb client (`Adb.java`, `AdbKey.java`, `Starter.java`), key format checked against Google's adb (`android/test/AdbKeyTest.java`)
- [x] Helper listens only on 127.0.0.1 and only obeys the app's signature
- [x] On the phone: started by itself after an app update, wireless debugging switched off again afterwards
- One-time setup: `adb tcpip 5555`, tap "Fix what is missing" in the app, Always allow, then `adb usb`
- [ ] Not yet seen: a real call on 1.1, start after a phone restart

- [x] Version 1.2: saved contact names in the list, call page and notifications (looked up on the phone, not stored or sent to the AI)

## Update 2026-12-23: versions 1.3 and 1.4
- [x] New look: tiles, live sound wave, avatars, filters, waveform for recordings (Bricolage Grotesque font, OFL)
- [x] Welcome tour: intro, owner's name, permissions with reasons, battery, call audio, Gemini key, switches
- [x] On-phone pairing without a laptop (`Spake2.java`, `Pairing.java`, `PairService.java`); maths checked by `android/test/Spake2Test.java`
- [x] The owner's name is used in the AI prompt; other owners get a busy message without a name
- [x] 1.5-1.7: renamed Yap; key box with an eye button; slim switches; editable greeting ("What I say")
- [x] Code review fixes: silent call if call audio stops while answering, second caller during a call, recordings and history survive a crash, faster helper handover
- [x] 1.8: a second caller who rings during a Yap call is recorded when the first call ends (`Lines.java`); if call audio drops, Yap keeps the caller up to 20 s and carries on
- [x] 1.8.2: security review (no copying to a new phone, Delete all removes damaged copies, limited helper connections). 1.9: App info page
- [x] 2.0: optimisation. Home wave rests after 8 s, helper sleeps between calls, R8 removes unused library code (`android/shrink.pro`), long call lists load in parts
- [x] 2.0: other phones. Fallback ways to hear (VOICE_DOWNLINK) and speak (uplink injection), auto-start and brand hints in the tour, Yap stops answering after call audio fails twice in a row. Fallbacks have never run: no other phone here
- [x] 2.1: no name in the code as a fallback; name can be changed in Settings
- [x] Repository set up as Yap: README, AGENTS.md, CLAUDE.md, `android/get-tools.sh`. The Bluetooth laptop version lives in its own repository
- [x] 3.8: Attend and Schedule tabs. Yap calls a number at a set time, waits until they pick up, plays the owner's message, records both sides and hangs up (`Plans.java`, `CallService.Dial`). NOT YET TRIED on a real call: dialling, noticing the pick-up, the message being heard, the recording
- [x] 3.8: no more false "needs Wi-Fi" warning when the helper restarts after an update without Wi-Fi
- [x] 3.7: a sound file can be uploaded as the busy message (Settings > Recorder's busy message). Reading MP3, M4A, WAV, FLAC and OGG files PASSED on the Realme, and the button was seen there with made-up data. Picking a file in the app and a real call are not yet tried
- [x] 3.6: the first page of the tour says what stays on the phone and what goes to Google
- [x] 3.5: the default AI greeting says every owner's name, followed by the polite அவர்கள் so the name needs no Tamil ending. The text was checked for names in English and Tamil letters; not yet heard from the live AI (the free Gemini limit was reached)
- [x] 3.4.1: the website moved to letyap.netlify.app, for updates and pairing help. The old address stopped working, so 3.4 and older cannot find updates by themselves: install 3.4.1 by hand
- [x] 3.4: robot icon (app, notifications, themed icons, website), light/dark button beside Settings on the home screen (follows the phone until tapped), Update card buttons no longer cut off
- [x] 3.3: checks the website for a newer version when opened, downloads and verifies it, and opens Android's Update question
- [x] 3.2: the default AI greeting fits any owner and has no name in it; an owner called Hari keeps the old one. The ready-made busy message already worked this way
- [x] 3.1: info button by the Gemini key in Settings, with steps, the link and the free limit
- [x] 3.0: contact photos in the call list and on the call page (tried with a drawn sample picture; real contact photos not checked)
- [x] 2.9: search on the home screen (names, numbers, notes, chat), and the Calls bar with search and filters stays at the top while scrolling
- [x] 2.8: the pairing code can be typed in the app, in split screen (notification kept as a backup). Built from reading Android's source; not yet tried on a phone
- [x] 2.7: "Know more" in the pairing step opens the pairing help on the website
- [x] 2.6: the pairing step checks for Wi-Fi and opens Android's Wi-Fi panel if there is none; it also names the line to tap 7 times for each phone brand (brand names not checked on those phones)
- [x] 2.5: Settings split into sections with headings, and pages keep their scroll position when they redraw
- [x] 2.4: longest call can be set (1 to 14 minutes), and the AI says goodbye 25 s before the limit (tested with the live AI, not on a real call)
- [x] 2.3: pop-up notifications when Yap needs Wi-Fi and when it is ready. PASSED on the Realme with Wi-Fi switched off and on: both appeared, call audio back in 14 s (over 60 s before the retry fix). Start after a phone restart PASSED on the Realme (user restart 17:33, call audio up about 2 minutes later)
- [x] 2.2: Share button on recordings (`ShareProvider.java`)
- [x] 2.2: the owner can record the busy message in their own voice (microphone used only on that screen). Not yet tried with a real microphone or call
- [ ] Not yet seen: these fixes in a real call, pairing on a real phone, the tour on a fresh install, any phone other than the Realme
