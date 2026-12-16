package io.rfsj.weeprayer;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Countdown drawn over other apps: click-through text, or a tappable pill in the compact style. Hidden via Dismiss (or when it reaches zero). */
final class O {
    private static LinearLayout v;
    private static WindowManager wm;
    private static long target;
    private static String label = "", shortName = "";
    private static boolean compact, open;   // compact style, and whether it is expanded
    private static int tint;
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

    /** Compact style: a themed pill with the time; open adds the label and a Dismiss button (child 2). */
    static LinearLayout pill(Context c, int color, boolean open) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(open ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);    // closed: name | time
        r.setGravity(open ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER_VERTICAL);
        r.setBackground(U.round(U.CARD, U.STROKE, U.dp(c, open ? 22 : 99)));
        int x = U.dp(c, open ? 20 : 16), y = U.dp(c, open ? 14 : 8);
        r.setPadding(x, y, x, y);
        TextView l = U.txt(c, "", 11f, U.TXT_DIM, true), t = new Drum(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, open ? 32f : 16f);
        t.setTextColor(U.ink(color));
        l.setLetterSpacing(0.08f);
        l.setSingleLine(true);                  // never wrap: a wrapped last digit is clipped away
        t.setSingleLine(true);
        if (!open) l.setGravity(Gravity.END);
        t.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        // wrap_content: a vertical layout defaults to match_parent, which would size these to the Dismiss button
        r.addView(l, new LinearLayout.LayoutParams(-2, -2));
        r.addView(t, new LinearLayout.LayoutParams(-2, -2));
        if (open) {
            TextView d = U.pill(c, "Dismiss", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 14f);
            d.setPadding(U.dp(c, 20), U.dp(c, 10), U.dp(c, 20), U.dp(c, 10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.topMargin = U.dp(c, 10);
            r.addView(d, lp);
        }
        return r;
    }

    /** Monospace time whose changed characters roll like a mechanical drum counter: down when counting down, up when counting up. */
    static class Drum extends TextView {
        private String was = "";
        private float p = 1f;               // how far the current roll has gone
        private int dir = 1;
        private android.animation.ValueAnimator roll;

        Drum(Context c) { super(c); }

        @Override
        protected void onTextChanged(CharSequence now, int start, int before, int after) {
            if (before == 0 || after == 0) return;          // first text: nothing to roll from
            String next = now.toString();
            if (next.equals(was)) return;
            if (roll != null) roll.cancel();
            dir = next.length() < was.length() || next.length() == was.length() && next.compareTo(was) < 0 ? 1 : -1;
            roll = android.animation.ValueAnimator.ofFloat(0f, 1f).setDuration(320);
            roll.setInterpolator(new android.view.animation.OvershootInterpolator(1.4f));    // settles with a small click past
            roll.addUpdateListener(a -> { p = (float) a.getAnimatedValue(); invalidate(); });
            p = 0f;
            roll.start();
        }

        @Override
        public void setText(CharSequence text, BufferType type) {
            // the closed pill is filled twice a tick: setting the same text again must not forget what is rolling out
            if (text != null && text.length() > 0 && getText() != null && text.toString().contentEquals(getText())) return;
            was = getText() == null ? "" : getText().toString();     // the text being replaced
            super.setText(text, type);
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            android.graphics.Paint paint = getPaint();
            paint.setColor(getCurrentTextColor());
            String now = getText().toString();
            android.graphics.Paint.FontMetrics m = paint.getFontMetrics();
            float x = getPaddingLeft(), base = getBaseline(), h = m.descent - m.ascent;
            canvas.save();
            canvas.clipRect(0, base + m.ascent, getWidth(), base + m.descent);     // the drum window
            for (int i = 0; i < now.length(); i++) {
                String c = now.substring(i, i + 1);
                int j = i + was.length() - now.length();     // line the two up from the right
                String old = j >= 0 && j < was.length() ? was.substring(j, j + 1) : "";
                if (p == 1f || old.equals(c)) canvas.drawText(c, x, base, paint);
                else {
                    canvas.drawText(old, x, base + dir * p * h, paint);
                    canvas.drawText(c, x, base + dir * (p - 1f) * h, paint);
                }
                x += paint.measureText(c);
            }
            canvas.restore();
        }
    }

    /** The top cutout if it is near the middle of the screen, else null (no cutout, a corner hole, landscape, below Android 10). */
    static Rect notch(Context c) {
        if (Build.VERSION.SDK_INT < 29) return null;
        DisplayCutout d = c.getSystemService(WindowManager.class).getDefaultDisplay().getCutout();
        if (d == null) return null;
        Rect n = d.getBoundingRectTop();
        int w = screen(c)[0];
        return n.isEmpty() || Math.abs(n.centerX() - w / 2) > w / 10 ? null : n;
    }

    /** Spaces a closed pill. Docked: equal sides around the cutout, reaching a little below the status bar so it can be tapped. */
    static void dock(LinearLayout r, boolean docked) {
        Context c = r.getContext();
        Rect n = docked ? notch(c) : null;
        TextView l = (TextView) r.getChildAt(0), t = (TextView) r.getChildAt(1);
        l.setMinWidth(0);
        t.setMinWidth(0);
        ((LinearLayout.LayoutParams) t.getLayoutParams()).leftMargin = n != null ? n.width() + U.dp(c, 12) : U.dp(c, 10);
        int x = U.dp(c, 16), y = U.dp(c, 8);
        r.setPadding(x, y, x, y);
        r.setMinimumHeight(0);
        if (n == null) return;
        r.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int side = Math.max(l.getMeasuredWidth(), t.getMeasuredWidth());
        l.setMinWidth(side);
        t.setMinWidth(side);
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        int bar = Math.max(n.bottom, id > 0 ? c.getResources().getDimensionPixelSize(id) : 0), chin = U.dp(c, 10);
        r.setPadding(x, 0, x, chin);
        r.setMinimumHeight(bar + chin);
    }

    /** Puts the texts in a pill and measures it. */
    static void fill(LinearLayout r, String lab, String time) {
        String[] text = {lab, time};
        for (int i = 0; i < 2; i++) {           // each line is at least as wide as its text
            TextView x = (TextView) r.getChildAt(i);
            x.setText(text[i]);
            x.setMinWidth((int) Math.ceil(x.getPaint().measureText(text[i])));
        }
        r.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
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
        if (!Settings.canDrawOverlays(c)) { hide(); return; }
        Context a = c.getApplicationContext();
        wanted = true; wCu = cu; wWhen = when; wColor = color; wTitle = title; wCtx = a;
        if (front) return;
        h.post(() -> {
            hideNow();
            up = cu;
            target = when;
            label = (cu ? "Since " + title + " azaan" : title + " in").toUpperCase();
            shortName = (cu ? "+ " + title : title).toUpperCase();
            wm = a.getSystemService(WindowManager.class);
            compact = M.on(a, "ovc", false);
            open = false;
            tint = color;
            if (compact) M.loc(a);                  // the pill follows the app theme
            v = compact ? pill(a, color, false) : make(a, color);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            if (compact) {                          // the pill takes taps; the classic text stays click-through
                lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                movable(v);
            }
            try { wm.addView(v, lp); } catch (Exception e) { v = null; return; }
            update();
        });
    }

    /** Swaps between the collapsed and expanded pill in the same window. */
    private static void toggle() {
        if (v == null) return;
        Context c = v.getContext();
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) v.getLayoutParams();
        LinearLayout old = v;
        WindowManager.LayoutParams copy = new WindowManager.LayoutParams();
        copy.copyFrom(lp);
        lp = copy;
        open = !open;
        lp.width = open ? cardWidth(c) : WindowManager.LayoutParams.WRAP_CONTENT;
        v = pill(c, tint, open);
        movable(v);
        if (open) v.getChildAt(2).setOnClickListener(x -> { end(); M.cancelNote(c); });
        // size it before it is shown, so the window never starts narrower than the text
        fill(v, open ? label : shortName, ((TextView) old.getChildAt(1)).getText().toString());
        try { wm.addView(v, lp); } catch (Exception e) { v = old; open = !open; return; }
        try { wm.removeView(old); } catch (Exception ignored) {}
        update();
        if (v == null) return;
        int e = edge(c, screen(c)), w = v.getMeasuredWidth(), ht = v.getMeasuredHeight();
        v.setPivotX(e == LEFT ? 0 : e == RIGHT ? w : w / 2f);      // grow out of the edge it belongs to
        v.setPivotY(e == TOP ? 0 : e == BOTTOM ? ht : ht / 2f);
        v.setAlpha(0.3f);
        v.setScaleX(open ? 0.35f : 0.85f);
        v.setScaleY(open ? 0.25f : 0.85f);
        v.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(2f));
    }

    private static final int TOP = 0, RIGHT = 1, BOTTOM = 2, LEFT = 3;

    /** The screen edge the saved position is nearest to; the top until the notch is first moved. */
    private static int edge(Context c, int[] s) {
        if (!M.sp(c).contains("ovcx")) return TOP;
        float x = M.val(c, "ovcx", 500, 0, 1000) / 1000f * s[0], y = M.val(c, "ovcy", 0, 0, 1000) / 1000f * s[1];
        float[] d = {y, s[0] - x, s[1] - y, x};
        int e = TOP;
        for (int i = 1; i < 4; i++) if (d[i] < d[e]) e = i;
        return e;
    }

    /** Height of a system bar, which app overlays are drawn under. */
    private static int bar(Context c, String name) {
        int id = c.getResources().getIdentifier(name, "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : 0;
    }

    /** Lays the view out as a notch on that edge, clear of the system bars so it can still be touched. */
    private static void shape(LinearLayout r, int edge, boolean docked) {
        Context c = r.getContext();
        boolean wide = r.getChildCount() > 2, side = edge == LEFT || edge == RIGHT;
        Rect n = docked ? notch(c) : null;
        if (!wide) {
            r.setOrientation(side ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            r.setGravity(side ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
            dock(r, docked);
            if (side) ((LinearLayout.LayoutParams) r.getChildAt(1).getLayoutParams()).leftMargin = 0;
        } else r.setPadding(U.dp(c, 20), U.dp(c, 14), U.dp(c, 20), U.dp(c, 14));
        if (wide) {                 // expanded: a floating card, detached from the edge
            r.setBackground(U.round(U.CARD, U.STROKE, U.dp(c, 32)));
            r.setPadding(U.dp(c, 24), U.dp(c, 18), U.dp(c, 24), U.dp(c, 18));
            return;
        }
        int f = U.dp(c, 12);
        r.setBackground(new Notch(edge, U.CARD, f, U.dp(c, 20)));
        int pl = r.getPaddingLeft(), pt = r.getPaddingTop(), pr = r.getPaddingRight(), pb = r.getPaddingBottom();
        if (edge == TOP) {
            if (n == null) pt += bar(c, "status_bar_height");
            else if (wide) pt = n.bottom + U.dp(c, 8);
        }
        if (edge == BOTTOM) pb += bar(c, "navigation_bar_height");
        if (side) { pt += f; pb += f; } else { pl += f; pr += f; }
        r.setPadding(pl, pt, pr, pb);
    }

    /** The floating form it takes while held. */
    private static void lift(LinearLayout r) {
        Context c = r.getContext();
        if (r.getChildCount() == 2) {
            r.setOrientation(LinearLayout.HORIZONTAL);
            dock(r, false);
        } else r.setPadding(U.dp(c, 20), U.dp(c, 14), U.dp(c, 20), U.dp(c, 14));
        r.setBackground(U.round(U.CARD, U.STROKE, U.dp(c, 99)));
        r.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
    }

    /** A tab that grows out of a screen edge: flared shoulders where it meets the edge, round corners away from it. */
    private static final class Notch extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int edge, f, r;

        Notch(int edge, int color, int flare, int radius) { this.edge = edge; f = flare; r = radius; paint.setColor(color); }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            float w = getBounds().width(), h = getBounds().height();
            boolean side = edge == LEFT || edge == RIGHT;
            float len = side ? h : w, deep = side ? w : h;          // along the edge, and out from it
            float k = Math.max(0, Math.min(r, Math.min(deep - f, len / 2 - f)));
            android.graphics.Path p = new android.graphics.Path();   // drawn as for the top edge, then turned
            p.moveTo(0, 0);
            p.quadTo(f, 0, f, Math.min(f, deep - k));
            p.lineTo(f, deep - k);
            p.quadTo(f, deep, f + k, deep);
            p.lineTo(len - f - k, deep);
            p.quadTo(len - f, deep, len - f, deep - k);
            p.lineTo(len - f, Math.min(f, deep - k));
            p.quadTo(len - f, 0, len, 0);
            p.close();
            android.graphics.Matrix m = new android.graphics.Matrix();
            if (edge == BOTTOM) m.setValues(new float[]{1, 0, 0, 0, -1, h, 0, 0, 1});
            else if (edge == LEFT) m.setValues(new float[]{0, 1, 0, 1, 0, 0, 0, 0, 1});
            else if (edge == RIGHT) m.setValues(new float[]{0, -1, w, 1, 0, 0, 0, 0, 1});
            p.transform(m);
            canvas.drawPath(p, paint);
        }

        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static boolean dragging;        // the pill is following a finger; the tick leaves it where it is

    /** Tap expands or collapses; hold, then drag, moves the pill. */
    private static void movable(View pill) {
        int slop = ViewConfiguration.get(pill.getContext()).getScaledTouchSlop();
        float[] from = new float[4];        // finger x, y and window x, y at touch down
        boolean[] moved = new boolean[1];
        Runnable hold = () -> {
            if (v != pill || open) return;          // only the notch is dragged
            dragging = true;
            lift((LinearLayout) pill);
            WindowManager.LayoutParams at = (WindowManager.LayoutParams) pill.getLayoutParams();
            at.x = Math.round(from[0]) - pill.getMeasuredWidth() / 2;
            at.y = Math.round(from[1]) - pill.getMeasuredHeight() / 2;
            from[2] = at.x;
            from[3] = at.y;
            wm.updateViewLayout(pill, at);
            pill.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            pill.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120);
        };
        pill.setOnTouchListener((x, e) -> {
            if (v != pill) return false;
            WindowManager.LayoutParams lp = (WindowManager.LayoutParams) pill.getLayoutParams();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    from[0] = e.getRawX(); from[1] = e.getRawY(); from[2] = lp.x; from[3] = lp.y;
                    moved[0] = dragging = false;
                    h.postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - from[0], dy = e.getRawY() - from[1];
                    if (dragging) {
                        int[] s = screen(pill.getContext());
                        lp.x = Math.max(0, Math.min(s[0] - pill.getWidth(), Math.round(from[2] + dx)));
                        lp.y = Math.max(0, Math.min(s[1] - pill.getHeight(), Math.round(from[3] + dy)));
                        wm.updateViewLayout(pill, lp);
                    } else if (Math.hypot(dx, dy) > slop) {     // moved before the hold: neither tap nor drag
                        moved[0] = true;
                        h.removeCallbacks(hold);
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    h.removeCallbacks(hold);
                    if (dragging) {
                        dragging = false;
                        pill.animate().scaleX(1f).scaleY(1f).setDuration(120);
                        settle(lp);
                    } else if (!moved[0] && e.getActionMasked() == MotionEvent.ACTION_UP) toggle();
                    break;
            }
            return true;
        });
    }

    /** Melds into the edge nearest to where it was let go, saved in the keys the position editor uses. */
    private static void settle(WindowManager.LayoutParams lp) {
        Context c = v.getContext();
        int[] s = screen(c);
        Rect n = notch(c);
        int w = v.getWidth(), ht = v.getHeight(), mx = lp.x + w / 2, my = lp.y + ht / 2;
        int[] d = {my, s[0] - mx, s[1] - my, mx};
        int e = TOP;
        for (int i = 1; i < 4; i++) if (d[i] < d[e]) e = i;
        if (e == TOP && Math.abs(mx - (n != null ? n.centerX() : s[0] / 2)) < U.dp(c, 32)) {
            M.sp(c).edit().remove("ovcx").remove("ovcy").apply();
        } else {
            // along the edge stays just short of 0 and 1000, so a corner never changes which edge it is
            int fx = s[0] > w ? Math.max(1, Math.min(999, Math.round(1000f * lp.x / (s[0] - w)))) : 500;
            int fy = s[1] > ht ? Math.max(1, Math.min(999, Math.round(1000f * lp.y / (s[1] - ht)))) : 500;
            if (e == TOP) fy = 0;
            if (e == BOTTOM) fy = 1000;
            if (e == LEFT) fx = 0;
            if (e == RIGHT) fx = 1000;
            M.sp(c).edit().putInt("ovcx", fx).putInt("ovcy", fy).apply();
        }
        update();
    }

    private static int cardWidth(Context c) { return screen(c)[0] - 2 * U.dp(c, 10); }

    /** Large digits, shrunk only if a long time or a big font setting would not fit the card. */
    private static void grow(LinearLayout r, String time, int width) {
        TextView t = (TextView) r.getChildAt(1);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 88f);
        float room = width - U.dp(r.getContext(), 48), need = t.getPaint().measureText(time);
        if (need > room) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (float) Math.floor(t.getTextSize() * room / need));
    }

    private static void update() {
        if (v == null) return;
        long now = System.currentTimeMillis(), left = up ? now - target : target - now;
        if (up ? now >= upEnd : left <= 0) { hideNow(); return; }
        Context c = v.getContext();
        int[] s = screen(c);
        String time = P.leftClock(up ? left : left + 999);
        if (compact) {
            boolean docked = !M.sp(c).contains("ovcx");     // still in its default place
            fill(v, open ? label : shortName, time);
            if (!dragging) shape(v, edge(c, s), docked);
            if (open) grow(v, time, cardWidth(c));
            fill(v, open ? label : shortName, time);
            if (open) v.measure(View.MeasureSpec.makeMeasureSpec(cardWidth(c), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        } else fit(v, label, time, M.val(c, "ovs", 48, 10, 1000), s[0], s[1]);
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) v.getLayoutParams();
        if (!dragging) {
            String kx = compact ? "ovcx" : "ovx", ky = compact ? "ovcy" : "ovy";
            lp.x = Math.round((s[0] - v.getMeasuredWidth()) * M.val(c, kx, 500, 0, 1000) / 1000f);
            lp.y = Math.round((s[1] - v.getMeasuredHeight()) * M.val(c, ky, 100, 0, 1000) / 1000f);
            if (compact && !open) {         // flush with its edge; by default at the top, around the cutout
                int e = edge(c, s);
                if (e == TOP) lp.y = 0;
                if (e == BOTTOM) lp.y = s[1] - v.getMeasuredHeight();
                if (e == LEFT) lp.x = 0;
                if (e == RIGHT) lp.x = s[0] - v.getMeasuredWidth();
                Rect n = notch(c);
                if (!M.sp(c).contains("ovcx") && n != null) lp.x = n.centerX() - v.getMeasuredWidth() / 2;
            }
            if (compact && open) {          // full width, clear of the bars and the cutout, on the notch's side
                int e = edge(c, s), h0 = v.getMeasuredHeight(), gap = U.dp(c, 8);
                Rect n = notch(c);
                int low = Math.max(bar(c, "status_bar_height"), n != null ? n.bottom : 0) + gap;
                int high = s[1] - bar(c, "navigation_bar_height") - h0 - gap;
                if (e == TOP) lp.y = low;
                else if (e == BOTTOM) lp.y = high;
                else lp.y = Math.max(low, Math.min(high, lp.y));
                lp.x = U.dp(c, 10);
                lp.width = cardWidth(c);
            }
            try { wm.updateViewLayout(v, lp); } catch (Exception ignored) {}
        }
        h.removeCallbacks(tick);
        h.postDelayed(tick, 1000 - (System.currentTimeMillis() % 1000) + 5);
    }

    /** Dismissed by the user: an alarm ending must not bring the count-up back. */
    static void end() { upOn = false; hide(); }

    static void hide() { wanted = false; h.post(O::hideNow); }

    private static void hideNow() {
        h.removeCallbacks(tick);
        dragging = false;
        if (v != null) { try { wm.removeView(v); } catch (Exception ignored) {} v = null; }
    }
}
