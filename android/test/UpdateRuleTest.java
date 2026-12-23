package com.hari.receptionist;

public class UpdateRuleTest {
    static int bad;
    static void check(String what, boolean ok) { if (!ok) bad++; System.out.println((ok ? "PASS " : "FAIL ") + what); }
    public static void main(String[] a) {
        long t = 1_800_000_000_000L, h = 3600_000; String s = "a".repeat(64);
        check("same version", UpdateRule.say(28, 28, 0, 0, 0, t) == 0); check("website is older", UpdateRule.say(29, 28, 0, 0, 0, t) == 0); check("newer version", UpdateRule.say(27, 28, 0, 0, 0, t) == 1);
        check("put off for now", UpdateRule.say(27, 28, 0, 28, t - h, t) == 0); check("asks again after a day", UpdateRule.say(27, 28, 0, 28, t - 25 * h, t) == 1); check("an even newer one asks at once", UpdateRule.say(27, 29, 0, 28, t - h, t) == 1);
        check("too old cannot be put off", UpdateRule.say(27, 29, 28, 29, t - h, t) == 2); check("clock set back asks", UpdateRule.say(27, 28, 0, 28, t + h, t) == 1); check("oldest above newest changes nothing", UpdateRule.say(28, 28, 99, 0, 0, t) == 0);
        check("good details", UpdateRule.sane(28, "3.3", s, 3_000_000)); check("bad checksum", !UpdateRule.sane(28, "3.3", "abc", 3_000_000)); check("bad name", !UpdateRule.sane(28, "<b>", s, 3_000_000)); check("huge file", !UpdateRule.sane(28, "3.3", s, 1L << 40)); check("no version", !UpdateRule.sane(0, "", s, 1));
        if (bad > 0) System.exit(1);
    }
}
