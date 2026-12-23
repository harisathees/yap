package com.hari.receptionist;

import android.content.Context;
import android.media.*;
import android.os.*;
import java.io.*;
import java.nio.file.*;
import java.util.function.Consumer;

/** What the recorder says before the beep: the owner's own recording, or one that comes with the app. */
class BusyMessage {
    static final int MAX_S = 20; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private volatile boolean on = true, keep; private final long began = SystemClock.elapsedRealtime();

    private static File file(Context c) { return c.getFileStreamPath("busy-own.pcm"); }
    static boolean own(Context c) { return file(c).length() > 2 * BusySound.RATE; }
    static void useDefault(Context c) { file(c).delete(); }
    static byte[] load(Context c) throws IOException {
        if (own(c)) try { return Files.readAllBytes(file(c).toPath()); } catch (IOException e) { }  // then use the one in the app
        try (InputStream in = c.getAssets().open(CallService.owner(c).equals("Hari") ? "busy.pcm" : "busy_any.pcm")) { return in.readAllBytes(); }
    }

    /** Records from the microphone until stop(). done gets "" or what went wrong; it is not called after cancel(). Needs RECORD_AUDIO. */
    static BusyMessage record(Context c, Consumer<String> done) {
        BusyMessage m = new BusyMessage(); new Thread(() -> { String r = m.take(c); if (m.keep) MAIN.post(() -> done.accept(r)); }, "busy-record").start(); return m;
    }
    void stop() { keep = true; on = false; }
    void cancel() { on = false; }
    int seconds() { return (int) (SystemClock.elapsedRealtime() - began) / 1000; }
    private String take(Context c) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); AudioRecord r = null;
        try {
            r = new AudioRecord(MediaRecorder.AudioSource.MIC, BusySound.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, BusySound.RATE);
            if (r.getState() != AudioRecord.STATE_INITIALIZED) { keep |= on; return "The microphone is not available"; }
            r.startRecording(); byte[] b = new byte[1920];
            while (on && o.size() < MAX_S * 2 * BusySound.RATE) { int n = r.read(b, 0, b.length); if (n < 0) { keep |= on; return "The microphone stopped"; } o.write(b, 0, n); }
            if (on) keep = true;  // reached the time limit
            if (!keep) return "";
            byte[] x = BusySound.finish(o.toByteArray()); if (x == null) return "I couldn't hear enough. Hold the phone closer and try again";
            File t = c.getFileStreamPath("busy-own.tmp"); Files.write(t.toPath(), x); Files.move(t.toPath(), file(c).toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); return "";
        } catch (IOException | RuntimeException e) { keep |= on; return "Could not record: " + e.getClass().getSimpleName(); }
        finally { if (r != null) r.release(); }
    }

    /** Plays the current message on the phone until it ends or cancel() is called. */
    static BusyMessage preview(Context c, Runnable done) {
        BusyMessage m = new BusyMessage();
        new Thread(() -> {
            AudioTrack t = null;
            try {
                byte[] x = load(c); t = new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(BusySound.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(9600).build(); t.play();
                for (int i = 0; m.on && i < x.length; i += 1920) if (t.write(x, i, Math.min(1920, x.length - i)) < 0) break;
                if (m.on) { t.stop(); Thread.sleep(250); }
            } catch (IOException | RuntimeException | InterruptedException e) { }
            finally { if (t != null) t.release(); }
            if (m.on) MAIN.post(done);
        }, "busy-play").start(); return m;
    }
}
