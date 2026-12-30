package com.hari.receptionist;

import android.content.*;

/** After a restart or an app update, start watching for calls again if a switch was on, and set the alarm for scheduled calls. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction()) && (CallService.ai(c) || CallService.record(c))) CallService.prefs(c).edit().putBoolean("tellReady", true).apply();  // say so when calls are being answered again
        Plans.tidy(c); CallService.sync(c);
    }
}
