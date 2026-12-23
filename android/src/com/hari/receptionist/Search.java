package com.hari.receptionist;

import java.text.Normalizer;
import java.util.Locale;

/** Finds calls by name, number, note or words from the chat. Every word typed has to be somewhere in the call. */
class Search {
    static boolean match(String query, String number, String... texts) {
        String q = plain(query).trim(), digits = q.replaceAll("[\\s()+.-]", ""), all = plain(String.join("\n", texts)); if (q.isEmpty()) return true;
        if (digits.matches("\\d+") && number.replaceAll("\\D", "").contains(digits)) return true;  // however the number is spaced
        for (String w : q.split("\\s+")) if (!all.contains(w) && !number.contains(w)) return false;
        return true;
    }
    private static String plain(String s) { return Normalizer.normalize(s, Normalizer.Form.NFC).toLowerCase(Locale.ROOT); }
}
