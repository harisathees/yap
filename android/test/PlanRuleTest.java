package com.hari.receptionist;
/** Runs on the laptop: scheduled calls start at the right moment, and only to full phone numbers. */
public class PlanRuleTest {
    static int bad; static void check(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) bad++; }
    public static void main(String[] a) {
        long t = 1800000000000L; check("an hour before: wait", PlanRule.due(t - 3600000, t, false) == PlanRule.WAIT); check("a minute before: announce once", PlanRule.due(t - 60000, t, false) == PlanRule.WARN && PlanRule.due(t - 59000, t, true) == PlanRule.WAIT);
        check("on time: call, announced or not", PlanRule.due(t, t, true) == PlanRule.GO && PlanRule.due(t, t, false) == PlanRule.GO); check("9 minutes late: still call", PlanRule.due(t + 540000, t, true) == PlanRule.GO); check("11 minutes late: give up", PlanRule.due(t + 660000, t, true) == PlanRule.LATE);
        check("alarms: announcement, then the call, then every minute", PlanRule.next(t - 3600000, t, false) == t - 60000 && PlanRule.next(t - 60000, t, true) == t && PlanRule.next(t - 30000, t, false) == t && PlanRule.next(t + 5000, t, true) == t + 65000);
        long now = t - 7200000, at; int warns = 0, goes = 0; boolean w = false; for (int i = 0; i < 20 && goes == 0; i++) { at = PlanRule.next(now, t, w); if (at <= now) { bad++; break; } now = at; int d = PlanRule.due(now, t, w); if (d == PlanRule.WARN) { warns++; w = true; } if (d == PlanRule.GO) goes++; } check("from set to called: one announcement, one call, on time", warns == 1 && goes == 1 && now == t);
        check("ordinary numbers", PlanRule.number("+91 00000-00001").equals("+910000000001") && PlanRule.number("(044) 0000 0000").equals("04400000000") && PlanRule.number("\u202a+91 00000 00001\u202c").equals("+910000000001"));
        boolean no = true; for (String x : new String[]{"", "100", "112", "911", "108", "*121#", "**21*0000000000#", "0000000,,123", "tel:0000000000", "00000a0000", "+", "1234567890123456"}) no &= PlanRule.number(x).isEmpty(); check("short numbers, codes and text are refused", no); System.exit(bad);
    }
}
