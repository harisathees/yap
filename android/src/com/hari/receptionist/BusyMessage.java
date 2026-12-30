package com.hari.receptionist;

import android.content.Context;
import android.media.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.nio.file.*;
import java.util.function.Consumer;

/** The owner's messages, recorded or from a sound file: what the recorder says before the beep, and what scheduled calls say. name is the file it is kept in. */
class BusyMessage {
    static final int MAX_S = 20, MAX_FILE = 40 << 20; static final String OWN = "busy-own.pcm"; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private volatile boolean on = true, keep; private final long began = SystemClock.elapsedRealtime();

    static boolean has(Context c, String name) { return c.getFileStreamPath(name).length() > 2 * BusySound.RATE; }
    static void delete(Context c, String name) { c.getFileStreamPath(name).delete(); }
    static byte[] read(Context c, String name) throws IOException { return Files.readAllBytes(c.getFileStreamPath(name).toPath()); }
    static void copy(Context c, String from, String to) throws IOException { save(c, to, read(c, from)); }
    /** The recorder's busy message: the owner's own, or the one in the app. */
    static byte[] load(Context c) throws IOException {
        if (has(c, OWN)) try { return read(c, OWN); } catch (IOException e) { }  // then use the one in the app
        try (InputStream in = c.getAssets().open(CallService.owner(c).equals("Hari") ? "busy.pcm" : "busy_any.pcm")) { return in.readAllBytes(); }
    }

    /** Records from the microphone until stop(). done gets "" or what went wrong; it is not called after cancel(). Needs RECORD_AUDIO. */
    static BusyMessage record(Context c, String name, Consumer<String> done) {
        BusyMessage m = new BusyMessage(); new Thread(() -> { String r = m.take(c, name); if (m.keep) MAIN.post(() -> done.accept(r)); }, "busy-record").start(); return m;
    }
    void stop() { keep = true; on = false; }
    void cancel() { on = false; }
    int seconds() { return (int) (SystemClock.elapsedRealtime() - began) / 1000; }
    private String take(Context c, String name) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); AudioRecord r = null;
        try {
            r = new AudioRecord(MediaRecorder.AudioSource.MIC, BusySound.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, BusySound.RATE);
            if (r.getState() != AudioRecord.STATE_INITIALIZED) { keep |= on; return "The microphone is not available"; }
            r.startRecording(); byte[] b = new byte[1920];
            while (on && o.size() < MAX_S * 2 * BusySound.RATE) { int n = r.read(b, 0, b.length); if (n < 0) { keep |= on; return "The microphone stopped"; } o.write(b, 0, n); }
            if (on) keep = true;  // reached the time limit
            if (!keep) return "";
            byte[] x = BusySound.finish(o.toByteArray()); if (x == null) return "I couldn't hear enough. Hold the phone closer and try again";
            save(c, name, x); return "";
        } catch (IOException | RuntimeException e) { keep |= on; return "Could not record: " + e.getClass().getSimpleName(); }
        finally { if (r != null) r.release(); }
    }
    private static void save(Context c, String name, byte[] x) throws IOException { File t = c.getFileStreamPath("message.tmp"); Files.write(t.toPath(), x); Files.move(t.toPath(), c.getFileStreamPath(name).toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }

    /** Uses a sound file from the phone. done gets "" or what went wrong; it is not called after cancel(), which keeps the old message. */
    static BusyMessage upload(Context c, String name, Uri from, Consumer<String> done) {
        BusyMessage m = new BusyMessage(); new Thread(() -> { String r = m.fetch(c, name, from); if (m.on) MAIN.post(() -> done.accept(r)); }, "busy-upload").start(); return m;
    }
    private String fetch(Context c, String name, Uri from) {
        File t = c.getFileStreamPath("busy-up.tmp");  // a copy first: files from online storage can't always be read out of order
        try {
            if (!"content".equals(from.getScheme())) throw new IOException("not from the file picker");
            try (InputStream in = c.getContentResolver().openInputStream(from); OutputStream o = new FileOutputStream(t)) {
                if (in == null) throw new IOException("nothing to read"); byte[] b = new byte[65536]; int n, all = 0;
                while (on && (n = in.read(b)) > 0) { if ((all += n) > MAX_FILE) return "That file is too big. Pick one of up to " + MAX_S + " seconds"; o.write(b, 0, n); }
            }
            byte[] raw = SoundFile.read(t, MAX_S, () -> on); if (raw == null) return "";
            byte[] x = BusySound.finish(raw); if (x == null) return "I couldn't hear enough in that file. Pick another one";
            if (on) save(c, name, x); return "";
        } catch (SoundFile.Bad e) { return e.getMessage(); }
        catch (IOException | RuntimeException e) { return "I can't read that file. Try an MP3, M4A or WAV"; }
        finally { t.delete(); }
    }

    /** Plays the message on the phone until it ends or cancel() is called. */
    static BusyMessage preview(Context c, String name, Runnable done) {
        BusyMessage m = new BusyMessage();
        new Thread(() -> {
            AudioTrack t = null;
            try {
                byte[] x = name.equals(OWN) ? load(c) : read(c, name); t = new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(BusySound.RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(9600).build(); t.play();
                for (int i = 0; m.on && i < x.length; i += 1920) if (t.write(x, i, Math.min(1920, x.length - i)) < 0) break;
                if (m.on) { t.stop(); Thread.sleep(250); }
            } catch (IOException | RuntimeException | InterruptedException e) { }
            finally { if (t != null) t.release(); }
            if (m.on) MAIN.post(done);
        }, "busy-play").start(); return m;
    }
}
