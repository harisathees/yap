package com.hari.receptionist;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.ContactsContract.PhoneLookup;

/** Looks up the saved name for a number. Names are only shown on this phone; they are never stored with the call or sent to the AI. */
class Contacts {
    static boolean allowed(Context c) { return c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED; }
    /** The saved name, or "" if there is none. */
    static String name(Context c, String number) {
        if (number.isEmpty() || !allowed(c)) return "";
        try (Cursor q = c.getContentResolver().query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)), new String[]{PhoneLookup.DISPLAY_NAME}, null, null, null)) {
            String n = q != null && q.moveToFirst() ? q.getString(0) : null; return n == null ? "" : n;
        } catch (RuntimeException e) { return ""; }
    }
}
