package io.rfsj.weeprayer;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Click-through countdown drawn over other apps. Hidden only via the notification's Dismiss action (or when it reaches zero). */
final class O {
    private static LinearLayout v;
    private static WindowManager wm;
    private static long target;
    private static String label = "";
    // Count-up after the iqamah: the time since the azaan, until upEnd. upHeld = hidden while an alarm rings.
    private static boolean up, upOn, upHeld;
    private static long upEnd, upSince;
    private static int upColor;
    private static String upName = "";
    private static Context upCtx;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static final Runnable tick = O::update;
    // The app's own screen is in front: the overlay stays hidden. `wanted` remembers what to bring back afterwards.
    private static boolean front, wanted, wCu;
    private static long wWhen;
    private static int wColor;
    private static String wTitle = "";
    private static Context wCtx;
    private static final Runnable back = O::reshow;

    /** Called by the app's screens as they come to or leave the front; the short delay avoids a flash while moving between them. */
    static void front(boolean f) {
        front = f;
        h.removeCallbacks(back);
        if (f) hideNow(); else h.postDelayed(back, 400);
    }

    private static void reshow() {
        if (!wanted || front) return;
        if (wCu ? System.currentTimeMillis() >= upEnd : wWhen <= System.currentTimeMillis()) { wanted = false; return; }
        show(wCtx, wWhen, wColor, wTitle, wCu);
    }

    /** "PRAYER NAME IN" above a big timer; shared with the position editor so both look identical. */
    static LinearLayout make(Context c, int color) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView l = new TextView(c), t = new TextView(c);
        l.setTypeface(Typeface.DEFAULT_BOLD);
        l.setLetterSpacing(0.08f);
        t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        for (TextView x : new TextView[]{l, t}) {
            x.setTextColor(color);
            x.setShadowLayer(8f, 0f, 0f, 0xFF000000);
            x.setIncludeFontPadding(false);
            x.setSingleLine(true);
            r.addView(x);
        }
        return r;
    }

    /** Sets the texts at timer size sp and shrinks them so the block fits w x h px. Leaves r measured; returns the shrink factor (1 = none). */
    static float fit(LinearLayout r, String lab, String time, float sp, int w, int hh) {
        DisplayMetrics dm = r.getResources().getDisplayMetrics();
        TextView l = (TextView) r.getChildAt(0), t = (TextView) r.getChildAt(1);
        l.setText(lab);
        t.setText(time);
        float pt = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, dm);
        l.setTextSize(TypedValue.COMPLEX_UNIT_PX, pt * 0.38f);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, pt);
        r.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        float k = Math.min(1f, Math.min((float) w / Math.max(1, r.getMeasuredWidth()), (float) hh / Math.max(1, r.getMeasuredHeight())));
        if (k < 1f) {
            k *= 0.98f;
            l.setTextSize(TypedValue.COMPLEX_UNIT_PX, pt * 0.38f * k);
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, pt * k);
            r.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        }
        return k;
    }

    static int[] screen(Context c) {
        DisplayMetrics m = new DisplayMetrics();
        c.getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(m);
        return new int[]{m.widthPixels, m.heightPixels};
    }

    static void show(Context c, long when, int color, String title) { show(c, when, color, title, false); }

    /** Counts up the time since this azaan until `end`; hold = an alarm is ringing, so show nothing yet. */
    static void showUp(Context c, long since, long end, int color, String name, boolean hold) {
        upOn = true; upHeld = hold; upSince = since; upEnd = end; upColor = color; upName = name;
        upCtx = c.getApplicationContext();
        if (!hold) show(upCtx, since, color, name, true);
    }

    /** An alarm starts ringing: hide the count-up. */
    static void hold() { if (upOn && !upHeld) { upHeld = true; hide(); } }

    /** The alarm was snoozed or ran out: show the count-up again. */
    static void release() {
        if (upOn && upHeld && System.currentTimeMillis() < upEnd) { upHeld = false; show(upCtx, upSince, upColor, upName, true); }
    }

    /** The alarm was stopped: no count-up. */
    static void drop() { if (upOn && upHeld) { upOn = false; hide(); } }

    private static void show(Context c, long when, int color, String title, boolean cu) {
        if (!cu) upOn = false;                       // a new countdown replaces the count-up
        if (!M.on(c, "ov", false) || !Settings.canDrawOverlays(c)) { hide(); return; }
        Context a = c.getApplicationContext();
        wanted = true; wCu = cu; wWhen = when; wColor = color; wTitle = title; wCtx = a;
        if (front) return;
        h.post(() -> {
            hideNow();
            up = cu;
            target = when;
            label = (cu ? "Since " + title + " azaan" : title + " in").toUpperCase();
            wm = a.getSystemService(WindowManager.class);
            v = make(a, color);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            try { wm.addView(v, lp); } catch (Exception e) { v = null; return; }
            update();
        });
    }

    private static void update() {
        if (v == null) return;
        long now = System.currentTimeMillis(), left = up ? now - target : target - now;
        if (up ? now >= upEnd : left <= 0) { hideNow(); return; }
        Context c = v.getContext();
        int[] s = screen(c);
        fit(v, label, P.leftClock(up ? left : left + 999), M.val(c, "ovs", 48, 10, 1000), s[0], s[1]);
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) v.getLayoutParams();
        lp.x = Math.round((s[0] - v.getMeasuredWidth()) * M.val(c, "ovx", 500, 0, 1000) / 1000f);
        lp.y = Math.round((s[1] - v.getMeasuredHeight()) * M.val(c, "ovy", 100, 0, 1000) / 1000f);
        try { wm.updateViewLayout(v, lp); } catch (Exception ignored) {}
        h.removeCallbacks(tick);
        h.postDelayed(tick, 1000 - (System.currentTimeMillis() % 1000) + 5);
    }

    /** Dismissed by the user: an alarm ending must not bring the count-up back. */
    static void end() { upOn = false; hide(); }

    static void hide() { wanted = false; h.post(O::hideNow); }

    private static void hideNow() {
        h.removeCallbacks(tick);
        if (v != null) { try { wm.removeView(v); } catch (Exception ignored) {} v = null; }
    }
}
