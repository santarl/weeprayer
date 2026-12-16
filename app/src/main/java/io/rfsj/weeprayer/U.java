package io.rfsj.weeprayer;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Lightweight pure-Android UI primitives: rounded cards, pills, switches, and clean typography. */
final class U {
    static int BG = 0xFF0A0F14;
    static int CARD = 0xFF131B24;
    static int CARD_HI = 0xFF1A2633;
    static int STROKE = 0xFF22303D;
    static int DIVIDER = 0xFF1C2733;
    static int ACCENT = 0xFF10B981;
    static int ACCENT_SOFT = 0x2610B981;
    static int ACCENT_TXT = 0xFF34D399;
    static boolean term;

    /** Order: BG, CARD, CARD_HI, STROKE, DIVIDER, ACCENT, ACCENT_TXT, TXT, TXT_DIM, TXT_MUTED. Index 0 is the default, 1 the plain monospace Terminal. */
    static final String[] THEME = {"Emerald", "Terminal", "Monokai", "Dracula", "Nord", "Solarized", "Gruvbox", "Tokyo Night",
            "One Dark", "Catppuccin", "GitHub Dark", "Ros\u00E9 Pine", "Midnight"};
    /** Order the pills are listed in; saved choices are PAL indexes, so those never move. */
    static final int[] ORDER = {0, 12, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
    static final int[][] PAL = {
            {0xFF0A0F14, 0xFF131B24, 0xFF1A2633, 0xFF22303D, 0xFF1C2733, 0xFF10B981, 0xFF34D399, 0xFFF1F5F9, 0xFF94A3B8, 0xFF64748B},
            {0xFF000000, 0xFF000000, 0xFF1A1A1A, 0xFF3A3A3A, 0xFF262626, 0xFF4ADE80, 0xFF86EFAC, 0xFFFFFFFF, 0xFFA3A3A3, 0xFF737373},
            {0xFF272822, 0xFF2F302A, 0xFF3E3D32, 0xFF49483E, 0xFF3A3A31, 0xFFA6E22E, 0xFFA6E22E, 0xFFF8F8F2, 0xFFB4B09A, 0xFF75715E},
            {0xFF282A36, 0xFF21222C, 0xFF343746, 0xFF44475A, 0xFF383A4A, 0xFFBD93F9, 0xFFBD93F9, 0xFFF8F8F2, 0xFFA9B0D6, 0xFF6272A4},
            {0xFF2E3440, 0xFF3B4252, 0xFF434C5E, 0xFF4C566A, 0xFF434C5E, 0xFF88C0D0, 0xFF88C0D0, 0xFFECEFF4, 0xFFD8DEE9, 0xFF7B88A1},
            {0xFF002B36, 0xFF073642, 0xFF0E4452, 0xFF174955, 0xFF0F3D49, 0xFF2AA198, 0xFF3CC4B8, 0xFFEEE8D5, 0xFF93A1A1, 0xFF657B83},
            {0xFF282828, 0xFF32302F, 0xFF3C3836, 0xFF504945, 0xFF3C3836, 0xFFFABD2F, 0xFFFABD2F, 0xFFEBDBB2, 0xFFBDAE93, 0xFF928374},
            {0xFF1A1B26, 0xFF24283B, 0xFF2F334D, 0xFF3B4261, 0xFF2A2E44, 0xFF7AA2F7, 0xFF7AA2F7, 0xFFC0CAF5, 0xFF9AA5CE, 0xFF565F89},
            {0xFF282C34, 0xFF21252B, 0xFF2C313C, 0xFF3E4451, 0xFF353B45, 0xFF61AFEF, 0xFF61AFEF, 0xFFDCDFE4, 0xFFABB2BF, 0xFF7F848E},
            {0xFF1E1E2E, 0xFF181825, 0xFF313244, 0xFF45475A, 0xFF2A2B3C, 0xFFCBA6F7, 0xFFCBA6F7, 0xFFCDD6F4, 0xFFA6ADC8, 0xFF6C7086},
            {0xFF0D1117, 0xFF161B22, 0xFF21262D, 0xFF30363D, 0xFF21262D, 0xFF58A6FF, 0xFF58A6FF, 0xFFE6EDF3, 0xFF8B949E, 0xFF6E7681},
            {0xFF191724, 0xFF1F1D2E, 0xFF26233A, 0xFF403D52, 0xFF2A273F, 0xFFC4A7E7, 0xFFEBBCBA, 0xFFE0DEF4, 0xFF908CAA, 0xFF6E6A86},
            {0xFF000000, 0xFF000000, 0xFF000000, 0xFF222222, 0xFF161616, 0xFF10B981, 0xFF34D399, 0xFFF1F5F9, 0xFF94A3B8, 0xFF64748B},
    };

    /** Light variant of each PAL entry, same indexes. */
    static final int[][] PAL_L = {
            {0xFFF5F7FA, 0xFFFFFFFF, 0xFFEAF0F4, 0xFFD5DEE6, 0xFFE2E8EE, 0xFF047857, 0xFF047857, 0xFF0F172A, 0xFF475569, 0xFF64748B},
            {0xFFFFFFFF, 0xFFFFFFFF, 0xFFEDEDED, 0xFFBDBDBD, 0xFFD9D9D9, 0xFF15803D, 0xFF166534, 0xFF000000, 0xFF404040, 0xFF666666},
            {0xFFFAFAFA, 0xFFFFFFFF, 0xFFEFEFE8, 0xFFD8D8CC, 0xFFE6E6DC, 0xFF4D7C0F, 0xFF4D7C0F, 0xFF272822, 0xFF55564C, 0xFF75715E},
            {0xFFF8F8F2, 0xFFFFFFFF, 0xFFEDEDF5, 0xFFD4D4E4, 0xFFE3E3EE, 0xFF7C3AED, 0xFF6D28D9, 0xFF282A36, 0xFF4B4F66, 0xFF6272A4},
            {0xFFECEFF4, 0xFFFFFFFF, 0xFFE5E9F0, 0xFFCDD4E0, 0xFFD8DEE9, 0xFF4C6A92, 0xFF3B5B85, 0xFF2E3440, 0xFF434C5E, 0xFF5E6A80},
            {0xFFFDF6E3, 0xFFFFFBF0, 0xFFEEE8D5, 0xFFDDD6C1, 0xFFE6DFCA, 0xFF1F7A73, 0xFF1B6E68, 0xFF073642, 0xFF586E75, 0xFF6E8186},
            {0xFFFBF1C7, 0xFFFFF8D9, 0xFFEBDBB2, 0xFFD5C4A1, 0xFFE0D0AA, 0xFFAF3A03, 0xFF9D3303, 0xFF3C3836, 0xFF504945, 0xFF7C6F64},
            {0xFFE1E2E7, 0xFFF0F1F5, 0xFFD5D6DE, 0xFFBFC1CF, 0xFFCDCEDA, 0xFF2E5CC7, 0xFF2450B0, 0xFF343B58, 0xFF4C5578, 0xFF6B7394},
            {0xFFFAFAFA, 0xFFFFFFFF, 0xFFEEEEF0, 0xFFDADBDF, 0xFFE5E5E8, 0xFF2F6FD0, 0xFF2A62BA, 0xFF383A42, 0xFF55575F, 0xFF73767E},
            {0xFFEFF1F5, 0xFFFFFFFF, 0xFFE6E9EF, 0xFFCCD0DA, 0xFFDCE0E8, 0xFF8839EF, 0xFF7528D8, 0xFF4C4F69, 0xFF5C5F77, 0xFF7C7F93},
            {0xFFFFFFFF, 0xFFF6F8FA, 0xFFEAEEF2, 0xFFD0D7DE, 0xFFD8DEE4, 0xFF0969DA, 0xFF0969DA, 0xFF1F2328, 0xFF57606A, 0xFF6E7781},
            {0xFFFAF4ED, 0xFFFFFAF3, 0xFFF2E9E1, 0xFFDFDAD9, 0xFFEBE4DF, 0xFF7C5FA3, 0xFF8B4A62, 0xFF575279, 0xFF6E6A86, 0xFF797593},
            {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFD0D0D0, 0xFFE4E4E4, 0xFF047857, 0xFF047857, 0xFF000000, 0xFF404040, 0xFF666666},
    };

    static boolean light, hc; // hc: high contrast outlines and text
    static int ON_ACCENT = 0xFF06281E;

    /** Darkens pale colours so they stay readable on a light background. */
    static int ink(int c) {
        return light && Color.luminance(c) > 0.2f ? blend(c, 0xFF000000, 0.4f) : c;
    }

    /** Status and navigation bar colour, with dark icons in light mode. */
    static void bars(android.view.Window w) {
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        int f = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        android.view.View d = w.getDecorView();
        d.setSystemUiVisibility(light ? d.getSystemUiVisibility() | f : d.getSystemUiVisibility() & ~f);
    }

    static void theme(int i, boolean lm) {
        i = Math.max(0, Math.min(PAL.length - 1, i));
        int[] p = (lm ? PAL_L : PAL)[i];
        light = lm;
        ON_ACCENT = lm ? 0xFFFFFFFF : 0xFF06281E;
        WARN_TXT = lm ? 0xFF92400E : 0xFFFBBF24;
        term = i == 1;
        BG = p[0]; CARD = p[1]; CARD_HI = p[2]; STROKE = p[3]; DIVIDER = p[4];
        ACCENT = p[5]; ACCENT_SOFT = (p[5] & 0xFFFFFF) | 0x26000000; ACCENT_TXT = p[6];
        TXT = p[7]; TXT_DIM = p[8]; TXT_MUTED = p[9];
        if (hc) { STROKE = DIVIDER = TXT_DIM = TXT_MUTED = TXT; }
    }

    /** Shrinks its content to fit the screen height. If that would take it below 80%, it stays full size and scrolls. */
    static class FitScroll extends android.widget.ScrollView {
        final Fit fit;
        FitScroll(Context c) { super(c); fit = new Fit(c); addView(fit); }

        @Override protected void onMeasure(int ws, int hs) {
            fit.avail = MeasureSpec.getSize(hs) - getPaddingTop() - getPaddingBottom();
            super.onMeasure(ws, hs);
        }
    }

    static class Fit extends ViewGroup {
        int avail;
        boolean free;                       // true: never shrink to fit (the table is expanded or opening)
        private float s = 1;
        Fit(Context c) { super(c); }

        private int measureAt(int w) {
            View v = getChildAt(0);
            v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED);
            return v.getMeasuredHeight();
        }

        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), h = measureAt(w);
            s = !free && h > avail && avail >= h * 0.8f ? avail / (float) h : 1;
            if (s < 1) { // wider before scaling, so it still spans the screen afterwards
                h = measureAt(Math.round(w / s));
                s = Math.min(s, avail / (float) h);
            }
            setMeasuredDimension(w, (int) (h * s));
        }

        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
            View v = getChildAt(0);
            v.setPivotX(0);
            v.setPivotY(0);
            v.setScaleX(s);
            v.setScaleY(s);
            v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        }
    }

    /** Wraps one child and reports p (0..1) times its height, so a row can grow in and out. */
    static class Grow extends FrameLayout {
        float p;
        int fh;                             // the full height, whatever p is
        int extra;                          // room added below the child, so the table can fill the screen
        Grow(Context c) { super(c); }

        void setP(float v) {
            p = v;
            getChildAt(0).setAlpha(v);
            requestLayout();
        }

        /** The height it would have at p = 1 for a width of w. */
        int full(int w) {
            float q = p;
            p = 1;
            measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED);
            p = q;
            requestLayout();
            return fh;
        }

        @Override protected void onMeasure(int ws, int hs) {
            super.onMeasure(ws, MeasureSpec.UNSPECIFIED);
            fh = getMeasuredHeight() + extra;
            setMeasuredDimension(getMeasuredWidth(), Math.round(fh * p));
        }
    }

    /** A Flow that shows at most two lines and scrolls beyond that. */
    static class Cap extends android.widget.ScrollView {
        Cap(Context c) {
            super(c);
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
        }

        @Override protected void onMeasure(int ws, int hs) {
            super.onMeasure(ws, MeasureSpec.UNSPECIFIED);
            ViewGroup f = (ViewGroup) getChildAt(0);
            int cap = f.getChildCount() == 0 ? 0 : 2 * f.getChildAt(0).getMeasuredHeight() + dp(getContext(), 8);
            setMeasuredDimension(getMeasuredWidth(), Math.min(getMeasuredHeight(), cap));
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN && (canScrollVertically(1) || canScrollVertically(-1)))
                getParent().requestDisallowInterceptTouchEvent(true);     // it scrolls: the page does not take the drag
            return super.dispatchTouchEvent(e);
        }
    }

    /** Lays children out left to right and wraps them onto new lines. */
    static class Flow extends ViewGroup {
        private final int gap;
        Flow(Context c) { super(c); gap = dp(c, 8); }

        @Override protected void onMeasure(int ws, int hs) {
            int max = MeasureSpec.getSize(ws), x = 0, y = 0, rh = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                v.measure(MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED);
                if (x > 0 && x + v.getMeasuredWidth() > max) { x = 0; y += rh + gap; rh = 0; }
                x += v.getMeasuredWidth() + gap;
                rh = Math.max(rh, v.getMeasuredHeight());
            }
            setMeasuredDimension(max, y + rh);
        }

        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
            int max = r - l, x = 0, y = 0, rh = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                int w = v.getMeasuredWidth(), h = v.getMeasuredHeight();
                if (x > 0 && x + w > max) { x = 0; y += rh + gap; rh = 0; }
                v.layout(x, y, x + w, y + h);
                x += w + gap;
                rh = Math.max(rh, h);
            }
        }
    }

    static Typeface font(boolean bold) {
        return term ? Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL) : bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    static final int WARN_BG = 0x26F59E0B;
    static final int WARN_STROKE = 0x66F59E0B;
    static int WARN_TXT = 0xFFFBBF24;
    static int TXT = 0xFFF1F5F9;
    static int TXT_DIM = 0xFF94A3B8;
    static int TXT_MUTED = 0xFF64748B;

    static int dp(Context c, float dp) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, c.getResources().getDisplayMetrics()));
    }

    static GradientDrawable round(int fill, int stroke, float rPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(rPx);
        if (hc) d.setStroke(3, stroke == 0 ? STROKE : stroke | 0xFF000000); // every shape gets a solid edge
        else if (stroke != 0) d.setStroke(1, stroke);
        return d;
    }

    static GradientDrawable heroBg(Context c, int accent) {
        int blended = blend(CARD_HI, accent, 0.16f);
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{blended, CARD});
        d.setCornerRadius(dp(c, 22));
        d.setStroke(dp(c, hc ? 2 : 1), hc ? STROKE : blend(STROKE, accent, 0.30f));
        return d;
    }

    static Drawable ripple(Context c, int fill, int stroke, float rDp) {
        GradientDrawable base = round(fill, stroke, dp(c, rDp));
        GradientDrawable mask = round(0xFFFFFFFF, 0, dp(c, rDp));
        return new RippleDrawable(ColorStateList.valueOf(light ? 0x22000000 : 0x33FFFFFF), base, mask);
    }

    /** A round 0-60 minute dial, like a clock face: drag the handle round; one lap is an hour. */
    static class Dial extends View {
        int v;
        final java.util.function.IntConsumer on;
        final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        Dial(Context c, int start, java.util.function.IntConsumer on) { super(c); v = start; this.on = on; setHapticFeedbackEnabled(true); p.setStrokeCap(android.graphics.Paint.Cap.ROUND); p.setTextAlign(android.graphics.Paint.Align.CENTER); }

        @Override protected void onMeasure(int w, int h) { int s = dp(getContext(), 240); setMeasuredDimension(s, s); }

        @Override protected void onDraw(Canvas c) {
            float m = getWidth() / 2f, r = m - dp(getContext(), 26), t = dp(getContext(), 8);
            p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeWidth(t);
            p.setColor(STROKE); c.drawCircle(m, m, r, p);
            for (int i = 0; i < 60; i++) { // a tick every minute, longer and brighter every five
                boolean big = i % 5 == 0;
                p.setStrokeWidth(dp(getContext(), big ? 2f : 1f));
                p.setColor(big ? TXT_MUTED : TXT_DIM);
                double a = Math.PI / 30 * i;
                float s = (float) Math.sin(a), q = (float) Math.cos(a), r0 = r + t, r1 = r0 + (big ? t * 1.3f : t * 0.6f);
                c.drawLine(m + s * r0, m - q * r0, m + s * r1, m - q * r1, p);
            }
            p.setStrokeWidth(t);
            p.setStrokeWidth(t); p.setColor(ACCENT);
            c.drawArc(m - r, m - r, m + r, m + r, -90, v * 6f, false, p);
            double a = Math.PI / 30 * v;
            p.setStyle(android.graphics.Paint.Style.FILL);
            c.drawCircle(m + (float) Math.sin(a) * r, m - (float) Math.cos(a) * r, t * 2, p);
            p.setColor(TXT); p.setTextSize(dp(getContext(), 40));
            c.drawText(String.valueOf(v), m, m + dp(getContext(), 8), p);
            p.setColor(TXT_MUTED); p.setTextSize(dp(getContext(), 14));
            c.drawText("min", m, m + dp(getContext(), 32), p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
            float m = getWidth() / 2f;
            int n = Math.round((float) (Math.atan2(e.getX() - m, m - e.getY()) / Math.PI * 30 + 60)) % 60;
            if (v > 50 && n < 10) n = 60; else if (v < 10 && n > 50) n = 0; // stop at 0 and 60 instead of wrapping round
            if (n != v) { v = n; invalidate(); if (hap) performHapticFeedback(Build.VERSION.SDK_INT >= 34 ? (n % 5 == 0 ? HapticFeedbackConstants.SEGMENT_TICK : HapticFeedbackConstants.SEGMENT_FREQUENT_TICK) : HapticFeedbackConstants.CLOCK_TICK); on.accept(n); }
            return true;
        }
    }

    /** The Haptics switch in Settings; off silences every tick. */
    static boolean hap = true;

    /** Light tick for a button press. Follows the system touch-feedback setting; no permission needed. */
    static void tap(View v) { if (hap) v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); }

    /** Tick for a switch flip: the distinct on/off feel on Android 14+, a plain tick before that. */
    static void tog(View v, boolean on) {
        if (hap) v.performHapticFeedback(Build.VERSION.SDK_INT >= 34
                ? (on ? HapticFeedbackConstants.TOGGLE_ON : HapticFeedbackConstants.TOGGLE_OFF)
                : HapticFeedbackConstants.VIRTUAL_KEY);
    }

    /** Runs swap (it rebuilds the screen in the new theme) and shows the result as a circle growing from src over a snapshot of the old screen. */
    static void reveal(Activity a, View src, Runnable swap) {
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        View content = a.findViewById(android.R.id.content);
        int w = decor.getWidth(), h = decor.getHeight();
        if (w == 0 || h == 0 || Settings.Global.getFloat(a.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) { swap.run(); return; }
        int[] s = new int[2], c = new int[2];
        src.getLocationInWindow(s);
        content.getLocationInWindow(c);
        int cx = s[0] - c[0] + src.getWidth() / 2, cy = s[1] - c[1] + src.getHeight() / 2;
        ImageView old = new ImageView(a);
        try {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            decor.draw(new Canvas(b));
            old.setImageBitmap(b);
        } catch (Throwable t) { swap.run(); return; }
        decor.addView(old, 0, new ViewGroup.LayoutParams(-1, -1));   // behind the content, which is about to be replaced
        swap.run();
        float r = (float) Math.hypot(Math.max(cx, content.getWidth() - cx), Math.max(cy, content.getHeight() - cy));
        Animator an = ViewAnimationUtils.createCircularReveal(content, cx, cy, 0, r);
        an.setDuration(450);
        an.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator x) { decor.removeView(old); }
        });
        an.start();
    }

    static int blend(int base, int overlay, float ratio) {
        int r = Math.round(Color.red(base) * (1 - ratio) + Color.red(overlay) * ratio);
        int g = Math.round(Color.green(base) * (1 - ratio) + Color.green(overlay) * ratio);
        int b = Math.round(Color.blue(base) * (1 - ratio) + Color.blue(overlay) * ratio);
        return Color.rgb(r, g, b);
    }

    static TextView txt(Context c, String s, float sp, int color, boolean bold) {
        TextView v = new TextView(c);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        v.setTypeface(font(bold));
        return v;
    }

    static TextView pill(Context c, String s, int bg, int stroke, int txtColor, float sp) {
        TextView v = txt(c, s, sp, txtColor, true);
        v.setBackground(round(bg, stroke, dp(c, 99)));
        v.setPadding(dp(c, 10), dp(c, 4), dp(c, 10), dp(c, 4));
        return v;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(CARD, STROKE, dp(c, 18)));
        return l;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1)));
        lp.leftMargin = dp(c, 16);
        lp.rightMargin = dp(c, 16);
        v.setLayoutParams(lp);
        return v;
    }

    static void styleSwitch(Switch sw) {
        ColorStateList thumb = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{0xFFFFFFFF, 0xFF94A3B8}
        );
        ColorStateList track = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{ACCENT, light ? 0xFFCBD5E1 : 0xFF334155}
        );
        sw.setThumbTintList(thumb);
        sw.setTrackTintList(track);
        sw.setShowText(false);
    }

    static TextView sectionLabel(Context c, String title) {
        TextView v = txt(c, title.toUpperCase(java.util.Locale.ROOT), 11.5f, ACCENT_TXT, true);
        v.setLetterSpacing(0.08f);
        v.setPadding(dp(c, 6), dp(c, 22), dp(c, 6), dp(c, 8));
        v.setTag(title);
        return v;
    }

    static LinearLayout.LayoutParams rowLp(Context c, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, bottomDp);
        return lp;
    }

    static TextView actionBtn(Context c, String label, boolean primary, View.OnClickListener onClick) {
        TextView b = txt(c, label, 14f, primary ? ON_ACCENT : TXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13));
        b.setBackground(ripple(c, primary ? ACCENT : CARD_HI, primary ? 0 : STROKE, 14));
        b.setOnClickListener(onClick);
        return b;
    }
}
