package io.rfsj.weeprayer;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.TypedValue;
import android.widget.RemoteViews;

import java.util.List;
import java.util.Locale;

/**
 * Adaptive home-screen widget in the app's dark emerald theme.
 * Scales smoothly from a 1x1 next-prayer card up to a full 5-prayer daily schedule.
 */
public class W extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager am, int[] ids) { all(c); }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager am, int id, Bundle o) { all(c); }

    @Override public void onDisabled(Context c) { M.minute(c, false); }

    static void all(Context c) { M.minute(c, render(c)); }

    static boolean render(Context c) {
        M.loc(c);
        AppWidgetManager am = AppWidgetManager.getInstance(c);
        int[] ids = am.getAppWidgetIds(new ComponentName(c, W.class));
        if (ids.length == 0) return false;
        long now = System.currentTimeMillis();
        List<String> l = M.lines(c);
        boolean port = c.getResources().getConfiguration().orientation != Configuration.ORIENTATION_LANDSCAPE;
        boolean minute = false;
        for (int id : ids) {
            Bundle o = am.getAppWidgetOptions(id);
            int w = o.getInt(port ? AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0);
            int h = o.getInt(port ? AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0);
            boolean[] m = new boolean[1];
            am.updateAppWidget(id, view(c, l, now, w > 0 ? w : 110, h > 0 ? h : 60, m));
            minute |= m[0];
        }
        return minute;
    }

    static RemoteViews view(Context c, List<String> l, long now, int w, int h, boolean[] minute) {
        String pkg = c.getPackageName();
        int wi = M.val(c, "wthm", 0, 0, U.PAL.length - 1);
        int[] pc = U.PAL[wi];
        boolean term = wi == 1;
        RemoteViews v = new RemoteViews(pkg, term ? R.layout.wt_root : R.layout.w_root);
        // tint the rounded shape with the theme; pure black (Midnight) stays opaque
        if (!term) v.setInt(R.id.wbg, "setColorFilter", (pc[0] == 0xFF000000 ? 0xFF000000 : 0xEB000000) | (pc[0] & 0xFFFFFF));
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, new Intent(c, M.class), PendingIntent.FLAG_IMMUTABLE));
        v.removeAllViews(R.id.rows);
        boolean cd = M.on(c, "wcd", true), secs = w >= 110;
        float avail = Math.max(20, w - 24);
        int[] fit = P.fit(w, h, cd);
        int lines = fit[1];
        List<String[]> e = P.upcoming(l, now, fit[0]);
        if (e.isEmpty()) {
            text(v, pkg, lay(term, R.layout.w_tc, R.layout.wt_tc), "Open the app to load times", Math.max(8f, Math.min(12f, avail / 16f)), term ? 0 : pc[8]);
            return v;
        }

        if (h < 40 || w < 48) {   // too small for a card: only the countdown (or the name), shrinking with the widget
            String[] x = e.get(0);
            int pd = (int) (Math.max(1, Math.min(12, Math.min(w, h) / 6)) * c.getResources().getDisplayMetrics().density);
            v.setViewPadding(term ? R.id.root : R.id.pad, pd, pd, pd, pd);
            float px = pd / c.getResources().getDisplayMetrics().density;
            float a = w - 2 * px, b = h - 2 * px;
            if (cd && x[3].equals("1")) chrono(v, pkg, lay(term, R.layout.w_cc, R.layout.wt_cc), Long.parseLong(x[2]), now, Math.max(4f, Math.min(14f, Math.min(a / 4.4f, b / 1.3f))), "%s", term ? 0 : pc[6]);
            else text(v, pkg, lay(term, R.layout.w_big, R.layout.wt_big), x[0], Math.max(4f, Math.min(14f, Math.min(a / (x[0].length() * 0.62f), b / 1.3f))), term ? 0 : pc[7]);
            return v;
        }

        if (e.size() == 1) {
            String[] x = e.get(0);
            long t = Long.parseLong(x[2]);
            boolean next = cd && x[3].equals("1");
            String time = M.fmt(c, x[1]);
            int rows = lines >= 3 ? (next ? 3 : 2) : (next ? 2 : 1);
            float sz = Math.max(9f, Math.min(18f, Math.min(avail / 5.8f, (h - 20) / (rows * 1.4f))));
            if (lines >= 3) {
                text(v, pkg, lay(term, R.layout.w_big, R.layout.wt_big), x[0], sz, term ? 0 : pc[7]);
                text(v, pkg, lay(term, R.layout.w_tc, R.layout.wt_tc), time, Math.max(9f, sz - 1f), term ? 0 : pc[8]);
            } else {
                text(v, pkg, lay(term, R.layout.w_big, R.layout.wt_big), x[0] + " " + time, sz, term ? 0 : pc[7]);
            }
            if (next) {
                if (secs) chrono(v, pkg, lay(term, R.layout.w_cc, R.layout.wt_cc), t, now, Math.max(9f, sz - 1f), term ? "(%s)" : "%s", term ? 0 : pc[6]);
                else {
                    text(v, pkg, lay(term, R.layout.w_tc, R.layout.wt_tc), "(" + P.leftMin(t - now) + ")", Math.max(9f, sz - 1f), term ? 0 : pc[6]);
                    minute[0] = true;
                }
            }
            return v;
        }

        float sz = P.lineSize(w);
        for (String[] x : e) {
            boolean next = x[3].equals("1");
            if (term) text(v, pkg, R.layout.wt_t, String.format(Locale.ROOT, "%s%-8s%8s", next ? "> " : "  ", x[0], M.fmt(c, x[1])), sz, 0);
            else row(v, pkg, (next ? "▸ " : "  ") + x[0], M.fmt(c, x[1]), sz,
                    next ? pc[6] : pc[7], next ? pc[6] : pc[8]);
            if (next && cd) chrono(v, pkg, lay(term, R.layout.w_c, R.layout.wt_c), Long.parseLong(x[2]), now, Math.max(9f, sz - 1f), term ? "(%s)" : "%s", term ? 0 : pc[6]);
        }
        if (M.on(c, "wl3", false) && lines >= e.size() + (cd ? 1 : 0) + 1) {
            long q = P.lastThird(l, now);
            if (q != 0 && term) text(v, pkg, R.layout.wt_t, String.format(Locale.ROOT, "  %-8s%8s", "Last 1/3", M.fmt(c, P.hm(q))), sz, 0);
            else if (q != 0) {
                boolean soon = P.nightNow(l, now);   // accent only overnight, like the next prayer's row
                row(v, pkg, "  Last 1/3", M.fmt(c, P.hm(q)), sz, soon ? pc[6] : pc[7], soon ? pc[6] : pc[8]);
            }
        }
        return v;
    }

    private static int lay(boolean term, int a, int b) { return term ? b : a; }

    private static void row(RemoteViews v, String pkg, String name, String time, float sz, int nameColor, int timeColor) {
        RemoteViews r = new RemoteViews(pkg, R.layout.w_t);
        r.setTextViewText(R.id.tx, name);
        r.setTextColor(R.id.tx, nameColor);
        r.setTextViewTextSize(R.id.tx, TypedValue.COMPLEX_UNIT_SP, sz);
        r.setTextViewText(R.id.tm, time);
        r.setTextColor(R.id.tm, timeColor);
        r.setTextViewTextSize(R.id.tm, TypedValue.COMPLEX_UNIT_SP, sz);
        v.addView(R.id.rows, r);
    }

    private static void text(RemoteViews v, String pkg, int layout, String s, float sz, int color) {
        RemoteViews r = new RemoteViews(pkg, layout);
        r.setTextViewText(R.id.tx, s);
        if (color != 0) r.setTextColor(R.id.tx, color);
        r.setTextViewTextSize(R.id.tx, TypedValue.COMPLEX_UNIT_SP, sz);
        v.addView(R.id.rows, r);
    }

    private static void chrono(RemoteViews v, String pkg, int layout, long t, long now, float sz, String fmt, int color) {
        RemoteViews r = new RemoteViews(pkg, layout);
        r.setChronometer(R.id.ch, SystemClock.elapsedRealtime() + (t - now), fmt, true);
        r.setChronometerCountDown(R.id.ch, true);
        if (color != 0) r.setTextColor(R.id.ch, color);
        r.setTextViewTextSize(R.id.ch, TypedValue.COMPLEX_UNIT_SP, sz);
        v.addView(R.id.rows, r);
    }
}
