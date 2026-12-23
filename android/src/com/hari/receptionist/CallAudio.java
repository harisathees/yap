package com.hari.receptionist;

import android.content.AttributionSource;
import android.content.Context;
import android.content.ContextWrapper;
import android.media.*;
import android.os.Looper;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayDeque;

/** Runs as the shell user, started by Starter. Listens only inside the phone, and only obeys the app: the app must sign a
 *  fresh random number with the key whose public half was given on the command line. Streams the caller's voice out and plays the AI's voice to the caller. Stores nothing. */
public class CallAudio {
    static final int PORT = 28761, VERSION = 6;  // raise VERSION when this file or the messages change
    static final byte[] PURPOSE = "receptionist-helper:".getBytes();
    private static final int IN = 16000, OUT = 48000;
    private final ArrayDeque<byte[]> queue = new ArrayDeque<>();
    private int queued;             // bytes of 24 kHz mono waiting
    private volatile boolean on; private final Object awake = new Object();
    private boolean muted;
    private AudioManager am;
    private Thread listen, speak;

    static class ShellContext extends ContextWrapper {
        ShellContext(Context c) { super(c); }
        @Override public String getPackageName() { return "com.android.shell"; }
        @Override public String getOpPackageName() { return "com.android.shell"; }
        @Override public Context getApplicationContext() { return this; }
        @Override public AttributionSource getAttributionSource() { return new AttributionSource.Builder(2000).setPackageName("com.android.shell").build(); }
    }

    private static AudioManager audio() throws Exception {
        Class<?> at = Class.forName("android.app.ActivityThread");
        Constructor<?> k = at.getDeclaredConstructor(); k.setAccessible(true); Object t = k.newInstance();
        Field f = at.getDeclaredField("sCurrentActivityThread"); f.setAccessible(true); f.set(null, t);
        Field m = at.getDeclaredField("mSystemThread"); m.setAccessible(true); m.setBoolean(t, true);
        return AudioManager.class.getConstructor(Context.class).newInstance(new ShellContext((Context) at.getMethod("getSystemContext").invoke(t)));
    }

    private static final java.util.concurrent.atomic.AtomicInteger guests = new java.util.concurrent.atomic.AtomicInteger();
    private static volatile DataOutputStream out; private static Socket client;
    private static void reply(char kind, byte[] b) {
        DataOutputStream o = out; if (o == null) return;
        synchronized (o) { try { o.writeByte(kind); o.writeInt(b.length); o.write(b); o.flush(); } catch (IOException e) { } }
    }

    public static void main(String[] a) throws Exception {
        PublicKey app = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(java.util.Base64.getDecoder().decode(a[0])));
        ServerSocket server = new ServerSocket(); server.setReuseAddress(true); server.bind(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}), PORT));
        Looper.prepareMainLooper(); CallAudio c = new CallAudio(); c.am = audio(); c.am.setMicrophoneMute(false);  // in case the last helper died in a call
       
        Thread q = new Thread(() -> { try { while (true) { synchronized (c.awake) { while (!c.on) c.awake.wait(); } Thread.sleep(200); if (c.on) reply('Q', String.valueOf(c.queuedMs()).getBytes()); } } catch (InterruptedException e) { } });
        q.setDaemon(true); q.start(); Runtime.getRuntime().addShutdownHook(new Thread(c::stop));
        while (true) { final Socket s; try { s = server.accept(); } catch (IOException e) { if (server.isClosed()) Thread.sleep(5000); throw e; }  // closed on purpose: serve() is handing over and will exit
            if (guests.incrementAndGet() > 16) { guests.decrementAndGet(); s.close(); continue; }  // other apps can knock, but not pile up
            new Thread(() -> { try { c.serve(s, app, server, a[0]); } finally { guests.decrementAndGet(); } }).start(); }
    }
    private void serve(Socket s, PublicKey app, ServerSocket server, String key) {
        boolean mine = false;
        try (Socket x = s) {
            s.setSoTimeout(5000); s.setTcpNoDelay(true); DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream())); DataOutputStream o = new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
            byte[] nonce = new byte[32]; new SecureRandom().nextBytes(nonce); o.write(nonce); o.flush();
            int n = in.readInt(); if (n != 256) return; byte[] sig = new byte[n]; in.readFully(sig);
            Signature v = Signature.getInstance("SHA256withRSA"); v.initVerify(app); v.update(PURPOSE); v.update(nonce); if (!v.verify(sig)) return;
            int version = in.readInt(); String apk = in.readUTF();
            if (version != VERSION) {  // the app was updated: hand over to the new code
                if (!apk.matches("/data/app/[A-Za-z0-9_.=~/+-]+/base\\.apk")) return;
                stop(); server.close();
                new ProcessBuilder("sh", "-c", "CLASSPATH='" + apk + "' nohup setsid app_process /system/bin --nice-name=receptionist_audio com.hari.receptionist.CallAudio " + key + " >/dev/null 2>&1 </dev/null &").start().waitFor();
                System.exit(0);
            }
            synchronized (CallAudio.class) { if (client != null) client.close(); client = s; out = o; mine = true; }
            s.setSoTimeout(0); reply('R', new byte[0]);
            while (true) {
                int kind = in.readByte(), len = in.readInt(); if (len < 0 || len > 1 << 20) return; byte[] b = new byte[len]; in.readFully(b);
                if (kind == 'S') reply('E', start(b[0] == 1).getBytes("UTF-8")); else if (kind == 'P') play(b); else if (kind == 'F') flush(); else if (kind == 'X') stop(); else if (kind == 'C') new Thread(() -> reply('C', lines().getBytes())).start();
            }
        } catch (Exception e) { /* the app closed or died */ }
        finally { synchronized (CallAudio.class) { if (mine && client == s) { client = null; out = null; stop(); } } }
    }

    private static String lines() {
        try { Process p = new ProcessBuilder("dumpsys", "-t", "2", "telephony.registry").redirectErrorStream(true).start(); try (InputStream in = p.getInputStream()) { return Lines.read(new String(in.readAllBytes(), "UTF-8")); } } catch (IOException e) { return ""; }
    }

    synchronized String start(boolean muteMic) {
        stop();
        AudioRecord r = null; AudioTrack t = null; injected = false;
        try {
            for (int i = 0; i < 15 && am.getMode() != AudioManager.MODE_IN_CALL; i++) Thread.sleep(200);  // some phones are slow to switch
            if (am.getMode() != AudioManager.MODE_IN_CALL) return "not in a call";
            try { r = (AudioRecord) AudioManager.class.getMethod("getCallDownlinkExtractionAudioRecord", AudioFormat.class).invoke(am,
                new AudioFormat.Builder().setSampleRate(IN).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()); if (r != null && r.getState() != AudioRecord.STATE_INITIALIZED) { r.release(); r = null; } } catch (ReflectiveOperationException | RuntimeException e) { r = null; }
            if (r == null) r = new AudioRecord(MediaRecorder.AudioSource.VOICE_DOWNLINK, IN, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, IN);  // the older way, for other phones
            if (r.getState() != AudioRecord.STATE_INITIALIZED) throw new Exception("this phone does not share the caller's voice");
            AudioDeviceInfo line = null;
            for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if (d.getType() == AudioDeviceInfo.TYPE_TELEPHONY) line = d;
            if (line == null) for (AudioDeviceInfo d : (AudioDeviceInfo[]) AudioManager.class.getMethod("getDevicesStatic", int.class).invoke(null, 2))
                if (d.getType() == AudioDeviceInfo.TYPE_TELEPHONY) line = d;
            if (line == null) t = inject(); else {
            // On this Realme only a media track pointed at the phone line reaches the caller.
            t = new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(new AudioFormat.Builder().setSampleRate(OUT).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                .setBufferSizeInBytes(OUT * 4 / 5).build();
            if (!t.setPreferredDevice(line)) { t.release(); t = inject(); }
            }
            r.startRecording(); t.play();
            if (muteMic) { am.setMicrophoneMute(true); muted = true; }
        } catch (Throwable e) {
            if (r != null) r.release();
            if (t != null) t.release();
            Throwable c = e.getCause() == null ? e : e.getCause();
            return c.getClass().getSimpleName() + ": " + c.getMessage();
        }
        on = true; synchronized (awake) { awake.notifyAll(); }
        final AudioRecord rec = r; final AudioTrack track = t;
        listen = new Thread(() -> listenLoop(rec)); speak = new Thread(() -> speakLoop(track));
        listen.start(); speak.start();
        return "";
    }

    private void listenLoop(AudioRecord r) {
        byte[] b = new byte[IN * 2 / 25];  // 40 ms
        try { while (on) { int n = r.read(b, 0, b.length); if (n < 0) break; reply('A', java.util.Arrays.copyOf(b, n)); } }
        finally { r.release(); }
    }

    /** Android's own way to speak into a call. It fails on the Realme, but some other phones only have this one. */
    private AudioTrack inject() throws Exception {
        AudioTrack t = (AudioTrack) AudioManager.class.getMethod("getCallUplinkInjectionAudioTrack", AudioFormat.class).invoke(am, new AudioFormat.Builder().setSampleRate(OUT).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build());
        if (t == null || t.getState() != AudioTrack.STATE_INITIALIZED) throw new Exception("this phone does not let apps speak in calls"); injected = true; return t;
    }
    private volatile boolean injected;

    private void speakLoop(AudioTrack t) {
        short last = 0; byte[] silence = new byte[960];
        try {
            while (on) {
                byte[] p;
                synchronized (queue) { p = queue.poll(); if (p != null) queued -= p.length; }
                if (p == null) p = silence;  // keep the channel open between sentences
                short[] x = new short[p.length / 2 * 4];
                for (int i = 0; i + 1 < p.length; i += 2) {  // 24 kHz mono -> 48 kHz stereo
                    short s = (short) ((p[i] & 255) | (p[i + 1] << 8)); short mid = (short) ((last + s) / 2); int k = i * 2;
                    x[k] = x[k + 1] = mid; x[k + 2] = x[k + 3] = s; last = s;
                }
                if (t.write(x, 0, x.length) < 0) break;
                AudioDeviceInfo d = t.getRoutedDevice();
                if (!injected && d != null && d.getType() != AudioDeviceInfo.TYPE_TELEPHONY) { t.pause(); t.flush(); try { AudioTrack x2 = inject(); t.release(); t = x2; t.play(); } catch (Exception e) { break; } }  // never play the AI on the phone's own speaker
            }
        } finally { t.release(); }
    }

    void play(byte[] pcm) {
        synchronized (queue) {
            for (int i = 0; i < pcm.length; i += 960) { byte[] c = java.util.Arrays.copyOfRange(pcm, i, Math.min(i + 960, pcm.length)); queue.add(c); queued += c.length; }
        }
    }
    void flush() { synchronized (queue) { queue.clear(); queued = 0; } }
    int queuedMs() { synchronized (queue) { return speak != null && speak.isAlive() ? queued / 48 : -1; } }

    synchronized void stop() {
        on = false; flush();
        for (Thread t : new Thread[]{listen, speak}) if (t != null) try { t.join(600); } catch (InterruptedException e) { }
        listen = speak = null;
        if (muted) { am.setMicrophoneMute(false); muted = false; }
    }
}
