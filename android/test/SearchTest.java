package com.hari.receptionist;

public class SearchTest {
    static int bad;
    static void check(String what, boolean want, String q) {
        boolean got = Search.match(q, "+91 00000 12345", "Priya", "Meeting tomorrow at 10 AM.", "நான் குமார் பேசுறேன்"); if (got != want) bad++; System.out.println((got == want ? "PASS " : "FAIL ") + what);
    }
    public static void main(String[] a) {
        check("empty finds all", true, "  "); check("name in any case", true, "PRI"); check("word in the note", true, "meeting"); check("Tamil word", true, "குமார்");
        check("all words, any order", true, "tomorrow priya"); check("one word missing", false, "priya courier"); check("number without spaces", true, "0000012345"); check("number spaced differently", true, "123 45");
        check("number with +91", true, "+91 000"); check("digits in the note", true, "10"); check("other number", false, "99999"); check("symbols are not patterns", false, ".*"); check("plus alone", true, "+");
        if (bad > 0) System.exit(1);
    }
}
