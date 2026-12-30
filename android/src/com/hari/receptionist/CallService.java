package com.hari.receptionist;

import android.app.*;
import android.content.*;
import android.os.*;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;
import android.util.Log;
import java.io.*;

/** Watches incoming calls (Session): the AI answers if its switch is on; otherwise, or if the AI fails, the recorder can take a message. Also makes the scheduled calls (Dial). */
public class CallService extends Service implements Helper.Events {
    static volatile String status = "Off"; static volatile boolean running, onCall; static volatile CallService self;
    static final int IDLE_MS = 45000, AI_GRACE_MS = 6000, RING_MS = 50000;
    private final Handler h = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs; private TelecomManager tm; private PowerManager.WakeLock wake;
    private Helper audio; private boolean audioReady, inCall; private volatile boolean ringing; private volatile Session session; private volatile Dial dial; private boolean cutAgain; private android.media.AudioManager phone; private String waiting;  // number of a second caller who is ringing during a call, or null

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", MODE_PRIVATE); }
    /** The name typed in the welcome tour or in Settings, or "" before that. */
    static String owner(Context c) {
        SharedPreferences p = prefs(c); if (!p.contains("name") && (p.getBoolean("welcomed", false) || ai(c) || record(c))) p.edit().putString("name", "Hari").apply();  // versions before 2.1 did not save the first owner's name
        return p.getString("name", "");
    }
    static String words(Context c) { return prefs(c).getString("words", ""); }
    /** Longest call in minutes. Gemini itself stops at 15. */
    static int longest(Context c) { return Math.max(1, Math.min(14, prefs(c).getInt("longest", 4))); }
    static boolean ai(Context c) { return prefs(c).getBoolean("ai", false); }
    static boolean record(Context c) { return prefs(c).getBoolean("record", false); }
    /** Something needs call audio: a switch is on, or a call is scheduled. */
    static boolean needed(Context c) { return ai(c) || record(c) || Plans.any(c); }
    static void sync(Context c) {
        Intent i = new Intent(c, CallService.class);
        if (needed(c)) { try { c.startForegroundService(i); } catch (IllegalStateException e) { Log.w("Receptionist", "could not start", e); } } else c.stopService(i);
    }

    @Override public void helperReady() { audioReady = true; fails = 0; tellReady(); if (session == null) idle(); else if (session.live) session.openAudio(); else session.answer(); plans(); }
    private int fails;
    /** A notification that pops up, unlike the quiet status one. */
    private void alert(String title, String text, Intent tap) {
        getSystemService(NotificationManager.class).notify(2, new Notification.Builder(this, "alert").setSmallIcon(R.drawable.ic_stat).setAutoCancel(true).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
            .setContentIntent(tap == null ? open(this) : PendingIntent.getActivity(this, 2, tap, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).build());
    }
    private void tellReady() {
        if (!prefs.getBoolean("tellReady", false)) return; prefs.edit().remove("tellReady").remove("toldProblem").apply();
        if (prefs.getInt("audioFails", 0) < 2) alert("Yap is ready", ready(), null);
    }
    private String ready() { return ai(this) ? (record(this) ? "AI is answering calls, recorder is the backup" : "AI is answering calls") : record(this) ? "Recorder answers calls you miss" : "Ready for your scheduled calls"; }
    /** Call audio could not start. Tell the owner once, and again when it works. */
    private void trouble(String why) {
        fails++; boolean wifi = why.startsWith("Connect to Wi-Fi"), allow = why.startsWith("Allow"); if (!wifi && !allow && fails < 3) return;
        h.postDelayed(() -> {  // the phone often finds its Wi-Fi by itself within seconds
            if (!running || audio != null || wifi && starting || prefs.getBoolean("toldProblem", false)) return; prefs.edit().putBoolean("toldProblem", true).putBoolean("tellReady", true).apply();
            if (wifi) alert("Yap needs Wi-Fi to start", "Calls are not being answered yet. Connect to Wi-Fi once. It doesn't need internet.", new Intent(android.provider.Settings.Panel.ACTION_WIFI)); else alert("Yap is not answering calls", why, null);
        }, wifi ? 12000 : 0);
    }
    /** While a second person rings, look every second which calls are left: Android does not announce it when the first one ends. */
    private final Runnable watch = new Runnable() { public void run() {
        if (waiting == null) return;
        if (audio != null) audio.askLines(); else if (phone.getMode() == android.media.AudioManager.MODE_RINGTONE) next("caller hung up");
        h.postDelayed(this, 1000);
    } };
    @Override public void lines(String s) {
        int x = Lines.state(s); if (x == Lines.UNKNOWN && phone.getMode() == android.media.AudioManager.MODE_RINGTONE) x = Lines.ONLY_RINGING;
        if (cutAgain) { cutAgain = false; if (x == Lines.SECOND_GAVE_UP) cut(); }
        if (dial != null) { if (x == Lines.SWITCHED) dial.end("You took another call"); else if (waiting == null || x != Lines.ONLY_RINGING) dial.lines(s); }
        if (x == Lines.SWITCHED && session != null && session.live) { session.end("you took another call"); return; }
        if (waiting != null && x == Lines.ONLY_RINGING) { next(session != null && !session.leaving.isEmpty() ? session.leaving : "caller hung up"); return; }
        if (session != null && !session.leaving.isEmpty()) session.leave();
    }
    /** The first call is over and the second caller still rings. After a call Yap took, the recorder answers at once; after your own call, the phone rings as usual first. */
    private void next(String why) {
        String number = waiting; boolean mine = session != null && session.live; waiting = null; h.removeCallbacks(watch); if (session != null) session.end(why); if (dial != null) dial.end("");
        inCall = false; ringing = true; session = new Session(mine); session.call.number = number;
    }
    @Override public void started(String error) { if (session != null) session.started(error); else if (dial != null) dial.started(error); }
    @Override public void caller(byte[] pcm) { Session x = session; if (x != null) x.caller(pcm); Dial d = dial; if (d != null) d.hear(pcm); }
    @Override public void queued(int ms) { if (session != null) session.queue = ms; if (dial != null) dial.queued(ms); }
    @Override public void helperGone() {
        audioReady = false; audio = null; if (session != null) session.audioLost(); if (dial != null) dial.hangUp("Call audio stopped during the call");
        say("Call audio stopped. Starting it again"); retry(1000);
    }
    private void retry(long ms) { h.removeCallbacks(again); h.postDelayed(again, ms); }
    private boolean starting; private long gap = 30000;
    private final Runnable again = () -> { if (running && audio == null && !starting) helper(); };
    private final android.net.ConnectivityManager.NetworkCallback wifi = new android.net.ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(android.net.Network n) { h.post(() -> { if (audio == null) { gap = 30000; if (session == null) say("Wi-Fi connected. Starting call audio"); retry(3000); } }); }
    };
    /** Connects to the helper, starting it first if it is not running (after a phone restart). */
    private void helper() {
        starting = true;
        new Thread(() -> {
            Helper x = null; String problem = "";
            try { x = link(1); } catch (Exception e) { problem = Starter.start(this); if (problem.isEmpty()) try { x = link(12); } catch (Exception e2) { problem = "Call audio did not start"; Log.w("Receptionist", "helper", e2); } }
            final Helper got = x; final String why = problem;
            h.post(() -> {
                starting = false; if (!running) { if (got != null) got.close(); return; }
                if (got != null) { audio = got; gap = 30000; helperReady(); } else { say(why); trouble(why); retry(gap); gap = Math.min(gap * 2, 900000); }
            });
        }, "helper-start").start();
    }
    private Helper link(int tries) throws Exception {
        for (int i = 1; ; i++) try { return new Helper(Starter.key(this), getPackageCodePath(), h, this); } catch (IOException e) { if ("the helper is restarting".equals(e.getMessage())) tries = 12; if (i >= tries) throw e; Thread.sleep(500); }
    }
    static void startNow() { CallService c = self; if (c != null) c.h.post(() -> { c.gap = 30000; if (c.audio == null) c.retry(0); }); }
    private void idle() {
        if (session != null || dial != null) return;
        if (!audioReady) return;
        if (prefs.getInt("audioFails", 0) > 1) { say("Not answering: call audio does not work on this phone. Turn a switch off and on to try again"); return; }
        say(ready());
    }

    private final BroadcastReceiver calls = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String state = i.getStringExtra(TelephonyManager.EXTRA_STATE), number = i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
            if (TelephonyManager.EXTRA_STATE_RINGING.equals(state)) {
                if (inCall) { if (number != null && !number.isEmpty() || waiting == null) waiting = number == null ? "" : number; h.removeCallbacks(watch); h.postDelayed(watch, 1000); return; }  // a second call during a call
                ringing = true; if (session == null) session = new Session();
                if (number != null && !number.isEmpty()) session.call.number = number;  // Android sends this twice, first without the number
            } else if (TelephonyManager.EXTRA_STATE_OFFHOOK.equals(state)) {
                ringing = false; inCall = true; if (waiting != null) { waiting = null; h.postDelayed(() -> { if (audio != null && session != null && session.live) audio.askLines(); }, 700); }  // the second caller gave up, or you took that call
                if (dial != null) dial.off = true; if (session != null) session.offhook();
            } else { ringing = inCall = false; waiting = null; cutAgain = false; if (dial != null && dial.off) dial.end(""); if (session != null) session.end(session.live ? "caller hung up" : session.why()); h.postDelayed(CallService.this::plans, 4000); }
        }
    };

    @Override public void onCreate() {
        prefs = prefs(this); tm = getSystemService(TelecomManager.class); running = true; self = this;
        phone = getSystemService(android.media.AudioManager.class); inCall = phone.getMode() == android.media.AudioManager.MODE_IN_CALL;
        wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "receptionist:call"); wake.setReferenceCounted(false); CallStore.recover(this);
        Plans.interrupted(this); channels(this);
        startForeground(1, note("Starting"));
        registerReceiver(calls, new IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)); helper(); h.postDelayed(() -> say(status), 4000);  // just after an update, Android clears our notification
        getSystemService(android.net.ConnectivityManager.class).registerNetworkCallback(new android.net.NetworkRequest.Builder().addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI).build(), wifi);
    }
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && "takeover".equals(i.getAction())) { if (session != null && session.live) session.end("you took over the call"); if (dial != null) dial.end("You took over the call"); } else { idle(); plans(); }
        return START_STICKY;
    }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onDestroy() {
        if (session != null) { if (session.live) { waiting = null; session.leaving = ""; session.hangUp("switched off"); } else session.end("switched off"); }
        if (dial != null) dial.hangUp("Yap was switched off");
        unregisterReceiver(calls); getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(wifi); running = false; self = null; status = "Off"; prefs.edit().remove("tellReady").remove("toldProblem").apply(); getSystemService(NotificationManager.class).cancel(2); h.removeCallbacksAndMessages(null); if (audio != null) audio.close();
    }
    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("on", "Status", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("alert", "Yap needs you, and Yap is ready", NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel("new", "New messages", NotificationManager.IMPORTANCE_DEFAULT));
    }
    static PendingIntent open(Context c) { return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE); }
    private Notification note(String s) {
        Notification.Builder b = new Notification.Builder(this, "on").setSmallIcon(R.drawable.ic_stat).setContentTitle("Yap").setContentText(s).setOngoing(true).setContentIntent(open(this));
        if (onCall) b.addAction(new Notification.Action.Builder(null, "Take over the call", PendingIntent.getService(this, 1, new Intent(this, CallService.class).setAction("takeover"), PendingIntent.FLAG_IMMUTABLE)).build());
        return b.build();
    }
    private void say(String s) { status = s; getSystemService(NotificationManager.class).notify(1, note(s)); }

    private void cut() { try { tm.endCall(); } catch (SecurityException e) { } }
    /** A notification about a scheduled call. */
    static void told(Context c, CallStore.Call x, String title) {
        channels(c); String n = Contacts.name(c, x.number);
        c.getSystemService(NotificationManager.class).notify((int) (x.time / 1000), new Notification.Builder(c, "new").setSmallIcon(R.drawable.ic_stat).setAutoCancel(true).setContentTitle(title + (n.isEmpty() ? x.number : n)).setContentText(x.note).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open(c)).build());
    }
    /** Makes a scheduled call if one is due and the phone is free. If not, the alarm comes back every minute until it is too late. */
    private void plans() {
        if (!running || dial != null) return; Plans.tidy(this); Plans.Plan p = Plans.due(this); if (p == null) return;
        if (inCall || ringing || session != null || phone.getMode() != android.media.AudioManager.MODE_NORMAL) { Plans.why = "your phone was in use"; return; }
        if (audio == null) { Plans.why = "call audio was not running. Connect to Wi-Fi once"; if (!starting) retry(0); return; }
        Plans.why = ""; byte[] words; try { words = BusyMessage.read(this, p.file()); } catch (IOException e) { Plans.failed(this, p, "Not called: the message is missing"); sync(this); return; }
        dial = new Dial(p, words); dial.go();
    }

    /** One scheduled call: dial, wait until they pick up, play the owner's message, record the reply, hang up. Main thread, except hear(). */
    private class Dial {
        final Plans.Plan plan; final byte[] words; final CallStore.Call call = new CallStore.Call(); final Endpointer ends = new Endpointer(); final int limit = longest(CallService.this) * 60000;
        volatile Recorder rec; volatile boolean done, up, listening; volatile int at = -1; boolean off, sound, played; int blind; long began;

        Dial(Plans.Plan p, byte[] w) { plan = p; words = w; call.time = System.currentTimeMillis(); call.number = p.number; call.kind = "out"; }
        void go() {
            plan.calling = true; Plans.put(CallService.this, plan); getSystemService(NotificationManager.class).cancel("plan", (int) plan.id); wake.acquire(limit + 120000); onCall = true; say("Calling. Waiting for them to pick up");
            try {
                if (getSystemService(TelephonyManager.class).isEmergencyNumber(plan.number)) { end("Not called: this is an emergency number"); return; }
                Bundle b = new Bundle(); if (tm.getDefaultOutgoingPhoneAccount("tel") == null && !tm.getCallCapablePhoneAccounts().isEmpty()) b.putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, tm.getCallCapablePhoneAccounts().get(0));  // two SIMs and no favourite: Android would stop to ask which
                tm.placeCall(android.net.Uri.fromParts("tel", plan.number, null), b);
            } catch (SecurityException e) { end("Not called: allow Yap to make phone calls"); return; } catch (RuntimeException e) { end("Not called: the phone refused"); return; }
            h.postDelayed(() -> { if (!done && !inCall) end("Not called: the phone did not dial"); }, 10000); h.postDelayed(() -> { if (!up) hangUp(""); }, RING_MS); h.postDelayed(this::ask, 1000);
        }
        /** Android does not tell apps when the other person picks up, but the helper can see it. */
        private void ask() { if (done || up) return; if (audio != null) audio.askLines(); h.postDelayed(this::ask, 500); }
        void lines(String s) {
            if (done || up || !inCall) return;
            if (Lines.picked(s)) {
                up = true; began = SystemClock.elapsedRealtime(); say("They picked up"); audio.start(true);
                h.postDelayed(() -> { if (!sound) hangUp("They picked up, but call audio did not start"); }, 8000); h.postDelayed(() -> hangUp(""), limit);
            } else if (Lines.state(s) == Lines.UNKNOWN && ++blind > 10) hangUp("This phone does not tell me when someone picks up");
        }
        void started(String error) {
            if (done || sound) return; if (!error.isEmpty()) { Log.w("Receptionist", "dial audio: " + error); hangUp("They picked up, but I couldn't play your message"); return; }
            sound = true; try { rec = new Recorder(getFileStreamPath("out-" + call.time + ".wav")); } catch (IOException e) { Log.w("Receptionist", "no recording", e); }
            h.postDelayed(() -> {  // give them time to say hello
                if (done || audio == null) return; say("Playing your message"); at = 0; audio.play(words);
                h.postDelayed(() -> { if (done) return; played = listening = true; say("Recording the reply"); }, words.length / 48 + 400);
            }, 1200);
        }
        void queued(int ms) { if (sound && ms < 0) hangUp("They picked up, but the speaking channel closed"); }
        void hear(byte[] pcm) {  // helper thread
            Recorder r = rec; if (done || r == null) return; int p = at; if (p < 0) r.write(pcm); else { r.write(BusySound.mix(pcm, words, p)); at = p + pcm.length / 2; }
            if (listening && ends.feed(pcm)) { listening = false; h.post(() -> hangUp("")); }
        }
        void hangUp(String why) { if (done) return; cut(); if (waiting != null && audio != null) { cutAgain = true; h.postDelayed(() -> { if (cutAgain && audio != null) audio.askLines(); }, 1500); } end(why); }  // with a second caller ringing, Android may turn that one away first
        /** why: what went wrong, or "" for a normal end. */
        void end(String why) {
            if (done) return; done = true; dial = null; onCall = listening = false; if (up && audio != null) audio.stop();
            if (up) call.seconds = (int) ((SystemClock.elapsedRealtime() - began) / 1000);
            if (rec != null) { rec.close(); if (rec.seconds() > 0) { call.recording = rec.file.getName(); call.seconds = rec.seconds(); } else rec.file.delete(); }
            boolean again = !up && why.isEmpty() && plan.retry && !plan.second;
            call.note = !why.isEmpty() ? why : !up ? again ? "Didn't pick up. I'll try once more in 5 minutes" : "Didn't pick up" : !played ? "Picked up, but hung up before your message ended" : ends.spoke() ? "Your message was played, and they replied" : "Your message was played. No reply";
            if (!CallStore.add(CallService.this, call)) Log.w("Receptionist", "could not save the call");
            if (again) { plan.second = true; plan.calling = plan.warned = false; plan.time = System.currentTimeMillis() + PlanRule.AGAIN_MS; Plans.put(CallService.this, plan); } else Plans.remove(CallService.this, plan.id);
            told(CallService.this, call, "Your call to "); Log.i("Receptionist", "scheduled call ended, picked up: " + up + ", played: " + played); idle(); if (session == null && wake.isHeld()) wake.release();
            h.post(() -> { if (running) sync(CallService.this); });
        }
    }

    private class Session implements Gemini.Events {
        final CallStore.Call call = new CallStore.Call(); final boolean mayRecord = record(CallService.this), useAi; final int limit = longest(CallService.this) * 60000;
        volatile Gemini ai; volatile boolean live, recording, turnOver; volatile Recorder rec; final Endpointer ends = new Endpointer();
        boolean ready, waited, answering, aiFailed, voicemail, finished; String problem = ""; int queue; long touched, began;
        volatile boolean done; boolean opened, sound; String leaving = ""; final Runnable tick = this::tick;

        Session() { this(false); }
        Session(boolean second) {  // second: this caller has been ringing during a call Yap took, so do not make them wait
            useAi = ai(CallService.this) && !(second && mayRecord);
            call.time = System.currentTimeMillis(); wake.acquire(limit + 120000); say("Phone is ringing");
            int wait = second ? 1500 : 1000 * prefs.getInt("delay", 10);
            if (useAi) {
                h.postDelayed(() -> { if (!done && ringing) ai = new Gemini(prefs.getString("key", ""), owner(CallService.this), words(CallService.this), this); }, Math.max(0, wait - 4000));
                h.postDelayed(() -> { waited = true; answer(); }, wait);
                h.postDelayed(() -> { if (!ready) { problem = "Gemini was too slow"; aiFailed = true; answer(); } }, wait + AI_GRACE_MS);
            } else h.postDelayed(() -> { waited = true; answer(); }, second ? 1500 : 1000 * prefs.getInt("recordDelay", 20));
        }
        void answer() {  // if neither the AI nor the recorder can take it, the phone just keeps ringing
            if (done || !waited || !ringing || answering || !audioReady || prefs.getInt("audioFails", 0) > 1) return;
            if (useAi && ready && !aiFailed) voicemail = false; else if (mayRecord && (!useAi || aiFailed)) voicemail = true; else return;
            answering = true;
            try { tm.acceptRingingCall(); } catch (SecurityException e) { end("no permission to answer"); }
        }
        String why() { return answering ? "the phone refused to answer" : !audioReady ? "not answered: call audio is not running" : !waited ? "caller hung up before it was answered" : "not answered: " + (problem.isEmpty() ? "Gemini was not ready" : problem); }
        void offhook() {
            if (!answering) { end("you answered"); return; }
            if (live) return;
            live = onCall = true; began = SystemClock.elapsedRealtime(); h.postDelayed(() -> { if (audio == null) audioLost(); else openAudio(); }, 700);
            h.postDelayed(() -> { if (touched == 0 && audio != null) hangUp("call audio did not start"); }, 8000);
            h.postDelayed(() -> { if (!done && !voicemail && !finished && ai != null) ai.wrapUp(); }, limit - 25000); h.postDelayed(() -> hangUp("time limit"), limit);
        }
        void openAudio() { if (done || !live || opened || audio == null) return; opened = true; audio.start(prefs.getBoolean("mute", true)); }
        void audioLost() {  // the helper usually comes back within seconds, so keep the caller for a while
            opened = false; queue = 0; if (!live || done) return;
            say("Call audio stopped. Trying to get it back"); h.removeCallbacks(tick); h.postDelayed(() -> { if (audio == null) hangUp("call audio stopped"); }, 20000);
        }
        void started(String error) {
            if (done) return;
            if (!error.isEmpty()) { audioFailed(); hangUp("audio: " + error); return; }
            boolean again = touched > 0; touched = SystemClock.elapsedRealtime();
            if (voicemail && rec != null) say("Taking a recorded message"); else if (voicemail) startRecorder(); else { say("AI is talking to a caller"); if (!again) ai.greet(); else if (!finished) ai.resume(); }
            h.removeCallbacks(tick); h.postDelayed(tick, 1000);
        }
        void startRecorder() {  // busy message, beep, then record until the caller goes silent
            voicemail = true; call.kind = "voicemail"; if (audio == null) { if (ai != null) ai.close(); return; }  // started() comes back here when the sound returns
            say("Taking a recorded message"); audio.flush();
            if (ai != null) ai.close();
            byte[] busy;
            try { busy = BusyMessage.load(CallService.this); } catch (IOException e) { hangUp("busy message missing"); return; }
            audio.play(busy);
            h.postDelayed(() -> {
                if (done || rec != null) return;
                try { rec = new Recorder(getFileStreamPath("rec-" + call.time + ".wav")); recording = true; } catch (IOException e) { hangUp("could not save the recording"); }
            }, busy.length / 48 + 500);
        }
        void caller(byte[] pcm) {  // helper thread
            if (!live) return;
            if (recording) { rec.write(pcm); if (ends.feed(pcm)) { recording = false; h.post(() -> hangUp("message recorded")); } }
            else if (!voicemail && ai != null) ai.hear(pcm, pcm.length);
        }
        void audioFailed() { int n = prefs.getInt("audioFails", 0) + 1; prefs.edit().putInt("audioFails", n).apply(); if (n == 2) alert("Yap stopped answering calls", "Call audio failed twice in a row. Open Yap and turn a switch off and on to try again.", null); }  // after two in a row, stop answering: cutting callers off is worse than ringing
        void tick() {
            if (done || !leaving.isEmpty()) return;
            if (queue < 0) { audioFailed(); hangUp("the speaking channel closed"); return; }
            if (!voicemail) {
                if (queue > 0) touched = SystemClock.elapsedRealtime();
                if (finished && turnOver && queue == 0) { h.postDelayed(() -> hangUp("message taken"), 800); return; }
                if (SystemClock.elapsedRealtime() - touched > (finished ? 3000 : IDLE_MS)) { hangUp("caller went silent"); return; }
            }
            if (!sound && queue >= 0 && SystemClock.elapsedRealtime() - began > 4000) { sound = true; if (prefs.getInt("audioFails", 0) > 0) prefs.edit().putInt("audioFails", 0).apply(); }
            h.postDelayed(tick, 300);
        }
        void hangUp(String why) {
            if (done || !leaving.isEmpty()) return;
            if (waiting == null) { cut(); end(why); return; }
            leaving = why; if (audio != null) audio.askLines(); h.postDelayed(this::leave, 2500);  // if this caller has just left, hanging up would reject the second one
        }
        void leave() {
            if (done) return; if (phone.getMode() == android.media.AudioManager.MODE_RINGTONE && waiting != null) { next(leaving); return; }
            cut(); if (waiting != null) next(leaving); else end(leaving);
        }
        void end(String why) {
            if (done) return;
            done = true; session = null; recording = false; onCall = false; if (ai != null) ai.close(); if (live && audio != null) audio.stop();
            if (live) {
                call.seconds = (int) ((SystemClock.elapsedRealtime() - began) / 1000);
                if (rec != null) { rec.close(); if (ends.spoke()) { call.recording = rec.file.getName(); call.seconds = rec.seconds(); } else rec.file.delete(); }
                if (!CallStore.add(CallService.this, call)) Log.w("Receptionist", "could not save the call");
                String saved = Contacts.name(CallService.this, call.number);
                boolean msg = !call.note.isEmpty() || !call.recording.isEmpty() || call.lines.length() > 1;
                if (msg) getSystemService(NotificationManager.class).notify((int) (call.time / 1000), new Notification.Builder(CallService.this, "new").setSmallIcon(R.drawable.ic_stat).setAutoCancel(true)
                    .setContentTitle((call.recording.isEmpty() ? "New message from " : "New recording from ") + (call.number.isEmpty() ? "a private number" : saved.isEmpty() ? call.number : saved))
                    .setContentText(call.note.isEmpty() ? "Tap to open" : call.note).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open(CallService.this)).build());
            }
            Log.i("Receptionist", "call ended: " + why); prefs.edit().putString("last", why).apply(); idle(); if (wake.isHeld()) wake.release();
        }
        @Override public void ready() { h.post(() -> { ready = true; answer(); }); }
        @Override public void audio(byte[] p) { Helper a = audio; if (a != null && live && !done && !voicemail) { turnOver = false; a.play(p); } }
        @Override public void interrupted() { Helper a = audio; if (a != null && !voicemail) a.flush(); }
        @Override public void heard(String t) { h.post(() -> { call.say("caller", t); touched = SystemClock.elapsedRealtime(); }); }
        @Override public void said(String t) { h.post(() -> call.say("ai", t)); }
        @Override public void turnDone() { h.post(() -> turnOver = true); }
        @Override public void finish(String c, String m) { h.post(() -> { call.name = c.trim(); call.note = m.trim(); finished = true; }); }
        @Override public void failed(String why) {
            h.post(() -> {
                if (done) return;
                problem = why; aiFailed = true; Log.w("Receptionist", "AI: " + why);
                if (!live) answer(); else if (!voicemail) { if (mayRecord && !finished) startRecorder(); else hangUp(why); }
            });
        }
    }
}
