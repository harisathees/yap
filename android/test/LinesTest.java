package com.hari.receptionist;
/** Runs on the laptop: decides correctly what to do when a second person calls. */
public class LinesTest {
    static int bad; static void check(String n, int want, int ring, int fg, int bg) {
        String other = "mCallState=0\nmRingingCallState=0\nmForegroundCallState=0\nmBackgroundCallState=0\n", d = "mCallState=1\nmRingingCallState=" + ring + "\nmForegroundCallState=" + fg + "\nmBackgroundCallState=" + bg + "\n";
        boolean ok = Lines.state(Lines.read(d + other)) == want && Lines.state(Lines.read(other + d)) == want; System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) bad++;
    }
    public static void main(String[] a) {
        check("second caller waits during a call", Lines.BOTH, 6, 1, 0); check("first caller left, second still rings", Lines.ONLY_RINGING, 5, 0, 0); check("first call just ended, second rings", Lines.ONLY_RINGING, 5, 7, 0);
        check("second caller gave up", Lines.SECOND_GAVE_UP, 0, 1, 0); check("owner took the second call", Lines.SWITCHED, 0, 1, 2); check("first call on hold, second rings", Lines.BOTH, 6, 0, 2); check("all calls over", Lines.NONE, 7, 7, 0);
        int[] stage = {0, 3, 4, 7, 2, 1}; boolean p = true; for (int s : stage) { String x = Lines.read("mRingingCallState=0\nmForegroundCallState=" + s + "\nmBackgroundCallState=0\nmForegroundCallState=-1\n"); p &= Lines.picked(x) == (s == 1); } p &= !Lines.picked(""); System.out.println((p ? "PASS " : "FAIL ") + "picked up only when talking, not while dialling or ringing"); if (!p) bad++;
        boolean u = Lines.state(Lines.read("no such fields")) == Lines.UNKNOWN; System.out.println((u ? "PASS " : "FAIL ") + "phone that does not say"); if (!u) bad++; System.exit(bad);
    }
}
