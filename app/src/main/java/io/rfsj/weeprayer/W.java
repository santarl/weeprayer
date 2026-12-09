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
        RemoteViews v = new RemoteViews(pkg, R.layout.w_root);
        v.setOnClickPendingIntent(R.id.root, PendingIntent.getActivity(c, 0, new Intent(c, M.class), PendingIntent.FLAG_IMMUTABLE));
        v.removeAllViews(R.id.rows);
        boolean cd = M.on(c, "wcd", true), secs = w >= 110;
        float avail = Math.max(20, w - 24);
        int[] fit = P.fit(w, h, cd);
        int lines = fit[1];
        List<String[]> e = P.upcoming(l, now, fit[0]);
        if (e.isEmpty()) {
            text(v, pkg, R.layout.w_tc, "Open the app to load times", Math.max(8f, Math.min(12f, avail / 16f)), 0xFF94A3B8);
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
                text(v, pkg, R.layout.w_big, x[0], sz, 0xFFF1F5F9);
                text(v, pkg, R.layout.w_tc, time, Math.max(9f, sz - 1f), 0xFF94A3B8);
            } else {
                text(v, pkg, R.layout.w_big, x[0] + " " + time, sz, 0xFFF1F5F9);
            }
            if (next) {
                if (secs) chrono(v, pkg, R.layout.w_cc, t, now, Math.max(9f, sz - 1f));
                else {
                    text(v, pkg, R.layout.w_tc, "(" + P.leftMin(t - now) + ")", Math.max(9f, sz - 1f), 0xFF34D399);
                    minute[0] = true;
                }
            }
            return v;
        }

        float sz = P.lineSize(w);
        for (String[] x : e) {
            boolean next = x[3].equals("1");
            row(v, pkg, (next ? "▸ " : "  ") + x[0], M.fmt(c, x[1]), sz,
                    next ? 0xFF34D399 : 0xFFE2E8F0, next ? 0xFF34D399 : 0xFF94A3B8);
            if (next && cd) chrono(v, pkg, R.layout.w_c, Long.parseLong(x[2]), now, Math.max(9f, sz - 1f));
        }
        if (M.on(c, "wl3", false) && lines >= e.size() + (cd ? 1 : 0) + 1) {
            long q = P.lastThird(l, now);
            if (q != 0) row(v, pkg, "  Last 1/3", M.fmt(c, P.hm(q)), sz, 0xFF2DD4BF, 0xFF2DD4BF);
        }
        return v;
    }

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
        r.setTextColor(R.id.tx, color);
        r.setTextViewTextSize(R.id.tx, TypedValue.COMPLEX_UNIT_SP, sz);
        v.addView(R.id.rows, r);
    }

    private static void chrono(RemoteViews v, String pkg, int layout, long t, long now, float sz) {
        RemoteViews r = new RemoteViews(pkg, layout);
        r.setChronometer(R.id.ch, SystemClock.elapsedRealtime() + (t - now), "%s", true);
        r.setChronometerCountDown(R.id.ch, true);
        r.setTextViewTextSize(R.id.ch, TypedValue.COMPLEX_UNIT_SP, sz);
        v.addView(R.id.rows, r);
    }
}
