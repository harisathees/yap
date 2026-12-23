package com.hari.receptionist;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.net.nsd.*;
import android.provider.Settings;
import android.util.Log;
import java.io.*;
import java.util.concurrent.*;

/** Starts the call-audio helper through the phone's own developer connection. Never call from the main thread. */
class Starter {
    static boolean ready(Context c) { return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED; }
    static int setting(Context c, String k) { try { return (int) Settings.Global.getLong(c.getContentResolver(), k, 0); } catch (SecurityException e) { return -1; } }  // -1: Android will not say
    static boolean wifi(Context c) {
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        for (Network n : cm.getAllNetworks()) { NetworkCapabilities k = cm.getNetworkCapabilities(n); if (k != null && k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return true; }
        return false;
    }
    static AdbKey key(Context c) throws Exception { return AdbKey.load(c.getFileStreamPath("adb.key")); }

    private static String grant(Context c, Adb a) throws Exception {
        String r = a.shell("pm grant " + c.getPackageName() + " " + Manifest.permission.WRITE_SECURE_SETTINGS + " 2>&1");
        if (!r.isEmpty()) { Log.w("Receptionist", "grant: " + r); return "The phone refused. In Developer options, turn on " + (colorOs() ? "Disable permission monitoring" : "USB debugging (Security settings), if you have it") + ", then pair again"; }
        launch(c, a); return "";
    }
    static boolean colorOs() { return android.os.Build.MANUFACTURER.toLowerCase().matches("oppo|realme|oneplus"); }
    /** Right after pairing on the phone itself; wireless debugging is on. */
    static synchronized String setUpWireless(Context c) {
        try {
            int p = port(c, "_adb-tls-connect._tcp", 20000, true); if (p == 0) return "Paired, but the developer connection was not found. Turn Wireless debugging off and on, then pair again";
            try (Adb a = new Adb(p, key(c), 8000)) { String r = grant(c, a); if (!r.isEmpty()) return r; }
            Settings.Global.putLong(c.getContentResolver(), "adb_allowed_connection_time", 0);  // the tour says so: otherwise Android forgets the pairing after 7 days
            Settings.Global.putInt(c.getContentResolver(), "adb_enabled", 1); Settings.Global.putInt(c.getContentResolver(), "adb_wifi_enabled", 0); return "";
        } catch (Exception e) { Log.w("Receptionist", "wireless setup", e); return "Paired, but could not connect (" + e.getClass().getSimpleName() + ")"; }
    }

    /** Turns wireless debugging on, starts the helper, and turns it off again if it was off before. */
    static synchronized String start(Context c) {
        if (!ready(c)) return "Finish the setup in Settings";
        if (!wifi(c)) return "Connect to Wi-Fi once to start";
        ContentResolver r = c.getContentResolver();
        if (setting(c, "adb_enabled") == 0) return "Turn on USB debugging in Developer options";
        boolean was = setting(c, "adb_wifi_enabled") == 1;
        try {
            if (!was) Settings.Global.putInt(r, "adb_wifi_enabled", 1);
            int port = 0;  // just after Wi-Fi connects, Android turns the setting straight off again, so ask up to four times
            for (int i = 0; i < 4 && port == 0; i++) { if (i > 0) Settings.Global.putInt(r, "adb_wifi_enabled", 1); port = port(c, "_adb-tls-connect._tcp", i < 3 ? 4000 : 10000, true); }
            if (port == 0) return setting(c, "adb_wifi_enabled") == 1 ? "The developer connection did not start" : "Allow wireless debugging on this Wi-Fi, then try again";
            try (Adb a = new Adb(port, key(c), 8000)) { launch(c, a); return ""; }
        } catch (Exception e) { Log.w("Receptionist", "start", e); return "Could not start (" + e.getClass().getSimpleName() + ")"; }
        finally { if (!was) Settings.Global.putInt(r, "adb_wifi_enabled", 0); }
    }
    private static void launch(Context c, Adb a) throws Exception {
        a.shell("pkill -f '[r]eceptionist_audio'");
        a.shell("CLASSPATH='" + c.getPackageCodePath() + "' nohup setsid app_process /system/bin --nice-name=receptionist_audio com.hari.receptionist.CallAudio " + java.util.Base64.getEncoder().encodeToString(key(c).pub.getEncoded()) + " >/dev/null 2>&1 </dev/null & sleep 2");  // hanging up sooner would end the helper before it has detached
    }

    private static int prop() {
        try (BufferedReader b = new BufferedReader(new InputStreamReader(new ProcessBuilder("getprop", "service.adb.tls.port").start().getInputStream()))) { String s = b.readLine(); return s == null || s.trim().isEmpty() ? 0 : Integer.parseInt(s.trim()); }
        catch (Exception e) { return 0; }
    }
    /** Android picks a new port every time; ask the system for it, or find it through the local network announcement. */
    static int port(Context c, String type, long ms, boolean ask) throws InterruptedException {
        BlockingQueue<Integer> found = new LinkedBlockingQueue<>(); NsdManager n = c.getSystemService(NsdManager.class); long end = System.currentTimeMillis() + ms;
        NsdManager.DiscoveryListener d = new NsdManager.DiscoveryListener() {
            public void onServiceFound(NsdServiceInfo i) {
                n.resolveService(i, new NsdManager.ResolveListener() {
                    public void onResolveFailed(NsdServiceInfo x, int e) { }
                    public void onServiceResolved(NsdServiceInfo x) { try { if (java.net.NetworkInterface.getByInetAddress(x.getHost()) != null) found.add(x.getPort()); } catch (IOException e) { } }  // only this phone
                });
            }
            public void onServiceLost(NsdServiceInfo i) { } public void onDiscoveryStarted(String t) { } public void onDiscoveryStopped(String t) { } public void onStartDiscoveryFailed(String t, int e) { } public void onStopDiscoveryFailed(String t, int e) { }
        };
        n.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, d);
        try {
            while (System.currentTimeMillis() < end) { int p = ask ? prop() : 0; if (p > 0) return p; Integer q = found.poll(500, TimeUnit.MILLISECONDS); if (q != null) return q; }
            return 0;
        } finally { try { n.stopServiceDiscovery(d); } catch (IllegalArgumentException e) { } }
    }
}
