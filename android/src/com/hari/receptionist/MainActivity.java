package com.hari.receptionist;

import android.Manifest;
import android.animation.*;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.provider.Settings;
import android.text.*;
import android.text.format.DateUtils;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import org.json.*;

public class MainActivity extends Activity {
    static final String[] PERMS = {Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG, Manifest.permission.ANSWER_PHONE_CALLS, Manifest.permission.POST_NOTIFICATIONS};
    static final int LIME = 0xFFD4FF3A, LILAC = 0xFFB9A5FF, DARK = 0xFF111109; static final int[] FUN = {0xFFFFB4D2, 0xFF8FE3FF, 0xFFFFC96B, 0xFFA8F0B4, 0xFFC9B8FF, 0xFFFF9E80};
    private final Handler h = new Handler(Looper.getMainLooper()); private final Map<String, String> names = new HashMap<>();
    private int bg, card, card2, ink, soft, link, warn, shown = -1; private boolean dark, demo; private Typeface big, mid;
    private String page = "home", tab = "attend", filter = "all", test = ""; private long openCall; private int most = 30, homeAt; private String query = ""; private boolean searching; private List<CallStore.Call> calls; private LinearLayout bar, rows; private EditText find; private LinearLayout chips; private TextView updating; private boolean wantUpdate, demoUpdate; private int updateShown; private int tall; private final Map<String, Bitmap> photos = new java.util.concurrent.ConcurrentHashMap<>(); private final Set<String> looked = java.util.concurrent.ConcurrentHashMap.newKeySet(); private final java.util.concurrent.ExecutorService loader = java.util.concurrent.Executors.newSingleThreadExecutor();
    private TextView status, result, clock; private WaveView wave, track; private View take; private LinearLayout checks; private String checked = ""; private MediaPlayer player; private ImageView play, themeIcon; private boolean changing;

    // ---- building blocks
    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private GradientDrawable round(int color, float r) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(r)); return d; }
    private Drawable tap(int color, float r) { return new RippleDrawable(ColorStateList.valueOf(0x33808080), round(color, r), round(Color.WHITE, r)); }
    private TextView text(ViewGroup l, String s, float size, int color, Typeface f) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); if (f != null) t.setTypeface(f); l.addView(t); return t; }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private LinearLayout.LayoutParams wide(int top) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(top); return p; }
    private LinearLayout.LayoutParams grow() { return new LinearLayout.LayoutParams(0, -2, 1); }
    private LinearLayout card(ViewGroup p, int color, int top) { LinearLayout l = column(); l.setBackground(round(color, 28)); l.setPadding(dp(20), dp(18), dp(20), dp(18)); p.addView(l, wide(top)); return l; }
    private ImageView icon(int id, int color, int back, int size, int pad) { ImageView i = new ImageView(this); i.setImageResource(id); i.setColorFilter(color); if (back != 0) i.setBackground(tap(back, size / 2f)); i.setPadding(dp(pad), dp(pad), dp(pad), dp(pad)); i.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size))); return i; }
    @SuppressWarnings("ClickableViewAccessibility")
    private <T extends View> T press(T v, Runnable r) {  // small squish when touched
        v.setOnClickListener(x -> { x.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); r.run(); });
        v.setOnTouchListener((x, e) -> { int a = e.getAction(); if (a == MotionEvent.ACTION_DOWN) x.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90); else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) x.animate().scaleX(1).scaleY(1).setDuration(160); return false; }); return v;
    }
    private TextView pill(ViewGroup p, String s, int back, int color, Runnable r) { TextView t = text(p, s, 15, color, mid); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(52)); t.setPadding(dp(20), dp(8), dp(20), dp(8)); t.setBackground(tap(back, 26)); t.setLayoutParams(wide(12)); return press(t, r); }
    private LinearLayout screen(boolean slide) {
        LinearLayout l = column(); l.setPadding(dp(18), dp(8), dp(18), dp(48)); ScrollView s = scroller = new ScrollView(this); s.setBackgroundColor(bg); s.setVerticalScrollBarEnabled(false); s.addView(l); s.setFitsSystemWindows(true); setContentView(s);
        if (slide) { l.setAlpha(0); l.setTranslationY(dp(18)); l.animate().alpha(1).translationY(0).setDuration(220); } return l;
    }
    private void top(LinearLayout l, String title) { LinearLayout r = row(); r.setMinimumHeight(dp(60)); ImageView b = icon(R.drawable.ic_back, ink, card, 48, 12); b.setContentDescription("Back"); r.addView(press(b, this::onBackPressed)); if (title != null) text(r, title, 26, ink, big).setPadding(dp(14), 0, 0, 0); l.addView(r); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private void go(String p) {
        boolean back = page.equals("call") && p.equals("home"); if (page.equals("home")) { homeAt = p.equals("call") && scroller != null ? scroller.getScrollY() : 0; if (!p.equals("call")) { searching = false; query = ""; } keyboard(false); }
        page = p; draw(true); if (back && homeAt > 0 && scroller != null) { final ScrollView v = scroller; final int at = homeAt; v.post(() -> { room(); v.post(() -> v.scrollTo(0, at)); }); }  // back to the same place in the list
    }

    // ---- state
    private SharedPreferences prefs() { return CallService.prefs(this); }
    private boolean aiOn() { return demo || CallService.ai(this); }
    private boolean recOn() { return demo || CallService.record(this); }
    private boolean granted() { for (String x : PERMS) if (checkSelfPermission(x) != PackageManager.PERMISSION_GRANTED) return false; return true; }
    private boolean battery() { return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()); }
    private boolean setUp() { if (granted() && Starter.ready(this)) return true; toast(!granted() ? "Allow the phone permissions first" : "Connect call audio first"); step = granted() ? 4 : 2; go("welcome"); return false; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); requestWindowFeature(Window.FEATURE_NO_TITLE); demo = getIntent().getBooleanExtra("demo", false);
        colours(night(getResources().getConfiguration()));
        big = font(800); mid = font(600);
        bars();
        if (demo) demoPage(getIntent());
        else if (!prefs().getBoolean("welcomed", false)) { if (!prefs().getString("key", "").isEmpty() && Starter.ready(this)) prefs().edit().putBoolean("welcomed", true).apply(); else { page = "welcome"; step = prefs().getInt("step", 0); } }
        if (b != null && !page.equals("welcome") && !b.getString("page", "welcome").equals("welcome")) { page = b.getString("page"); openCall = b.getLong("call"); tab = b.getString("tab", "attend"); dId = b.getLong("dId"); dTime = b.getLong("dTime"); dNumber = b.getString("dNumber", ""); dRetry = b.getBoolean("dRetry"); }  // the same place after a change of colours
        draw(false); final int at = b == null ? 0 : b.getInt("at"); if (at > 0 && scroller != null) { final ScrollView v = scroller; v.post(() -> v.scrollTo(0, at)); }
    }
    private static boolean night(Configuration c) { return (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; }
    private void colours(boolean night) {
        dark = night; bg = dark ? 0xFF0B0B0F : 0xFFF5F3EC; card = dark ? 0xFF18181F : 0xFFFFFFFF; card2 = dark ? 0xFF26262F : 0xFFE9E6DB; ink = dark ? 0xFFF7F7F2 : 0xFF14140F; soft = dark ? 0xFFA3A3B0 : 0xFF5F5F57; link = dark ? LIME : ink; warn = dark ? 0xFFFF8A66 : 0xFFB93A14;
    }
    private void bars() { getWindow().setStatusBarColor(bg); getWindow().setNavigationBarColor(bg); barIcons(); }
    private void barIcons() { getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR); }
    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); if (night(c) != dark) recolour(null); }  // the phone changed its theme
    /** Draws the page in the other colours: a circle that grows out of the button that was tapped, or a short fade. */
    private void recolour(View from) {
        ViewGroup root = findViewById(android.R.id.content); int w = root.getWidth(), h = root.getHeight(); if (w == 0 || h == 0) { colours(!dark); bars(); draw(false); return; }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); root.draw(new Canvas(b)); ImageView old = new ImageView(this); old.setImageBitmap(b); old.setScaleType(ImageView.ScaleType.FIT_XY); old.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int[] a = new int[2], z = new int[2]; if (from != null) { from.getLocationInWindow(a); root.getLocationInWindow(z); } final int x = from == null ? 0 : a[0] - z[0] + from.getWidth() / 2, y = from == null ? 0 : a[1] - z[1] + from.getHeight() / 2, was = bg;
        colours(!dark); draw(false); final View page = root.getChildAt(0); final int now = bg; FrameLayout.LayoutParams full = new FrameLayout.LayoutParams(-1, -1);
        if (from == null) { bars(); root.addView(old, full); old.animate().alpha(0).setDuration(260).withEndAction(() -> root.removeView(old)); return; }
        root.addView(old, 0, full); page.setVisibility(View.INVISIBLE); changing = true;
        page.post(() -> {
            page.setVisibility(View.VISIBLE); if (!page.isAttachedToWindow()) { changing = false; bars(); root.removeView(old); return; }
            Animator c = ViewAnimationUtils.createCircularReveal(page, x, y, 0, (float) Math.hypot(Math.max(x, w - x), Math.max(y, h - y))); c.setDuration(520); c.setInterpolator(new PathInterpolator(0.4f, 0, 0.2f, 1));
            c.addListener(new AnimatorListenerAdapter() { @Override public void onAnimationEnd(Animator q) { changing = false; root.removeView(old); bars(); } }); c.start();
            ValueAnimator t = ValueAnimator.ofArgb(was, now); t.setDuration(300); t.addUpdateListener(q -> { int m = (int) q.getAnimatedValue(); getWindow().setStatusBarColor(m); getWindow().setNavigationBarColor(m); if (q.getAnimatedFraction() > 0.4f) barIcons(); }); t.start();
            if (themeIcon != null) { themeIcon.setRotation(-120); themeIcon.setScaleX(0.4f); themeIcon.setScaleY(0.4f); themeIcon.animate().rotation(0).scaleX(1).scaleY(1).setDuration(520).setInterpolator(new OvershootInterpolator(1.6f)); }
        });
    }
    private Typeface font(int weight) { Typeface t = new Typeface.Builder(getAssets(), "fonts/bricolage.ttf").setFontVariationSettings("'wght' " + weight + ", 'opsz' 24").build(); return t == null ? Typeface.DEFAULT_BOLD : t; }
    @Override protected void onNewIntent(Intent i) { setIntent(i); demo = i.getBooleanExtra("demo", false); if (demo) { demoPage(i); scroller = null; draw(false); final int down = i.getIntExtra("down", 0); if (down > 0 && scroller != null) { final ScrollView v = scroller; v.post(() -> v.scrollTo(0, dp(down))); } if (i.getBooleanExtra("keyhelp", false)) keyHelp(); } else if (!page.equals("welcome") || prefs().getBoolean("welcomed", false)) go("home"); }
    @Override public void onBackPressed() { if (page.equals("home") && searching) closeSearch(); else if (page.equals("welcome") && step > 0) toStep(step - 1); else if (page.equals("about")) go("settings"); else if (page.equals("home") || page.equals("welcome") && !prefs().getBoolean("welcomed", false)) super.onBackPressed(); else go("home"); }
    @Override protected void onResume() { super.onResume(); if (!CallService.running && CallService.needed(this)) CallService.sync(this); names.clear(); looked.clear(); shown = -1; h.post(refresh);
        if (!demo && prefs().getBoolean("welcomed", false)) { if (wantUpdate && getPackageManager().canRequestPackageInstalls()) { wantUpdate = false; Update.install(this); } else Update.check(this, false); } }
    @Override protected void onPause() { super.onPause(); if ((getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) != 0) draw(false); h.removeCallbacks(refresh); stopPlaying(); busyStop(); busyLook(""); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) { if (c == 3) { if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) toast("Allowed. Tap Record when you are ready"); return; } if (c == 6) { toast(r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED ? "Allowed. Tap the button again" : "I can't call anyone without that"); return; } names.clear(); looked.clear(); draw(false); }
    @Override protected void onDestroy() { super.onDestroy(); loader.shutdownNow(); }
    private final Runnable refresh = new Runnable() { public void run() {
        if (page.equals("home") && searching && rows != null) { if (shown != CallStore.version) { shown = CallStore.version; if (!demo) calls = taken(); fillCalls(); } }
        else if ((page.equals("home") || page.equals("about")) && updateShown != Update.stamp || page.equals("home") && shown != CallStore.version || page.equals("welcome") && !tourState().equals(tourShown)) draw(false); else live();
        if (player != null && track != null) { track.played(player.getCurrentPosition() / (float) Math.max(1, player.getDuration())); clock.setText(time(player.getCurrentPosition() / 1000)); }
        h.postDelayed(this, player != null ? 100 : 700);
    } };
    private void live() {
        if (status != null) {
            boolean call = CallService.onCall, any = aiOn() || recOn();
            if (tab.equals("schedule")) { status.setText(call && !demo ? CallService.status : nextCall); wave.mode(call ? WaveView.BUSY : planned ? WaveView.CALM : WaveView.OFF); } else {
            status.setText(demo ? "AI is answering calls, recorder is the backup" : CallService.running ? CallService.status : "Calls ring as normal"); wave.mode(call ? WaveView.BUSY : any ? WaveView.CALM : WaveView.OFF); } take.setVisibility(call ? View.VISIBLE : View.GONE);
        }
        if (updating != null) { updating.setText(demo ? "" : Update.state); updating.setVisibility(updating.length() == 0 ? View.GONE : View.VISIBLE); }
        if (checks != null) checklist();
        if (taking != null) busyLook("");
        if (result != null) { result.setText(test); result.setVisibility(test.isEmpty() ? View.GONE : View.VISIBLE); }
    }
    private ScrollView scroller;
    private void draw(boolean slide) {
        final int at = slide || scroller == null ? 0 : scroller.getScrollY(); scroller = null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE); stopPlaying(); busyStop(); busyText = busyRec = busyPlay = busyBack = null; status = result = clock = null; wave = track = null; bar = rows = null; find = null; updating = null; updateShown = Update.stamp; checks = null; checked = ""; shown = CallStore.version;
        if (page.equals("settings")) settings(slide); else if (page.equals("about")) about(slide); else if (page.equals("welcome")) welcome(slide); else if (page.equals("call")) detail(slide); else if (page.equals("plan")) plan(slide); else home(slide);
        live(); if (at > 0 && scroller != null) { final ScrollView v = scroller; v.post(() -> v.scrollTo(0, at)); }
    }

    // ---- home
    private void home(boolean slide) {
        LinearLayout l = screen(slide), r = row(); boolean any = aiOn() || recOn(); int back = any ? LIME : card, on = any ? DARK : ink;
        r.setMinimumHeight(dp(64)); TextView hey = text(r, CallService.owner(this).isEmpty() ? "Hey there" : "Hey " + CallService.owner(this), 30, ink, big); hey.setLayoutParams(grow()); hey.setMaxLines(2); hey.setEllipsize(TextUtils.TruncateAt.END); ImageView g = icon(R.drawable.ic_tune, ink, card, 48, 12); g.setContentDescription("Settings"); ((LinearLayout.LayoutParams) g.getLayoutParams()).leftMargin = dp(10);
        ImageView k = icon(dark ? R.drawable.ic_moon : R.drawable.ic_sun, ink, card, 48, 12); k.setContentDescription(dark ? "Dark theme. Tap for light" : "Light theme. Tap for dark"); themeIcon = k; r.addView(press(k, this::flipTheme));
        r.addView(press(g, () -> go("settings"))); l.addView(r); updateCard(l); LinearLayout t = row(); t.setBackground(round(card, 28)); t.setPadding(dp(5), dp(5), dp(5), dp(5)); tab(t, "Attend", "attend"); tab(t, "Schedule", "schedule"); l.addView(t, wide(8)); if (tab.equals("schedule")) { schedule(l); return; }

        LinearLayout hero = card(l, back, 8); hero.setPadding(dp(22), dp(22), dp(22), dp(22));
        text(hero, any ? "Relax, I've got\nyour calls" : "You're on\nyour own", 34, on, big).setLineSpacing(0, 0.95f);
        wave = new WaveView(this, 34, on, on); LinearLayout.LayoutParams w = new LinearLayout.LayoutParams(-1, dp(56)); w.topMargin = dp(16); w.bottomMargin = dp(14); hero.addView(wave, w);
        status = text(hero, "", 14.5f, on, null); take = pill(hero, "Take over the call", DARK, LIME, () -> startService(new Intent(this, CallService.class).setAction("takeover")));

        LinearLayout two = column(); l.addView(two, wide(12));
        tile(two, R.drawable.ic_spark, "AI answers", "After " + prefs().getInt("delay", 10) + " seconds", aiOn(), LIME, this::flipAi);
        tile(two, R.drawable.ic_mic, "Recorder", "When nobody answers", recOn(), LILAC, this::flipRec);

        calls = taken(); if (calls.isEmpty()) { searching = false; query = ""; }
        l.setClipToPadding(false); bar = column(); bar.setBackgroundColor(bg); bar.setPadding(dp(18), dp(8), dp(18), dp(10)); bar.setClickable(true); LinearLayout.LayoutParams b = wide(20); b.leftMargin = b.rightMargin = -dp(18); l.addView(bar, b); callsBar();
        if (!demo && !Contacts.allowed(this)) pill(l, "Show names and photos from my contacts", card2, ink, this::askContacts);
        rows = column(); l.addView(rows); fillCalls(); final ScrollView v = scroller; v.setOnScrollChangeListener((x, a, c, d, e) -> stick()); l.addOnLayoutChangeListener((x, a, c, d, e, f, m, n, o) -> stick()); v.post(this::room);
    }
    private void tab(LinearLayout p, String s, String name) { boolean on = tab.equals(name); TextView t = text(p, s, 15.5f, on ? bg : ink, mid); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(48)); t.setBackground(tap(on ? ink : card, 24)); t.setSelected(on); t.setLayoutParams(grow()); press(t, () -> { if (tab.equals(name)) return; keyboard(false); searching = false; query = ""; tab = name; draw(true); }); }
    /** Calls Yap answered. The ones it made are on the Schedule tab. */
    private List<CallStore.Call> taken() { List<CallStore.Call> l = demo ? sample() : CallStore.all(this); l.removeIf(x -> x.kind.equals("out")); return l; }

    // ---- scheduled calls
    private String nextCall = ""; private boolean planned;
    private void schedule(LinearLayout l) {
        List<Plans.Plan> ps = demo ? samplePlans() : Plans.all(this); planned = !ps.isEmpty(); int on = planned ? DARK : ink; LinearLayout hero = card(l, planned ? LILAC : card, 8); hero.setPadding(dp(22), dp(22), dp(22), dp(22));
        text(hero, planned ? "I'll make\nthe call" : "Someone\nto call?", 34, on, big).setLineSpacing(0, 0.95f); wave = new WaveView(this, 34, on, on); LinearLayout.LayoutParams w = new LinearLayout.LayoutParams(-1, dp(56)); w.topMargin = dp(16); w.bottomMargin = dp(14); hero.addView(wave, w);
        nextCall = planned ? "Next: " + title(as(ps.get(0))) + ", " + when(ps.get(0).time) : "Pick a person, a time and your message. I call, play it, and record what they say."; status = text(hero, "", 14.5f, on, null); take = pill(hero, "Take over the call", DARK, LILAC, () -> startService(new Intent(this, CallService.class).setAction("takeover")));
        pill(l, "Schedule a call", ink, bg, () -> { if (!demo && ps.size() >= PlanRule.MOST) { toast("Up to " + PlanRule.MOST + " calls can wait at once"); return; } edit(null); });
        if (planned) { l.addView(heading("Coming up"), wide(24)); for (Plans.Plan p : ps) planRow(l, p); }
        List<CallStore.Call> out = demo ? sample() : CallStore.all(this); out.removeIf(x -> !x.kind.equals("out")); if (out.isEmpty()) return;
        l.addView(heading("Calls I made"), wide(24)); int n = 0; for (CallStore.Call x : out) if (n++ < most) callRow(l, x); if (n > most) pill(l, "Show older calls", card2, ink, () -> { most += 30; draw(false); });
    }
    private CallStore.Call as(Plans.Plan p) { CallStore.Call x = new CallStore.Call(); x.number = p.number; x.time = p.time; return x; }  // to show its name and photo
    private String when(long t) { String day = DateUtils.isToday(t) ? "today" : DateUtils.isToday(t - 86400000) ? "tomorrow" : new SimpleDateFormat("EEE d MMM", Locale.ENGLISH).format(new Date(t)); return day + ", " + new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(new Date(t)); }
    private void planRow(LinearLayout l, Plans.Plan p) {
        CallStore.Call x = as(p); LinearLayout k = row(), m = column(); k.setBackground(tap(card, 26)); k.setPadding(dp(14), dp(14), dp(18), dp(14)); k.addView(avatar(x, 52)); m.setPadding(dp(14), 0, 0, 0); k.addView(m, grow());
        TextView n = text(m, title(x), 17, ink, mid); n.setMaxLines(1); n.setEllipsize(TextUtils.TruncateAt.END); text(m, p.calling ? "Calling now" : when(p.time) + (p.second ? "  ·  second try" : ""), 14.5f, soft, null).setPadding(0, dp(3), 0, 0); l.addView(press(k, () -> { if (!p.calling) edit(p); }), wide(10));
    }
    // the page for one scheduled call; d is for draft
    private long dId, dTime; private String dNumber = ""; private boolean dRetry;
    private void edit(Plans.Plan p) {
        Calendar c = Calendar.getInstance(); c.add(Calendar.HOUR_OF_DAY, 1); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); dId = p == null ? 0 : p.id; dTime = p == null ? c.getTimeInMillis() : p.time; dNumber = p == null ? "" : p.number; dRetry = p != null && p.retry;
        if (!demo) { BusyMessage.delete(this, Plans.DRAFT); if (p != null) try { BusyMessage.copy(this, p.file(), Plans.DRAFT); } catch (IOException e) { toast("The message is missing. Record it again"); } } go("plan");
    }
    private void plan(boolean slide) {
        LinearLayout l = screen(slide); top(l, dId == 0 ? "New call" : "Change call");
        LinearLayout a = card(l, card, 12); named(a, R.drawable.ic_call, LIME, "Who"); EditText n = new EditText(this); n.setInputType(InputType.TYPE_CLASS_PHONE); n.setSingleLine(); n.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)}); n.setText(dNumber); n.setHint("Phone number"); n.setTextSize(20); n.setTextColor(ink); n.setHintTextColor(soft); n.setBackground(round(card2, 22)); n.setPadding(dp(18), dp(14), dp(18), dp(14)); n.setContentDescription("Phone number"); a.addView(n, wide(12));
        CallStore.Call x = new CallStore.Call(); x.number = dNumber; TextView known = text(a, "", 15.5f, ink, mid); known.setPadding(dp(4), dp(8), 0, 0); String name = dNumber.isEmpty() ? "" : saved(x); known.setText(name); known.setVisibility(name.isEmpty() ? View.GONE : View.VISIBLE);
        n.addTextChangedListener(new TextWatcher() { public void beforeTextChanged(CharSequence s, int i, int j, int k) { } public void onTextChanged(CharSequence s, int i, int j, int k) { } public void afterTextChanged(Editable s) { dNumber = s.toString(); known.setVisibility(View.GONE); } });
        pill(a, "Pick a contact", card2, ink, () -> { if (demo) return; try { startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), 5); } catch (ActivityNotFoundException e) { toast("No contacts app found"); } });

        LinearLayout b = card(l, card, 10); named(b, R.drawable.ic_bell, FUN[2], "When"); LinearLayout r = row(); TextView day = pill(r, "", card2, ink, () -> { }), hour = pill(r, "", card2, ink, () -> { }); day.setLayoutParams(grow()); hour.setLayoutParams(half(10)); b.addView(r, wide(12));
        Runnable show = () -> { day.setText(new SimpleDateFormat("EEE d MMM", Locale.ENGLISH).format(new Date(dTime))); hour.setText(new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(new Date(dTime))); }; show.run();
        press(day, () -> { Calendar c = Calendar.getInstance(); c.setTimeInMillis(dTime); DatePickerDialog d = new DatePickerDialog(this, (v, y, m, k) -> { c.set(y, m, k); dTime = c.getTimeInMillis(); show.run(); }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)); d.getDatePicker().setMinDate(System.currentTimeMillis() - 1000); d.show(); });
        press(hour, () -> { Calendar c = Calendar.getInstance(); c.setTimeInMillis(dTime); new TimePickerDialog(this, (v, k, m) -> { c.set(Calendar.HOUR_OF_DAY, k); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0); dTime = c.getTimeInMillis(); show.run(); }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), android.text.format.DateFormat.is24HourFormat(this)).show(); });
        toggle(b, "Try once more", "5 minutes later, if they don't pick up", dRetry, on -> dRetry = on);

        messageCard(l, Plans.DRAFT);
        pill(l, dId == 0 ? "Schedule it" : "Save changes", ink, bg, () -> keep(false)); pill(l, "Call now", card, ink, () -> keep(true));
        if (dId != 0) pill(l, "Delete this call", card, warn, () -> new AlertDialog.Builder(this).setMessage("Delete this scheduled call?").setPositiveButton("Delete", (d, w) -> { if (!demo) { Plans.remove(this, dId); CallService.sync(this); } go("home"); }).setNegativeButton("Cancel", null).show());
        text(l, "Your SIM's call charges apply. Keep the phone on. I can't tell a person from their voicemail. Only call people who won't mind, and never use this for ads.", 14, soft, null).setPadding(dp(4), dp(16), dp(4), 0);
    }
    private void keep(boolean now) {
        if (demo) return; String to = PlanRule.number(dNumber); if (to.isEmpty()) { toast("Type a full phone number, or pick a contact"); return; }
        if (getSystemService(android.telephony.TelephonyManager.class).isEmergencyNumber(to)) { toast("I can't call emergency numbers"); return; }
        if (taking != null || reading != null) { toast("Finish your message first"); return; } if (!BusyMessage.has(this, Plans.DRAFT)) { toast("Record or upload your message first"); return; }
        if (!now && dTime < System.currentTimeMillis() + 30000) { toast("Pick a time that is still to come"); return; } if (now && CallService.onCall) { toast("Wait until the call is over"); return; } if (!setUp()) return;
        if (!has(Manifest.permission.CALL_PHONE)) {
            if (prefs().getBoolean("askedCall", false) && !shouldShowRequestPermissionRationale(Manifest.permission.CALL_PHONE)) { toast("Tap Permissions and allow Phone"); startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))); }
            else { prefs().edit().putBoolean("askedCall", true).apply(); requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, 6); } return;
        }
        CallStore.Call x = new CallStore.Call(); x.number = to; busyStop(); busyLook("");
        new AlertDialog.Builder(this).setTitle("Call " + title(x) + (now ? " now?" : "?")).setMessage((now ? "" : "I'll call " + when(dTime) + ". ") + "When they pick up, I play your message and record the reply.").setPositiveButton(now ? "Call now" : "Schedule", (d, w) -> {
            for (Plans.Plan q : Plans.all(this)) if (q.id == dId && q.calling) { toast("That call is already being made"); go("home"); return; }
            Plans.Plan p = new Plans.Plan(); p.id = dId == 0 ? System.currentTimeMillis() : dId; p.number = to; p.retry = dRetry; p.time = now ? System.currentTimeMillis() : dTime; p.warned = now;
            try { BusyMessage.copy(this, Plans.DRAFT, p.file()); } catch (IOException e) { toast("Could not save your message"); return; }
            BusyMessage.delete(this, Plans.DRAFT); Plans.put(this, p); CallService.sync(this); if (!now) toast("Scheduled for " + when(p.time)); tab = "schedule"; go("home");
        }).setNegativeButton("Cancel", null).show();
    }
    private void toggle(LinearLayout p, String title, String about, boolean on, java.util.function.Consumer<Boolean> set) {
        LinearLayout m = row(), t = column(); text(t, title, 16, ink, null); text(t, about, 13.5f, soft, null); m.addView(t, grow()); Switch s = new Switch(this); s.setChecked(on); s.setMinHeight(dp(48)); s.setContentDescription(title); int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(st, new int[]{link, soft})); s.setTrackTintList(new ColorStateList(st, new int[]{(link & 0xFFFFFF) | 0x66000000, (soft & 0xFFFFFF) | 0x44000000})); s.setOnCheckedChangeListener((v, x) -> set.accept(x)); m.addView(s); p.addView(m, wide(4));
    }
    /** Keeps the title, search and filters at the top once the page has scrolled past them. */
    private void stick() { if (bar == null || scroller == null) return; int past = Math.max(0, scroller.getScrollY() - bar.getTop()); bar.setTranslationY(past); bar.setElevation(past > 0 ? dp(6) : 0); }
    /** With few results the page would be too short to stay scrolled, and the bar would jump. */
    private void room() {
        if (bar == null || rows == null || scroller == null || scroller.getHeight() == 0) return; boolean stuck = searching || bar.getTranslationY() > 0; tall = Math.max(tall, scroller.getHeight());  // the height without the keyboard
        rows.setMinimumHeight(stuck ? Math.max(0, tall - scroller.getPaddingTop() - scroller.getPaddingBottom() - bar.getHeight() - dp(48)) : 0);
    }
    private void callsBar() {
        bar.removeAllViews(); LinearLayout t = row(); t.setMinimumHeight(dp(52)); bar.addView(t); int fresh = 0; for (CallStore.Call x : calls) if (!x.seen) fresh++;
        if (searching) {
            EditText e = find = new EditText(this); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); e.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_FLAG_NO_EXTRACT_UI); e.setSingleLine(); e.setHint("Name, number or word"); e.setText(query); e.setSelection(query.length()); e.setTextSize(17); e.setTextColor(ink); e.setHintTextColor(soft); e.setBackground(round(card, 24)); e.setPadding(dp(18), 0, dp(18), 0); e.setMinHeight(dp(48));
            e.addTextChangedListener(new TextWatcher() { public void beforeTextChanged(CharSequence x, int a, int b, int c) { } public void onTextChanged(CharSequence x, int a, int b, int c) { } public void afterTextChanged(Editable x) { query = x.toString(); most = 30; h.removeCallbacks(refill); h.postDelayed(refill, 120); } });
            e.setOnEditorActionListener((x, a, k) -> { keyboard(false); return true; }); t.addView(e, grow()); ImageView c = icon(R.drawable.ic_close, ink, card, 48, 13); c.setContentDescription("Close search"); ((LinearLayout.LayoutParams) c.getLayoutParams()).leftMargin = dp(8); t.addView(press(c, this::closeSearch));
        } else {
            text(t, "Calls", 26, ink, big).setLayoutParams(grow()); if (fresh > 0) { TextView n = text(t, fresh + " new", 13, DARK, mid); n.setBackground(round(LIME, 14)); n.setPadding(dp(12), dp(4), dp(12), dp(5)); }
            if (!calls.isEmpty()) { ImageView g = icon(R.drawable.ic_search, ink, card, 48, 12); g.setContentDescription("Search calls"); ((LinearLayout.LayoutParams) g.getLayoutParams()).leftMargin = dp(10); t.addView(press(g, this::openSearch)); }
        }
        if (!calls.isEmpty()) { chips = row(); bar.addView(chips, wide(8)); chipsRow(); }
    }
    private void chipsRow() { chips.removeAllViews(); chip(chips, "All", "all"); chip(chips, "AI", "ai"); chip(chips, "Recordings", "voicemail"); }
    private final Runnable refill = () -> { if (rows != null && !isDestroyed()) fillCalls(); };
    private void fillCalls() {
        rows.removeAllViews(); int count = 0; for (CallStore.Call x : calls) if ((filter.equals("all") || filter.equals(x.kind)) && found(x)) { if (count++ < most) callRow(rows, x); }
        if (count > most) pill(rows, "Show older calls", card2, ink, () -> { most += 30; fillCalls(); });
        if (count == 0) { boolean none = calls.isEmpty(), q = !query.trim().isEmpty(); LinearLayout e = card(rows, card, 4); text(e, none ? "Nothing yet" : q ? "No matches" : "Nothing here", 20, ink, big); text(e, none ? "Calls I take for you show up here." : !q ? "Try another filter." : filter.equals("all") ? "Try a name, a number or a word from the chat." : "Try All, or another word.", 15, soft, null); }
        room();
    }
    private boolean found(CallStore.Call x) {
        if (query.trim().isEmpty()) return true; StringBuilder chat = new StringBuilder(); for (int i = 0; i < x.lines.length(); i++) chat.append(x.lines.optJSONArray(i).optString(1)).append('\n');
        return Search.match(query, x.number, x.number.isEmpty() || x.kind.equals("old") ? title(x) : demo ? saved(x) : names.getOrDefault(x.number, ""), x.name, summary(x), chat.toString());
    }
    private void openSearch() {
        searching = true; callsBar(); room(); find.requestFocus(); keyboard(true); h.postDelayed(() -> { if (bar != null && scroller != null) scroller.smoothScrollTo(0, bar.getTop()); }, 120);
        Set<String> need = new HashSet<>(); for (CallStore.Call x : calls) if (!names.containsKey(x.number)) need.add(x.number); if (demo || need.isEmpty()) return;
        new Thread(() -> { Map<String, String> got = new HashMap<>(); for (String n : need) got.put(n, Contacts.name(this, n)); h.post(() -> { names.putAll(got); if (!query.trim().isEmpty()) refill.run(); }); }, "names").start();  // rows look names up as they are shown; searching needs them all
    }
    private void closeSearch() { keyboard(false); searching = false; query = ""; most = 30; h.removeCallbacks(refill); callsBar(); fillCalls(); }
    private void keyboard(boolean show) { InputMethodManager m = getSystemService(InputMethodManager.class); if (find == null) return; if (show) find.post(() -> m.showSoftInput(find, 0)); else m.hideSoftInputFromWindow(find.getWindowToken(), 0); }
    /** False if there is nothing to update to. */
    private boolean updateCard(LinearLayout l) {
        int say = demo ? demoUpdate ? UpdateRule.OFFER : UpdateRule.NONE : Update.say(this); JSONObject o = demo ? null : Update.found(this); if (say == UpdateRule.NONE || o == null && !demo) return false;
        String news = demo ? "Made-up news for a screenshot." : o.optString("news"); LinearLayout c = card(l, FUN[1], 8), b = row(); text(c, say == UpdateRule.MUST ? "Please update Yap" : "Yap " + (demo ? "9.9" : o.optString("name")) + " is ready", 22, DARK, big);
        text(c, news.length() > 160 ? news.substring(0, 160) : news, 15, DARK, null).setPadding(0, dp(4), 0, 0); updating = text(c, "", 15, DARK, mid); updating.setPadding(0, dp(8), 0, 0); if (!demo && Update.busy) return true;
        b.setBaselineAligned(false); c.addView(b, wide(12)); pill(b, "Update", DARK, FUN[1], this::update).setLayoutParams(half(0)); if (say != UpdateRule.MUST) pill(b, "Later", 0x22111109, DARK, () -> { if (demo) return; Update.later(this); Update.state = ""; draw(false); }).setLayoutParams(half(10)); return true;
    }
    private LinearLayout.LayoutParams half(int left) { LinearLayout.LayoutParams p = grow(); p.leftMargin = dp(left); return p; }
    private void update() {
        if (demo) return; if (getPackageManager().canRequestPackageInstalls()) { Update.install(this); return; }
        wantUpdate = true; toast("Allow Yap to install its updates, then come back"); startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", getPackageName(), null)));
    }
    private void tile(LinearLayout p, int ic, String title, String about, boolean on, int color, Runnable r) {
        LinearLayout c = row(), t = column(); int fg = on ? DARK : ink; c.setBackground(tap(on ? color : card, 24)); c.setPadding(dp(12), dp(9), dp(16), dp(9)); c.setMinimumHeight(dp(60));
        c.addView(icon(ic, on ? color : ink, on ? DARK : card2, 40, 10)); t.setPadding(dp(12), 0, dp(8), 0); text(t, title, 17, fg, mid); text(t, about, 13, on ? 0xCC111109 : soft, null); c.addView(t, grow());
        TextView s = text(c, on ? "On" : "Off", 13, on ? color : soft, mid); s.setBackground(round(on ? DARK : card2, 14)); s.setPadding(dp(14), dp(5), dp(14), dp(6));
        c.setContentDescription(title + ". " + about); c.setAccessibilityDelegate(new View.AccessibilityDelegate() { @Override public void onInitializeAccessibilityNodeInfo(View v, AccessibilityNodeInfo i) { super.onInitializeAccessibilityNodeInfo(v, i); i.setClassName("android.widget.Switch"); i.setCheckable(true); i.setChecked(on); } });
        p.addView(press(c, r), wide(p.getChildCount() > 0 ? 8 : 0));
    }
    private void flipRec() { if (demo || !recOn() && !setUp()) return; prefs().edit().putInt("audioFails", 0).putBoolean("record", !recOn()).apply(); CallService.sync(this); draw(false); }
    private void flipAi() {
        if (demo) return;
        if (aiOn()) { prefs().edit().putBoolean("ai", false).apply(); CallService.sync(this); draw(false); return; }
        if (prefs().getString("key", "").isEmpty()) { toast("Add the Gemini key first"); go("settings"); return; }
        if (!setUp()) return;
        Runnable on = () -> { prefs().edit().putInt("audioFails", 0).putBoolean("ai", true).putBoolean("agreed", true).apply(); CallService.sync(this); draw(false); };
        if (prefs().getBoolean("agreed", false)) on.run();
        else new AlertDialog.Builder(this).setTitle("Let the AI answer every caller?").setMessage("Callers' voices are sent to Google Gemini. With a free key, Google may use the calls to improve its products, and staff may review them. A paid key avoids that.").setPositiveButton("Turn on", (d, w) -> on.run()).setNegativeButton("Cancel", null).show();
    }
    private void chip(LinearLayout p, String s, String f) { boolean on = filter.equals(f); TextView t = text(p, s, 14, on ? bg : ink, mid); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(44)); t.setPadding(dp(18), 0, dp(18), 0); t.setBackground(tap(on ? ink : card, 22)); t.setSelected(on); LinearLayout.LayoutParams x = new LinearLayout.LayoutParams(-2, -2); x.rightMargin = dp(8); t.setLayoutParams(x); press(t, () -> { filter = f; most = 30; chipsRow(); fillCalls(); }); }
    private TextView avatar(CallStore.Call x, int size) {
        TextView t = new TextView(this); t.setTextSize(size / 2.5f); t.setTypeface(big); t.setTextColor(DARK); t.setGravity(Gravity.CENTER); t.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size))); t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        face(t, x, size, photos.get(x.number)); if (x.number.isEmpty() || looked.contains(x.number) || !demo && !Contacts.allowed(this)) return t;
        loader.execute(() -> { 
            if (!looked.contains(x.number)) { Bitmap p = demo ? samplePhoto(x) : Contacts.photo(this, x.number, dp(76)); if (p == null) photos.remove(x.number); else photos.put(x.number, p); looked.add(x.number); }  // once per person
            h.post(() -> face(t, x, size, photos.get(x.number)));
        }); return t;
    }
    /** The contact's photo, or the first letter on a colour. */
    private void face(TextView t, CallStore.Call x, int size, Bitmap photo) {
        if (photo != null) { t.setText(""); t.setBackground(new BitmapDrawable(getResources(), photo)); return; }
        String s = saved(x); int c = s.isEmpty() ? 0 : s.codePointAt(0); t.setText(c != 0 && Character.isLetter(c) ? new String(Character.toChars(c)).toUpperCase() : "#"); t.setBackground(round(FUN[Math.floorMod(x.number.hashCode(), FUN.length)], size / 2f));
    }
    private Bitmap samplePhoto(CallStore.Call x) {  // a drawn face, for screenshots
        if (!x.number.endsWith("2")) return null; Bitmap b = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); c.drawColor(0xFF6A4FD0); p.setColor(0xFFFFC96B); c.drawCircle(150, 80, 38, p); c.drawOval(75, 128, 225, 280, p); return Contacts.circle(b, dp(76));
    }
    private void callRow(LinearLayout l, CallStore.Call x) {
        LinearLayout k = row(), m = column(), a = row(), b = row(); k.setBackground(tap(card, 26)); k.setPadding(dp(14), dp(14), dp(18), dp(14)); k.addView(avatar(x, 52)); m.setPadding(dp(14), 0, 0, 0); k.addView(m, grow());
        TextView n = text(a, title(x), 17, ink, mid); n.setLayoutParams(grow()); n.setMaxLines(1); n.setEllipsize(TextUtils.TruncateAt.END); text(a, ago(x), 12.5f, soft, null).setPadding(dp(8), 0, 0, 0); m.addView(a);
        boolean out = x.kind.equals("out"); ImageView i = icon(out ? R.drawable.ic_call : x.kind.equals("voicemail") ? R.drawable.ic_mic : R.drawable.ic_spark, x.kind.equals("voicemail") ? (dark ? LILAC : 0xFF6A4FD0) : link, 0, 16, 0); i.setContentDescription(out ? "Scheduled call" : x.kind.equals("voicemail") ? "Recorder" : "AI"); b.addView(i);
        TextView s = text(b, summary(x), 14.5f, x.seen ? soft : ink, null); s.setLayoutParams(grow()); s.setPadding(dp(7), 0, 0, 0); s.setMaxLines(1); s.setEllipsize(TextUtils.TruncateAt.END);
        if (!x.seen) { View d = new View(this); d.setBackground(round(dark ? LIME : 0xFF6A4FD0, 5)); d.setContentDescription("New"); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(10), dp(10)); p.leftMargin = dp(10); b.addView(d, p); }
        LinearLayout.LayoutParams q = wide(3); m.addView(b, q); l.addView(press(k, () -> { openCall = x.time; if (!demo && !x.seen) CallStore.seen(this, x.time); go("call"); }), wide(10));
    }
    private void askContacts() {
        if (prefs().getBoolean("askedContacts", false) && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS)) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
        else { prefs().edit().putBoolean("askedContacts", true).apply(); requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, 2); }
    }
    private String saved(CallStore.Call x) { return demo ? x.number.endsWith("1") ? "Kumar" : x.number.endsWith("2") ? "Priya" : "" : names.computeIfAbsent(x.number, n -> Contacts.name(this, n)); }
    private String title(CallStore.Call x) { return x.kind.equals("old") ? "Test version messages" : x.number.isEmpty() ? "Private number" : saved(x).isEmpty() ? x.number : saved(x); }
    private String ago(CallStore.Call x) { long now = System.currentTimeMillis(); return now - x.time < 60000 ? "now" : DateUtils.getRelativeTimeSpanString(x.time, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_ALL).toString(); }
    private String time(int s) { return s / 60 + ":" + String.format(Locale.ENGLISH, "%02d", s % 60); }
    private String summary(CallStore.Call x) { return !x.note.isEmpty() ? (x.name.isEmpty() || x.name.equalsIgnoreCase(saved(x)) ? "" : x.name + ": ") + x.note : !x.recording.isEmpty() ? "Left a recording, " + time(x.seconds) : x.kind.equals("voicemail") ? "Hung up without a message" : x.lines.length() > 1 ? "No note. Open to read the chat" : "No message left"; }

    // ---- one call
    private void detail(boolean slide) {
        CallStore.Call f = null; for (CallStore.Call y : demo ? sample() : CallStore.all(this)) if (y.time == openCall) f = y;
        if (f == null) { page = "home"; home(slide); return; }
        final CallStore.Call x = f; LinearLayout l = screen(slide); top(l, null);
        LinearLayout who = row(), w = column(); who.addView(avatar(x, 76)); w.setPadding(dp(16), 0, 0, 0); text(w, title(x), 28, ink, big); if (!saved(x).isEmpty()) text(w, x.number, 15, soft, null).setTextIsSelectable(true);
        text(w, new SimpleDateFormat("EEE d MMM, h:mm a", Locale.ENGLISH).format(new Date(x.time)) + (x.seconds > 0 ? "  ·  " + time(x.seconds) : ""), 14, soft, null); who.addView(w, grow()); l.addView(who, wide(12));

        if (!x.recording.isEmpty()) {
            LinearLayout c = card(l, LILAC, 20), r = row(); play = icon(R.drawable.ic_play, LILAC, DARK, 60, 17); play.setContentDescription("Play recording"); r.addView(press(play, () -> playOrPause(x)));
            track = new WaveView(this, 36, DARK, 0x55111109); track.setContentDescription("Recording. Tap to jump"); track.peaks(new float[]{0.1f}); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(56), 1); p.leftMargin = dp(16); r.addView(track, p); c.addView(r);
            LinearLayout b = row(); clock = text(b, "0:00", 13, DARK, mid); clock.setLayoutParams(grow()); text(b, time(x.seconds), 13, DARK, mid); LinearLayout.LayoutParams q = wide(6); q.leftMargin = dp(76); c.addView(b, q);
            track.onSeek(v -> { if (player == null) playOrPause(x); if (player != null) { player.seekTo((int) (v * player.getDuration())); track.played(v); } });
            final WaveView t = track; new Thread(() -> { float[] k = peaks(x, t.bars()); h.post(() -> t.peaks(k)); }).start();
        } else { LinearLayout c = card(l, LIME, 20); text(c, "The gist", 14, DARK, mid); TextView s = text(c, summary(x), 21, DARK, mid); s.setPadding(0, dp(4), 0, 0); s.setTextIsSelectable(true); }

        if (x.kind.equals("out") && !x.recording.isEmpty()) text(l, x.note, 16, ink, mid).setPadding(dp(4), dp(14), dp(4), 0);
        if (!x.recording.isEmpty()) pill(l, "Share recording", card, ink, () -> { if (demo) return; if (getFileStreamPath(x.recording).isFile()) startActivity(ShareProvider.intent(this, x.recording)); else toast("This recording is gone"); });
        LinearLayout act = row(); boolean can = !x.number.isEmpty();
        if (can) { TextView c = pill(act, x.kind.equals("out") ? "Call" : "Call back", ink, bg, () -> startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", x.number, null)))); c.setLayoutParams(grow()); }
        TextView d = pill(act, "Delete", card, warn, () -> new AlertDialog.Builder(this).setMessage(x.recording.isEmpty() ? "Delete this call?" : "Delete this call and its recording?").setPositiveButton("Delete", (a, z) -> { if (!demo) CallStore.delete(this, x.time); go("home"); }).setNegativeButton("Cancel", null).show());
        LinearLayout.LayoutParams dl = grow(); if (can) dl.leftMargin = dp(10); d.setLayoutParams(dl); l.addView(act, wide(12));

        if (x.lines.length() > 0) l.addView(heading("The chat"), wide(28));
        for (int i = 0; i < x.lines.length(); i++) {
            JSONArray a = x.lines.optJSONArray(i); boolean ai = a.optString(0).equals("ai"); LinearLayout b = column(); b.setPadding(dp(18), dp(12), dp(18), dp(14)); float R = dp(24), z = dp(6);
            GradientDrawable g = round(ai ? card2 : card, 24); g.setCornerRadii(ai ? new float[]{R, R, R, R, z, z, R, R} : new float[]{R, R, R, R, R, R, z, z}); b.setBackground(g);
            text(b, ai ? "AI" : saved(x).isEmpty() ? "Caller" : saved(x), 12.5f, ai ? link : dark ? LILAC : 0xFF6A4FD0, mid); TextView m = text(b, a.optString(1).trim(), 16, ink, null); m.setTextIsSelectable(true); m.setLineSpacing(dp(2), 1);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.topMargin = dp(8); p.gravity = ai ? Gravity.END : Gravity.START; if (ai) p.leftMargin = dp(44); else p.rightMargin = dp(44); l.addView(b, p);
        }
    }
    private TextView heading(String s) { TextView t = new TextView(this); t.setText(s); t.setTextSize(22); t.setTextColor(ink); t.setTypeface(big); return t; }
    private float[] peaks(CallStore.Call x, int n) {
        float[] p = new float[n]; if (demo) { for (int i = 0; i < n; i++) p[i] = 0.15f + 0.8f * (float) Math.abs(Math.sin(i * 0.9) * Math.cos(i * 0.31)); return p; }
        try (RandomAccessFile f = new RandomAccessFile(getFileStreamPath(x.recording), "r")) {
            long len = (f.length() - 44) / 2; byte[] b = new byte[4096]; float max = 0.02f;
            for (int i = 0; i < n; i++) { for (int k = 0; k < 4; k++) { f.seek(44 + 2 * (len * (i * 4 + k) / (n * 4))); int got = f.read(b); for (int j = 0; j + 1 < got; j += 2) p[i] = Math.max(p[i], Math.abs((short) ((b[j] & 255) | (b[j + 1] << 8))) / 32768f); } max = Math.max(max, p[i]); }
            for (int i = 0; i < n; i++) p[i] = (float) Math.pow(p[i] / max, 0.8);
        } catch (IOException e) { }
        return p;
    }
    private void playing(boolean on) { if (play != null) { play.setImageResource(on ? R.drawable.ic_pause : R.drawable.ic_play); play.setContentDescription(on ? "Pause" : "Play recording"); } h.removeCallbacks(refresh); h.post(refresh); }
    private void playOrPause(CallStore.Call c) {
        if (player != null) { if (player.isPlaying()) player.pause(); else player.start(); playing(player.isPlaying()); return; }
        try (FileInputStream f = openFileInput(c.recording)) {
            player = new MediaPlayer(); player.setDataSource(f.getFD()); player.prepare(); player.setOnCompletionListener(m -> { stopPlaying(); playing(false); if (track != null) { track.played(0); clock.setText("0:00"); } }); player.start(); playing(true);
        } catch (IOException e) { stopPlaying(); toast("This recording could not be played"); }
    }
    private void stopPlaying() { if (player != null) { player.release(); player = null; } }

    // ---- settings
    private void check(String what, String state, int back, int color) { LinearLayout r = row(); r.setMinimumHeight(dp(44)); text(r, what, 16, ink, null).setLayoutParams(grow()); TextView s = text(r, state, 13, color, mid); s.setBackground(round(back, 14)); s.setPadding(dp(12), dp(4), dp(12), dp(5)); checks.addView(r); }
    private void checklist() {
        boolean[] ok = {granted(), Starter.ready(this), battery(), Contacts.allowed(this), !prefs().getString("key", "").isEmpty()}; String now = Arrays.toString(ok); if (now.equals(checked)) return; checked = now; checks.removeAllViews();
        String[] what = {"Phone permissions", "Connected to call audio", "Runs in the background", "Contact names", "Gemini key"}; boolean all = true; for (boolean x : ok) all &= x;
        for (int i = 0; i < ok.length; i++) if (!ok[i]) check(what[i], "Missing", warn, bg); if (all) check("Setup", "All done", LIME, DARK);
        if (!all) pill(checks, "Fix what is missing", ink, bg, this::fix);
    }
    private void fix() {
        if (!granted()) requestPermissions(PERMS, 1); else if (!Starter.ready(this)) { step = 4; go("welcome"); }
        else if (!battery()) startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", getPackageName(), null)));
        else if (!Contacts.allowed(this)) askContacts(); else toast("Paste your Gemini key in AI brain, below");
    }
    private void slider(ViewGroup p, String title, String key, int low, int high, int normal, String unit) {
        LinearLayout r = row(); text(r, title, 16, ink, null).setLayoutParams(grow()); TextView v = text(r, prefs().getInt(key, normal) + unit, 20, ink, big); p.addView(r, wide(14));
        SeekBar s = new SeekBar(this); s.setMax(high - low); s.setProgress(prefs().getInt(key, normal) - low); s.setProgressTintList(ColorStateList.valueOf(link)); s.setThumbTintList(ColorStateList.valueOf(link)); s.setProgressBackgroundTintList(ColorStateList.valueOf(soft)); s.setMinimumHeight(dp(48)); s.setPadding(dp(12), dp(14), dp(12), dp(14)); s.setContentDescription(title + (unit.equals(" s") ? ", seconds" : ", minutes")); p.addView(s, wide(0));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() { public void onProgressChanged(SeekBar b, int n, boolean user) { v.setText(low + n + unit); if (user && !demo) prefs().edit().putInt(key, low + n).apply(); } public void onStartTrackingTouch(SeekBar b) { } public void onStopTrackingTouch(SeekBar b) { } });
    }
    // your own messages: the recorder's busy message, or the one for a scheduled call. message is the file
    private String message = BusyMessage.OWN;
    private BusyMessage taking, trying, reading; private TextView busyText, busyRec, busyPlay, busyUp, busyBack;
    private void messageCard(LinearLayout l, String file) {
        message = file; boolean own = file.equals(BusyMessage.OWN); LinearLayout c = card(l, card, 10); named(c, R.drawable.ic_mic, LILAC, own ? "Recorder's busy message" : "Your message"); text(c, !own ? "Played when they pick up. Say who you are, and that the call is recorded. Record it here or upload a sound file, up to " + BusyMessage.MAX_S + " seconds. I add a beep, then record the reply." : "Played before the recorder starts. Say that you're busy, and that their message will be recorded. Record it here or upload a sound file, up to " + BusyMessage.MAX_S + " seconds. I add the beep.", 13.5f, soft, null).setPadding(0, dp(10), 0, 0);
        busyText = text(c, "", 15.5f, ink, mid); busyText.setPadding(0, dp(12), 0, 0); LinearLayout r = row(); busyRec = pill(r, "", ink, bg, this::busyRecord); busyRec.setLayoutParams(grow()); busyPlay = pill(r, "", card2, ink, this::busyTry); LinearLayout.LayoutParams p = grow(); p.leftMargin = dp(10); busyPlay.setLayoutParams(p); c.addView(r, wide(12));
        busyUp = pill(c, "Upload a file", card2, ink, this::busyUpload);
        busyBack = pill(c, "Use Yap's voice", card2, ink, () -> new AlertDialog.Builder(this).setMessage("Delete your message and use Yap's voice?").setPositiveButton("Delete", (d, w) -> { busyStop(); if (!demo) BusyMessage.delete(this, BusyMessage.OWN); busyLook(""); }).setNegativeButton("Cancel", null).show()); busyLook("");
    }
    private void busyLook(String problem) {
        if (busyText == null) return; boolean own = !demo && BusyMessage.has(this, message), busyOne = message.equals(BusyMessage.OWN);
        busyText.setText(taking != null ? "Recording " + time(taking.seconds()) + ". Up to " + BusyMessage.MAX_S + " seconds" : reading != null ? "Reading your file" : !problem.isEmpty() ? problem : !busyOne ? own ? "Your message is ready" : "No message yet" : own ? "Now playing to callers: your own message" : "Now playing to callers: Yap's voice, in Tamil");
        busyRec.setText(taking != null ? "Stop" : own ? "Record new" : "Record"); busyPlay.setText(trying != null ? "Stop" : "Play"); boolean busy = taking != null || reading != null; busyRec.setAlpha(reading != null ? 0.4f : 1); busyPlay.setAlpha(busy ? 0.4f : 1); busyUp.setAlpha(busy ? 0.4f : 1); busyBack.setVisibility(busyOne && own && !busy ? View.VISIBLE : View.GONE);
    }
    private void busyStop() { if (taking != null) taking.cancel(); if (trying != null) trying.cancel(); if (reading != null) reading.cancel(); taking = trying = reading = null; }
    private void busyRecord() {
        if (taking != null) { taking.stop(); return; } if (demo || reading != null) return;
        if (CallService.onCall) { toast("Wait until the call is over"); return; }
        if (!has(Manifest.permission.RECORD_AUDIO)) {
            if (prefs().getBoolean("askedMic", false) && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) { toast("Tap Permissions and allow the microphone"); startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))); }
            else { prefs().edit().putBoolean("askedMic", true).apply(); requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 3); } return;
        }
        busyStop(); final BusyMessage[] m = new BusyMessage[1]; m[0] = BusyMessage.record(this, message, problem -> { if (taking != m[0]) return; taking = null; busyLook(problem); if (problem.isEmpty()) toast("Saved. Tap Play to hear it"); }); taking = m[0]; busyLook("");
    }
    private void busyTry() { if (taking != null || reading != null) return; if (trying != null) { busyStop(); busyLook(""); return; } if (CallService.onCall) { toast("Wait until the call is over"); return; } if (!message.equals(BusyMessage.OWN) && !BusyMessage.has(this, message)) { toast("Record or upload your message first"); return; } trying = BusyMessage.preview(this, message, () -> { trying = null; busyLook(""); }); busyLook(""); }

    private void picked(Uri u) {  // Android lets Yap read just this one number, even without the contacts permission
        try (android.database.Cursor q = getContentResolver().query(u, new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER}, null, null, null)) { if (q != null && q.moveToFirst() && q.getString(0) != null) { dNumber = q.getString(0); draw(false); return; } } catch (RuntimeException e) { }
        toast("I couldn't read that number. Type it instead");
    }
    private void busyUpload() {
        if (taking != null || reading != null || demo) return; busyStop(); busyLook("");
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"audio/*", "application/ogg"}), 4); }
        catch (ActivityNotFoundException e) { toast("No file picker found"); }
    }
    @Override protected void onActivityResult(int c, int r, Intent i) {
        super.onActivityResult(c, r, i); if (c == 5 && r == RESULT_OK && i != null && i.getData() != null && page.equals("plan")) { picked(i.getData()); return; } if (c != 4 || r != RESULT_OK || i == null || i.getData() == null || demo) return;
        busyStop(); final BusyMessage[] m = new BusyMessage[1]; m[0] = BusyMessage.upload(this, message, i.getData(), problem -> { if (reading != m[0]) return; reading = null; busyLook(problem); if (problem.isEmpty()) toast("Saved. Tap Play to hear it"); }); reading = m[0]; busyLook("");
    }

    private String savedKey() { return demo ? "made-up-key-for-screenshots" : prefs().getString("key", ""); }
    /** Shows the saved key as dots; the eye reveals it. While it is visible, screenshots and screen sharing are blocked. */
    private void web(String u) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (ActivityNotFoundException e) { toast("No browser found"); } }
    private void keyHelp() {
        Dialog d = new Dialog(this); d.requestWindowFeature(Window.FEATURE_NO_TITLE); ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); s.setBackground(round(bg, 28)); LinearLayout l = column(); l.setPadding(dp(18), dp(22), dp(18), dp(18)); s.addView(l);
        text(l, "Get your free key", 26, ink, big); text(l, "The key lets me talk through Google Gemini.", 15, soft, null).setPadding(0, dp(4), 0, dp(4));
        point(l, "1", FUN[0], "Open Google AI Studio", "Sign in with Google. You must be 18 or older.", null); point(l, "2", FUN[1], "Tap Create API key", "Then copy the whole key.", null); point(l, "3", FUN[2], "Paste it in Yap", "Tap Save key, then Test it.", null);
        LinearLayout c = card(l, LIME, 10); text(c, "Free to use", 20, DARK, big); text(c, "About 20 AI calls a day, then the recorder takes over if it's on. Google sets this limit and can change it.", 15, DARK, null);
        text(l, "With a free key, Google may use calls to improve its products, and staff may review them. Never share your key.", 14, soft, null).setPadding(dp(4), dp(12), dp(4), 0);
        pill(l, "Open Google AI Studio", ink, bg, () -> { d.dismiss(); web(KEYS); }); pill(l, "Close", card, ink, d::dismiss);
        d.setContentView(s); d.getWindow().setBackgroundDrawable(new ColorDrawable(0)); d.show(); d.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels - dp(32), -2);
    }
    private EditText keyField(ViewGroup p, int back) {
        LinearLayout r = row(); r.setBackground(round(back, 22)); r.setPadding(dp(20), dp(4), dp(6), dp(4)); EditText k = new EditText(this); int text = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        k.setInputType(text | InputType.TYPE_TEXT_VARIATION_PASSWORD); k.setSingleLine(); k.setTypeface(Typeface.MONOSPACE); k.setText(savedKey()); k.setHint("Paste your key"); k.setTextSize(16); k.setTextColor(ink); k.setHintTextColor(soft); k.setBackground(null); k.setPadding(0, dp(12), 0, dp(12)); k.setSelectAllOnFocus(true); k.setSaveEnabled(false); k.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO); k.setContentDescription("Gemini key"); r.addView(k, grow());
        ImageView e = icon(R.drawable.ic_eye, ink, back, 48, 12); e.setContentDescription("Show key"); boolean[] open = {false};
        r.addView(press(e, () -> {
            open[0] = !open[0]; if (open[0]) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE); int at = k.getSelectionEnd();
            k.setInputType(text | (open[0] ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD : InputType.TYPE_TEXT_VARIATION_PASSWORD)); k.setTypeface(Typeface.MONOSPACE); k.setSelection(Math.max(0, Math.min(at, k.length()))); e.setImageResource(open[0] ? R.drawable.ic_eye_off : R.drawable.ic_eye); e.setContentDescription(open[0] ? "Hide key" : "Show key");
        })); p.addView(r, wide(12)); return k;
    }
    // ---- settings page, in sections
    /** Yap looks like the phone until this is tapped, and again once both match. Android remembers the choice. */
    private void flipTheme() {
        if (changing) return; UiModeManager m = getSystemService(UiModeManager.class); int want = dark ? UiModeManager.MODE_NIGHT_NO : UiModeManager.MODE_NIGHT_YES; recolour(themeIcon); m.setApplicationNightMode(m.getNightMode() == want ? UiModeManager.MODE_NIGHT_AUTO : want);
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("page", page); b.putLong("call", openCall); b.putString("tab", tab); b.putLong("dId", dId); b.putLong("dTime", dTime); b.putString("dNumber", dNumber); b.putBoolean("dRetry", dRetry); b.putInt("at", scroller == null ? 0 : scroller.getScrollY()); b.putBoolean("demo", demo); }
    private void section(LinearLayout l, String title, String about) { LinearLayout h = column(); h.setPadding(dp(6), 0, dp(6), 0); TextView t = text(h, title, 23, ink, big); t.setAccessibilityHeading(true); if (about != null) text(h, about, 14, soft, null).setPadding(0, dp(2), 0, 0); l.addView(h, wide(34)); }
    private void named(LinearLayout c, int ic, int color, String title) { LinearLayout r = row(); r.addView(icon(ic, DARK, color, 36, 9)); text(r, title, 18, ink, mid).setPadding(dp(12), 0, 0, 0); c.addView(r); }
    private void rule(LinearLayout c) { View v = new View(this); v.setBackgroundColor(card2); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))); p.topMargin = dp(8); p.bottomMargin = dp(4); c.addView(v, p); }
    private void thin(LinearLayout c) { View v = new View(this); v.setBackgroundColor(card2); c.addView(v, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1)))); }
    private void line(LinearLayout c, String title, int color, Runnable r) {
        LinearLayout x = row(); x.setMinimumHeight(dp(56)); x.setPadding(dp(20), 0, dp(14), 0); x.setBackground(tap(card, 0)); text(x, title, 16, color, mid).setLayoutParams(grow()); ImageView a = icon(R.drawable.ic_back, soft, 0, 28, 5); a.setRotation(180); a.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); x.addView(a); x.setContentDescription(title);
        x.setOnClickListener(v -> { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); r.run(); }); c.addView(x, new LinearLayout.LayoutParams(-1, -2));
    }
    private void setupCard(LinearLayout l, int top) { LinearLayout c = card(l, card, top); c.setPadding(dp(20), dp(10), dp(20), dp(12)); checks = column(); c.addView(checks); }
    private void settings(boolean slide) {
        LinearLayout l = screen(slide); top(l, "Settings"); boolean done = granted() && Starter.ready(this) && battery() && Contacts.allowed(this) && !prefs().getString("key", "").isEmpty();
        if (!done) { section(l, "Finish setup", "Some things are still missing."); setupCard(l, 12); }

        section(l, "You", "I tell callers I'm your assistant."); LinearLayout nc = card(l, card, 12); text(nc, "Your name", 16, ink, mid);
        EditText nm = new EditText(this); nm.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME | InputType.TYPE_TEXT_FLAG_CAP_WORDS); nm.setSingleLine(); nm.setFilters(new InputFilter[]{new InputFilter.LengthFilter(30)}); nm.setText(CallService.owner(this)); nm.setHint("Your name"); nm.setTextSize(17); nm.setTextColor(ink); nm.setHintTextColor(soft); nm.setBackground(round(card2, 22)); nm.setPadding(dp(18), dp(14), dp(18), dp(14)); nm.setContentDescription("Your name"); nc.addView(nm, wide(12));
        pill(nc, "Save name", ink, bg, () -> { String v = cleanName(nm); if (v.isEmpty()) { toast("Type your name first"); return; } if (demo) return; prefs().edit().putString("name", v).apply(); toast(CallService.words(this).isEmpty() ? "Saved" : "Saved. Check the name in AI's greeting too"); draw(false); });

        section(l, "Answering", "When I pick up, and for how long."); LinearLayout t = card(l, card, 12); t.setPadding(dp(20), dp(8), dp(20), dp(14));
        slider(t, "AI answers after", "delay", 3, 25, 10, " s"); rule(t); slider(t, "Recorder answers after", "recordDelay", 5, 30, 20, " s"); text(t, "Only when the AI is off.", 13.5f, soft, null); rule(t);
        slider(t, "Longest call", "longest", 1, 14, 4, " min"); text(t, "The AI says goodbye when time is nearly up.", 13.5f, soft, null); rule(t);
        toggle(t, "Mute my mic", "While I'm on a call", prefs().getBoolean("mute", true), on -> { if (!demo) prefs().edit().putBoolean("mute", on).apply(); });

        section(l, "What callers hear", null); LinearLayout y = card(l, card, 12); named(y, R.drawable.ic_spark, LIME, "AI's greeting"); text(y, "My first words to every caller, in Tamil or English. Tell people they are talking to an AI.", 13.5f, soft, null).setPadding(0, dp(10), 0, 0); String normal = Gemini.greeting(CallService.owner(this)), mine = demo ? "" : CallService.words(this);
        EditText words = new EditText(this); words.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES); words.setFilters(new InputFilter[]{new InputFilter.LengthFilter(400)}); words.setText(mine.isEmpty() ? normal : mine); words.setTextSize(16); words.setTextColor(ink); words.setGravity(Gravity.TOP); words.setBackground(round(card2, 22)); words.setPadding(dp(18), dp(14), dp(18), dp(14)); words.setContentDescription("Greeting"); y.addView(words, wide(12));
        LinearLayout yb = row(); pill(yb, "Save words", ink, bg, () -> { String v = words.getText().toString().trim().replaceAll("\\s+", " "); if (v.isEmpty()) { toast("Write something first"); return; } if (demo) return; SharedPreferences.Editor d = prefs().edit(); if (v.equals(normal)) d.remove("words"); else d.putString("words", v); d.apply(); toast("Saved. I'll say this from the next call"); }).setLayoutParams(grow());
        TextView un = pill(yb, "Use default", card2, ink, () -> { words.setText(normal); if (!demo) prefs().edit().remove("words").apply(); toast("Back to the default"); }); LinearLayout.LayoutParams up = grow(); up.leftMargin = dp(10); un.setLayoutParams(up); y.addView(yb, wide(12));
        messageCard(l, BusyMessage.OWN);
        
        section(l, "AI brain", "I use Google Gemini to talk. A free key gives about 20 calls a day."); LinearLayout g = card(l, card, 12), kt = row(); text(kt, "Gemini key", 16, ink, mid); ImageView info = icon(R.drawable.ic_info, link, 0, 48, 13); info.setBackground(tap(card, 24)); info.setContentDescription("How to get a Gemini key"); kt.addView(press(info, this::keyHelp)); g.addView(kt); EditText k = keyField(g, card2);
        LinearLayout b = row(); TextView save = pill(b, "Save key", ink, bg, () -> { String v = k.getText().toString().trim(); if (v.isEmpty()) { toast("Paste a key first"); return; } if (demo) return; prefs().edit().putString("key", v).apply(); toast("Saved"); draw(false); }); save.setLayoutParams(grow()); TextView tst = pill(b, "Test it", card2, ink, this::testGemini); LinearLayout.LayoutParams p = grow(); p.leftMargin = dp(10); tst.setLayoutParams(p); g.addView(b, wide(12));
        result = text(g, "", 14.5f, soft, null); result.setPadding(0, dp(12), 0, 0);

        section(l, "Status", null); if (done) setupCard(l, 12); LinearLayout z = card(l, card, 10); String last = prefs().getString("last", "none yet"); text(z, "Last call", 16, ink, mid); text(z, last.substring(0, 1).toUpperCase() + last.substring(1), 14.5f, soft, null).setPadding(0, dp(3), 0, 0);

        section(l, "More", null); LinearLayout o = column(); o.setBackground(round(card, 28)); o.setClipToOutline(true); l.addView(o, wide(12));
        line(o, "Welcome tour", ink, () -> { step = 0; go("welcome"); }); thin(o);
        line(o, "Delete all calls and recordings", warn, () -> new AlertDialog.Builder(this).setMessage("Delete all calls and recordings? This cannot be undone.").setPositiveButton("Delete all", (a, w) -> { if (demo) return; CallStore.delete(this, 0); toast("Deleted"); }).setNegativeButton("Cancel", null).show()); thin(o);
        line(o, "App info", ink, () -> go("about"));
    }
    private String version() { try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { return ""; } }
    private void about(boolean slide) {
        LinearLayout l = screen(slide); top(l, "App info"); int ai = prefs().getInt("delay", 10), rec = prefs().getInt("recordDelay", 20);
        LinearLayout c = card(l, LIME, 12); text(c, "Yap", 42, DARK, big); text(c, "It yaps so you don't have to.", 17, DARK, null); TextView v = text(c, "Version " + version(), 14, LIME, mid); v.setTextIsSelectable(true); v.setBackground(round(DARK, 14)); v.setPadding(dp(12), dp(5), dp(12), dp(6)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.topMargin = dp(16); v.setLayoutParams(p);
        if (!updateCard(l)) { updating = text(l, "", 15, ink, mid); updating.setPadding(dp(4), dp(12), dp(4), 0); pill(l, "Check for updates", card, ink, () -> { if (!demo) Update.check(this, true); }); }
        l.addView(heading("How it works"), wide(26));
        point(l, "1", FUN[0], "Your phone rings", "Pick up any time. If you do, I stay out of it.", null);
        point(l, "2", FUN[1], "The AI answers", "After " + ai + " seconds, if it is on. It chats in Tamil or English and takes a message.", null);
        point(l, "3", FUN[2], "Or the recorder does", "If the AI can't answer, or after " + rec + " seconds if the AI is off. It says you're busy, records, and hangs up when the caller goes quiet.", null);
        point(l, "4", FUN[3], "You get the gist", "The number, the chat and any recording show up on the home screen.", null);
        point(l, "5", FUN[4], "Two callers at once", "The second one hears ringing. When the first call ends, I take a recording from them, or the AI answers if the recorder is off.", null);
        point(l, "6", FUN[5], "I can call for you", "In the Schedule tab, pick a person, a time and your message. I play it when they pick up, record the reply, and hang up.", null);
        l.addView(heading("Your privacy"), wide(26)); LinearLayout y = card(l, card, 10);
        text(y, "Calls and recordings are saved only on this phone, until you delete them. Uninstalling Yap deletes them too. If you share a recording, the app you pick gets a copy.", 15.5f, ink, null);
        text(y, "When the AI answers, the call's sound goes to Google Gemini. With a free key, Google may use it, and staff may review it. The recorder sends nothing.", 15.5f, ink, null).setPadding(0, dp(12), 0, 0);
        text(y, "When you open me, I ask my website if there is a newer version. I send no names, numbers or calls.", 15.5f, ink, null).setPadding(0, dp(12), 0, 0);
        l.addView(heading("Good to know"), wide(26)); LinearLayout g = card(l, card, 10);
        text(g, "The AI needs internet. The recorder doesn't.", 15.5f, ink, null);
        text(g, "After restarting your phone, connect to Wi-Fi once so I can start. Keep USB debugging on, and never allow a computer you don't know.", 15.5f, ink, null).setPadding(0, dp(12), 0, 0);
    }
    private void testGemini() {
        test = "Connecting"; live(); final Gemini[] g = new Gemini[1];
        g[0] = new Gemini(prefs().getString("key", ""), CallService.owner(this), CallService.words(this), new Gemini.Events() {
            int bytes; public void ready() { g[0].greet(); } public void audio(byte[] b) { bytes += b.length; }
            public void heard(String t) { } public void said(String t) { } public void interrupted() { } public void finish(String c, String m) { }
            public void turnDone() { test = bytes > 0 ? "Gemini works" : "Connected, but no sound came back"; g[0].close(); } public void failed(String w) { test = "That failed: " + w; }
        });
    }

    // ---- welcome tour
    private int step; private boolean demoWifi, demoPair, many; private String tourShown = "";
    static final int LAST = 6; private static final String HELP = "https://letyap.netlify.app/#pairing", KEYS = "https://aistudio.google.com/apikey";
    private void toStep(int n) { step = Math.max(0, Math.min(LAST, n)); if (!demo) prefs().edit().putInt("step", step).apply(); go("welcome"); if (step == 4 && !demo && !Starter.ready(this) && !wifi()) askWifi(); }
    private boolean wifi() { return demo ? demoWifi : Starter.wifi(this); }
    private static String buildName() {  // what each maker calls the line to tap
        String m = Build.MANUFACTURER.toLowerCase(Locale.ROOT); if (m.matches("xiaomi|redmi|poco")) return "OS version (or MIUI version)";
        return m.equals("samsung") ? "Software information, then Build number" : m.matches("vivo|iqoo") ? "Software version" : Starter.colorOs() ? "Version, then Build number (or Version number)" : "Build number";
    }
    /** Next to Yap where the phone can split its screen: the pairing code dies as soon as Settings is covered. */
    private void besideSettings() {
        try { startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)); } catch (ActivityNotFoundException e) { open(Settings.ACTION_SETTINGS); }
    }
    /** Short on purpose: it has to fit half a screen with the keyboard open. */
    private void codeScreen(LinearLayout l, LinearLayout foot) {
        l.removeAllViews(); boolean split = demo || isInMultiWindowMode(), code = demo || PairService.status.equals(PairService.CODE);
        LinearLayout c = card(l, LILAC, 4); text(c, demo ? PairService.CODE : PairService.status, 20, DARK, big);
        text(c, !wifi() ? "Tap Open Wi-Fi below." : !split ? "Leaving Settings cancels the code. Open your recent apps and put Yap and Settings in split screen, or type the code in my notification." : code ? "Keep the code on screen while you type it here." : "In Settings, tap the words Wireless debugging, then Pair device with pairing code.", 15, DARK, null);
        if (!PairService.problem.isEmpty()) text(l, PairService.problem, 15, ink, mid).setPadding(dp(4), dp(10), dp(4), 0);
        if (!wifi()) pill(foot, "Open Wi-Fi", ink, bg, this::askWifi);
        else if (split) {
            EditText n = new EditText(this); n.setInputType(InputType.TYPE_CLASS_NUMBER); n.setSingleLine(); n.setHint("000000"); n.setTextSize(30); n.setTypeface(big); n.setLetterSpacing(0.25f); n.setGravity(Gravity.CENTER); n.setTextColor(ink); n.setHintTextColor(soft); n.setBackground(round(card, 24)); n.setPadding(dp(22), dp(10), dp(22), dp(10)); n.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)}); n.setContentDescription("6-digit pairing code"); l.addView(n, wide(10)); if (code) n.requestFocus();
            pill(foot, "Pair", ink, bg, () -> { String v = n.getText().toString(); if (v.length() != 6) { toast("Type all 6 digits"); return; } if (!demo) startService(new Intent(this, PairService.class).putExtra("typed", v)); });
        }
        pill(l, "Open Settings again", card2, ink, this::besideSettings); pill(l, "Cancel", card, ink, () -> { stopService(new Intent(this, PairService.class)); PairService.status = PairService.problem = ""; draw(false); });
    }
    private void askWifi() { toast("Connect to Wi-Fi first"); open(Settings.Panel.ACTION_WIFI); }  // Android lets only the owner switch Wi-Fi on
    private String tourState() { return step == 1 || step == 5 ? "typing" + step + (step == 5 ? test : "") : step + "" + granted() + battery() + Starter.ready(this) + Contacts.allowed(this) + PairService.status + PairService.problem + PairService.running + isInMultiWindowMode() + wifi() + aiOn() + recOn(); }
    private boolean has(String p) { return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED; }
    private void open(String action) { try { startActivity(new Intent(action)); } catch (ActivityNotFoundException e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); } }
    private void point(LinearLayout l, String mark, int color, String title, String about, Boolean done) { point(l, mark, color, title, about, done, "Allowed"); }
    private void point(LinearLayout l, String mark, int color, String title, String about, Boolean done, String yes) {
        LinearLayout r = row(), t = column(); r.setBackground(round(card, 24)); r.setPadding(dp(16), dp(14), dp(16), dp(14)); TextView m = text(r, mark, 18, DARK, big); m.setGravity(Gravity.CENTER); m.setBackground(round(color, 22)); m.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        t.setPadding(dp(14), 0, dp(8), 0); text(t, title, 17, ink, mid); text(t, about, 14.5f, soft, null); r.addView(t, grow()); if (done != null) { TextView s = text(r, done ? yes : "Needed", 12.5f, done ? DARK : ink, mid); s.setBackground(round(done ? LIME : card2, 14)); s.setPadding(dp(11), dp(4), dp(11), dp(5)); } l.addView(r, wide(10));
    }
    private static String cleanName(EditText n) { return n.getText().toString().replaceAll("[^\\p{L}\\p{M} .]", "").trim(); }
    private void autoStart() {
        String[][] known = {{"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"}, {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"}};
        for (String[] k : known) try { startActivity(new Intent().setClassName(k[0], k[1])); return; } catch (ActivityNotFoundException | SecurityException e) { }  // not this brand
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }
    private void ask() {
        List<String> need = new ArrayList<>(Arrays.asList(PERMS)); need.add(Manifest.permission.READ_CONTACTS); need.removeIf(this::has); boolean blocked = prefs().getBoolean("askedAll", false); for (String x : need) if (shouldShowRequestPermissionRationale(x)) blocked = false;
        prefs().edit().putBoolean("askedAll", true).putBoolean("askedContacts", true).apply();
        if (blocked) { toast("Tap Permissions and allow them there"); startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))); } else requestPermissions(need.toArray(new String[0]), 1);
    }
    private void welcome(boolean slide) {
        tourShown = tourState(); LinearLayout page = column(), l = column(), foot = column(); page.setBackgroundColor(bg); page.setFitsSystemWindows(true); LinearLayout bar = row(); bar.setPadding(dp(20), dp(14), dp(20), dp(4)); bar.setContentDescription("Step " + (step + 1) + " of " + (LAST + 1));
        for (int i = 0; i <= LAST; i++) { View v = new View(this); v.setBackground(round(i <= step ? link : card2, 3)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(6), 1); p.rightMargin = i < LAST ? dp(6) : 0; bar.addView(v, p); } page.addView(bar);
        ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); l.setPadding(dp(20), dp(8), dp(20), dp(24)); s.addView(l); page.addView(s, new LinearLayout.LayoutParams(-1, 0, 1)); foot.setPadding(dp(20), 0, dp(20), dp(18)); page.addView(foot); setContentView(page); if (slide) { l.setAlpha(0); l.setTranslationX(dp(28)); l.animate().alpha(1).translationX(0).setDuration(240); }
        if (step > 0) { ImageView b = icon(R.drawable.ic_back, ink, card, 48, 12); b.setContentDescription("Back"); l.addView(press(b, this::onBackPressed)); }
        String[] titles = {"Never miss\na call again", "What's\nyour name?", "Let me handle\nyour calls", "Keep me\nawake", "Connect\ncall audio", "Give me\na brain", "How should\nI help?"};
        String[] abouts = {"Can't pick up? I answer, chat in Tamil or English, and take the message.", "I say it when I greet callers, so they know they reached you.", "Android asks about each one. Here is why I need them.", "Phones close apps to save battery. If that happens, I can't answer.", "Android keeps call audio locked. This one-time step lets me hear the caller and talk back.", "I use Google Gemini to talk. The key is free, and stays on this phone.", "You can change these any time."};
        if (step == 0) { LinearLayout hero = card(l, LIME, 14); hero.setPadding(dp(24), dp(26), dp(24), dp(26)); text(hero, titles[0], 42, DARK, big).setLineSpacing(0, 0.92f); WaveView w = new WaveView(this, 34, DARK, DARK); w.mode(WaveView.BUSY); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(84)); p.topMargin = dp(22); p.bottomMargin = dp(18); hero.addView(w, p); text(hero, abouts[0], 17, DARK, null); }
        else { TextView t = text(l, titles[step], 38, ink, big); t.setLineSpacing(0, 0.94f); t.setPadding(0, dp(18), 0, dp(8)); text(l, abouts[step], 16.5f, soft, null).setPadding(0, 0, 0, dp(10)); }
        Runnable next = () -> toStep(step + 1); boolean ready = Starter.ready(this) && !demo;
        if (step == 0) {
            LinearLayout safe = card(l, card, 12); named(safe, R.drawable.ic_lock, LILAC, "Your data stays on this phone"); text(safe, "Your name, calls, notes and recordings are saved only here. No account, no Yap server, no tracking.", 15, ink, null).setPadding(0, dp(12), 0, 0);
            text(safe, "One exception: when the AI answers, the call's sound and your name go to Google Gemini. With only the recorder on, calls never leave this phone.", 14, soft, null).setPadding(0, dp(8), 0, 0);
            point(l, "1", FUN[0], "AI answers", "It talks to the caller and writes you a note.", null); point(l, "2", FUN[1], "Recorder as backup", "Takes a voice message when nobody answers.", null); point(l, "3", FUN[2], "You're in charge", "Turn each one on or off with a tap.", null); pill(foot, "Let's go", ink, bg, next);
        }
        if (step == 1) {
            EditText n = new EditText(this); n.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME | InputType.TYPE_TEXT_FLAG_CAP_WORDS); n.setSingleLine(); n.setHint("Your name"); n.setText(CallService.owner(this)); n.setTextSize(24); n.setTypeface(mid); n.setTextColor(ink); n.setHintTextColor(soft); n.setBackground(round(card, 24)); n.setPadding(dp(22), dp(18), dp(22), dp(18)); n.setFilters(new InputFilter[]{new InputFilter.LengthFilter(30)}); n.setContentDescription("Your name"); l.addView(n, wide(8));
            pill(foot, "Next", ink, bg, () -> { String v = cleanName(n); if (v.isEmpty()) { toast("Type your name first"); return; } if (!demo) prefs().edit().putString("name", v).apply(); next.run(); });
        }
        if (step == 2) {
            point(l, "1", FUN[0], "Phone", "To know when it rings, and to answer and hang up.", has(PERMS[0]) && has(PERMS[2])); point(l, "2", FUN[1], "Call log", "To show you who called.", has(PERMS[1])); point(l, "3", FUN[2], "Notifications", "To tell you about new messages.", has(PERMS[3])); point(l, "4", FUN[3], "Contacts (optional)", "To show saved names and photos. They never leave this phone.", Contacts.allowed(this));
            if (granted()) pill(foot, "Next", ink, bg, next); else pill(foot, "Allow", ink, bg, this::ask);
        }
        if (step == 3) {
            point(l, "1", FUN[4], "Run in the background", "Tap Allow on the next pop-up.", battery());
            if (Build.MANUFACTURER.toLowerCase(Locale.ROOT).matches("xiaomi|redmi|poco|oppo|realme|oneplus|vivo|iqoo|huawei|honor|tecno|infinix|itel")) { point(l, "2", FUN[0], "Allow auto start", "This phone's maker closes apps more than most. Look for Auto launch, Autostart or Background activity, and allow it.", null); pill(l, "Open that setting", card2, ink, this::autoStart); } if (!battery()) pill(foot, "Allow", ink, bg, () -> startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", getPackageName(), null)))); pill(foot, battery() ? "Next" : "Skip for now", battery() ? ink : card, battery() ? bg : ink, next);
        }
        if (step == 4) {
            if (ready) { LinearLayout c = card(l, LIME, 10); text(c, "Connected", 26, DARK, big); text(c, "You won't need to do this again, unless you reinstall the app.", 16, DARK, null); pill(foot, "Next", ink, bg, next); }
            else if (PairService.running || demo && demoPair) codeScreen(l, foot);
            else {
                point(l, "1", FUN[3], "Connect to Wi-Fi", wifi() ? "Stay on Wi-Fi until we're done." : "Pairing only works on Wi-Fi. Mobile data isn't enough.", wifi(), "Connected"); if (!wifi()) pill(l, "Open Wi-Fi", card2, ink, this::askWifi);
                point(l, "2", FUN[0], "Turn on Developer options", "Open About phone and tap " + buildName() + " 7 times. The name differs between phones: look for Build number, Version number or Software version.", null); pill(l, "Open About phone", card2, ink, () -> open(Settings.ACTION_DEVICE_INFO_SETTINGS));
                point(l, "3", FUN[1], "Turn on these switches", "In Developer options: USB debugging and Wireless debugging." + (Starter.colorOs() ? " On this phone, also turn on Disable permission monitoring." : ""), null);
                String maker = Build.MANUFACTURER.toLowerCase(Locale.ROOT); if (maker.matches("xiaomi|redmi|poco")) point(l, "!", FUN[5], "On this phone", "Also turn on USB debugging (Security settings) in Developer options.", null); else if (maker.equals("samsung")) point(l, "!", FUN[5], "On this phone", "If USB debugging is greyed out, turn off Auto Blocker in Settings, Security and privacy.", null);
                point(l, "4", FUN[2], "Pair", "Tap Start pairing below. Tap the words Wireless debugging, then Pair device with pairing code. Then type the 6 digits here. I ask for split screen, because closing Settings cancels the code.", null);
                pill(l, "Know more", card2, ink, () -> web(HELP));
                if (!PairService.status.isEmpty()) { LinearLayout c = card(l, LILAC, 10); text(c, PairService.status, 17, DARK, mid); }
                text(l, "Good to know: this gives the app powerful access, so only continue if you trust it. I also stop Android from forgetting approved connections after 7 days. Some banking apps complain while Developer options is on.", 14, soft, null).setPadding(dp(4), dp(16), dp(4), 0);
                pill(foot, "Start pairing", ink, bg, () -> { if (!has(PERMS[3])) { toast("Allow notifications first"); toStep(2); return; } if (!wifi()) { askWifi(); return; } startForegroundService(new Intent(this, PairService.class)); besideSettings(); });
            }
        }
        if (step == 5) {
            boolean have = !prefs().getString("key", "").isEmpty() && !demo; point(l, "1", FUN[0], "Get a free key", "Sign in with Google and tap Create API key. You must be 18 or older.", null); pill(l, "Open Google AI Studio", card2, ink, () -> web(KEYS));
            point(l, "2", FUN[1], "Paste it here", have ? "Your key is saved. Tap the eye to see it." : "Copy the whole key.", null); EditText k = keyField(l, card);
            result = text(l, "", 15, ink, null); result.setPadding(dp(4), dp(10), 0, 0); text(l, "With a free key, Google may use calls to improve its products, and staff may review them. A paid key avoids that.", 14, soft, null).setPadding(dp(4), dp(12), dp(4), 0);
            pill(foot, have ? "Next" : "Save and test", ink, bg, () -> { String v = k.getText().toString().trim(); if (have && v.equals(savedKey())) { test = ""; next.run(); return; } if (v.isEmpty()) { toast("Paste your key first"); return; } if (demo) return; prefs().edit().putString("key", v).apply(); testGemini(); draw(false); }); if (!have) pill(foot, "Skip, just use the recorder", card, ink, next);
        }
        if (step == 6) {
            LinearLayout two = column(); l.addView(two, wide(10)); tile(two, R.drawable.ic_spark, "AI answers", "After " + prefs().getInt("delay", 10) + " seconds", aiOn(), LIME, this::flipAi); tile(two, R.drawable.ic_mic, "Recorder", "When nobody answers", recOn(), LILAC, this::flipRec);
            text(l, "After restarting your phone, connect to Wi-Fi once so I can start again.", 15, soft, null).setPadding(dp(4), dp(18), dp(4), 0); pill(foot, "Open the app", ink, bg, () -> { if (!demo) prefs().edit().putBoolean("welcomed", true).apply(); go("home"); });
        }
    }

    // Made-up calls for checking the screens: adb shell am start -n com.hari.receptionist/.MainActivity --ez demo true [--ei step 0-6 [--ez wifi true --ez pair true] | --ei call 0-4 | --es page settings|plan | --es tab schedule | --ez many true | --ez update true | --es find WORD]
    private void demoPage(Intent i) {
        page = i.hasExtra("step") ? "welcome" : i.hasExtra("call") ? "call" : Arrays.asList("settings", "about", "plan").contains(i.getStringExtra("page")) ? i.getStringExtra("page") : "home"; tab = "schedule".equals(i.getStringExtra("tab")) ? "schedule" : "attend"; Plans.Plan p = samplePlans().get(0); dId = p.id; dTime = p.time; dNumber = p.number; dRetry = true; most = 30; many = i.getBooleanExtra("many", false); demoUpdate = i.getBooleanExtra("update", false); query = i.hasExtra("find") ? i.getStringExtra("find") : ""; searching = !query.isEmpty(); step = i.getIntExtra("step", 0); demoWifi = i.getBooleanExtra("wifi", false); demoPair = i.getBooleanExtra("pair", false); openCall = sample().get(i.getIntExtra("call", 0)).time;
    }
    private List<Plans.Plan> samplePlans() { Plans.Plan a = new Plans.Plan(), b = new Plans.Plan(); long now = System.currentTimeMillis() / 3600000 * 3600000; a.id = 1; a.time = now + 86400000; a.number = "+91 00000 00002"; b.id = 2; b.time = now + 3 * 86400000L; b.number = "+91 00000 00001"; b.second = true; return new ArrayList<>(Arrays.asList(a, b)); }
    private List<CallStore.Call> sample() {
        CallStore.Call a = new CallStore.Call(), b = new CallStore.Call(), c = new CallStore.Call(); long now = System.currentTimeMillis() / 3600000 * 3600000; a.time = now - 7200000; a.number = "+91 00000 00001"; a.name = "Kumar"; a.note = "Meeting tomorrow at 10 AM."; a.seconds = 42;
        a.say("ai", "வணக்கம்! நான் ஹரியின் AI உதவியாளர். உங்கள் செய்தியைச் சொல்லுங்கள்."); a.say("caller", "நான் குமார் பேசுறேன். நாளைக்கு காலை 10 மணிக்கு மீட்டிங் இருக்கு."); a.say("ai", "சரி குமார், ஹரியிடம் சொல்கிறேன்.");
        b.time = now - 18000000; b.number = "+91 00000 00002"; b.kind = "voicemail"; b.recording = "none.wav"; b.seconds = 17; b.seen = true; c.time = now - 90000000; c.number = "+91 00000 00003"; c.note = "Courier is at the gate."; c.name = "Delivery"; c.seconds = 23; c.seen = true; CallStore.Call o1 = new CallStore.Call(), o2 = new CallStore.Call(); o1.kind = o2.kind = "out"; o1.time = now - 10800000; o1.number = a.number; o1.recording = "none.wav"; o1.seconds = 24; o1.note = "Your message was played, and they replied"; o2.time = now - 97200000; o2.number = c.number; o2.note = "Didn't pick up"; o2.seen = true; List<CallStore.Call> l = new ArrayList<>(Arrays.asList(a, b, c, o1, o2));
        for (int i = 1; many && i < 14; i++) { CallStore.Call o = i % 3 == 0 ? a : i % 3 == 1 ? b : c, n = new CallStore.Call(); n.time = o.time - i * 86400000L; n.number = o.number; n.kind = o.kind; n.name = o.name; n.note = o.note; n.recording = o.recording; n.seconds = o.seconds; n.lines = o.lines; n.seen = true; l.add(n); } return l;
    }
}
