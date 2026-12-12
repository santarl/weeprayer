package io.rfsj.weeprayer;

import android.app.Activity;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;

/** Full-screen alarm page: shows over the lock screen or other apps with a clear Stop button. */
public class K extends Activity {
    private static WeakReference<K> current;

    private TextView badge, title, text, clock;
    private Slide slide;
    private boolean autoCloseWithService;

    static void closeCurrent() {
        WeakReference<K> ref = current;
        if (ref == null) return;
        K k = ref.get();
        if (k != null && !k.isFinishing()) {
            k.runOnUiThread(() -> {
                if (!k.isFinishing()) k.finishAndRemoveTask();
            });
        }
    }

    /** Drag the handle to the left end to snooze, to the right end to stop; letting go anywhere else springs it back. */
    static class Slide extends View {
        interface Cb { void snooze(); void stop(); }
        Cb cb;
        String left = "SNOOZE", sub = "", right = "STOP";
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clip = new Path();
        private final int pad, snz = 0xFFF59E0B;
        private float hx, r;
        private boolean drag, armed;

        Slide(Context c) {
            super(c);
            pad = U.dp(c, 6);
            p.setTextSize(U.dp(c, 13));
            p.setFakeBoldText(true);
            p.setLetterSpacing(0.06f);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            r = h / 2f - pad;
            hx = w / 2f;
            clip.reset();
            clip.addRoundRect(new RectF(0, 0, w, h), h / 2f, h / 2f, Path.Direction.CW);
        }

        private float lo() { return pad + r; }
        private float hi() { return getWidth() - pad - r; }
        private float frac() { return (hx - lo()) / (hi() - lo()); }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            float mid = w / 2f, cy = h / 2f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(U.CARD_HI);
            c.drawPath(clip, p);
            float t = Math.min(1f, Math.abs(hx - mid) / (mid - lo()));
            c.save();
            c.clipPath(clip);
            p.setColor(hx < mid ? snz : U.ACCENT);
            p.setAlpha((int) (140 * t));
            c.drawRect(Math.min(hx, mid), 0, Math.max(hx, mid), h, p);
            c.restore();
            p.setColor(U.TXT_DIM);
            // Labels sit at the ends, clear of the resting handle, and shrink if the track is narrow.
            float in = U.dp(getContext(), 16), room = mid - r - in - pad, size = p.getTextSize();
            String l = "\u2039 " + left, rt = right + " \u203A";
            float fit = Math.min(1f, room / Math.max(p.measureText(l), p.measureText(rt)));
            p.setTextSize(size * fit);
            float base = cy + p.getTextSize() / 3f, half = sub.isEmpty() ? 0 : p.getTextSize() * 0.6f;
            p.setTextAlign(Paint.Align.LEFT);
            c.drawText(l, in, base - half, p);
            if (!sub.isEmpty()) c.drawText(sub, in + p.measureText("\u2039 "), base + half, p);
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText(rt, w - in, base, p);
            p.setTextSize(size);
            p.setColor(hx < mid ? snz : U.ACCENT);
            c.drawCircle(hx, cy, r, p);
            p.setColor(0xFF06281E);
            p.setStrokeWidth(U.dp(getContext(), 2.5f));
            p.setStrokeCap(Paint.Cap.ROUND);
            for (int i = -1; i <= 1; i++) c.drawLine(hx + i * r * 0.3f, cy - r * 0.35f, hx + i * r * 0.3f, cy + r * 0.35f, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (Math.abs(e.getX() - hx) > r * 1.6f) return false;
                    drag = true;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (!drag) return false;
                    hx = Math.max(lo(), Math.min(hi(), e.getX()));
                    boolean now = frac() <= 0.1f || frac() >= 0.9f;
                    if (now && !armed) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    armed = now;
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (!drag) return false;
                    drag = false;
                    armed = false;
                    float f = frac();
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && cb != null && f >= 0.9f) { cb.stop(); return true; }
                    if (e.getActionMasked() == MotionEvent.ACTION_UP && cb != null && f <= 0.1f) { cb.snooze(); return true; }
                    ValueAnimator a = ValueAnimator.ofFloat(hx, getWidth() / 2f);
                    a.setDuration(180);
                    a.addUpdateListener(v -> { hx = (float) v.getAnimatedValue(); invalidate(); });
                    a.start();
                    return true;
            }
            return false;
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        M.loc(this);
        current = new WeakReference<>(this);
        wakeScreen();
        getWindow().setStatusBarColor(U.BG);
        getWindow().setNavigationBarColor(U.BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(U.BG);
        root.setPadding(U.dp(this, 24), U.dp(this, 28), U.dp(this, 24), U.dp(this, 28));

        LinearLayout card = U.card(this);
        card.setGravity(Gravity.CENTER);
        card.setPadding(U.dp(this, 24), U.dp(this, 32), U.dp(this, 24), U.dp(this, 28));

        badge = U.pill(this, "PRAYER REMINDER", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 11f);
        badge.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-2, -2);
        bLp.bottomMargin = U.dp(this, 18);
        card.addView(badge, bLp);

        clock = U.txt(this, "", 16f, U.TXT_MUTED, true);
        clock.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        clock.setGravity(Gravity.CENTER);
        clock.setPadding(0, 0, 0, U.dp(this, 10));
        card.addView(clock, new LinearLayout.LayoutParams(-1, -2));

        title = U.txt(this, "", 30f, U.TXT, true);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(U.font(true));
        card.addView(title, new LinearLayout.LayoutParams(-1, -2));

        text = U.txt(this, "", 17f, U.TXT_DIM, false);
        text.setGravity(Gravity.CENTER);
        text.setPadding(0, U.dp(this, 10), 0, U.dp(this, 36));
        card.addView(text, new LinearLayout.LayoutParams(-1, -2));

        slide = new Slide(this);
        slide.sub = M.val(this, "snz", 5, 1, 60) + " MIN";
        slide.cb = new Slide.Cb() {
            @Override public void snooze() { M.snooze(K.this, getIntent()); finishAndRemoveTask(); }
            @Override public void stop() { M.stopAlert(K.this); finishAndRemoveTask(); }
        };
        card.addView(slide, new LinearLayout.LayoutParams(-1, U.dp(this, 76)));

        root.addView(card, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        show(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        wakeScreen();
        show(i);
    }

    private void wakeScreen() {
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    }

    private void show(Intent i) {
        if (i == null) return;
        int color = i.getIntExtra("c", U.TXT);
        boolean ring = i.getBooleanExtra("r", true);
        autoCloseWithService = i.getBooleanExtra("w", true);
        title.setText(i.getStringExtra("t"));
        text.setText(i.getStringExtra("x"));
        title.setTextColor(color);
        clock.setText(M.fmt(this, P.hm(System.currentTimeMillis())));
        slide.right = ring ? "STOP" : "DISMISS";
        slide.invalidate();
    }

    final Runnable watch = new Runnable() {
        @Override public void run() {
            if (autoCloseWithService && !L.running) {
                finishAndRemoveTask();
                return;
            }
            clock.setText(M.fmt(K.this, P.hm(System.currentTimeMillis())));
            title.postDelayed(this, 500);
        }
    };

    @Override protected void onResume() {
        super.onResume();
        current = new WeakReference<>(this);
        title.removeCallbacks(watch);
        title.postDelayed(watch, 1000);
    }

    @Override protected void onPause() {
        super.onPause();
        title.removeCallbacks(watch);
    }

    @Override protected void onDestroy() {
        title.removeCallbacks(watch);
        if (current != null && current.get() == this) current = null;
        super.onDestroy();
    }
}
