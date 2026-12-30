package com.hari.receptionist;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.json.*;

/** Call history in the app's private storage. */
class CallStore {
    static class Call {
        long time; String number = "", kind = "ai" /* or voicemail; out for a scheduled call; old */, name = "", note = "", recording = ""; int seconds; boolean seen; JSONArray lines = new JSONArray();  // lines: [who, text], who = "caller" or "ai"
        JSONObject json() throws JSONException {
            return new JSONObject().put("time", time).put("number", number).put("kind", kind).put("name", name).put("note", note).put("recording", recording).put("seconds", seconds).put("seen", seen).put("lines", lines);
        }
        static Call of(JSONObject o) {
            Call c = new Call(); c.time = o.optLong("time"); c.number = o.optString("number"); c.kind = o.optString("kind"); c.name = o.optString("name"); c.note = o.optString("note");
            c.recording = o.optString("recording"); c.seconds = o.optInt("seconds"); c.seen = o.optBoolean("seen"); if (o.optJSONArray("lines") != null) c.lines = o.optJSONArray("lines"); return c;
        }
        void say(String who, String text) {  // joins pieces from the same speaker
            try {
                JSONArray last = lines.length() > 0 ? lines.getJSONArray(lines.length() - 1) : null;
                if (last != null && last.getString(0).equals(who)) last.put(1, last.getString(1) + text); else if (!text.trim().isEmpty()) lines.put(new JSONArray().put(who).put(text));
            } catch (JSONException e) { }
        }
    }
    static volatile int version;

    static synchronized List<Call> all(Context c) {
        List<Call> l = new ArrayList<>();
        try { JSONArray a = new JSONArray(new String(Files.readAllBytes(c.getFileStreamPath("calls.json").toPath()), StandardCharsets.UTF_8)); for (int i = 0; i < a.length(); i++) l.add(Call.of(a.getJSONObject(i))); }
        catch (IOException e) { }  // no calls yet
        catch (JSONException e) { c.getFileStreamPath("calls.json").renameTo(c.getFileStreamPath("calls-damaged-" + System.currentTimeMillis() + ".json")); l.clear(); }  // keep it, do not overwrite it
        File old = c.getFileStreamPath("notes.txt");  // messages from the test version
        if (old.exists()) try {
            Call n = new Call(); n.time = old.lastModified(); n.kind = "old"; n.note = new String(Files.readAllBytes(old.toPath()), StandardCharsets.UTF_8).trim(); n.seen = true;
            l.add(n); if (write(c, l)) old.delete();
        } catch (IOException e) { }
        return l;
    }
    private static boolean write(Context c, List<Call> l) {
        try {
            JSONArray a = new JSONArray(); for (Call x : l) a.put(x.json());
            File t = c.getFileStreamPath("calls.tmp"); Files.write(t.toPath(), a.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(t.toPath(), c.getFileStreamPath("calls.json").toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); version++; return true;
        } catch (IOException | JSONException e) { return false; }
    }
    /** Puts recordings back in the list if the app was killed while making them. */
    static synchronized void recover(Context c) {
        List<Call> l = all(c); Set<String> known = new HashSet<>(); for (Call x : l) known.add(x.recording); boolean found = false; File[] files = c.getFilesDir().listFiles();
        for (File f : files == null ? new File[0] : files) if (f.getName().matches("(rec|out)-\\d+\\.wav") && !known.contains(f.getName())) try {
            int s = Recorder.repair(f); if (s < 1) { f.delete(); continue; }
            Call x = new Call(); x.time = Long.parseLong(f.getName().replaceAll("\\D", "")); x.kind = f.getName().startsWith("out") ? "out" : "voicemail"; x.recording = f.getName(); x.seconds = s; l.add(x); found = true;
        } catch (IOException e) { }
        if (found) { l.sort((a, b) -> Long.compare(b.time, a.time)); write(c, l); }
    }
    static synchronized boolean add(Context c, Call x) { List<Call> l = all(c); l.add(0, x); return write(c, l); }
    static synchronized void seen(Context c, long time) { List<Call> l = all(c); for (Call x : l) if (x.time == time) x.seen = true; write(c, l); }
    /** time 0 deletes everything. */
    static synchronized void delete(Context c, long time) {
        List<Call> keep = new ArrayList<>();
        for (Call x : all(c)) if (time != 0 && x.time != time) keep.add(x); else if (!x.recording.isEmpty()) c.getFileStreamPath(x.recording).delete();
        File[] old = time == 0 ? c.getFilesDir().listFiles() : null; if (old != null) for (File f : old) if (f.getName().startsWith("calls-damaged-")) f.delete();
        write(c, keep);
    }
}
