package com.hari.receptionist;

import android.app.PendingIntent;
import android.content.*;
import android.content.pm.*;
import android.os.SystemClock;
import android.telecom.TelecomManager;
import android.util.Log;
import java.io.*;
import java.security.*;
import okhttp3.*;
import org.json.*;

/** Asks the website for a newer version and hands it to Android to install. Android only accepts one signed with the same key. */
class Update {
    static final String SITE = "https://yap-apk.netlify.app/", DONE = "com.hari.receptionist.INSTALLED";
    static volatile String state = ""; static volatile int stamp; static volatile boolean busy; private static volatile boolean checking; private static volatile long checked = -60000; private static BroadcastReceiver answers;

    static int mine(Context c) { try { return (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode(); } catch (PackageManager.NameNotFoundException e) { return Integer.MAX_VALUE; } }
    /** What the website last said, or null. */
    static JSONObject found(Context c) { try { return new JSONObject(CallService.prefs(c).getString("update", "")); } catch (JSONException e) { return null; } }
    static int say(Context c) { JSONObject o = found(c); SharedPreferences p = CallService.prefs(c); return o == null ? UpdateRule.NONE : UpdateRule.say(mine(c), o.optInt("code"), o.optInt("oldest"), p.getInt("updateLater", 0), p.getLong("updateLaterAt", 0), System.currentTimeMillis()); }
    static void later(Context c) { JSONObject o = found(c); if (o != null) CallService.prefs(c).edit().putInt("updateLater", o.optInt("code")).putLong("updateLaterAt", System.currentTimeMillis()).apply(); }
    static boolean inCall(Context c) { try { return CallService.onCall || c.getSystemService(TelecomManager.class).isInCall(); } catch (SecurityException e) { return CallService.onCall; } }
    private static void tell(String s, boolean working) { state = s; busy = working; stamp++; }

    /** Every time the app is opened, but not twice in a minute. asked: the owner tapped the button. */
    static void check(Context a, boolean asked) {
        Context c = a.getApplicationContext(); if (checking || busy || !asked && SystemClock.elapsedRealtime() - checked < 60000) return; checking = true; checked = SystemClock.elapsedRealtime(); if (asked) tell("Checking", false); else if (!state.isEmpty()) tell("", false);
        new Thread(() -> {
            try (Response r = Gemini.HTTP.newCall(new Request.Builder().url(SITE + "version.json").build()).execute()) {
                if (!r.isSuccessful()) throw new IOException("answer " + r.code());
                JSONObject o = new JSONObject(r.peekBody(20000).string()); if (!UpdateRule.sane(o.optInt("code"), o.optString("name"), o.optString("sha256"), o.optLong("size"))) throw new IOException("odd details");
                boolean news = !o.toString().equals(CallService.prefs(c).getString("update", "")); if (news) CallService.prefs(c).edit().putString("update", o.toString()).apply(); if (asked) CallService.prefs(c).edit().remove("updateLater").apply();
                if (asked) tell(o.optInt("code") > mine(c) ? "" : "You have the newest version", false); else if (news) stamp++;
            } catch (IOException | JSONException e) { Log.w("Receptionist", "update check: " + e.getMessage()); if (asked) tell("Couldn't check. Are you online?", false); }
            finally { checking = false; }
        }, "update-check").start();
    }

    /** Downloads the new version, checks it, and opens Android's own Update question. */
    static void install(Context a) {
        Context c = a.getApplicationContext(); JSONObject o = found(c); if (busy || o == null) return; if (inCall(c)) { tell("Try again after this call", false); return; } tell("Downloading", true);
        new Thread(() -> {
            File f = new File(c.getCacheDir(), "update.apk"); String problem = "The download failed. Try again";
            try (Response r = Gemini.HTTP.newCall(new Request.Builder().url(SITE + "yap.apk").build()).execute()) {
                if (!r.isSuccessful()) throw new IOException("answer " + r.code());
                long size = o.optLong("size"), got = 0; MessageDigest d = MessageDigest.getInstance("SHA-256"); InputStream in = r.body().byteStream(); byte[] b = new byte[65536];
                try (OutputStream out = new FileOutputStream(f)) { for (int n; (n = in.read(b)) > 0; ) { got += n; if (got > size) break; d.update(b, 0, n); out.write(b, 0, n); state = "Downloading " + 100 * got / size + "%"; } }
                StringBuilder hex = new StringBuilder(); for (byte x : d.digest()) hex.append(String.format("%02x", x));
                if (got != size || !hex.toString().equals(o.optString("sha256"))) { problem = "The download didn't match. Check for updates again"; throw new IOException("checksum"); }
                PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0); if (p == null || !p.packageName.equals(c.getPackageName()) || p.getLongVersionCode() <= mine(c)) { problem = "That file isn't a newer Yap"; throw new IOException("wrong app"); }
                if (inCall(c)) { problem = "Try again after this call"; throw new IOException("in a call"); }
                problem = "Android couldn't install it"; tell("Tap Update when Android asks", true); commit(c, f);
            } catch (IOException | GeneralSecurityException | RuntimeException e) { Log.w("Receptionist", "update: " + e.getMessage()); tell(problem, false); }
            finally { f.delete(); }
        }, "update").start();
    }
    private static synchronized void commit(Context c, File f) throws IOException {
        if (answers == null) c.registerReceiver(answers = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { answer(x, i); } }, new IntentFilter(DONE), Context.RECEIVER_NOT_EXPORTED);
        PackageInstaller m = c.getPackageManager().getPackageInstaller(); for (PackageInstaller.SessionInfo old : m.getMySessions()) try { m.abandonSession(old.getSessionId()); } catch (SecurityException e) { }
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); p.setAppPackageName(c.getPackageName()); p.setSize(f.length()); int id = m.createSession(p);
        try (PackageInstaller.Session s = m.openSession(id)) {
            try (OutputStream out = s.openWrite("yap", 0, f.length()); InputStream in = new FileInputStream(f)) { in.transferTo(out); s.fsync(out); }
            s.commit(PendingIntent.getBroadcast(c, 7, new Intent(DONE).setPackage(c.getPackageName()), PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());
        }
    }
    private static void answer(Context c, Intent i) {
        int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) { Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class); try { c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); tell("Tap Update when Android asks", false); } catch (RuntimeException e) { tell("Android couldn't open the Update question", false); } }
        else if (s == PackageInstaller.STATUS_SUCCESS) tell("Updated", false);  // normally Android has restarted the app by now
        else { Log.w("Receptionist", "update answer " + s); tell(s == PackageInstaller.STATUS_FAILURE_ABORTED ? "Not updated yet" : s == PackageInstaller.STATUS_FAILURE_CONFLICT || s == PackageInstaller.STATUS_FAILURE_INVALID ? "Android refused this file" : s == PackageInstaller.STATUS_FAILURE_STORAGE ? "Not enough space on this phone" : "Android couldn't install it", false); }
    }
}
