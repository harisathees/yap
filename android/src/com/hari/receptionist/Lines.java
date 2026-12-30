package com.hari.receptionist;

import java.util.regex.*;

/** What the phone's calls are doing, read from Android's own list. Needed when a second person calls during a call, and to know when someone Yap called picks up. */
class Lines {
    static final int NONE = 0, SECOND_GAVE_UP = 1, BOTH = 2, ONLY_RINGING = 3, SWITCHED = 4, UNKNOWN = 5;
    /** Shortens "dumpsys telephony.registry" to "active,ringing,held,stage", over all SIMs. stage is Android's number for the active call: 1 talking, 3 dialling, 4 ringing at the other end. Numbers are never read. */
    static String read(String dump) {
        boolean a = false, r = false, b = false, any = false; int stage = 0; Matcher m = Pattern.compile("m(Ringing|Foreground|Background)CallState=(-?\\d+)").matcher(dump);
        while (m.find()) { any = true; int s = Integer.parseInt(m.group(2)); boolean on = s > 0 && s < 7; if (m.group(1).equals("Ringing")) r |= on; else if (m.group(1).equals("Foreground")) { a |= on; if (on) stage = s; } else b |= on; }  // 0 idle, 7 and 8 ended
        return any ? (a ? 1 : 0) + "," + (r ? 1 : 0) + "," + (b ? 1 : 0) + "," + stage : "";
    }
    /** The person at the other end has picked up. */
    static boolean picked(String s) { return state(s) != UNKNOWN && s.endsWith(",1"); }
    static int state(String s) {
        if (!s.matches("[01],[01],[01],\\d")) return UNKNOWN; boolean a = s.charAt(0) == '1', r = s.charAt(2) == '1', b = s.charAt(4) == '1';
        return r ? a || b ? BOTH : ONLY_RINGING : a && b ? SWITCHED : a || b ? SECOND_GAVE_UP : NONE;
    }
}
