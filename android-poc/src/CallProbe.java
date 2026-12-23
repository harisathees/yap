import android.app.ActivityThread;
import android.content.*;
import android.media.*;
import android.os.*;
import java.lang.reflect.*;

/** Runs as the adb shell user. "check" asks Android if call audio is reachable; "test" waits for a call, measures the
 *  caller's level for 6 s (nothing is saved) and then plays beeps to the caller. It never answers or makes calls. */
public class CallProbe {
    static final int RATE = 16000;

    static class ShellContext extends ContextWrapper {
        ShellContext(Context c) { super(c); }
        @Override public String getPackageName() { return "com.android.shell"; }
        @Override public String getOpPackageName() { return "com.android.shell"; }
        @Override public Context getApplicationContext() { return this; }
        @Override public AttributionSource getAttributionSource() {
            return new AttributionSource.Builder(2000).setPackageName("com.android.shell").build();
        }
    }

    static AudioManager audio() throws Exception {
        Looper.prepareMainLooper();
        Constructor<ActivityThread> k = ActivityThread.class.getDeclaredConstructor(); k.setAccessible(true);
        ActivityThread t = k.newInstance();
        Field f = ActivityThread.class.getDeclaredField("sCurrentActivityThread"); f.setAccessible(true); f.set(null, t);
        Field s = ActivityThread.class.getDeclaredField("mSystemThread"); s.setAccessible(true); s.setBoolean(t, true);
        // by reflection: the real return type is the hidden ContextImpl
        return new AudioManager(new ShellContext((Context) ActivityThread.class.getMethod("getSystemContext").invoke(t)));
    }

    static AudioFormat format(int mask) {
        return new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(mask).build();
    }

    public static void main(String[] a) throws Exception {
        AudioManager am = audio();
        System.out.println("call audio reachable: " + am.isPstnCallAudioInterceptable() + ", audio mode: " + am.getMode());
        if (a.length > 0 && a[0].equals("speak")) { Speak.run(am, a.length > 1 && a[1].equals("dry")); System.exit(0); }
        if (a.length == 0 || !a[0].equals("test")) System.exit(0);

        System.out.println("waiting up to 120 s for an answered call..."); System.out.flush();
        long end = System.currentTimeMillis() + 120000;
        while (am.getMode() != AudioManager.MODE_IN_CALL) {
            if (System.currentTimeMillis() > end) { System.out.println("no call"); System.exit(1); }
            Thread.sleep(200);
        }
        Thread.sleep(1500);
        try {
            AudioRecord r = am.getCallDownlinkExtractionAudioRecord(format(AudioFormat.CHANNEL_IN_MONO));
            r.startRecording();
            AudioDeviceInfo d = r.getRoutedDevice();
            System.out.println("LISTEN: caller should talk now (6 s). source type " + (d == null ? "?" : d.getType()) + " (18 = phone line)"); System.out.flush();
            short[] b = new short[RATE / 10];
            for (int s = 0; s < 6; s++) {
                double sum = 0; int n = 0, peak = 0;
                for (int i = 0; i < 10; i++) {
                    int got = r.read(b, 0, b.length);
                    for (int j = 0; j < got; j++) { sum += (double) b[j] * b[j]; peak = Math.max(peak, Math.abs(b[j])); n++; }
                }
                System.out.printf("  second %d: level %.1f dBFS, peak %d, samples %d%n", s + 1, 20 * Math.log10(Math.max(Math.sqrt(sum / Math.max(n, 1)) / 32768, 1e-6)), peak, n);
            }
            r.stop(); r.release();
        } catch (Throwable t) { System.out.println("LISTEN failed: " + t); }
        try {
            AudioTrack t = am.getCallUplinkInjectionAudioTrack(format(AudioFormat.CHANNEL_OUT_MONO));
            short[] x = new short[RATE * 4];
            int[] tones = {440, 660, 880};
            for (int i = 0; i < x.length; i++) {
                double at = (double) i / RATE; int k = (int) (at / 0.45);
                if (at - k * 0.45 < 0.3) x[i] = (short) (9000 * Math.sin(2 * Math.PI * tones[k % 3] * at));
            }
            t.play();
            AudioDeviceInfo d = t.getRoutedDevice();
            System.out.println("SPEAK: playing beeps to the caller. target type " + (d == null ? "?" : d.getType()) + " (18 = phone line)"); System.out.flush();
            int w = t.write(x, 0, x.length); Thread.sleep(800); t.stop(); t.release();
            System.out.println("SPEAK: wrote " + w + " samples. Did the caller hear rising beeps?");
        } catch (Throwable t) { System.out.println("SPEAK failed: " + t); }
        System.exit(0);
    }
}
