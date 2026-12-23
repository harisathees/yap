package com.hari.receptionist;

import android.app.*;
import android.content.*;
import android.os.*;
import android.util.Log;

/** Runs while the owner pairs the app in Android's settings. The code is typed into the notification, because leaving that settings screen cancels it. */
public class PairService extends Service {
    static volatile String status = ""; static volatile boolean running; private final Handler h = new Handler(Looper.getMainLooper()); private volatile int port; private volatile boolean busy;
    private NotificationManager nm;

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        nm = getSystemService(NotificationManager.class); nm.createNotificationChannel(new NotificationChannel("pair", "Setup", NotificationManager.IMPORTANCE_HIGH)); running = true;
        startForeground(3, note("Waiting for the pairing screen", "Open Wireless debugging, then Pair device with pairing code", false)); status = "Waiting for the pairing screen";
        h.postDelayed(() -> finish("Pairing timed out. Try again"), 600000);
        new Thread(() -> { while (running) try { int p = Starter.port(this, "_adb-tls-pairing._tcp", 20000, false); if (p > 0 && p != port && !busy) { port = p; status = "Type the 6-digit code in the notification"; h.post(() -> nm.notify(3, note("Enter the 6-digit pairing code", "Keep the code on screen. Pull this down and type it here", true))); } Thread.sleep(1000); } catch (Exception e) { return; } }, "pair-find").start();
    }
    @Override public int onStartCommand(Intent i, int f, int id) {
        Bundle b = i == null ? null : RemoteInput.getResultsFromIntent(i); CharSequence c = b == null ? null : b.getCharSequence("code");
        if (c != null && !busy) { busy = true; String code = c.toString().replaceAll("\\D", ""); nm.notify(3, note("Pairing", "One moment", false)); status = "Pairing"; new Thread(() -> pair(code), "pair").start(); }
        return START_NOT_STICKY;
    }
    private void pair(String code) {
        String problem;
        try { Pairing.pair(port, code, Starter.key(this)); h.post(() -> nm.notify(3, note("Paired", "Getting call audio ready", false))); problem = Starter.setUpWireless(this); }
        catch (Pairing.WrongCode e) { problem = "Wrong or expired code. Open Pair device with pairing code again"; }
        catch (Exception | LinkageError e) { Log.w("Receptionist", "pairing", e); problem = "Pairing failed: " + e.getClass().getSimpleName(); }
        final String p = problem;
        h.post(() -> { busy = false; if (p.isEmpty()) finish(""); else { status = p; port = 0; nm.notify(3, note("Not paired yet", p, false)); } });
    }
    private void finish(String problem) {
        status = problem; running = false; stopForeground(STOP_FOREGROUND_REMOVE);
        nm.notify(4, new Notification.Builder(this, "pair").setSmallIcon(R.drawable.ic_stat).setAutoCancel(true).setContentTitle(problem.isEmpty() ? "Connected" : "Not connected").setContentText(problem.isEmpty() ? "Tap to go back and finish" : problem).setContentIntent(CallService.open(this)).build()); stopSelf();
    }
    @Override public void onDestroy() { running = false; h.removeCallbacksAndMessages(null); }
    private Notification note(String title, String text, boolean ask) {
        Notification.Builder b = new Notification.Builder(this, "pair").setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setOngoing(true).setOnlyAlertOnce(!ask).setContentIntent(CallService.open(this));
        if (ask) b.addAction(new Notification.Action.Builder(null, "Type the code", PendingIntent.getForegroundService(this, 5, new Intent(this, PairService.class), PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)).addRemoteInput(new RemoteInput.Builder("code").setLabel("6-digit code").build()).build());
        return b.build();
    }
}
