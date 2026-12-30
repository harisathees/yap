package com.hari.receptionist;
import java.io.*; import java.util.*; import javax.sound.sampled.*;
/** Runs on the laptop: BusySoundTest speech.wav. The owner's recording is trimmed, made louder and gets a beep. */
public class BusySoundTest {
    static int bad; static void check(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) bad++; }
    static int at(byte[] b, int i) { return (short) ((b[2 * i] & 255) | (b[2 * i + 1] << 8)); }
    static byte[] make(short[] s, double gain, double before, double after) { Random r = new Random(1); int a = (int) (before * 24000), n = a + s.length + (int) (after * 24000); byte[] o = new byte[2 * n]; for (int i = 0; i < n; i++) { int v = (int) ((i >= a && i < a + s.length ? s[i - a] * gain : 0) + r.nextGaussian() * 8); o[2 * i] = (byte) v; o[2 * i + 1] = (byte) (v >> 8); } return o; }
    static int peak(byte[] b, int from, int to) { int p = 0; for (int i = from; i < to; i++) p = Math.max(p, Math.abs(at(b, i))); return p; }
    static short[] tone(int rate, double hz, double s) { short[] o = new short[(int) (rate * s)]; for (int i = 0; i < o.length; i++) o[i] = (short) (10000 * Math.sin(2 * Math.PI * hz * i / rate)); return o; }
    static boolean near(int a, int b, int by) { return Math.abs(a - b) <= by; }
    public static void main(String[] a) throws Exception {
        AudioInputStream in = AudioSystem.getAudioInputStream(new File(a[0])); byte[] w = in.readAllBytes(); double k = in.getFormat().getSampleRate() / 24000; short[] s = new short[(int) (w.length / 2 / k)]; for (int i = 0; i < s.length; i++) s[i] = (short) at(w, (int) (i * k));
        int top = 0; for (short v : s) top = Math.max(top, Math.abs(v)); byte[] x = BusySound.finish(make(s, 2500.0 / top, 3, 4)); check("speech is kept", x != null); int n = x.length / 2, beep = n - 12000;
        check("silence is cut off (" + n / 24000.0 + " s)", n < s.length + 24000 * 1.5 && n > s.length * 0.7); check("quiet speech is made louder", peak(x, 0, beep) > 20000 && peak(x, 0, beep) < 24000); check("ends with a beep", peak(x, beep, n) > 11000 && peak(x, beep, n) < 11700 && peak(x, beep - 7000, beep) == 0);
        check("silence is refused", BusySound.finish(make(new short[0], 1, 3, 3)) == null); check("a very short tap is refused", BusySound.finish(new byte[4000]) == null && BusySound.finish(new byte[0]) == null);
        short[] click = new short[2400]; Arrays.fill(click, (short) 9000); check("a click is refused", BusySound.finish(make(click, 1, 2, 2)) == null);
        for (int rate : new int[]{8000, 16000, 24000, 44100, 48000, 96000}) { byte[] f = BusySound.fit(tone(rate, 440, 2), 2 * rate, rate); check("a file at " + rate + " Hz keeps its length and volume", near(f.length / 2, 48000 + 7200, 2) && near(peak(f, 10000, 40000), 10000, 150) && peak(f, 0, 3500) == 0); }
        check("sounds too high for a call are removed", peak(BusySound.fit(tone(48000, 18000, 2), 96000, 48000), 10000, 40000) < 100);
        int sr = (int) in.getFormat().getSampleRate(); short[] orig = new short[w.length / 2]; for (int i = 0; i < orig.length; i++) orig[i] = (short) at(w, i); byte[] up = BusySound.finish(BusySound.fit(orig, orig.length, sr)); check("a speech file becomes a message", up != null && up.length / 2 > s.length * 0.7);
        short[] loud = tone(24000, 300, 2); byte[] whole = BusySound.finish(BusySound.fit(loud, loud.length, 24000)); check("the first word of a file is not cut", whole.length / 2 - 12000 - 7200 >= loud.length); 
        byte[] hush = new byte[1280]; short[] beep2 = tone(24000, 440, 1); byte[] msg = new byte[48000]; for (int i = 0; i < 24000; i++) { msg[2 * i] = (byte) beep2[i]; msg[2 * i + 1] = (byte) (beep2[i] >> 8); }
        int heard = 0; boolean right = true; for (int i = 0; i < 50; i++) { byte[] m = BusySound.mix(hush, msg, heard); for (int q = 0; q < 640; q++) { double want = heard + q < 15990 ? 10000 * Math.sin(2 * Math.PI * 440 * (heard + q) / 16000.0) : heard + q > 16010 ? 0 : at(m, q); right &= Math.abs(at(m, q) - want) < 150; } heard += 640; } check("our message is laid into the recording at the right speed", right);
        byte[] talk = new byte[640]; Arrays.fill(talk, (byte) 5); check("the reply is kept as it is after the message", Arrays.equals(BusySound.mix(talk, msg, 20000), talk)); System.exit(bad);
    }
}
