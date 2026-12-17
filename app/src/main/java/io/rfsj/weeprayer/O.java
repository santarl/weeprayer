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
        int small = M.val(c, "ovcn", 16, 10, 32);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, open ? M.val(c, "ovcb", 88, 40, 140) : small);
        if (!open) l.setTextSize(TypedValue.COMPLEX_UNIT_SP, small * 11f / 16f);     // the name scales with it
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
        ((LinearLayout.LayoutParams) t.getLayoutParams()).leftMargin = docked ? (n != null ? n.width() : 0) + U.dp(c, M.val(c, "ovg", 12, 0, 200)) : U.dp(c, 10);   // ovg: room for the camera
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
        if (open) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);     // opening, by tap or by force, has its own pulse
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
    /** Whether the collapsed pill sits in a corner: 1 when it also meets the start side of its edge (left or top), 2 the end side, else 0. */
    private static int corner(Context c, int[] s, int edge) {
        if (!M.on(c, "ovm", true) || !M.sp(c).contains("ovcx") || v == null) return 0;
        boolean side = edge == LEFT || edge == RIGHT;
        float span = side ? s[1] - v.getMeasuredHeight() : s[0] - v.getMeasuredWidth();
        float at = span * M.val(c, side ? "ovcy" : "ovcx", side ? 0 : 500, 0, 1000) / 1000f, thr = U.dp(c, 40);
        return at < thr ? 1 : span - at < thr ? 2 : 0;
    }

    private static void shape(LinearLayout r, int edge, boolean docked, int corner) {
        Context c = r.getContext();
        boolean wide = r.getChildCount() > 2, meld = M.on(c, "ovm", true);
        if (!meld) edge = TOP;                  // floating stays a horizontal pill
        boolean side = edge == LEFT || edge == RIGHT;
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
        if (!meld) {
            r.setBackground(U.round(U.CARD, U.STROKE, U.dp(c, 99)));
            return;
        }
        int f = U.dp(c, 12);
        r.setBackground(new Notch(edge, corner, U.CARD, f, U.dp(c, 20)));
        int pl = r.getPaddingLeft(), pt = r.getPaddingTop(), pr = r.getPaddingRight(), pb = r.getPaddingBottom();
        if (edge == TOP) {
            if (n == null) pt += bar(c, "status_bar_height");
            else if (wide) pt = n.bottom + U.dp(c, 8);
        }
        if (edge == BOTTOM) pb += bar(c, "navigation_bar_height");
        int a = corner == 1 ? 0 : f, b = corner == 2 ? 0 : f;      // no flare where it meets the other edge
        if (side) { pt += a; pb += b; } else { pl += a; pr += b; }
        r.setPadding(pl, pt, pr, pb);
    }

    /** A tab that grows out of a screen edge: flared shoulders where it meets the edge, round corners away from it. */
    private static final class Notch extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int edge, corner, f, r;

        Notch(int edge, int corner, int color, int flare, int radius) { this.edge = edge; this.corner = corner; f = flare; r = radius; paint.setColor(color); }

        @Override
        public void draw(android.graphics.Canvas canvas) {
            float w = getBounds().width(), h = getBounds().height();
            boolean side = edge == LEFT || edge == RIGHT;
            float len = side ? h : w, deep = side ? w : h;          // along the edge, and out from it
            float k = Math.max(0, Math.min(r, Math.min(deep - f, len / 2 - f)));
            android.graphics.Path p = new android.graphics.Path();   // drawn as for the top edge, then turned
            float a = corner == 1 ? 0 : f, b = corner == 2 ? 0 : f;  // a corner end runs straight into the other edge
            p.moveTo(0, 0);
            if (a > 0) { p.quadTo(a, 0, a, Math.min(a, deep - k)); p.lineTo(a, deep - k); }
            else p.lineTo(0, deep - k);
            p.quadTo(a, deep, a + k, deep);
            p.lineTo(len - b - k, deep);
            p.quadTo(len - b, deep, len - b, deep - k);
            if (b > 0) { p.lineTo(len - b, Math.min(b, deep - k)); p.quadTo(len - b, 0, len, 0); }
            else p.lineTo(len, 0);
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

    private static int cardWidth(Context c) { return screen(c)[0] - 2 * U.dp(c, 10); }

    /** Large digits, shrunk only if a long time or a big font setting would not fit the card. */
    private static void grow(LinearLayout r, String time, int width) {
        TextView t = (TextView) r.getChildAt(1);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, M.val(r.getContext(), "ovcb", 88, 40, 140));
        float room = width - U.dp(r.getContext(), 48), need = t.getPaint().measureText(time);
        if (need > room) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, (float) Math.floor(t.getTextSize() * room / need));
    }

    private static long shook;            // the countdown second last shaken at
    private static boolean dragging;        // the pill is following a finger; the tick leaves it where it is

    /** Tap expands or collapses; hold, then drag, moves the collapsed pill. */
    private static void movable(View pill) {
        int slop = ViewConfiguration.get(pill.getContext()).getScaledTouchSlop();
        float[] from = new float[4];        // finger x, y and window x, y at touch down
        boolean[] moved = new boolean[1];
        Runnable hold = () -> {
            if (v != pill || open) return;
            dragging = true;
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

    /** Saves where the pill was let go, in the keys the position editor uses. */
    private static void settle(WindowManager.LayoutParams lp) {
        Context c = v.getContext();
        int[] s = screen(c);
        int w = s[0] - v.getWidth(), ht = s[1] - v.getHeight();
        M.sp(c).edit().putInt("ovcx", w > 0 ? Math.round(1000f * lp.x / w) : 500)
                .putInt("ovcy", ht > 0 ? Math.round(1000f * lp.y / ht) : 0).apply();
        update();
    }

    private static void update() {
        if (v == null) return;
        long now = System.currentTimeMillis(), left = up ? now - target : target - now;
        if (up ? now >= upEnd : left <= 0) { hideNow(); return; }
        Context c = v.getContext();
        int[] s = screen(c);
        String time = P.leftClock(up ? left : left + 999);
        long sec = (left + 999) / 1000;
        if (!up && !dragging && sec <= 60 && shook != 60) {      // the last minute opens the pill, the biggest attention grab
            shook = 60;
            if (!open) h.post(() -> { if (!open && v != null) toggle(); });
        }
        if (!up && !dragging && sec >= 120 && sec <= 300 && sec % 60 == 0 && sec != shook) {     // 5:00 to 2:00 shake harder each minute
            shook = sec;
            int n = (int) (7 - sec / 60), d = U.dp(c, 3 + 3 * n);       // 2..5: the swing and tilt grow, the length stays at 4 swings in 490 ms
            for (int i = 0; i < Math.min(n, 3); i++)                    // soft ticks with the swings, at most three
                h.postDelayed(() -> { if (v != null) v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }, i * 122L);
            v.animate().translationX(d).rotation(n).setDuration(490)
                    .setInterpolator(new android.view.animation.CycleInterpolator(4)).start();
        }
        if (compact) {
            boolean docked = !M.sp(c).contains("ovcx");     // still in its default place
            fill(v, open ? label : shortName, time);
            int ed = edge(c, s), cn = open ? 0 : corner(c, s, ed);
            shape(v, ed, docked, cn);
            if (open) grow(v, time, cardWidth(c));
            fill(v, open ? label : shortName, time);
            if (open) v.measure(View.MeasureSpec.makeMeasureSpec(cardWidth(c), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        } else fit(v, label, time, M.val(c, "ovs", 48, 10, 1000), s[0], s[1]);
        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) v.getLayoutParams();
        if (!dragging) {
            String kx = compact ? "ovcx" : "ovx", ky = compact ? "ovcy" : "ovy";
            lp.x = Math.round((s[0] - v.getMeasuredWidth()) * M.val(c, kx, 500, 0, 1000) / 1000f);
            lp.y = Math.round((s[1] - v.getMeasuredHeight()) * M.val(c, ky, 100, 0, 1000) / 1000f);
            if (compact && !open && !M.on(c, "ovm", true)) {     // floating: where the editor put it, else top centre
                    if (!M.sp(c).contains("ovcx"))
                        lp.y = notch(c) != null ? U.dp(c, 2) : bar(c, "status_bar_height") + U.dp(c, 4);
                    Rect n = notch(c);
                    if (!M.sp(c).contains("ovcx") && n != null) lp.x = n.centerX() - v.getMeasuredWidth() / 2;
                } else if (compact && !open) {  // flush with its edge; by default at the top, around the cutout
                int e = edge(c, s);
                if (e == TOP) lp.y = 0;
                if (e == BOTTOM) lp.y = s[1] - v.getMeasuredHeight();
                if (e == LEFT) lp.x = 0;
                if (e == RIGHT) lp.x = s[0] - v.getMeasuredWidth();
                int cn = corner(c, s, e);
                if (cn != 0 && (e == TOP || e == BOTTOM)) lp.x = cn == 1 ? 0 : s[0] - v.getMeasuredWidth();
                if (cn != 0 && (e == LEFT || e == RIGHT)) lp.y = cn == 1 ? 0 : s[1] - v.getMeasuredHeight();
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
        shook = 0;
        if (v != null) { try { wm.removeView(v); } catch (Exception ignored) {} v = null; }
    }
}
