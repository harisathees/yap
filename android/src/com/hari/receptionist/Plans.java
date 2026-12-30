package com.hari.receptionist;

import android.app.*;
import android.content.*;
import android.util.Log;
import java.util.*;
import org.json.*;

/** Calls the owner has scheduled, and the alarm that starts them. Each has its own message in plan-<id>.pcm. */
public class Plans extends BroadcastReceiver {
    static class Plan {
        long id, time; String number = ""; boolean retry, warned, calling, second;  // calling: it has been dialled, so never dial it again by itself. second: this is the second try
        String file() { return "plan-" + id + ".pcm"; }
    }
    static final String DRAFT = "plan-draft.pcm"; static String why = "";  // what kept a due call from starting

    static synchronized List<Plan> all(Context c) {
        List<Plan> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(CallService.prefs(c).getString("plans", "[]"));
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Plan p = new Plan(); p.id = o.getLong("id"); p.time = o.getLong("time"); p.number = o.getString("number"); p.retry = o.optBoolean("retry"); p.warned = o.optBoolean("warned"); p.calling = o.optBoolean("calling"); p.second = o.optBoolean("second"); l.add(p); }
        } catch (JSONException e) { Log.w("Receptionist", "scheduled calls could not be read"); }
        l.sort((x, y) -> Long.compare(x.time, y.time)); return l;
    }
    private static void write(Context c, List<Plan> l) {
        JSONArray a = new JSONArray();
        try { for (Plan p : l) a.put(new JSONObject().put("id", p.id).put("time", p.time).put("number", p.number).put("retry", p.retry).put("warned", p.warned).put("calling", p.calling).put("second", p.second)); } catch (JSONException e) { return; }
        CallService.prefs(c).edit().putString("plans", a.toString()).commit(); CallStore.version++;  // written at once, so a call is never dialled twice. The home screen redraws when the version changes
    }
    static boolean any(Context c) { return !all(c).isEmpty(); }
    static synchronized void put(Context c, Plan p) { List<Plan> l = all(c); l.removeIf(x -> x.id == p.id); l.add(p); write(c, l); arm(c); }
    static synchronized void remove(Context c, long id) {
        List<Plan> l = all(c); l.removeIf(x -> x.id == id); write(c, l); c.getFileStreamPath("plan-" + id + ".pcm").delete(); c.getSystemService(NotificationManager.class).cancel("plan", (int) id); arm(c);
    }
    /** The call to make now, or null. */
    static Plan due(Context c) { for (Plan p : all(c)) if (!p.calling && PlanRule.due(System.currentTimeMillis(), p.time, p.warned) == PlanRule.GO) return p; return null; }

    /** Announces calls that are a minute away, gives up on those that are too late, and sets the next alarm. */
    static synchronized void tidy(Context c) {
        long now = System.currentTimeMillis();
        for (Plan p : all(c)) {
            int d = p.calling ? PlanRule.WAIT : PlanRule.due(now, p.time, p.warned);
            if (d == PlanRule.WARN) { p.warned = true; put(c, p); warn(c, p); }
            if (d == PlanRule.LATE) { failed(c, p, "Not called: " + (why.isEmpty() ? "the phone was off or Yap was not running" : why)); }
        }
        arm(c);
    }
    /** Saves the reason in the list, tells the owner and drops the call. */
    static void failed(Context c, Plan p, String note) {
        CallStore.Call x = new CallStore.Call(); x.time = System.currentTimeMillis(); x.number = p.number; x.kind = "out"; x.note = note; CallStore.add(c, x); remove(c, p.id); CallService.told(c, x, "Your call to ");
    }
    /** The app was killed in the middle of these. Trying again could annoy someone who did pick up. */
    static synchronized void interrupted(Context c) { for (Plan p : all(c)) if (p.calling) failed(c, p, "Yap was interrupted during this call"); }

    private static PendingIntent intent(Context c, String action, long id) { return PendingIntent.getBroadcast(c, (int) id, new Intent(c, Plans.class).setAction(action).putExtra("id", id), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); }
    /** One alarm for whatever comes next. An alarm clock also works while the phone sleeps. */
    static synchronized void arm(Context c) {
        AlarmManager m = c.getSystemService(AlarmManager.class); PendingIntent i = intent(c, "look", 0); long now = System.currentTimeMillis(), at = Long.MAX_VALUE; for (Plan p : all(c)) if (!p.calling) at = Math.min(at, PlanRule.next(now, p.time, p.warned));
        if (at == Long.MAX_VALUE) m.cancel(i); else m.setAlarmClock(new AlarmManager.AlarmClockInfo(at, CallService.open(c)), i);
    }
    private static void warn(Context c, Plan p) {
        CallService.channels(c); String n = Contacts.name(c, p.number);
        c.getSystemService(NotificationManager.class).notify("plan", (int) p.id, new Notification.Builder(c, "alert").setSmallIcon(R.drawable.ic_stat).setAutoCancel(true).setContentTitle("Calling " + (n.isEmpty() ? p.number : n) + " in a minute").setContentText("I'll play your message and record the reply").setVisibility(Notification.VISIBILITY_PRIVATE)
            .setTimeoutAfter(PlanRule.WARN_MS).setContentIntent(CallService.open(c)).addAction(new Notification.Action.Builder(null, "Cancel the call", intent(c, "cancel", p.id)).build()).build());
    }
    @Override public void onReceive(Context c, Intent i) {
        if ("cancel".equals(i.getAction())) { long id = i.getLongExtra("id", 0); for (Plan p : all(c)) if (p.id == id && !p.calling) remove(c, id); CallService.sync(c); return; }
        tidy(c); CallService.sync(c);  // the service makes the call
    }
}
