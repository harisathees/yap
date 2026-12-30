package com.hari.receptionist;

/** When a scheduled call is due, and which numbers may be called. */
class PlanRule {
    static final int WAIT = 0, WARN = 1, GO = 2, LATE = 3; static final long WARN_MS = 60000, LATE_MS = 600000, AGAIN_MS = 300000; static final int MOST = 10;
    /** WARN is a minute before, so the owner can still cancel. After ten minutes it is too late to call. */
    static int due(long now, long time, boolean warned) { return now - time > LATE_MS ? LATE : now >= time ? GO : !warned && now >= time - WARN_MS ? WARN : WAIT; }
    /** When to look at this call again. One that is due but could not start, for example during another call, is tried every minute. */
    static long next(long now, long time, boolean warned) { return now >= time ? now + 60000 : !warned && now < time - WARN_MS ? time - WARN_MS : time; }
    /** The number without spaces, or "" for anything that is not a full phone number: short and emergency numbers, and codes with * or #. */
    static String number(String typed) { String n = typed.replaceAll("[\\s().\\u00a0\\u2010-\\u2015\\u202a-\\u202e-]", ""); return n.matches("\\+?[0-9]{7,15}") ? n : ""; }
}
