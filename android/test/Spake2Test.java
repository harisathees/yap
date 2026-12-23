package com.hari.receptionist;
import java.util.*;
/** Runs on the laptop: both sides agree with the same code, and disagree with a different one. */
public class Spake2Test {
    static byte[][] run(String a, String b) throws Exception { byte[] c = "client\0".getBytes(), s = "server\0".getBytes(); Spake2 x = new Spake2(true, c, s, a.getBytes()), y = new Spake2(false, s, c, b.getBytes()); return new byte[][]{x.key(y.message()), y.key(x.message())}; }
    public static void main(String[] z) throws Exception {
        int bad = 0; byte[] id = Spake2.encode(Spake2.mul(Spake2.L, Spake2.B)); boolean ok = id[0] == 1 && id[31] == 0; System.out.println((ok ? "PASS" : "FAIL") + " curve order"); if (!ok) bad++;
        for (int i = 0; i < 10; i++) { String c = String.format("%06d", new Random().nextInt(1000000)); byte[][] k = run(c, c), w = run(c, c + "1"); if (!Arrays.equals(k[0], k[1]) || Arrays.equals(w[0], w[1])) bad++; } System.out.println((bad == 0 ? "PASS" : "FAIL") + " same code agrees, wrong code does not (10 rounds)"); System.exit(bad);
    }
}
