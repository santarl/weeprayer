package io.rfsj.weeprayer;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full-screen editor for the overlay countdown: drag to move, pinch to resize, snaps like a photo editor. Nothing is stored until Save. */
public class V extends Activity {
    private static final String LAB = "ASR IN", TIME = "12:34";

    private FrameLayout root;
    private LinearLayout pv;
    private Guides guides;
    private ScaleGestureDetector sd;
    private int w, h;                       // screen size in px
    private float sp, rawL, rawT, left, top, lx, ly;
    private int snapX = -1, snapY = -1;
    private boolean docked;                 // compact pill sits in its default place around the cutout
    private boolean ready, compact;          // compact pill: fixed size, position only

    /** Faint centre cross + margin frame, and bright lines where the preview is snapped. */
    private static class Guides extends View {
        final Paint faint = new Paint(), hot = new Paint();
        float[] xs = new float[0], ys = new float[0];
        float m;
        Guides(Context c) {
            super(c);
            faint.setColor(U.light ? 0x33000000 : 0x33FFFFFF);
            faint.setStrokeWidth(U.dp(c, 1));
            faint.setStyle(Paint.Style.STROKE);
            hot.setColor(U.ACCENT);
            hot.setStrokeWidth(U.dp(c, 1.5f));
            m = U.dp(c, 16);
        }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            c.drawLine(w / 2f, 0, w / 2f, h, faint);
            c.drawLine(0, h / 2f, w, h / 2f, faint);
            c.drawRect(m, m, w - m, h - m, faint);
            for (float x : xs) c.drawLine(x, 0, x, h, hot);
            for (float y : ys) c.drawLine(0, y, w, y, hot);
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        M.loc(this);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        sp = M.val(this, "ovs", 48, 10, 1000);

        root = new FrameLayout(this);
        root.setBackgroundColor(U.BG);
        guides = new Guides(this);
        root.addView(guides, new FrameLayout.LayoutParams(-1, -1));
        compact = M.on(this, "ovc", false);
        docked = compact && !M.sp(this).contains("ovcx");
        if (compact && android.os.Build.VERSION.SDK_INT >= 28) {    // cover the cutout, like the overlay does
            android.view.WindowManager.LayoutParams a = getWindow().getAttributes();
            a.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(a);
        }
        pv = compact ? O.pill(this, M.col(2), false) : O.make(this, M.col(2));
        root.addView(pv, new FrameLayout.LayoutParams(-2, -2));

        TextView hint = U.txt(this, compact ? "Drag to move" : "Drag to move  •  Pinch to resize", 13f, U.TXT_DIM, false);
        hint.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        hl.topMargin = U.dp(this, 40);
        root.addView(hint, hl);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1);
        bl.setMargins(U.dp(this, 6), 0, U.dp(this, 6), 0);
        bar.addView(U.actionBtn(this, "Cancel", false, v -> finish()), bl);
        bar.addView(U.actionBtn(this, "Save", true, v -> save()), bl);
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        barLp.setMargins(U.dp(this, 18), 0, U.dp(this, 18), U.dp(this, 36));
        root.addView(bar, barLp);

        sd = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                if (!ready || compact) return true;
                float ow = pv.getMeasuredWidth(), oh = pv.getMeasuredHeight();
                sp = Math.max(10f, Math.min(1000f, sp * d.getScaleFactor()));
                refit(true);
                rawL += (ow - pv.getMeasuredWidth()) / 2f;   // grow/shrink around the centre
                rawT += (oh - pv.getMeasuredHeight()) / 2f;
                place();
                return true;
            }
        });
        root.setOnTouchListener((v, e) -> touch(e));
        root.addOnLayoutChangeListener((v, l, t, r, bt, a, b2, c2, d2) -> {
            if (ready || r - l <= 0) return;
            w = r - l;
            h = bt - t;
            refit(false);
            rawL = (w - pv.getMeasuredWidth()) * M.val(this, compact ? "ovcx" : "ovx", 500, 0, 1000) / 1000f;
            rawT = (h - pv.getMeasuredHeight()) * M.val(this, compact ? "ovcy" : "ovy", 100, 0, 1000) / 1000f;
            if (docked) { rawL = homeX(); rawT = homeY(); }
            ready = true;
            place();
        });
        setContentView(root);
    }

    /** Fit to the screen (cap sp so it never exceeds it) and, when pinching, snap the width to the full width or the margin frame ("justify"). */
    private void refit(boolean snapWidth) {
        if (compact) {
            O.fill(pv, "ASR", TIME);
            O.dock(pv, docked);
            O.fill(pv, "ASR", TIME);
            return;
        }
        float k = O.fit(pv, LAB, TIME, sp, w, h);
        if (k < 1f) sp *= k;
        if (snapWidth) {
            float th = U.dp(this, 10), m = U.dp(this, 16), mw = pv.getMeasuredWidth();
            for (float t : new float[]{w, w - 2 * m}) {
                if (Math.abs(mw - t) < th && mw > 0) {
                    sp = Math.min(1000f, sp * t / mw);
                    O.fit(pv, LAB, TIME, sp, w, h);
                    break;
                }
            }
        }
    }

    private boolean touch(MotionEvent e) {
        sd.onTouchEvent(e);
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            lx = e.getX();
            ly = e.getY();
        } else if (a == MotionEvent.ACTION_POINTER_DOWN || a == MotionEvent.ACTION_POINTER_UP) {
            int i = a == MotionEvent.ACTION_POINTER_UP ? (e.getActionIndex() == 0 ? 1 : 0) : 0;
            lx = e.getX(i);
            ly = e.getY(i);
        } else if (a == MotionEvent.ACTION_MOVE && !sd.isInProgress() && e.getPointerCount() == 1 && ready) {
            rawL += e.getX() - lx;
            rawT += e.getY() - ly;
            lx = e.getX();
            ly = e.getY();
            place();
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            guides.xs = guides.ys = new float[0];
            guides.invalidate();
        }
        return true;
    }

    private float homeX() {
        android.graphics.Rect n = O.notch(this);
        return (n != null ? n.centerX() : w / 2f) - pv.getMeasuredWidth() / 2f;
    }

    private float homeY() {
        if (O.notch(this) != null) return 0;
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return (id > 0 ? getResources().getDimensionPixelSize(id) : 0) + U.dp(this, 4);
    }

    /** Index of the nearest candidate within th, or -1. */
    private static int near(float v, float[] c, float th) {
        int best = -1;
        float d = th;
        for (int i = 0; i < c.length; i++) {
            float x = Math.abs(v - c[i]);
            if (x < d) { d = x; best = i; }
        }
        return best;
    }

    /** Snaps the raw drag position to: edge, margin, centre (equal borders), margin and edge on the far side. */
    private void place() {
        float pw = pv.getMeasuredWidth(), ph = pv.getMeasuredHeight(), m = U.dp(this, 16), th = U.dp(this, 8);
        rawL = Math.max(0, Math.min(w - pw, rawL));
        rawT = Math.max(0, Math.min(h - ph, rawT));
        float[] cx = {0, m, (w - pw) / 2f, w - pw - m, w - pw}, lineX = {0, m, w / 2f, w - m, w};
        float[] cy = {0, m, (h - ph) / 2f, h - ph - m, h - ph}, lineY = {0, m, h / 2f, h - m, h};
        int ix = near(rawL, cx, th), iy = near(rawT, cy, th);
        left = ix >= 0 ? cx[ix] : rawL;
        top = iy >= 0 ? cy[iy] : rawT;
        if (compact) {      // near its default place it docks again
            docked = Math.abs(rawL + pw / 2f - (homeX() + pw / 2f)) < 3 * th && Math.abs(rawT - homeY()) < 3 * th;
            refit(false);
            if (docked) { left = homeX(); top = homeY(); ix = iy = -1; }
        }
        if (U.hap && ((ix >= 0 && ix != snapX) || (iy >= 0 && iy != snapY))) pv.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        snapX = ix;
        snapY = iy;
        guides.xs = ix >= 0 ? new float[]{lineX[ix]} : new float[0];
        guides.ys = iy >= 0 ? new float[]{lineY[iy]} : new float[0];
        guides.invalidate();
        pv.setTranslationX(left);
        pv.setTranslationY(top);
    }

    private void save() {
        float fw = w - pv.getMeasuredWidth(), fh = h - pv.getMeasuredHeight();
        android.content.SharedPreferences.Editor ed = M.sp(this).edit();
        if (!compact) ed.putInt("ovs", Math.round(sp));     // keep the classic size
        if (compact) {
            if (docked) ed.remove("ovcx").remove("ovcy");
            else ed.putInt("ovcx", fw > 0 ? Math.round(1000f * left / fw) : 500).putInt("ovcy", fh > 0 ? Math.round(1000f * top / fh) : 0);
            ed.apply();
            finish();
            return;
        }
        ed
                .putInt("ovx", fw > 0 ? Math.round(1000f * left / fw) : 500)
                .putInt("ovy", fh > 0 ? Math.round(1000f * top / fh) : 0)
                .apply();
        finish();
    }

    @Override protected void onResume() { super.onResume(); O.front(true); }

    @Override protected void onPause() { super.onPause(); O.front(false); }
}
