package com.hari.receptionist;

import android.content.*;

/** After a restart or an app update, start watching for calls again if a switch was on. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { CallService.sync(c); }
}
