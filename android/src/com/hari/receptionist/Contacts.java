package com.hari.receptionist;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.provider.ContactsContract.PhoneLookup;

/** Looks up the saved name and photo for a number. They are only shown on this phone; they are never stored with the call or sent to the AI. */
class Contacts {
    static boolean allowed(Context c) { return c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED; }
    /** The saved name, or "" if there is none. */
    static String name(Context c, String number) {
        if (number.isEmpty() || !allowed(c)) return "";
        try (Cursor q = c.getContentResolver().query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)), new String[]{PhoneLookup.DISPLAY_NAME}, null, null, null)) {
            String n = q != null && q.moveToFirst() ? q.getString(0) : null; return n == null ? "" : n;
        } catch (RuntimeException e) { return ""; }
    }
    /** The contact's photo as a circle, or null. Slow: not for the main thread. */
    static Bitmap photo(Context c, String number, int size) {
        if (number.isEmpty() || !allowed(c)) return null;
        try (Cursor q = c.getContentResolver().query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)), new String[]{PhoneLookup.PHOTO_URI}, null, null, null)) {
            String u = q != null && q.moveToFirst() ? q.getString(0) : null; if (u == null) return null;
            return circle(ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), Uri.parse(u)), (d, i, s) -> {
                float k = Math.min(1, size / (float) Math.min(i.getSize().getWidth(), i.getSize().getHeight())); d.setTargetSize(Math.max(1, Math.round(i.getSize().getWidth() * k)), Math.max(1, Math.round(i.getSize().getHeight() * k))); d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            }), size);
        } catch (java.io.IOException | RuntimeException e) { return null; }
    }
    static Bitmap circle(Bitmap b, int size) {
        Bitmap o = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); Matrix m = new Matrix();
        float k = size / (float) Math.min(b.getWidth(), b.getHeight()); m.setScale(k, k); m.postTranslate((size - b.getWidth() * k) / 2, (size - b.getHeight() * k) / 2); s.setLocalMatrix(m); p.setShader(s); new Canvas(o).drawCircle(size / 2f, size / 2f, size / 2f, p); return o;
    }
}
