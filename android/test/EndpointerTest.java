package com.hari.receptionist;
import java.nio.file.*; import java.util.*;
/** Runs on the laptop: EndpointerTest speech.wav (16 kHz mono) */
public class EndpointerTest {
    static byte[] noise(int ms, double db, int seed) { Random r = new Random(seed); byte[] b = new byte[ms * 32]; double a = Math.pow(10, db / 20) * 32768; for (int i = 0; i < b.length; i += 2) { int s = (int) (r.nextGaussian() * a); b[i] = (byte) s; b[i + 1] = (byte) (s >> 8); } return b; }
    static byte[] mix(byte[] a, double db, int seed) { byte[] n = noise(a.length / 32 + 1, db, seed), o = a.clone(); for (int i = 0; i + 1 < a.length; i += 2) { int s = (short) ((a[i] & 255) | (a[i + 1] << 8)) + (short) ((n[i] & 255) | (n[i + 1] << 8)); s = Math.max(-32768, Math.min(32767, s)); o[i] = (byte) s; o[i + 1] = (byte) (s >> 8); } return o; }
    static byte[] scale(byte[] a, double g) { byte[] o = a.clone(); for (int i = 0; i + 1 < a.length; i += 2) { int s = (int) (((short) ((a[i] & 255) | (a[i + 1] << 8))) * g); o[i] = (byte) s; o[i + 1] = (byte) (s >> 8); } return o; }
    static byte[] cat(byte[]... x) { int n = 0; for (byte[] b : x) n += b.length; byte[] o = new byte[n]; n = 0; for (byte[] b : x) { System.arraycopy(b, 0, o, n, b.length); n += b.length; } return o; }
    static int bad;
    static void check(String name, byte[] a, double lo, double hi, boolean spoke) {
        Endpointer e = new Endpointer(); double at = -1; for (int i = 0; i + 1280 <= a.length; i += 1280) if (e.feed(Arrays.copyOfRange(a, i, i + 1280))) { at = (i + 1280) / 32000.0; break; }
        boolean ok = at >= lo && at <= hi && e.spoke() == spoke; if (!ok) bad++; System.out.printf("%s %-34s hang up at %.1f s (expected %.1f-%.1f), spoke %b%n", ok ? "PASS" : "FAIL", name, at, lo, hi, e.spoke());
    }
    public static void main(String[] a) throws Exception {
        byte[] w = Files.readAllBytes(Paths.get(a[0])), v = Arrays.copyOfRange(w, 44, w.length - (w.length % 2)); double s = v.length / 32000.0; byte[] zero = new byte[32 * 20000];
        check("speech, silent line", cat(v, zero), s + 3, s + 4.5, true);
        check("speech, 3 s thinking pause, speech", cat(v, new byte[32 * 3000], v, zero), 2 * s + 6, 2 * s + 7.5, true);
        check("nobody speaks", zero, 7.9, 8.2, false);
        check("noisy line, nobody speaks", noise(20000, -38, 1), 7.9, 8.6, false);
        check("speech on a noisy line", mix(cat(v, zero), -42, 2), s + 3, s + 4.6, true);
        check("quiet speech", cat(scale(v, 0.2), zero), s + 2.8, s + 4.5, true);
        byte[] l = v; while (l.length < 32 * 130000) l = cat(l, v); check("never stops talking", l, 119.9, 120.2, true);
        System.exit(bad);
    }
}
