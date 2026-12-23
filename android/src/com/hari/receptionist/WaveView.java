package com.hari.receptionist;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.*;

/** Rounded sound bars: a living wave on the home screen, or the shape of a recording that can be tapped to seek. */
class WaveView extends View {
    interface Seek { void to(float part); }
    static final int OFF = 0, CALM = 1, BUSY = 2; static final long CALM_MS = 8000;  // then it rests, to save battery
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final int bars, on, off; private final RectF r = new RectF();
    private int mode; private float[] peaks; private float played; private Seek seek;

    WaveView(Context c, int bars, int on, int off) { super(c); this.bars = bars; this.on = on; this.off = off; }
    private long since = android.os.SystemClock.uptimeMillis();
    void mode(int m) { if (m != mode) { mode = m; since = android.os.SystemClock.uptimeMillis(); invalidate(); } }
    void peaks(float[] p) { peaks = p; invalidate(); }
    void played(float p) { played = p; invalidate(); }
    void onSeek(Seek s) { seek = s; }
    int bars() { return bars; }

    @Override protected void onDraw(Canvas c) {
        float step = getWidth() / (float) bars, w = step * 0.52f, h = getHeight(), t = Math.min(android.os.SystemClock.uptimeMillis() - since, mode == BUSY ? Long.MAX_VALUE : CALM_MS) / 1000f; boolean live = peaks == null && (mode == BUSY || mode == CALM && t * 1000 < CALM_MS) && ValueAnimator.areAnimatorsEnabled();
        for (int i = 0; i < bars; i++) {
            float v;
            if (peaks != null) v = peaks[i * peaks.length / bars];
            else if (mode == OFF) v = 0;
            else { float speed = mode == BUSY ? 5f : 1.6f, edge = (float) Math.sin(Math.PI * (i + 0.5) / bars); v = edge * (0.22f + (mode == BUSY ? 0.78f : 0.5f) * Math.abs((float) (Math.sin(i * 0.55 + t * speed) * Math.cos(i * 0.23 - t * speed * 0.6)))); }
            float half = Math.max(w, v * h) / 2, x = i * step + (step - w) / 2; r.set(x, h / 2 - half, x + w, h / 2 + half);
            paint.setColor(peaks != null && (i + 0.5f) / bars > played ? off : on); c.drawRoundRect(r, w / 2, w / 2, paint);
        }
        if (live && isShown()) postInvalidateDelayed(mode == BUSY ? 40 : 50);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (seek == null) return super.onTouchEvent(e);
        if (e.getAction() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        if (e.getAction() == MotionEvent.ACTION_UP) performClick();
        seek.to(Math.max(0, Math.min(1, e.getX() / getWidth()))); return true;
    }
    @Override public boolean performClick() { return super.performClick(); }
}
