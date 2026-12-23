package com.hari.receptionist;

/** Decides what to say about the version the website offers. */
class UpdateRule {
    static final int NONE = 0, OFFER = 1, MUST = 2; static final long LATER = 24 * 3600 * 1000L;
    /** oldest: versions below it have to update. later, laterAt: the version the owner put off, and when. */
    static int say(int mine, int newest, int oldest, int later, long laterAt, long now) {
        if (newest <= mine) return NONE; if (mine < oldest) return MUST;
        return later == newest && now >= laterAt && now - laterAt < LATER ? NONE : OFFER;
    }
    static boolean sane(int code, String name, String sha, long size) { return code > 0 && name.matches("[0-9.]{1,12}") && sha.matches("[0-9a-f]{64}") && size > 0 && size < 100_000_000L; }
}
