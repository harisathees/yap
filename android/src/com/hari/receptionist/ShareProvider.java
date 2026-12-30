package com.hari.receptionist;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Lets one app the owner picks read one recording. Android blocks everyone else, and nothing but recordings can be opened. */
public class ShareProvider extends ContentProvider {
    static Intent intent(Context c, String recording) {
        Uri u = new Uri.Builder().scheme("content").authority(c.getPackageName() + ".share").appendPath(recording).build();
        Intent i = new Intent(Intent.ACTION_SEND).setType("audio/wav").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.setClipData(ClipData.newRawUri(null, u));
        return Intent.createChooser(i, "Share recording");
    }
    private File file(Uri u) throws FileNotFoundException {
        List<String> p = u.getPathSegments(); if (p.size() != 1 || !p.get(0).matches("(rec|out)-\\d{1,18}\\.wav")) throw new FileNotFoundException("not a recording");
        File f = getContext().getFileStreamPath(p.get(0)); if (!f.isFile()) throw new FileNotFoundException("deleted"); return f;
    }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { return "audio/wav"; }
    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException { if (!"r".equals(mode)) throw new FileNotFoundException("read only"); return ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.MODE_READ_ONLY); }
    /** The file's name and size. The name has the date, but never the caller's number. */
    @Override public Cursor query(Uri u, String[] want, String s, String[] a, String o) {
        File f; try { f = file(u); } catch (FileNotFoundException e) { return null; }
        String[] cols = want == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : want; Object[] row = new Object[cols.length]; long time = Long.parseLong(f.getName().replaceAll("\\D", ""));
        for (int i = 0; i < cols.length; i++) row[i] = OpenableColumns.DISPLAY_NAME.equals(cols[i]) ? "Yap recording " + new SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.ENGLISH).format(new Date(time)) + ".wav" : OpenableColumns.SIZE.equals(cols[i]) ? f.length() : null;
        MatrixCursor c = new MatrixCursor(cols, 1); c.addRow(row); return c;
    }
    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}
