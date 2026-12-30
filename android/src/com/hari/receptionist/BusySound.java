package com.hari.receptionist;

import java.util.Arrays;

/** Turns the owner's raw recording, or a file they picked, into a busy message: silence cut off, even volume, beep at the end. 24 kHz mono, 16-bit. */
class BusySound {
    static final int RATE = 24000, FRAME = RATE / 50; private static final double LOUD = 0.7 * 32767;

    /** Returns null if there is less than a second of speech. */
    static byte[] finish(byte[] raw) {
        int n = raw.length / 2, skip = RATE * 15 / 100; short[] x = new short[n]; for (int i = 0; i < n; i++) x[i] = (short) ((raw[2 * i] & 255) | (raw[2 * i + 1] << 8));
        int from = skip, to = n - skip, top = 0; if (to - from < RATE) return null;  // the ends hold the sound of tapping the button
        for (int i = from; i < to; i++) top = Math.max(top, Math.abs(x[i])); if (top < 500) return null;
        int first = -1, last = -1, voiced = 0; double limit = Math.max(150, top * 0.04);
        for (int f = from; f + FRAME <= to; f += FRAME) { double s = 0; for (int i = f; i < f + FRAME; i++) s += (double) x[i] * x[i]; if (Math.sqrt(s / FRAME) > limit) { if (first < 0) first = f; last = f + FRAME; voiced++; } }
        if (voiced * FRAME < RATE * 6 / 10 || last - first < RATE) return null;
        from = Math.max(from, first - RATE / 5); to = Math.min(to, last + RATE / 4); double gain = Math.min(20, LOUD / top); int gap = RATE * 3 / 10, beep = RATE / 2;
        byte[] out = new byte[2 * (to - from + gap + beep)];
        for (int i = from; i < to; i++) put(out, i - from, x[i] * gain);
        for (int i = 0; i < beep; i++) put(out, to - from + gap + i, 0.35 * 32767 * Math.sin(2 * Math.PI * 1000 * i / RATE) * Math.min(1, Math.min(i, beep - 1 - i) / 240.0));
        return out;
    }
    /** Any sample rate to a raw recording for finish(), with quiet ends in place of the button taps it cuts off. */
    static byte[] fit(short[] x, int n, int rate) {
        int pad = RATE * 15 / 100, m = (int) ((long) n * RATE / rate), side = 16, fine = 512; byte[] out = new byte[2 * (m + 2 * pad)];
        double cut = rate > RATE ? 0.94 * RATE / rate : 1, wide = side / cut; double[] h = new double[side * fine + 2];  // half of a smooth low-pass filter, so high sounds don't fold into noise
        for (int i = 0; i <= side * fine; i++) { double t = Math.PI * i / fine; h[i] = (i == 0 ? 1 : Math.sin(t) / t) * (0.5 + 0.5 * Math.cos(t / side)); }
        for (int i = 0; i < m; i++) {
            double at = (double) i * rate / RATE, s = 0; int to = (int) Math.min(n - 1, Math.floor(at + wide));
            for (int k = (int) Math.max(0, Math.ceil(at - wide)); k <= to; k++) { double p = Math.abs(k - at) * cut * fine; int j = Math.min(side * fine, (int) p); s += x[k] * (h[j] + (h[j + 1] - h[j]) * (p - j)); }
            put(out, pad + i, s * cut);
        }
        return out;
    }
    /** Lays our message (24 kHz) over what we hear (16 kHz), so a recording has both sides. at: how many 16 kHz samples of the message have been heard. */
    static byte[] mix(byte[] heard, byte[] message, int at) {
        byte[] out = new byte[heard.length / 2 * 2]; int all = message.length / 2;
        for (int i = 0; i < out.length / 2; i++) { long p = (at + (long) i) * 3; int k = (int) (p / 2); double v = k + 1 >= all ? 0 : p % 2 == 0 ? at(message, k) : (at(message, k) + at(message, k + 1)) / 2.0; put(out, i, at(heard, i) + v); }
        return out;
    }
    private static int at(byte[] b, int i) { return (short) ((b[2 * i] & 255) | (b[2 * i + 1] << 8)); }
    private static void put(byte[] b, int i, double v) { int s = (int) Math.max(-32768, Math.min(32767, v)); b[2 * i] = (byte) s; b[2 * i + 1] = (byte) (s >> 8); }
}
