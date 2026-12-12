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

    static void theme(int i) {
        int[] p = PAL[Math.max(0, Math.min(PAL.length - 1, i))];
        term = i == 1;
        BG = p[0]; CARD = p[1]; CARD_HI = p[2]; STROKE = p[3]; DIVIDER = p[4];
        ACCENT = p[5]; ACCENT_SOFT = (p[5] & 0xFFFFFF) | 0x26000000; ACCENT_TXT = p[6];
        TXT = p[7]; TXT_DIM = p[8]; TXT_MUTED = p[9];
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
