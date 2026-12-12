package io.rfsj.weeprayer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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

    /** App style: false = the default emerald look, true = black, monospace and phosphor green. Colours are re-read on every screen build. */
    static void theme(boolean t) {
        term = t;
        BG = t ? 0xFF000000 : 0xFF0A0F14;
        CARD = t ? 0xFF000000 : 0xFF131B24;
        CARD_HI = t ? 0xFF1A1A1A : 0xFF1A2633;
        STROKE = t ? 0xFF3A3A3A : 0xFF22303D;
        DIVIDER = t ? 0xFF262626 : 0xFF1C2733;
        ACCENT = t ? 0xFF4ADE80 : 0xFF10B981;
        ACCENT_SOFT = t ? 0x264ADE80 : 0x2610B981;
        ACCENT_TXT = t ? 0xFF86EFAC : 0xFF34D399;
        TXT = t ? 0xFFFFFFFF : 0xFFF1F5F9;
        TXT_DIM = t ? 0xFFA3A3A3 : 0xFF94A3B8;
        TXT_MUTED = t ? 0xFF737373 : 0xFF64748B;
    }

    static Typeface font(boolean bold) {
        return term ? Typeface.create(Typeface.MONOSPACE, bold ? Typeface.BOLD : Typeface.NORMAL) : bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
    }

    static final int WARN_BG = 0x26F59E0B;
    static final int WARN_STROKE = 0x66F59E0B;
    static final int WARN_TXT = 0xFFFBBF24;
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
        if (stroke != 0) d.setStroke(1, stroke);
        return d;
    }

    static GradientDrawable heroBg(Context c, int accent) {
        int blended = blend(CARD_HI, accent, 0.16f);
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{blended, CARD});
        d.setCornerRadius(dp(c, 22));
        d.setStroke(dp(c, 1), blend(STROKE, accent, 0.30f));
        return d;
    }

    static Drawable ripple(Context c, int fill, int stroke, float rDp) {
        GradientDrawable base = round(fill, stroke, dp(c, rDp));
        GradientDrawable mask = round(0xFFFFFFFF, 0, dp(c, rDp));
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), base, mask);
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
                new int[]{ACCENT, 0xFF334155}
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
        TextView b = txt(c, label, 14f, primary ? 0xFF06281E : TXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13));
        b.setBackground(ripple(c, primary ? ACCENT : CARD_HI, primary ? 0 : STROKE, 14));
        b.setOnClickListener(onClick);
        return b;
    }
}
