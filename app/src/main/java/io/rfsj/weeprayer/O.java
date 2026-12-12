package io.rfsj.weeprayer;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

/** Click-through countdown drawn over other apps. Hidden only via the notification's Dismiss action (or when it reaches zero). */
final class O {
    private static TextView v;
    private static WindowManager wm;
    private static long target;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static final Runnable tick = O::update;

    static void show(Context c, long when, int color) {
        if (!M.on(c, "ov", false) || !Settings.canDrawOverlays(c)) { hide(); return; }
        Context a = c.getApplicationContext();
        h.post(() -> {
            hideNow();
            target = when;
            wm = a.getSystemService(WindowManager.class);
            v = new TextView(a);
            v.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            v.setTextColor(color);
            v.setShadowLayer(8f, 0f, 0f, 0xFF000000);
            v.setIncludeFontPadding(false);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            try { wm.addView(v, lp); } catch (Exception e) { v = null; return; }
            update();
        });
    }

    private static void update() {
        if (v == null) return;
        long left = target - System.currentTimeMillis();
        if (left <= 0) { hideNow(); return; }
        Context c = v.getContext();
        String s = P.leftClock(left + 999);
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        float sp = M.val(c, "ovs", 48, 10, 1000);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        // shrink to fit the screen, never beyond it
        v.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        float k = Math.min(1f, Math.min((float) dm.widthPixels / Math.max(1, v.getMeasuredWidth()),
                (float) dm.heightPixels / Math.max(1, v.getMeasuredHeight())));
        if (k < 1f) {
            v.setTextSize(TypedValue.COMPLEX_UNIT_PX, v.getTextSize() * k * 0.98f);
            v.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        }
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) v.getLayoutParams();
        lp.x = Math.round((dm.widthPixels - v.getMeasuredWidth()) * M.val(c, "ovx", 50, 0, 100) / 100f);
        lp.y = Math.round((dm.heightPixels - v.getMeasuredHeight()) * M.val(c, "ovy", 10, 0, 100) / 100f);
        try { wm.updateViewLayout(v, lp); } catch (Exception ignored) {}
        h.removeCallbacks(tick);
        h.postDelayed(tick, 1000 - (System.currentTimeMillis() % 1000) + 5);
    }

    static void hide() { h.post(O::hideNow); }

    private static void hideNow() {
        h.removeCallbacks(tick);
        if (v != null) { try { wm.removeView(v); } catch (Exception ignored) {} v = null; }
    }
}
