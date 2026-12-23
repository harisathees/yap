import android.media.*;
import android.media.audiopolicy.AudioProductStrategy;
import java.io.*;
import java.nio.channels.FileLock;

/** Tries three ways of sending sound into an answered call: 1, 2 or 3 beeps, so the listener can say which arrived. */
class Speak {
    static final int RATE = 48000;  // what the phone-line output natively accepts, in stereo
    static AudioManager am; static AudioDeviceInfo line; static AudioProductStrategy strategy;

    static void p(String s) { System.out.println(s); System.out.flush(); }
    static AudioFormat fmt() { return new AudioFormat.Builder().setSampleRate(RATE).setEncoding(2).setChannelMask(12).build(); }
    static AudioAttributes attrs(int usage, int content) {
        AudioAttributes.Builder b = new AudioAttributes.Builder().setContentType(content);
        return (usage == 17 ? b.setSystemUsage(usage) : b.setUsage(usage)).build();
    }
    static void unpin() { if (strategy != null) try { am.removePreferredDeviceForStrategy(strategy); } catch (Throwable t) { p("unpin: " + t); } }

    static short[] beeps(int count) {
        short[] x = new short[(int) (RATE * 2 * (0.3 + count * 0.5))];
        for (int k = 0; k < count; k++) for (int i = 0; i < RATE * 0.3; i++) {
            int at = 2 * ((int) (RATE * (0.3 + k * 0.5)) + i);
            if (at + 1 < x.length) x[at] = x[at + 1] = (short) (10000 * Math.sin(2 * Math.PI * 700 * i / RATE));
        }
        return x;
    }

    static AudioTrack make(int way) {
        if (way != 2) return am.getCallUplinkInjectionAudioTrack(fmt());
        AudioTrack t = new AudioTrack(attrs(1, 2), fmt(), RATE, 1, 0);  // media sound, pointed at the phone line
        t.setPreferredDevice(line);
        return t;
    }

    static void attempt(int way) throws Exception {
        String[] names = {"", "official call channel", "media sound sent to the line", "phone line pinned in the audio system"};
        AudioTrack t = null; String result = "";
        try {
            if (way == 3) p("  pin accepted: " + am.setPreferredDeviceForStrategy(strategy, new AudioDeviceAttributes(line)));
            short[] x = beeps(way); int done = 0, restarts = 0;
            t = make(way); t.play();
            while (done < x.length) {
                int w = t.write(x, done, Math.min(3840, x.length - done));
                if (w > 0) { done += w; continue; }
                result += " err " + w;
                if (++restarts > 3) break;
                t.release(); Thread.sleep(150); t = make(way); t.play();
            }
            AudioDeviceInfo d = t.getRoutedDevice();
            Thread.sleep(700);
            p(way + " beep(s), " + names[way] + ": sent " + (100L * done / x.length) + "%, played " + t.getPlaybackHeadPosition() + " frames, target type "
              + (d == null ? "?" : d.getType()) + (result.isEmpty() ? "" : "," + result));
        } catch (Throwable e) { p(way + " beep(s), " + names[way] + ": FAILED " + e); }
        finally { if (t != null) t.release(); if (way == 3) unpin(); }
    }

    static void run(AudioManager m, boolean dry) throws Exception {
        am = m;
        FileLock lock = new RandomAccessFile("/data/local/tmp/callprobe.lock", "rw").getChannel().tryLock();
        if (lock == null) { p("another copy is already running"); return; }
        for (AudioDeviceInfo d : AudioManager.getDevicesStatic(2)) if (d.getType() == 18) line = d;
        for (AudioProductStrategy s : AudioManager.getAudioProductStrategies()) if (s.supportsAudioAttributes(attrs(17, 1))) strategy = s;
        p("phone line output found: " + (line != null) + ", call-assistant strategy found: " + (strategy != null));
        if (line == null || strategy == null) return;
        if (dry) { p("pin: " + am.setPreferredDeviceForStrategy(strategy, new AudioDeviceAttributes(line)) + ", unpin: " + am.removePreferredDeviceForStrategy(strategy)); return; }
        Runtime.getRuntime().addShutdownHook(new Thread(Speak::unpin));
        p("waiting up to 300 s for an answered call...");
        long end = System.currentTimeMillis() + 300000;
        while (am.getMode() != 2) { if (System.currentTimeMillis() > end) { p("no call"); return; } Thread.sleep(200); }
        p("call answered; beeps start in 5 s"); Thread.sleep(5000);
        for (int round = 1; round <= 2; round++) for (int way = 1; way <= 3; way++) {
            if (am.getMode() != 2) { p("call ended"); return; }
            attempt(way); Thread.sleep(2000);
        }
        p("finished");
    }
}
