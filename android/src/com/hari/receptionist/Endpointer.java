package com.hari.receptionist;

/** Decides when a caller has finished leaving a message, from 16 kHz 16-bit sound. */
class Endpointer {
    static final int START_MS = 8000, PAUSE_MS = 4000, MAX_MS = 120000;
    private final double[] recent = new double[75]; private int at, run, silentMs, totalMs, voicedMs;

    /** Returns true when it is time to hang up. */
    boolean feed(byte[] b) {
        double sum = 0; int n = b.length / 2;
        if (n == 0) return false;
        for (int i = 0; i + 1 < b.length; i += 2) { double s = (short) ((b[i] & 255) | (b[i + 1] << 8)); sum += s * s; }
        double db = 20 * Math.log10(Math.max(Math.sqrt(sum / n) / 32768, 1e-5)); int ms = n / 16;
        recent[at++ % recent.length] = db;  // the quietest moment of the last 3 s is the line's background noise
        double floor = 0; for (int i = 0; i < Math.min(at, recent.length); i++) floor = Math.min(floor, recent[i]);
        floor = Math.min(-36, floor);
        run = db > Math.max(-48, floor + 9) ? run + ms : 0;
        totalMs += ms;
        if (run >= 120) { voicedMs += ms; silentMs = 0; } else silentMs += ms;  // clicks do not count as speech
        return totalMs >= MAX_MS || silentMs >= (voicedMs > 0 ? PAUSE_MS : START_MS);
    }
    boolean spoke() { return voicedMs >= 300; }
}
