package io.rfsj.weeprayer;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class M extends Activity {
    // published by the "times" workflow (see scripts/scrape.py); the repo must be public
    static final String URL = "https://raw.githubusercontent.com/santarl/weeprayer/data/dubai.txt";
    // used only when the data branch has not got this month yet
    static final String KT = "https://www.khaleejtimes.com/prayer-time-uae/dubai";
    static final String UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";

    static final String EVT = "io.rfsj.weeprayer.EVT";
    static final String EVT_RING = "io.rfsj.weeprayer.EVT_RING";
    static final String STOP = "io.rfsj.weeprayer.STOP";
    static final String TEST = "io.rfsj.weeprayer.TEST";
    static final String MINUTE = "io.rfsj.weeprayer.MINUTE";
    static final String SNOOZE = "io.rfsj.weeprayer.SNOOZE";
    static final String OVD = "io.rfsj.weeprayer.OVD";
    static final String DISMISS = "io.rfsj.weeprayer.DISMISS";
    /** A reminder delivered later than this (inexact alarms, phone asleep) updates silently instead of ringing. */
    static final long STALE = 15 * 60000L;
    static final int RING_SLOTS = 12;
    static final int RING_REQ_BASE = 100;
    static final int DEV = 201;
    static final int NOTE = 100;
    static final int ALERT = 101;

    /** One accent colour per prayer (Fajr, Dhuhr/Jumu'ah, Asr, Maghrib, Isha) and Last 1/3. */
    static final int[] COL = {0xFF818CF8, 0xFFFBBF24, 0xFFFB923C, 0xFFF87171, 0xFF38BDF8, 0xFF2DD4BF};

    /** Adirampattinam local iqamah offsets (minutes after azaan): Fajr 30, Dhuhr 20, Asr 20, Maghrib 7, Isha 20. */
    static final int[] IQ_ADI = {30, 20, 20, 7, 20};

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", Locale.ENGLISH);

    // Main screen views
    View mainV, confV, menuV;
    boolean inConf, inMenu;                 // inMenu: the left Menu screen is showing
    ScrollView cfgSv;
    /** Settings sections the person has opened; everything else starts collapsed, also after the screen is rebuilt. */
    final java.util.Set<String> openSecs = new java.util.HashSet<>();
    ImageView hdrMode;
    TextView hdrLoc, hdrDate, hdrJumuah, hdrDots;
    // Swipe preview of the other location. Look only: it never touches prefs, alarms, widgets or P.Z.
    static final String[] LOC_NAME = {"Dubai", "Adirampattinam"}, LOC_ABBR = {"GST", "IST"}, LOC_ZONE = {"Asia/Dubai", "Asia/Kolkata"};
    int viewIdx = -1;                       // which location the main screen is showing (-1: the active one)
    ScrollView mainSv;
    VelocityTracker vt;                     // follows the finger while a sideways drag is tracked
    float dragX, dragY;                     // where the drag started
    boolean dragging;                       // the screen is following the finger
    // The table expanded in place (swipe up on Home): 0 is Home as always, 1 is the table filling the screen
    float expP, expP0, expPivot;            // progress, where this drag started, and the scroll that puts the table at the top
    boolean expDrag, upTried;               // upTried: this touch already got the friend-location toast
    ValueAnimator expAnim;
    LinearLayout schedCard;
    int hl = -1;                            // the prayer a bell long press pointed at, highlighted until hlUntil
    long hlUntil;
    final long[] rowAt = new long[6];       // the time each Home row shows, for muting it once
    final View[] muteBtn = new View[6];     // the crossed speaker on a muted row
    final U.Grow[] pBox = new U.Grow[6];    // the pill area under each prayer (5: last third); exFill lets Home scroll far enough
    U.Grow exFill;
    boolean swiping;                        // a slide between locations is running
    BitmapDrawable pvSnap;                  // the other location's screen, parked beside this one while dragging
    boolean pvMenu;                         // the parked screen is the Menu (left of Home) or Home (right of the Menu)
    int pvW;                                // how far the drag travels: a screen's width, or the Menu panel's
    int pvDir;                              // 1: it waits on the right, -1: on the left
    List<String> pvDubai, pvAdi;            // in memory only; never written to the prefs cache
    String pvDubaiYm = "", pvAdiYm = "", pvErr = "";
    boolean pvFetching;
    long pvRetryAt;
    LinearLayout heroCard, alertCard, l3Row;
    View l3Divider;
    TextView heroBadge, heroMeta, heroName, heroCountdown, heroSub, heroIqamahPill;
    View heroProgTrack, heroProgFill;
    TextView alertTitle, alertBody, alertAction;
    LinearLayout[] pRows = new LinearLayout[5];
    View[] pBars = new View[5];
    final View[] stateBar = new View[6];                    // each Home row's colour bar (5: last third): hollow when it will not remind
    TextView[] pNames = new TextView[5], pTags = new TextView[5], pAzaan = new TextView[5], pIqamah = new TextView[5];
    View tomorrowDivider;
    LinearLayout tomorrowRow;
    TextView tomorrowTime, l3Time, l3Left, schedTitle;

    // Rows in Settings
    View sdRow, sdtRow;
    /** Settings controls that must redraw from the prefs when Settings opens. */
    final List<Runnable> repaints = new ArrayList<>();
    boolean setupAfterNotif, awaitingBattery;

    // Config screen views & dynamic rows
    View dndbRow, dndaRow, kaBtn, dtRow;
    TextView cfgLocBadge, dndBadge, batBadge, notifBadge, exactBadge, ovBadge, fsiBadge, testStatus;
    EditText[] iqEdits = new EditText[5];
    Runnable pendingAlertClick;

    // ---------- storage ----------
    static SharedPreferences sp(Context c) { return c.getSharedPreferences("p", 0); }

    static boolean on(Context c, String k, boolean def) { return sp(c).getBoolean(k, def); }

    static int val(Context c, String k, int def, int lo, int hi) { return Math.max(lo, Math.min(hi, sp(c).getInt(k, def))); }

    /** The two locations: Dubai (times from the data branch) or Adirampattinam (the town's printed sheet, built in). */
    static boolean adi(Context c) { return on(c, "adi", false); }

    /** Sets the time zone for the chosen location. Called at every entry point. */
    static boolean light(Context c) {
        if (!on(c, "sys", false)) return on(c, "lm", false);
        return (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                != android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    static void loc(Context c) {
        migrate(c);
        boolean lm = light(c);
        int i = val(c, "athm", 0, 0, U.PAL.length - 1);
        if (lm) { int l = val(c, "lthm", -1, -1, U.PAL.length - 1); if (l >= 0) i = l; } // -1 is Auto
        U.hc = on(c, "hc", false);
        U.hap = on(c, "hap", true);
        U.theme(i, lm);
        c.setTheme(lm ? android.R.style.Theme_DeviceDefault_Light_NoActionBar : android.R.style.Theme_DeviceDefault_NoActionBar);
        P.Z = ZoneId.of(adi(c) ? "Asia/Kolkata" : "Asia/Dubai"); }

    static int iqDef(Context c, int i) { return adi(c) ? IQ_ADI[Math.max(0, Math.min(4, i))] : 10; }

    static int iq(Context c, int i) { return val(c, "iq" + i, iqDef(c, Math.min(i, 4)), 1, 180); }

    static int[] iqAll(Context c) {
        int[] a = new int[5];
        for (int i = 0; i < 5; i++) a[i] = iq(c, i);
        return a;
    }

    static int col(int idx) { return U.ink(COL[Math.max(0, Math.min(5, idx))]); }

    static YearMonth ym() { return YearMonth.now(P.Z); }

    static List<String> lines(Context c) {
        String s = sp(c).getString("d", "");
        return s.isEmpty() ? new ArrayList<>() : Arrays.asList(s.split("\n"));
    }

    static boolean fresh(Context c) { return sp(c).getString("m", "").equals(ym().toString()); }

    // ---------- network & timetable refresh ----------
    static String get(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(4000);
        c.setReadTimeout(5000);
        c.setRequestProperty("User-Agent", UA);
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return o.toString("UTF-8");
        }
    }

    /** Fetch the workflow's file for Dubai, or generate the built-in Adirampattinam sheet. */
    static void refresh(Context c) {
        loc(c);
        if (adi(c)) {
            YearMonth y = ym();
            List<String> l = A.lines(y);
            l.addAll(A.lines(y.plusMonths(1)));
            sp(c).edit().putString("d", String.join("\n", l)).putString("m", y.toString())
                    .putLong("f", System.currentTimeMillis()).putString("e", "").putString("w", "").apply();
            return;
        }
        String why = "", err = "", note = "";
        List<String> l = null;
        try {
            l = P.load(get(URL), ym());
            if (l == null) why = "the data branch has no " + ym() + " yet";
        } catch (Exception e) { why = "data branch: " + e; }
        if (l == null && on(c, "kt", false)) {   // Khaleej Times directly: opt-in, the offline table below comes first
            try {
                l = P.parse(get(KT), ym());
                if (l == null) err = why + "; Khaleej Times did not parse";
                else note = "Using Khaleej Times directly (the data branch is behind)";
            } catch (Exception e) { err = why + "; Khaleej Times: " + e; }
        }
        if (l == null && !fresh(c)) {              // nothing stored for this month: calculate it
            l = P.compute(ym());
            l.addAll(P.compute(ym().plusMonths(1)));   // so tomorrow exists on the last day, like Adirampattinam
            note = "Using the offline calculation (the data branch is behind)";
        } else if (l == null) note = sp(c).getString("w", "");   // keep the stored table and what it says about itself
        SharedPreferences.Editor ed = sp(c).edit().putString("e", err).putString("w", note);
        if (l != null) ed.putString("d", String.join("\n", l)).putString("m", ym().toString()).putLong("f", System.currentTimeMillis());
        ed.apply();
        devCheck(c, err, note.isEmpty() ? "" : why);
    }

    /** Developer mode: the name field says "Atef" (any case). */
    static boolean dev(Context c) { return "atef".equalsIgnoreCase(sp(c).getString("name", "").trim()); }

    static void devCheck(Context c, String err, String behind) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (!dev(c) || (err.isEmpty() && behind.isEmpty())) { nm.cancel(DEV); return; }
        nm.createNotificationChannel(new NotificationChannel("dev", "Developer", NotificationManager.IMPORTANCE_DEFAULT));
        String title = err.isEmpty() ? "Check the workflow: the data branch is behind" : "Prayer times: could not fetch";
        String text = err.isEmpty() ? behind + ". " + sp(c).getString("w", "").replace(" (the data branch is behind)", "") + "." : err;
        nm.notify(DEV, new Notification.Builder(c, "dev")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(open(c))
                .build());
    }

    // ---------- Clock app timer, and dismissing it when it runs out ----------
    /** True when the countdown runs as a timer in the phone's Clock app instead of the built-in alarm screen. */
    static boolean clockTimer(Context c) { return on(c, "tmr", false); }

    static void timer(Context c, String label, int secs, int slot) {
        String err = "";
        try {
            c.startActivity(new Intent(AlarmClock.ACTION_SET_TIMER)
                    .putExtra(AlarmClock.EXTRA_LENGTH, secs)
                    .putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) { err = "timer: " + e; }
        sp(c).edit().putString("te", err).putLong("tl", System.currentTimeMillis()).apply();
        // it rings when it runs out: clear it just after that instead of waiting for a tap
        if (err.isEmpty() && on(c, "dt", true)) armDismiss(c, slot, System.currentTimeMillis() + secs * 1000L + 2500);
    }

    /** A separate alarm that clears the expired timer. */
    static void armDismiss(Context c, int slot, long at) {
        set(c, at, PendingIntent.getBroadcast(c, slot, new Intent(c, T.class).setAction(DISMISS),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    /** Asks the Clock app to dismiss timers that have run out (not every Clock app supports it). */
    static void dismissTimers(Context c) {
        String err = "";
        try {
            c.startActivity(new Intent(AlarmClock.ACTION_DISMISS_TIMER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) { err = "dismiss: " + e; }
        sp(c).edit().putString("te", err).apply();
    }

    // ---------- scheduling: 12 rolling AlarmClock slots + independent silent event ----------
    static void set(Context c, long at, PendingIntent pi) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    /** The Tools switch that silences this install, e.g. a test build running beside the release one. */
    static boolean paused(Context c) { return on(c, "off", false); }

    /** Drops pending alarms (silent and rolling rings) and anything showing or sounding. T ignores whatever else still fires. */
    static void quiet(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(PendingIntent.getBroadcast(c, 0, new Intent(c, T.class).setAction(EVT),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        for (int slot = 0; slot < RING_SLOTS; slot++) {
            PendingIntent pi = PendingIntent.getBroadcast(c, RING_REQ_BASE + slot,
                    new Intent(c, T.class).setAction(EVT_RING), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (pi != null) am.cancel(pi);
        }
        stopAlert(c);
        cancelNote(c);
        sp(c).edit().putLong("dnduntil", 0).remove("nra").apply();
    }

    /** The pills as P reads them: [prayer][index] = {type, anchor, direction, minutes, live}, null for one switched off. */
    static int[][][] pills(Context c) {
        int[][][] out = new int[6][][];
        for (int k = 0; k < 6; k++) {
            List<Q> l = Q.get(c, k);
            out[k] = new int[l.size()][];
            for (int i = 0; i < l.size(); i++) {
                Q q = l.get(i);
                out[k][i] = q.off ? null : new int[]{q.type, q.anchor, q.dir, q.min, q.live ? 1 : 0};
            }
        }
        return out;
    }

    /** True if some prayer has a pill of this type that is switched on. */
    static boolean has(Context c, int type) {
        for (int[][] k : pills(c)) for (int[] q : k) if (q != null && q[0] == type) return true;
        return false;
    }

    /** Once, the first time the pills drive the reminders: turns the old settings into pills (next to any already made), so nothing changes. */
    static void migrate(Context c) {
        if (on(c, "rmv", false)) return;
        List<int[]>[] conv = P.migrate(new P.Old() {
            @Override public boolean on(String key, boolean def) { return M.on(c, key, def); }
            @Override public int val(String key, int def, int lo, int hi) { return M.val(c, key, def, lo, hi); }
        }, iqAll(c));
        for (int k = 0; k < 6; k++) {
            List<Q> l = Q.get(c, k);
            for (int[] x : conv[k]) {
                Q q = new Q(x[0], x[1], x[2], x[3], x[4] == 1, x[5] == 1);
                boolean dup = false;
                for (Q o : l) dup |= o.enc().equals(q.enc());
                if (!dup) l.add(q);
            }
            Q.put(c, k, l);
        }
        long key = P.ekeyAfter(System.currentTimeMillis());
        sp(c).edit().putBoolean("rmv", true).putLong("rk2", key).putLong("sk2", key).commit();
    }

    /** Arms up to RING_SLOTS upcoming Alarm pills via AlarmClock so Doze and OEM standby cannot defer them. */
    static void scheduleRing(Context c) {
        loc(c);
        if (paused(c)) { quiet(c); return; }
        if (adi(c) && !fresh(c)) refresh(c);
        if (!fresh(c)) {
            sp(c).edit().remove("nra").commit();
            return;
        }
        long now = System.currentTimeMillis();
        long rk = sp(c).getLong("rk2", P.ekeyAfter(now));
        int[][][] pills = pills(c);
        int[] iq = iqAll(c);
        List<String> l = lines(c);
        List<long[]> events = P.upcomingEvents(l, rk, pills, iq, true, 0, 0, RING_SLOTS);
        while (!events.isEmpty() && events.get(0)[0] < now - STALE && events.get(0)[5] <= now) {     // a window still open is better late than never
            long[] skipped = events.get(0);
            rk = P.ekey(skipped[0], (int) skipped[1]);
            events = P.upcomingEvents(l, rk, pills, iq, true, 0, 0, RING_SLOTS);
        }
        AlarmManager am = c.getSystemService(AlarmManager.class);
        boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
        for (int slot = 0; slot < RING_SLOTS; slot++) {
            int req = RING_REQ_BASE + slot;
            if (slot < events.size()) {
                long[] e = events.get(slot);
                Intent i = new Intent(c, T.class).setAction(EVT_RING).putExtra("ev", e);
                PendingIntent pi = PendingIntent.getBroadcast(c, req, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                long at = Math.max(e[0], now + 200 + slot * 50L);
                if (exact) am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, open(c)), pi);
                else set(c, at, pi);
            } else {
                PendingIntent pi = PendingIntent.getBroadcast(c, req, new Intent(c, T.class).setAction(EVT_RING),
                        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pi != null) am.cancel(pi);
            }
        }
        if (!events.isEmpty()) sp(c).edit().putLong("rk2", rk).putLong("nra", events.get(0)[0]).commit();
        else sp(c).edit().putLong("rk2", rk).remove("nra").commit();
    }

    /** Schedules the single next silent/maintenance event (every pill but Alarm, DND, the daily refresh) independently of the rolling AlarmClock slots. */
    static void scheduleSilent(Context c) {
        loc(c);
        if (paused(c)) { quiet(c); return; }
        if (adi(c) && !fresh(c)) refresh(c);
        long now = System.currentTimeMillis();
        long sk = sp(c).getLong("sk2", P.ekeyAfter(now));
        boolean dnd = on(c, "dnd", false);
        long b = dnd ? val(c, "dndb", 5, 1, 120) * 60000L : 0;
        long a = dnd ? val(c, "dnda", 35, 1, 120) * 60000L : 0;
        long[] e = fresh(c) ? P.nextEvent(lines(c), sk, pills(c), iqAll(c), false, b, a) : null;
        long at;
        Intent i = new Intent(c, T.class).setAction(EVT);
        if (e != null) {
            at = e[0];
            i.putExtra("ev", e);
        } else {
            at = fresh(c)
                    ? ym().plusMonths(1).atDay(1).atTime(0, 10).atZone(P.Z).toInstant().toEpochMilli()
                    : now + 3600_000L;
            i.putExtra("ev", new long[]{at, P.SLOT_DAY, 0, 0, 0, 0, -1, 0, 0, 0, 0});      // nothing to do but refresh the table
        }
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        set(c, Math.max(at, now + 200), pi);
    }

    static void schedule(Context c, long afterKey) {
        loc(c);
        if (paused(c)) { quiet(c); return; }
        sp(c).edit().putLong("rk2", afterKey).putLong("sk2", afterKey).apply();
        scheduleRing(c);
        scheduleSilent(c);
    }

    static void minute(Context c, boolean on) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 3, new Intent(c, T.class).setAction(MINUTE),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (on) am.setRepeating(AlarmManager.RTC, (System.currentTimeMillis() / 60000 + 1) * 60000, 60000, pi);
        else am.cancel(pi);
    }

    static void after(Context c) {
        schedule(c, P.ekeyAfter(System.currentTimeMillis()));
        dndOff(c);
        W.all(c);
        keep(c);
        c.getSystemService(NotificationManager.class).deleteNotificationChannel("live");
    }

    static void afterSilent(Context c, long silentKey) {
        sp(c).edit().putLong("sk2", silentKey).commit();
        scheduleSilent(c);
        if (fresh(c) && !paused(c) && sp(c).getLong("nra", 0) < System.currentTimeMillis() - STALE) scheduleRing(c);
        dndOff(c);
        W.all(c);
        keep(c);
    }

    // ---------- keep-alive foreground notification ----------
    static void keepChannel(Context c) {
        c.getSystemService(NotificationManager.class)
                .createNotificationChannel(new NotificationChannel("keep", "Keep-alive (hide this one)", NotificationManager.IMPORTANCE_MIN));
    }

    static void keep(Context c) {
        try {
            Intent i = new Intent(c, S.class);
            if (on(c, "ka", false) && !paused(c)) c.startForegroundService(i);
            else c.stopService(i);
        } catch (Exception e) {
            sp(c).edit().putString("te", "Keep-alive service blocked by battery settings").apply();
        }
    }

    // ---------- built-in countdown notification (silent, ticks by itself) ----------
    static void note(Context c, String title, String text, long when, long timeoutMs, int color) {
        note(c, title, text, when, timeoutMs, color, false, false);
    }

    /** up = counts the time since `when` instead of down to it. overlay = an Overlay pill: also draws it over other apps (and the notification gets Dismiss). */
    static void note(Context c, String title, String text, long when, long timeoutMs, int color, boolean up, boolean overlay) {
        if (paused(c)) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("rem", "Prayer countdown", NotificationManager.IMPORTANCE_LOW));
        Notification.Builder b = new Notification.Builder(c, "rem")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setColor(color)
                .setColorized(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setWhen(when)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(!up)
                .setTimeoutAfter(Math.max(1000, timeoutMs))
                .setContentIntent(open(c));
        if (overlay)
            b.addAction(new Notification.Action.Builder((Icon) null, "Dismiss", PendingIntent.getBroadcast(c, 6,
                    new Intent(c, T.class).setAction(OVD), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
        nm.notify(NOTE, b.build());
        if (overlay && !up) O.show(c, when, color, title);
    }

    static void cancelNote(Context c) { c.getSystemService(NotificationManager.class).cancel(NOTE); O.hide(); }

    static PendingIntent open(Context c) {
        return PendingIntent.getActivity(c, 0, new Intent(c, M.class), PendingIntent.FLAG_IMMUTABLE);
    }

    // ---------- built-in reminder alarm (sound only, no vibration) ----------
    static void alert(Context c, String title, String text, int color, boolean ring, long maxRingMs) {
        c.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "weeprayer:alert").acquire(10000);
        try {
            c.startForegroundService(new Intent(c, L.class).putExtra("t", title).putExtra("x", text).putExtra("c", color)
                    .putExtra("r", ring).putExtra("m", maxRingMs));
        } catch (Exception e) {
            alertNote(c, title, text, color, ring, maxRingMs);
        }
    }

    static PendingIntent stopIntent(Context c) {
        return PendingIntent.getBroadcast(c, 5, new Intent(c, T.class).setAction(STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Backup when the sound service cannot start: a plain notification that carries its own sound (no vibration) + full-screen page. */
    static void alertNote(Context c, String title, String text, int color, boolean ring, long maxRingMs) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.deleteNotificationChannel("alarm");
        nm.deleteNotificationChannel("beep");
        // A channel's sound cannot be changed once created, so each picked sound gets its own channel.
        Uri snd = ring ? alarmSound(c) : Settings.System.DEFAULT_NOTIFICATION_URI;
        String id = !ring ? "beep_nv" : Settings.System.DEFAULT_ALARM_ALERT_URI.equals(snd) ? "alarm_nv" : "alarm_nv_" + snd.hashCode();
        if (ring) for (NotificationChannel old : nm.getNotificationChannels())
            if (old.getId().startsWith("alarm_nv") && !old.getId().equals(id)) nm.deleteNotificationChannel(old.getId());
        NotificationChannel ch = new NotificationChannel(id, ring ? "Prayer alarm (sound only)" : "Prayer alert (single sound)",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(snd,
                new AudioAttributes.Builder()
                        .setUsage(ring ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build());
        ch.enableVibration(false);
        ch.setVibrationPattern(null);
        ch.setBypassDnd(true);
        nm.createNotificationChannel(ch);

        Intent page = new Intent(c, K.class)
                .putExtra("t", title).putExtra("x", text).putExtra("c", color).putExtra("r", ring).putExtra("w", false)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        int reqCode = (int) (System.currentTimeMillis() & 0x7FFF);
        PendingIntent full = PendingIntent.getActivity(c, reqCode, page, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = stopIntent(c);
        Notification.Builder b = new Notification.Builder(c, id)
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setColor(color)
                .setCategory(ring ? Notification.CATEGORY_ALARM : Notification.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setDeleteIntent(stop)
                .setTimeoutAfter(Math.max(1000, Math.min(ring ? 30_000 : 10 * 60_000, maxRingMs)))
                .setContentIntent(full)
                .setFullScreenIntent(full, true);
        b.addAction(new Notification.Action.Builder((Icon) null, ring ? "Stop" : "Dismiss", stop).build());
        Notification n = b.build();
        if (ring) n.flags |= Notification.FLAG_INSISTENT;
        nm.cancel(ALERT);
        nm.notify(ALERT, n);
        if (Settings.canDrawOverlays(c)) {
            try { c.startActivity(page); } catch (Exception ignored) {}
        }
    }

    /** Silences the alert and rings it again after the snooze time, unless that would be past its own end. */
    static void snooze(Context c, Intent i) {
        long now = System.currentTimeMillis(), at = now + val(c, "snz", 5, 1, 60) * 60000L;
        long left = i.getLongExtra("s", now) + i.getLongExtra("m", 30000) - at;
        boolean ring = i.getBooleanExtra("r", true);
        stopAlert(c);
        O.release();
        if (left < 10000) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 7, new Intent(c, T.class).setAction(SNOOZE)
                .putExtra("t", i.getStringExtra("t")).putExtra("x", i.getStringExtra("x"))
                .putExtra("c", i.getIntExtra("c", 0)).putExtra("r", ring).putExtra("m", left),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, open(c)), pi);
        else set(c, at, pi);
    }

    static void stopAlert(Context c) {
        c.stopService(new Intent(c, L.class));
        c.getSystemService(NotificationManager.class).cancel(ALERT);
        K.closeCurrent();
    }

    // ---------- Do Not Disturb ----------
    static void dndOn(Context c, long until) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (!on(c, "dnd", false) || !nm.isNotificationPolicyAccessGranted()) return;
        SharedPreferences p = sp(c);
        if (!p.getBoolean("dndon", false)) {
            if (nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL) return;
            p.edit().putBoolean("dndon", true).apply();
        }
        p.edit().putLong("dnduntil", Math.max(p.getLong("dnduntil", 0), until)).apply();
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
    }

    static void dndOff(Context c) {
        SharedPreferences p = sp(c);
        if (!p.getBoolean("dndon", false) || System.currentTimeMillis() < p.getLong("dnduntil", 0) - 1000) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.isNotificationPolicyAccessGranted()) nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
        p.edit().putBoolean("dndon", false).apply();
    }

    // ---------- Smart DND off: learning step (see docs/smart-dnd.md) ----------
    static final String SD = "io.rfsj.weeprayer.SD", SDL = "io.rfsj.weeprayer.SDL", SDP = "io.rfsj.weeprayer.SDP", SDU = "io.rfsj.weeprayer.SDU";
    static final int SDN = 102;

    /** Arms the exit window at iqamah + 10 min, only if that is before DND would end anyway. */
    static void sdArm(Context c, long iqAt, long until) {
        long at = iqAt + 600000L;
        if (!on(c, "sd", false) || !sp(c).getBoolean("dndon", false)) return;
        if (val(c, "sdt", 0, 0, 300) == 0)
            sdNote(c, at >= until ? "Won't run this time: DND ends before iqamah + 10 min."
                    : "The Left button appears at " + fmt(c, new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(new java.util.Date(at))) + ".", until);
        if (at >= until) return;
        set(c, at, PendingIntent.getBroadcast(c, 8, new Intent(c, T.class).setAction(SD), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    /** The learning-mode status, from the azaan until DND's limit. */
    static void sdNote(Context c, String text, long until) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("sd", "Smart DND", NotificationManager.IMPORTANCE_LOW));
        nm.notify(SDN, new Notification.Builder(c, "sd")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("Smart DND is learning")
                .setContentText(text)
                .setTimeoutAfter(Math.max(1000, until - System.currentTimeMillis()))
                .build());
    }

    /** One reading of the phone's step counter (-1 if it has none, no permission, or no answer in 3 s). Reads on the main thread. */
    static void steps(Context c, java.util.function.LongConsumer cb) {
        final SensorManager sm = c.getSystemService(SensorManager.class);
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        if (s == null) { cb.accept(-1); return; }
        final boolean[] done = new boolean[1];
        final SensorEventListener l = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent e) {
                if (done[0]) return;
                done[0] = true; sm.unregisterListener(this); cb.accept((long) e.values[0]);
            }
            @Override public void onAccuracyChanged(Sensor x, int a) { }
        };
        sm.registerListener(l, s, SensorManager.SENSOR_DELAY_NORMAL);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (done[0]) return;
            done[0] = true; sm.unregisterListener(l); cb.accept(-1);
        }, 3000);
    }

    /** Window opens: take the baseline. Learning (threshold 0) asks to be told when the user leaves; otherwise start checking. */
    static void sdOpen(Context c, Runnable end) {
        SharedPreferences p = sp(c);
        if (!on(c, "sd", false) || !p.getBoolean("dndon", false)) { end.run(); return; }
        final boolean learn = val(c, "sdt", 0, 0, 300) == 0;
        steps(c, v -> {
            if (v >= 0 && !learn) { p.edit().putLong("sdb", v).apply(); sdPollAt(c); }
            else if (v >= 0) {
                p.edit().putLong("sdb", v).apply();
                NotificationManager nm = c.getSystemService(NotificationManager.class);
                nm.createNotificationChannel(new NotificationChannel("sd", "Smart DND", NotificationManager.IMPORTANCE_LOW));
                nm.notify(SDN, new Notification.Builder(c, "sd")
                        .setSmallIcon(R.drawable.ic_stat)
                        .setContentTitle("Smart DND is learning")
                        .setContentText("Tap Left once you are out of the masjid. DND ends then.")
                        .setTimeoutAfter(Math.max(1000, p.getLong("dnduntil", 0) - System.currentTimeMillis()))
                        .addAction(new Notification.Action.Builder((Icon) null, "Left", PendingIntent.getBroadcast(c, 9,
                                new Intent(c, T.class).setAction(SDL), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build())
                        .build());
            }
            else if (learn) sdNote(c, "Can't read steps. Check the Physical activity permission.", p.getLong("dnduntil", 0));
            end.run();
        });
    }

    /** Next check in a minute, only if DND would still be on then. */
    static void sdPollAt(Context c) {
        long at = System.currentTimeMillis() + 60000L;
        if (at >= sp(c).getLong("dnduntil", 0)) return;
        set(c, at, PendingIntent.getBroadcast(c, 10, new Intent(c, T.class).setAction(SDP), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    /** Once steps since the baseline reach the threshold, end DND early. A missing reading just retries; a reboot or a state that no longer fits stops checking and the timer ends DND as usual. */
    static void sdPoll(Context c, Runnable end) {
        SharedPreferences p = sp(c);
        final long b = p.getLong("sdb", -1);
        final int t = val(c, "sdt", 0, 0, 300);
        if (!on(c, "sd", false) || !p.getBoolean("dndon", false) || b < 0 || t == 0) { p.edit().remove("sdb").apply(); end.run(); return; }
        steps(c, v -> {
            long w = v - b;
            if (v < 0) sdPollAt(c);
            else if (w < 0) p.edit().remove("sdb").apply();
            else if (w < t) sdPollAt(c);
            else {
                long until = p.getLong("dnduntil", 0);
                int g = p.getInt("sdg", 0);
                p.edit().remove("sdb").putLong("dnduntil", 0).putInt("sdg", g + 1).apply();
                dndOff(c);
                if (g < 15) {   // Undo is offered for the first 15 automatic turn-offs
                    NotificationManager nm = c.getSystemService(NotificationManager.class);
                    nm.createNotificationChannel(new NotificationChannel("sd", "Smart DND", NotificationManager.IMPORTANCE_LOW));
                    nm.notify(SDN + 1, new Notification.Builder(c, "sd")
                            .setSmallIcon(R.drawable.ic_stat)
                            .setContentTitle("DND turned off early")
                            .setContentText("Tap Undo if you are still in the masjid.")
                            .setTimeoutAfter(10 * 60000L)
                            .addAction(new Notification.Action.Builder((Icon) null, "Undo", PendingIntent.getBroadcast(c, 11,
                                    new Intent(c, T.class).setAction(SDU).putExtra("u", until).putExtra("n", w),
                                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build())
                            .build());
                }
            }
            end.run();
        });
    }

    /** Undo: DND goes back on until it would have ended, and the threshold rises past the steps that fooled it. */
    static void sdUndo(Context c, Intent i) {
        c.getSystemService(NotificationManager.class).cancel(SDN + 1);
        long u = i.getLongExtra("u", 0), n = i.getLongExtra("n", 0);
        if (u > System.currentTimeMillis()) dndOn(c, u);
        sp(c).edit().putInt("sdt", (int) Math.min(300, Math.max(val(c, "sdt", 0, 0, 300), n + Math.max(10, n / 5)))).apply();
    }

    /** Left tapped: record the steps since the baseline, end DND, and after 3 exits set the threshold to the largest count plus a margin. */
    static void sdLeft(Context c, Runnable end) {
        c.getSystemService(NotificationManager.class).cancel(SDN);
        SharedPreferences p = sp(c);
        final long b = p.getLong("sdb", -1);
        steps(c, v -> {
            SharedPreferences.Editor ed = p.edit().remove("sdb").putLong("dnduntil", 0);
            if (b >= 0 && v >= b) {   // a lower reading means the phone rebooted, so the count is unusable
                String l = p.getString("sdl", "");
                l = (l.isEmpty() ? "" : l + ",") + (v - b);
                ed.putString("sdl", l);
                String[] a = l.split(",");
                if (a.length >= 3) {
                    int mx = 0;
                    for (String x : a) mx = Math.max(mx, Integer.parseInt(x));
                    ed.putInt("sdt", Math.min(300, Math.max(30, mx + Math.max(10, mx / 5))));
                }
            }
            ed.apply();
            dndOff(c);
            end.run();
        });
    }

    static String fmt(Context c, String hm) {
        if (!on(c, "h12", true)) return hm;
        int h = Integer.parseInt(hm.substring(0, 2));
        return (h % 12 == 0 ? 12 : h % 12) + hm.substring(2) + (h < 12 ? " AM" : " PM");
    }

    // ---------- lifecycle ----------
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        loc(this);
        U.bars(getWindow());

        mainV = U.term ? buildTerm() : buildMain();
        confV = buildConfig();
        setContentView(mainV);

        new Thread(() -> {
            if (!fresh(this)) refresh(this);
            after(this);
            runOnUiThread(this::draw);
        }).start();

        if (!on(this, "setup", false)) firstRunSetup();
    }

    // ---------- first-run setup ----------
    void firstRunSetup() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            setupAfterNotif = true;
            askNotif();
        } else {
            askBattery();
        }
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (setupAfterNotif) {
            setupAfterNotif = false;
            askBattery();
        }
    }

    void askBattery() {
        sp(this).edit().putBoolean("setup", true).apply();
        if (ignoring()) {
            keepOn();
            askAutoStart();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Don't miss prayer reminders")
                .setMessage("Your phone may stop reminders to save battery, especially after you clear recent apps.\n\n"
                        + "Tap Continue, then choose Allow to remove the battery restriction for this app. "
                        + "A small keep-alive notification will also be switched on.")
                .setCancelable(false)
                .setPositiveButton("Continue", (d, w) -> {
                    keepOn();
                    awaitingBattery = true;
                    requestBattery();
                })
                .setNegativeButton("Later", null)
                .show();
    }

    void keepOn() {
        sp(this).edit().putBoolean("ka", true).apply();
        keep(this);
        confV = buildConfig();
    }

    void requestBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            openAppSettings();
        }
    }

    private static final String[][] AUTOSTART = {
        {"xiaomi", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
        {"redmi", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
        {"poco", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
        {"oppo", "com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
        {"realme", "com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
        {"vivo", "com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
        {"iqoo", "com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
        {"huawei", "com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
        {"honor", "com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
        {"oneplus", "", ""}, {"samsung", "", ""}, {"infinix", "", ""}, {"tecno", "", ""}
    };

    static String[] maker() {
        for (String[] m : AUTOSTART) if (m[0].equalsIgnoreCase(Build.MANUFACTURER) || m[0].equalsIgnoreCase(Build.BRAND)) return m;
        return null;
    }

    void askAutoStart() {
        if (maker() == null) return;
        new AlertDialog.Builder(this)
                .setTitle("One more step for your " + Build.MANUFACTURER + " phone")
                .setMessage("Open the settings and turn on Auto-start (or Allow background activity) for Prayer. "
                        + "In Battery, choose Unrestricted or No restrictions.\n\n"
                        + "So the alarm can appear on a locked screen, also allow \"Display pop-up windows while running in the background\" "
                        + "and \"Lock screen display\" if you see them under App permissions.\n\n"
                        + "Also lock the app in your recent apps screen if your phone offers it.")
                .setPositiveButton("Open settings", (d, w) -> openAutoStart())
                .setNegativeButton("Later", null)
                .show();
    }

    void openAutoStart() {
        String[] m = maker();
        if (m != null && !m[1].isEmpty()) {
            try {
                startActivity(new Intent().setComponent(new ComponentName(m[1], m[2])));
                return;
            } catch (Exception ignored) {}
        }
        openAppSettings();
    }

    void openAppSettings() {
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    final Runnable tick = new Runnable() {
        @Override public void run() {
            if (inMenu) { /* Menu is showing: nothing to redraw */ }
            else if (!inConf) draw();
            else updatePermBadges();
            mainV.postDelayed(this, 1000);
        }
    };

    @Override protected void onResume() {
        super.onResume();
        O.front(true);
        loc(this);
        if (fresh(this) && !paused(this) && sp(this).getLong("nra", 0) <= System.currentTimeMillis()) scheduleRing(this);
        mainV.removeCallbacks(tick);
        mainV.post(tick);
        if (awaitingBattery) {
            awaitingBattery = false;
            askAutoStart();
        }
    }

    /** Also closes the open prayer's pills when a tap lands outside it (the tap still goes through). */
    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        int a = ev.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            outsideDown = !inConf && !inMenu && (expP == 1f ? openK >= 0 && !hitOpen(ev, openK)
                    : expP == 0f && homeK >= 0 && !hitOpen(ev, homeK));
            downX = ev.getRawX();
            downY = ev.getRawY();
        }
        boolean r = drag(ev);
        if ((a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) && copyK >= 0 && mainV != null) {
            final int was = copyK;                          // posted, so a tap on a source pill runs first
            mainV.post(() -> { if (copyK == was) endCopy(); });
        }
        if (a == MotionEvent.ACTION_UP && outsideDown) {
            int slop = ViewConfiguration.get(this).getScaledTouchSlop();
            if (Math.abs(ev.getRawX() - downX) < slop && Math.abs(ev.getRawY() - downY) < slop) {
                if (expP == 1f) setOpen(-1);
                else homeShut(true);
            }
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) outsideDown = false;
        return r;
    }

    /**
     * Watches every touch on the main screen. Until the finger clearly moves sideways nothing is consumed, so
     * scrolling and taps work as before. Then the screen follows the finger with the other location's screen right
     * beside it and, on release, both slide on to the other location (dragged past a third of the width, or flicked)
     * or back again.
     */
    boolean drag(MotionEvent ev) {
        if (inConf || cur() == null || swiping) return super.dispatchTouchEvent(ev);
        int a = ev.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            dragX = ev.getX();
            dragY = ev.getY();
            dragging = false;
            upTried = false;
            if (vt != null) vt.recycle();
            vt = VelocityTracker.obtain();
        }
        if (vt == null) return super.dispatchTouchEvent(ev);
        vt.addMovement(ev);
        float dx = ev.getX() - dragX, dy = ev.getY() - dragY;
        if (expDrag) {                                      // the table is following the finger
            float p = Math.max(0f, Math.min(1f, expP0 - dy / (mainSv.getHeight() * 0.35f)));
            if (a == MotionEvent.ACTION_MOVE) applyExp(p);
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                vt.computeCurrentVelocity(1000);
                float vy = vt.getYVelocity();
                boolean open = a == MotionEvent.ACTION_UP ? (Math.abs(vy) > 800 && Math.abs(p - expP0) > 0.05f ? vy < 0 : p > 0.5f) : expP0 == 1f;
                vt.recycle();
                vt = null;
                finishExp(p, open);
            }
            return true;
        }
        if (!dragging) {
            int slop = ViewConfiguration.get(this).getScaledTouchSlop();
            if (a == MotionEvent.ACTION_MOVE && Math.abs(dx) > slop && Math.abs(dx) > 2 * Math.abs(dy) && !(inMenu && dx > 0) && expP == 0f) {
                dragging = true;
                boolean right = dx > 0;
                MotionEvent c = MotionEvent.obtain(ev);     // the views under the finger drop the touch: no tap, no scroll
                c.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(c);
                c.recycle();
                dragX = ev.getX();
                dx = 0;
                if (inMenu) peekClose();                    // the Menu only goes left, back Home
                else if (right && viewIdx() == 0) peekMenu();   // the Menu waits left of the first location
                else peek();
            } else if (a == MotionEvent.ACTION_MOVE && Math.abs(dy) > 2 * slop && Math.abs(dy) > 2 * Math.abs(dx) && expStart(ev, dy < 0)) {
                return true;
            } else {
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    vt.recycle();
                    vt = null;
                }
                return super.dispatchTouchEvent(ev);
            }
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            vt.computeCurrentVelocity(1000);
            float vx = vt.getXVelocity();
            vt.recycle();
            vt = null;
            dragging = false;
            boolean toward = dx * pvDir < 0;                // the other screen is on the side the finger is pulling from
            boolean far = Math.abs(dx) > pvW / 3f;
            boolean flick = Math.abs(vx) > 600 && vx * dx > 0 && Math.abs(dx) > U.dp(this, 30);
            if (a == MotionEvent.ACTION_UP && toward && (far || flick)) {
                if (pvMenu) goMenu();
                else go();
            }
            else snapBack();
        } else {
            float w = pvW;
            place(Math.max(-w, Math.min(w, dx * pvDir < 0 ? dx : dx * 0.25f)));     // nothing on that side: it resists
        }
        return true;
    }

    @Override protected void onPause() {
        super.onPause();
        O.front(false);
        homeShut(false);
        viewIdx = -1;   // come back to your own location
        stopSwipeAnim();
        mainV.removeCallbacks(tick);
        if (inConf) after(this);
    }

    @Override public void onBackPressed() {
        if (inConf) showConfig(false);
        else if (inMenu) showMenu(false);
        else if (expP > 0f && !swiping) finishExp(expP, false);
        else if (homeK >= 0 && expP == 0f) homeShut(true);
        else super.onBackPressed();
    }

    /** The left Menu: a plain screen of entries, built fresh each time so it follows the theme. Back returns Home. */
    void showMenu(boolean open) {
        stopSwipeAnim();                                // first, while cur() is still the screen being left
        inMenu = open;
        viewIdx = -1;
        if (open) {
            int w = mainV.getWidth() > 0 ? mainV.getWidth() : getResources().getDisplayMetrics().widthPixels, pw = panelW();
            menuV = buildMenu();
            setContentView(menuV, new ViewGroup.LayoutParams(w + pw, -1));   // the Menu panel, then Home beside it: the right part is off screen
        }
        else {
            setContentView(mainV);
            after(this);
            draw();
        }
    }

    /** The Menu's width: under half of the screen, so Home stays partly in view beside it. */
    int panelW() {
        int w = mainV != null && mainV.getWidth() > 0 ? mainV.getWidth() : getResources().getDisplayMetrics().widthPixels;
        return Math.round(w * 0.45f);
    }

    /** The Menu as it rests: the panel on the left and Home (as it shows now, dimmed) beside it. Tap Home to close. */
    View buildMenu() {
        int w = mainV.getWidth() > 0 ? mainV.getWidth() : getResources().getDisplayMetrics().widthPixels;
        int h = mainV.getHeight() > 0 ? mainV.getHeight() : getResources().getDisplayMetrics().heightPixels;
        draw();
        ImageView home = new ImageView(this);
        home.setImageDrawable(snapOf(mainV, w, h));
        home.setColorFilter(0x40000000);
        home.setOnClickListener(v -> closeMenu());
        FrameLayout f = new FrameLayout(this);
        f.addView(buildPanel(), new FrameLayout.LayoutParams(panelW(), -1));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
        lp.leftMargin = panelW();
        f.addView(home, lp);
        return f;
    }

    View buildPanel() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(U.BG);
        LinearLayout topBar = new LinearLayout(this);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(U.CARD);
        topBar.setPadding(U.dp(this, 10), U.dp(this, 10), U.dp(this, 16), U.dp(this, 10));
        ImageView backBtn = new ImageView(this);
        backBtn.setImageResource(R.drawable.ic_back);
        backBtn.setColorFilter(U.TXT);
        backBtn.setPadding(U.dp(this, 10), U.dp(this, 10), U.dp(this, 10), U.dp(this, 10));
        backBtn.setBackground(U.ripple(this, 0, 0, 12));
        backBtn.setContentDescription("Back");
        backBtn.setOnClickListener(v -> { U.tap(v); showMenu(false); });
        topBar.addView(backBtn, new LinearLayout.LayoutParams(U.dp(this, 44), U.dp(this, 44)));
        TextView title = U.txt(this, "Menu", 19f, U.TXT, true);
        title.setPadding(U.dp(this, 8), 0, 0, 0);
        topBar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        outer.addView(topBar);
        View div = new View(this);
        div.setBackgroundColor(U.STROKE);
        outer.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, U.dp(this, 1))));
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(U.dp(this, 16), U.dp(this, 12), U.dp(this, 16), U.dp(this, 32));
        LinearLayout card = U.card(this);
        TextView settings = U.txt(this, "Settings", 16f, U.TXT, false);
        settings.setPadding(U.dp(this, 16), U.dp(this, 16), U.dp(this, 16), U.dp(this, 16));
        settings.setBackground(U.ripple(this, 0, 0, 12));
        settings.setOnClickListener(v -> { U.tap(v); inMenu = false; openConf(0); });
        card.addView(settings);
        card.addView(U.divider(this));
        TextView rem = U.txt(this, "Reminders", 16f, U.TXT, false);
        rem.setPadding(U.dp(this, 16), U.dp(this, 16), U.dp(this, 16), U.dp(this, 16));
        rem.setBackground(U.ripple(this, 0, 0, 12));
        rem.setOnClickListener(v -> {                       // Home, with the table already open
            U.tap(v);
            showMenu(false);
            mainV.post(() -> { if (mainSv != null && viewIdx() == actIdx()) { expBegin(); settleExp(true); } });
        });
        card.addView(rem);
        String[] mn = {"Widget", "Backup", "Tools"};
        for (int i = 0; i < 3; i++) {
            final int sub = i + 1;
            card.addView(U.divider(this));
            TextView t = U.txt(this, mn[i], 16f, U.TXT, false);
            t.setPadding(U.dp(this, 16), U.dp(this, 16), U.dp(this, 16), U.dp(this, 16));
            t.setBackground(U.ripple(this, 0, 0, 12));
            t.setOnClickListener(v -> { U.tap(v); inMenu = false; openConf(sub); });
            card.addView(t);
        }
        f.addView(card);
        outer.addView(f);
        applyInsets(outer);
        return outer;
    }

    void showConfig(boolean open) {
        inConf = open;
        viewIdx = -1;
        stopSwipeAnim();
        setContentView(open ? confV : mainV);
        if (open) {
            for (Runnable r : repaints) r.run();
            gates();
            updatePermBadges();
        } else {
            after(this);
            draw();
        }
    }

    // ---------- main screen UI ----------
    View buildMain() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(U.BG);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(U.dp(this, 18), U.dp(this, 14), U.dp(this, 18), U.dp(this, 24));

        if (paused(this)) {
            TextView off = U.txt(this, "Paused: no alarms or reminders. Tap to change.", 13f, U.WARN_TXT, true);
            off.setPadding(0, 0, 0, U.dp(this, 10));
            off.setOnClickListener(v -> openConf(3));
            content.addView(off);
        }

        // 1. Top Header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setLayoutParams(U.rowLp(this, 16));

        LinearLayout hdrLeft = new LinearLayout(this);
        hdrLeft.setOrientation(LinearLayout.VERTICAL);

        LinearLayout locRow = new LinearLayout(this);
        locRow.setOrientation(LinearLayout.HORIZONTAL);
        locRow.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(U.round(U.ACCENT, 0, U.dp(this, 4)));
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(U.dp(this, 8), U.dp(this, 8));
        dotLp.rightMargin = U.dp(this, 8);
        locRow.addView(dot, dotLp);
        hdrLoc = U.txt(this, "", 13f, U.ACCENT_TXT, true);
        hdrLoc.setSingleLine(true);
        hdrLoc.setEllipsize(android.text.TextUtils.TruncateAt.END);
        locRow.addView(hdrLoc);
        hdrDots = U.txt(this, "", 13f, U.TXT_MUTED, true);
        LinearLayout.LayoutParams dotsLp = new LinearLayout.LayoutParams(-2, -2);
        dotsLp.leftMargin = U.dp(this, 10);
        locRow.addView(hdrDots, dotsLp);
        hdrLeft.addView(locRow);

        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setOrientation(LinearLayout.HORIZONTAL);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);
        dateRow.setPadding(0, U.dp(this, 4), 0, 0);
        hdrDate = U.txt(this, "", 19f, U.TXT, true);
        hdrDate.setSingleLine(true);
        hdrDate.setEllipsize(android.text.TextUtils.TruncateAt.END);
        dateRow.addView(hdrDate);
        hdrJumuah = U.pill(this, "Jumu'ah", 0x26FBBF24, 0x66FBBF24, U.ink(0xFFFBBF24), 11f);
        LinearLayout.LayoutParams jumLp = new LinearLayout.LayoutParams(-2, -2);
        jumLp.leftMargin = U.dp(this, 8);
        hdrJumuah.setVisibility(View.GONE);
        dateRow.addView(hdrJumuah, jumLp);
        hdrLeft.addView(dateRow);

        hdr.addView(hdrLeft, new LinearLayout.LayoutParams(0, -2, 1));

        ImageView mode = hdrMode = new ImageView(this);
        final boolean follow = on(this, "sys", false);
        mode.setImageResource(follow ? R.drawable.ic_auto : U.light ? R.drawable.ic_moon : R.drawable.ic_sun);
        mode.setColorFilter(U.TXT);
        mode.setPadding(U.dp(this, 11), U.dp(this, 11), U.dp(this, 11), U.dp(this, 11));
        mode.setBackground(U.ripple(this, U.CARD, U.STROKE, 14));
        mode.setContentDescription(follow ? "Following system theme. Tap to pick manually, hold to stop following"
                : (U.light ? "Switch to dark mode" : "Switch to light mode") + ". Hold to follow system");
        mode.setOnClickListener(v -> {
            U.tap(v);
            sp(this).edit().putBoolean("lm", !U.light).putBoolean("sys", false).apply(); // a manual pick ends Follow system
            if (!on(this, "hm", false)) { sp(this).edit().putBoolean("hm", true).apply(); toast("Hold to follow system"); } // one-time hint
            U.reveal(this, v, () -> themeChanged(false));
        });
        mode.setOnLongClickListener(v -> { // the system's own long-press haptic gives the distinct feel
            sp(this).edit().putBoolean("sys", !follow).putBoolean("lm", U.light).apply(); // leaving Follow system keeps the look as shown
            U.reveal(this, v, () -> themeChanged(false));
            return true;
        });
        LinearLayout.LayoutParams modeLp = new LinearLayout.LayoutParams(U.dp(this, 44), U.dp(this, 44));
        modeLp.rightMargin = U.dp(this, 8);
        hdr.addView(mode, modeLp);

        ImageView gear = new ImageView(this);
        gear.setImageResource(R.drawable.ic_settings);
        gear.setColorFilter(U.TXT);
        gear.setPadding(U.dp(this, 11), U.dp(this, 11), U.dp(this, 11), U.dp(this, 11));
        gear.setBackground(U.ripple(this, U.CARD, U.STROKE, 14));
        gear.setContentDescription("Settings");
        gear.setOnClickListener(v -> { U.tap(v); openConf(0); });
        hdr.addView(gear, new LinearLayout.LayoutParams(U.dp(this, 44), U.dp(this, 44)));
        content.addView(hdr);

        // 2. Hero Card
        heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setPadding(U.dp(this, 20), U.dp(this, 18), U.dp(this, 20), U.dp(this, 18));
        heroCard.setLayoutParams(U.rowLp(this, 14));

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        heroBadge = U.pill(this, "NEXT PRAYER", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 10.5f);
        heroBadge.setLetterSpacing(0.06f);
        heroTop.addView(heroBadge);
        heroTop.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        heroMeta = U.txt(this, "", 12.5f, U.TXT_DIM, false);
        heroTop.addView(heroMeta);
        heroCard.addView(heroTop);

        heroName = U.txt(this, "", 28f, U.TXT, true);
        heroName.setPadding(0, U.dp(this, 10), 0, 0);
        heroCard.addView(heroName);

        LinearLayout cdRow = new LinearLayout(this);
        cdRow.setOrientation(LinearLayout.HORIZONTAL);
        cdRow.setGravity(Gravity.BOTTOM);
        cdRow.setPadding(0, U.dp(this, 2), 0, U.dp(this, 10));
        heroCountdown = U.txt(this, "00:00", 36f, U.TXT, true);
        heroCountdown.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        cdRow.addView(heroCountdown);
        heroSub = U.txt(this, "  until Azaan", 13f, U.TXT_DIM, false);
        heroSub.setPadding(0, 0, 0, U.dp(this, 5));
        cdRow.addView(heroSub);
        heroCard.addView(cdRow);

        heroIqamahPill = U.pill(this, "", U.ACCENT_SOFT, 0x5510B981, U.ACCENT_TXT, 12f);
        LinearLayout.LayoutParams iqPillLp = new LinearLayout.LayoutParams(-2, -2);
        iqPillLp.bottomMargin = U.dp(this, 12);
        heroCard.addView(heroIqamahPill, iqPillLp);

        FrameLayout progWrap = new FrameLayout(this);
        heroProgTrack = new View(this);
        heroProgTrack.setBackground(U.round(U.light ? 0x26000000 : 0x26FFFFFF, 0, U.dp(this, 3)));
        progWrap.addView(heroProgTrack, new FrameLayout.LayoutParams(-1, U.dp(this, 5)));
        heroProgFill = new View(this);
        heroProgFill.setBackground(U.round(U.ACCENT, 0, U.dp(this, 3)));
        progWrap.addView(heroProgFill, new FrameLayout.LayoutParams(0, U.dp(this, 5)));
        heroCard.addView(progWrap);
        content.addView(heroCard);

        // 3. Actionable Permission / Alert Banner
        alertCard = new LinearLayout(this);
        alertCard.setOrientation(LinearLayout.HORIZONTAL);
        alertCard.setGravity(Gravity.CENTER_VERTICAL);
        alertCard.setBackground(U.ripple(this, U.WARN_BG, U.WARN_STROKE, 16));
        alertCard.setPadding(U.dp(this, 16), U.dp(this, 12), U.dp(this, 14), U.dp(this, 12));
        alertCard.setLayoutParams(U.rowLp(this, 14));
        alertCard.setVisibility(View.GONE);
        alertCard.setOnClickListener(v -> { if (pendingAlertClick != null) pendingAlertClick.run(); });

        LinearLayout alertTxt = new LinearLayout(this);
        alertTxt.setOrientation(LinearLayout.VERTICAL);
        alertTitle = U.txt(this, "", 13.5f, U.WARN_TXT, true);
        alertBody = U.txt(this, "", 12f, U.TXT_DIM, false);
        alertBody.setPadding(0, U.dp(this, 2), 0, 0);
        alertTxt.addView(alertTitle);
        alertTxt.addView(alertBody);
        alertCard.addView(alertTxt, new LinearLayout.LayoutParams(0, -2, 1));

        alertAction = U.pill(this, "Fix", U.WARN_BG, U.WARN_STROKE, U.WARN_TXT, 11.5f);
        LinearLayout.LayoutParams aaLp = new LinearLayout.LayoutParams(-2, -2);
        aaLp.leftMargin = U.dp(this, 10);
        alertCard.addView(alertAction, aaLp);
        content.addView(alertCard);

        // 4. Today's Timetable Card
        schedCard = U.card(this);
        schedCard.setClipChildren(false);
        schedCard.setPadding(U.dp(this, 8), U.dp(this, 14), U.dp(this, 8), U.dp(this, 8));
        schedCard.setLayoutParams(U.rowLp(this, 14));

        LinearLayout schedHdr = new LinearLayout(this);
        schedHdr.setOrientation(LinearLayout.HORIZONTAL);
        // right inset = row padding (12), so AZAAN lines up with the times
        schedHdr.setPadding(U.dp(this, 10), 0, U.dp(this, 12), U.dp(this, 10));
        TextView shL = schedTitle = U.txt(this, "TODAY'S TIMETABLE", 11f, U.TXT_MUTED, true);
        shL.setLetterSpacing(0.08f);
        TextView shR = U.txt(this, "AZAAN", 11f, U.TXT_MUTED, true);
        shR.setLetterSpacing(0.08f);
        schedHdr.addView(shL, new LinearLayout.LayoutParams(0, -2, 1));
        schedHdr.addView(shR);
        schedCard.addView(schedHdr);

        for (int i = 0; i < 5; i++) {
            if (i > 0) schedCard.addView(U.divider(this));
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(U.dp(this, 10), U.dp(this, 11), U.dp(this, 12), U.dp(this, 11));

            View bar = new View(this);
            bar.setBackground(U.round(col(i), 0, U.dp(this, 3)));
            LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(U.dp(this, 6), U.dp(this, 30));
            bLp.rightMargin = U.dp(this, 10);
            r.addView(stateBar[i] = bar, bLp);

            LinearLayout nameWrap = new LinearLayout(this);
            nameWrap.setOrientation(LinearLayout.HORIZONTAL);
            nameWrap.setGravity(Gravity.CENTER_VERTICAL);
            TextView nm = U.txt(this, P.N[i], 16f, U.TXT, false);
            TextView tag = U.pill(this, "NEXT", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 10f);
            tag.setVisibility(View.GONE);
            LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(-2, -2);
            tagLp.leftMargin = U.dp(this, 8);
            nameWrap.addView(nm);
            nameWrap.addView(tag, tagLp);
            r.addView(nameWrap, new LinearLayout.LayoutParams(0, -2, 1));

            LinearLayout timesCol = new LinearLayout(this);
            timesCol.setOrientation(LinearLayout.VERTICAL);
            timesCol.setGravity(Gravity.END);
            TextView az = U.txt(this, "", 16f, U.TXT, true);
            az.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            TextView iq = U.txt(this, "", 11.5f, U.TXT_MUTED, false);
            iq.setPadding(0, U.dp(this, 2), 0, 0);
            az.setGravity(Gravity.END);
            iq.setGravity(Gravity.END);
            timesCol.addView(az);
            timesCol.addView(iq);
            az.setMinWidth((int) Math.ceil(az.getPaint().measureText("00:00 AM")));
            r.addView(muteBtn[i] = muteButton(i));
            r.addView(timesCol);

            final int k = i;
            LinearLayout blk = new LinearLayout(this);     // the row and its pill area, so the Next highlight and dimming cover both
            blk.setOrientation(LinearLayout.VERTICAL);
            blk.setClipChildren(false);
            blk.addView(r);
            blk.addView(pBox[i] = pillBox(i));
            blk.setOnClickListener(v -> tapRow(k));   // tap the row: all its pills
            blk.setOnLongClickListener(v -> holdRow(k));
            pRows[i] = blk;
            pBars[i] = bar;
            pNames[i] = nm;
            pTags[i] = tag;
            pAzaan[i] = az;
            pIqamah[i] = iq;
            schedCard.addView(blk);
        }

        // Last third of the night (optional): after Isha, before tomorrow's Fajr
        l3Divider = U.divider(this);
        l3Divider.setVisibility(View.GONE);
        schedCard.addView(l3Divider);
        l3Row = new LinearLayout(this);
        l3Row.setOrientation(LinearLayout.HORIZONTAL);
        l3Row.setGravity(Gravity.CENTER_VERTICAL);
        l3Row.setPadding(U.dp(this, 10), U.dp(this, 11), U.dp(this, 12), U.dp(this, 11));
        l3Row.setVisibility(View.GONE);

        View l3Bar = new View(this);
        l3Bar.setBackground(U.round(col(5), 0, U.dp(this, 3)));
        LinearLayout.LayoutParams l3bLp = new LinearLayout.LayoutParams(U.dp(this, 6), U.dp(this, 30));
        l3bLp.rightMargin = U.dp(this, 10);
        l3Row.addView(stateBar[5] = l3Bar, l3bLp);
        l3Row.addView(U.txt(this, "Last 1/3 of Night", 16f, U.TXT, false), new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout l3Col = new LinearLayout(this);
        l3Col.setOrientation(LinearLayout.VERTICAL);
        l3Col.setGravity(Gravity.END);
        l3Time = U.txt(this, "", 16f, col(5), true);
        l3Time.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        l3Left = U.txt(this, "", 11.5f, U.TXT_MUTED, false);
        l3Left.setPadding(0, U.dp(this, 2), 0, 0);
        l3Time.setGravity(Gravity.END);
        l3Left.setGravity(Gravity.END);
        l3Col.addView(l3Time);
        l3Col.addView(l3Left);
        l3Time.setMinWidth((int) Math.ceil(l3Time.getPaint().measureText("00:00 AM")));
        l3Row.addView(muteBtn[5] = muteButton(5));
        l3Row.addView(l3Col);

        l3Row.setOnClickListener(v -> tapRow(5));
        l3Row.setOnLongClickListener(v -> holdRow(5));
        schedCard.addView(l3Row);
        schedCard.addView(pBox[5] = pillBox(5));

        tomorrowDivider = U.divider(this);
        tomorrowDivider.setVisibility(View.GONE);
        schedCard.addView(tomorrowDivider);
        tomorrowRow = new LinearLayout(this);
        tomorrowRow.setOrientation(LinearLayout.HORIZONTAL);
        tomorrowRow.setGravity(Gravity.CENTER_VERTICAL);
        tomorrowRow.setPadding(U.dp(this, 14), U.dp(this, 11), U.dp(this, 12), U.dp(this, 10));
        tomorrowRow.setVisibility(View.GONE);
        TextView tmLbl = U.txt(this, "Tomorrow's Fajr", 13.5f, U.ACCENT_TXT, true);
        tomorrowTime = U.txt(this, "", 14f, U.TXT, true);
        tomorrowTime.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tomorrowRow.addView(tmLbl, new LinearLayout.LayoutParams(0, -2, 1));
        tomorrowRow.addView(tomorrowTime);
        schedCard.addView(tomorrowRow);
        content.addView(schedCard);

        exFill = new U.Grow(this);
        exFill.addView(new View(this), new FrameLayout.LayoutParams(-1, 1));
        exFill.setVisibility(View.GONE);
        content.addView(exFill);
        expP = 0f;                                  // a rebuilt Home starts collapsed

        ScrollView sv = new U.FitScroll(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        ((U.FitScroll) sv).fit.addView(content);
        ((U.FitScroll) sv).fit.stretch = this::stretchHome;
        mainSv = sv;
        root.addView(sv, new LinearLayout.LayoutParams(-1, -1));

        applyInsets(root);
        return root;
    }

    /** Fills a tall screen: most of the spare height goes to the timetable rows, the rest to the hero card. */
    void stretchHome(int spare) {
        int n = l3Row.getVisibility() == View.VISIBLE ? 6 : 5;
        int row = spare * 3 / 4 / (n * 2);                      // above and below each row
        for (int k = 0; k < 6; k++) {
            View r = k < 5 ? pRows[k].getChildAt(0) : l3Row;
            int v = U.dp(this, 11) + (k < n ? row : 0);
            r.setPadding(r.getPaddingLeft(), v, r.getPaddingRight(), v);
        }
        int hero = U.dp(this, 18) + (spare - row * n * 2) / 2;
        heroCard.setPadding(heroCard.getPaddingLeft(), hero, heroCard.getPaddingRight(), hero);
    }

    // ---------- Terminal app style: the plain monospace list, "config" top left ----------
    TextView termT, termSt;

    View buildTerm() {
        termT = new TextView(this);
        termT.setTextColor(U.TXT);
        termT.setTextSize(22);
        termT.setTypeface(Typeface.MONOSPACE);
        termSt = new TextView(this);
        termSt.setTextColor(U.TXT_MUTED);
        termSt.setTextSize(12);
        termSt.setPadding(0, 48, 0, 0);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.addView(termT);
        c.addView(termSt);
        TextView cf = new TextView(this);
        cf.setText("config");
        cf.setTextColor(U.TXT_MUTED);
        cf.setTextSize(16);
        cf.setPadding(48, 120, 96, 48);
        cf.setOnClickListener(v -> openConf(0));
        FrameLayout m = new FrameLayout(this);
        m.setBackgroundColor(U.BG);
        m.addView(c, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        m.addView(cf, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START));
        return m;
    }

    String termLine(boolean next, String name, String hm, long target, long now) {
        String l = String.format(Locale.ROOT, "%s%-8s%8s", next ? "> " : "  ", name, fmt(this, hm));
        return l + "\n" + (next ? String.format(Locale.ROOT, "%" + l.length() + "s", "(" + P.left(target - now) + ")") + "\n" : "");
    }

    void drawTerm() {
        List<String> l = lines(this);
        long now = System.currentTimeMillis();
        LocalDate d = Instant.ofEpochMilli(now).atZone(P.Z).toLocalDate();
        String[] r = P.row(l, d);
        StringBuilder b = new StringBuilder();
        if (r != null) {
            int nx = 5;
            for (int i = 4; i >= 0; i--) if (P.at(d, r[i + 1]) > now) nx = i;
            LocalDate td = d;
            String[] tr = r, n = P.row(l, d.plusDays(1));
            if (nx == 5 && n != null) { td = d.plusDays(1); tr = n; nx = 0; }   // after Isha: tomorrow's table, Fajr next
            for (int i = 0; i < 5; i++) b.append(termLine(i == nx, P.name(i, td), tr[i + 1], P.at(td, tr[i + 1]), now));
            long q = P.lastThird(l, now);
            if (q != 0 && on(this, "l3", false)) b.append('\n').append(termLine(false, "Last 1/3", P.hm(q), q, now));
        } else b.append(fresh(this) ? "no times for today" : "no data for " + ym());
        termT.setText(b.toString().replaceAll("\\s+$", ""));
        SharedPreferences p = sp(this);
        String e = p.getString("e", ""), w = p.getString("w", ""), te = p.getString("te", "");
        String all = ((e.isEmpty() ? "" : "fetch: " + e + "\n") + (w.isEmpty() ? "" : w + "\n") + te).trim();
        termSt.setText(all);
        termSt.setVisibility(all.isEmpty() ? View.GONE : View.VISIBLE);
    }

    void draw() {
        loc(this);
        if (U.term) { drawTerm(); return; }
        hdrDots.setText(viewIdx() == 0 ? "● ○" : "○ ●");
        hdrDate.setSingleLine(true); // preview may have wrapped it
        if (viewIdx() != actIdx()) { drawOther(); return; }
        for (int k = 0; k < 6; k++) paintRow(k);
        hdrMode.setVisibility(View.VISIBLE);
        boolean isAdi = adi(this);
        List<String> l = lines(this);
        long now = System.currentTimeMillis();
        LocalDate d = Instant.ofEpochMilli(now).atZone(P.Z).toLocalDate();
        String[] r = P.row(l, d);

        hdrLoc.setText(isAdi ? "Adirampattinam  •  IST" : "Dubai  •  GST");
        hdrDate.setText(d.format(DATE_FMT));
        hdrJumuah.setVisibility(d.getDayOfWeek() == DayOfWeek.FRIDAY ? View.VISIBLE : View.GONE);

        P.Phase ph = P.phase(l, now, iqAll(this));
        if (r == null || ph == null) {
            heroCard.setBackground(U.heroBg(this, U.ACCENT));
            heroBadge.setText(fresh(this) ? "NO TIMES FOR TODAY" : "LOADING TIMES");
            heroBadge.setTextColor(U.ACCENT_TXT);
            heroBadge.setBackground(U.round(U.ACCENT_SOFT, 0, U.dp(this, 99)));
            heroName.setText(isAdi ? "Adirampattinam" : "Dubai");
            heroMeta.setText(ym().toString());
            heroCountdown.setText("--:--");
            heroSub.setText(fresh(this) ? "  no timetable entry" : "  fetching monthly times");
            heroIqamahPill.setVisibility(View.GONE);
            for (int i = 0; i < 5; i++) {
                pRows[i].setBackground(null);
                pRows[i].setAlpha(0.6f);
                pNames[i].setText(P.name(i, d));
                pTags[i].setVisibility(View.GONE);
                pAzaan[i].setText("--:--");
                pIqamah[i].setText("");
            }
            tomorrowDivider.setVisibility(View.GONE);
            tomorrowRow.setVisibility(View.GONE);
            l3Show(false);
        } else {
            int nx = ph.nextIdx;
            boolean afterIshaToday = (P.at(d, r[5]) <= now);
            String[] tom = P.row(l, d.plusDays(1));
            // once Isha and its iqamah are over the table moves on to tomorrow, with Fajr as the next prayer
            boolean roll = afterIshaToday && !ph.iqamah && tom != null;
            LocalDate td = roll ? d.plusDays(1) : d;
            String[] tr = roll ? tom : r;
            schedTitle.setText(roll ? "TOMORROW'S TIMETABLE" : "TODAY'S TIMETABLE");

            int accent = col(ph.idx);
            heroCard.setBackground(U.heroBg(this, accent));
            heroBadge.setText(ph.iqamah ? "NEXT IQAMAH" : (afterIshaToday && nx >= 0) ? "TOMORROW • FAJR" : "NEXT PRAYER");
            heroBadge.setTextColor(accent);
            heroBadge.setBackground(U.round(U.blend(U.CARD, accent, 0.22f), 0, U.dp(this, 99)));

            String azTxt = fmt(this, P.hm(ph.azaan)), iqTxt = fmt(this, P.hm(ph.iqamahAt));
            heroName.setText(P.nameAt(ph.idx, ph.azaan) + (ph.iqamah ? " Iqamah" : ""));
            heroMeta.setText(ph.iqamah ? "Azaan was " + azTxt : "Azaan " + azTxt);
            if (!ph.iqamah && nx < 0) {
                heroCountdown.setText("Done");
                heroSub.setText("  for today");
                heroIqamahPill.setVisibility(View.GONE);
            } else {
                heroCountdown.setText(P.leftClock(ph.target() - now + 999));
                heroSub.setText(ph.iqamah ? "  until Iqamah" : "  until Azaan");
                heroIqamahPill.setVisibility(View.VISIBLE);
                if (ph.iqamah && nx >= 0) {
                    heroIqamahPill.setText("Next Azaan  •  " + P.nameAt(ph.nextIdx, ph.nextAzaan) + " "
                            + fmt(this, P.hm(ph.nextAzaan)) + "  •  in " + P.left(ph.nextAzaan - now));
                } else if (ph.iqamah) {
                    heroIqamahPill.setText("Iqamah at " + iqTxt);
                } else {
                    heroIqamahPill.setText("Iqamah at " + iqTxt);
                }
            }

            heroProgFill.setBackground(U.round(accent, 0, U.dp(this, 3)));
            int trackW = heroProgTrack.getWidth();
            if (trackW > 0 && ph.target() > ph.from) {
                float frac = Math.max(0.02f, Math.min(1f, (float) (now - ph.from) / (float) (ph.target() - ph.from)));
                ViewGroup.LayoutParams lp = heroProgFill.getLayoutParams();
                lp.width = Math.round(trackW * frac);
                heroProgFill.setLayoutParams(lp);
            } else if (trackW == 0) {
                heroProgTrack.post(this::draw);
            }

            for (int i = 0; i < 5; i++) {
                long pMs = P.at(td, tr[i + 1]);
                rowAt[i] = pMs;
                boolean isNext = (!afterIshaToday || roll) && (i == (roll ? 0 : nx));
                boolean isNowWin = (now >= pMs && now < pMs + iq(this, i) * 60000L);
                boolean passed = pMs <= now && !isNowWin;

                boolean focus = (ph.iqamah ? isNowWin : isNext) || (hl == i && now < hlUntil);   // hl: shown by a long press on its bell
                pRows[i].setBackground(focus ? U.round(U.CARD_HI, U.blend(U.STROKE, col(i), 0.35f), U.dp(this, 14)) : null);
                pRows[i].setAlpha(passed ? 0.48f : 1f);

                pNames[i].setText(P.name(i, td));
                pNames[i].setTextColor(U.TXT);
                pNames[i].setTypeface(U.font(isNext || isNowWin));

                if (isNowWin) {
                    pTags[i].setVisibility(View.VISIBLE);
                    pTags[i].setText("IQAMAH");
                    pTags[i].setTextColor(U.ACCENT_TXT);
                    pTags[i].setBackground(U.round(U.ACCENT_SOFT, 0, U.dp(this, 99)));
                } else if (isNext) {
                    pTags[i].setVisibility(View.VISIBLE);
                    pTags[i].setText("NEXT");
                    pTags[i].setTextColor(col(i));
                    pTags[i].setBackground(U.round(U.blend(U.CARD, col(i), 0.20f), 0, U.dp(this, 99)));
                } else {
                    pTags[i].setVisibility(View.GONE);
                }

                pAzaan[i].setText(fmt(this, tr[i + 1]));
                pAzaan[i].setTextColor(isNext ? col(i) : U.TXT);
                boolean rowIq = on(this, "tiq", false); // off by default: the big card already shows iqamah
                pIqamah[i].setText(rowIq ? "Iqamah " + fmt(this, P.addMinutesHm(tr[i + 1], iq(this, i))) : "");
                pIqamah[i].setVisibility(rowIq ? View.VISIBLE : View.GONE);
            }

            boolean showTom = afterIshaToday && tom != null && !roll;
            tomorrowDivider.setVisibility(showTom ? View.VISIBLE : View.GONE);
            tomorrowRow.setVisibility(showTom ? View.VISIBLE : View.GONE);
            if (showTom) {
                tomorrowTime.setText(fmt(this, tom[1])
                        + (on(this, "tiq", false) ? "  (" + fmt(this, P.addMinutesHm(tom[1], iq(this, 0))) + ")" : ""));
            }

            boolean showL3 = on(this, "l3", false);
            long q = showL3 ? P.lastThird(l, now) : 0;
            l3Show(showL3 && q != 0);
            if (showL3 && q != 0) {
                boolean soon = P.nightNow(l, now);   // highlight and count down only once the other prayers are done
                rowAt[5] = q;
                l3Time.setText(fmt(this, P.hm(q)));
                l3Time.setTextColor(soon ? col(5) : U.TXT);
                l3Left.setVisibility(soon ? View.VISIBLE : View.GONE);
                if (soon) l3Left.setText(q > now ? "Starts in " + P.left(q - now) : "Tahajjud window active");
            }
        }

        updateAlertBanner();
    }

    // ---------- swipe preview of the other location (look only) ----------
    int actIdx() { return adi(this) ? 1 : 0; }

    int viewIdx() {
        if (viewIdx < 0 || viewIdx > 1) viewIdx = actIdx();
        return viewIdx;
    }

    /**
     * Draws the other location into a bitmap and parks it beside this screen (on the side it will come from), so a
     * drag shows both. The views are put back as they were in the same step, so nothing flickers and no pref,
     * alarm or widget is touched.
     */
    void peek() {
        int from = viewIdx(), to = from == 0 ? 1 : 0, sy = mainSv.getScrollY();
        int w = mainSv.getWidth(), h = mainSv.getHeight();
        pvDir = to > from ? 1 : -1;
        pvW = w;
        viewIdx = to;
        draw();
        mainSv.scrollTo(0, 0);
        mainSv.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        mainSv.layout(mainSv.getLeft(), mainSv.getTop(), mainSv.getRight(), mainSv.getBottom());
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        mainSv.draw(new Canvas(b));
        viewIdx = from;
        draw();
        mainSv.scrollTo(0, sy);
        pvSnap = new BitmapDrawable(getResources(), b);
        ((ViewGroup) mainSv.getParent()).getOverlay().add(pvSnap);
        place(0f);
    }

    /** The screen being dragged: Home's scroll view, or the Menu while it shows. */
    View cur() { return inMenu ? menuV : mainSv; }

    /** Moves this screen by t and keeps the parked screen one width beside it. */
    void place(float t) {
        cur().setTranslationX(t);
        moveSnap();
    }

    void moveSnap() {
        if (pvSnap == null) return;
        View v = cur();
        int w = pvW, l = v.getLeft() + Math.round(v.getTranslationX()) + pvDir * w;
        int t = pvMenu ? 0 : v.getTop(), h = pvMenu ? ((View) v.getParent()).getHeight() : v.getHeight();   // Menu and Home snaps cover the whole window
        pvSnap.setBounds(l, t, l + w, t + h);
        ((ViewGroup) v.getParent()).invalidate();
    }

    /** The pill area under a prayer row: its reminders and the add button. */
    U.Grow pillBox(int k) {
        U.Grow g = new U.Grow(this);
        U.Flow fl = new U.Flow(this);
        fillPills(fl, k);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
        lp.leftMargin = U.dp(this, 26);                              // under the prayer name
        lp.rightMargin = U.dp(this, 12);
        lp.bottomMargin = U.dp(this, 10);
        g.addView(fl, lp);
        g.setVisibility(View.GONE);
        g.setP(0f);
        return g;
    }

    /** Redraws every area: whether "Copy from" shows depends on the other prayers. */
    void fillAllPills() {
        for (int k = 0; k < 6; k++) fillPills(flowOf(k), k);
    }

    U.Flow flowOf(int k) { return (U.Flow) pBox[k].getChildAt(0); }

    /** The prayer whose pills are all showing (the others show glyphs), or -1. */
    int openK = -1;
    int homeK = -1;                         // the Home row showing its count pills, or -1
    int pendingK = -1;                      // the prayer to open fully once the table has expanded
    ValueAnimator homeAnim;
    boolean outsideDown;                    // this touch began outside the open prayer
    float downX, downY;
    static final int[] GLYPH = {R.drawable.ic_bell, R.drawable.ic_alarm, R.drawable.ic_overlay, R.drawable.ic_timer};

    /** Opens prayer k's pills (-1 closes them), closing the one that was open. */
    void setOpen(int k) {
        int old = openK;
        openK = k;
        if (old >= 0 && old != k) fillPills(flowOf(old), old);
        if (k >= 0) {
            U.Flow fl = flowOf(k);
            int[][] r = old != k && expP == 1f && k != homeK ? glyphRects(fl, k) : null;   // where the glyphs are now, to unfold from
            fillPills(fl, k);
            if (r != null) unfold(fl, k, r);
        }
    }

    ValueAnimator unfoldAnim;
    int fillGen;                            // bumped by every fillPills, so an unfold waiting for its layout can tell it is stale

    /** Left, top, width and height of each type's glyph in prayer k's closed pill area (null if they are not laid out). */
    int[][] glyphRects(U.Flow fl, int k) {
        boolean[] has = new boolean[4];
        for (Q q : Q.get(this, k)) has[q.type] = true;
        int[][] r = new int[4][];
        int c = 0;
        for (int t = 0; t < 4; t++) {
            if (!has[t]) continue;
            if (c >= fl.getChildCount()) return null;
            View v = fl.getChildAt(c++);
            if (v.getWidth() == 0) return null;
            r[t] = new int[]{v.getLeft(), v.getTop(), v.getWidth(), v.getHeight()};
        }
        return c == 0 ? null : r;
    }

    /**
     * Opening a prayer in the table: each type's glyph is copied once per reminder of that type, and the copies spread out and grow into the full size pills (the glyph itself
     * fades as its pill fades in). The other buttons fade in. Runs once the new layout is known, just before it is first drawn.
     */
    void unfold(U.Flow fl, int k, int[][] r) {
        final List<Q> all = Q.get(this, k);
        final int gen = fillGen;
        fl.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                fl.getViewTreeObserver().removeOnPreDrawListener(this);
                final int n = all.size();
                if (gen != fillGen || n == 0 || fl.getChildCount() < n) return true;
                final android.widget.FrameLayout box = pBox[k];
                final View[] pv = new View[n], gh = new View[n];
                final float[] fin = new float[n], gfin = new float[n];
                final int[] j = new int[n], tp = new int[n], cnt = new int[4], off = new int[4];
                for (int i = 0; i < n; i++) {
                    tp[i] = all.get(i).type;
                    j[i] = cnt[tp[i]]++;
                    if (all.get(i).off) off[tp[i]]++;
                }
                for (int pass = 1; pass >= 0; pass--) {         // the copies first, the glyph with the count on top of them
                    for (int i = 0; i < n; i++) {
                        if ((j[i] > 0 ? 1 : 0) != pass) continue;
                        int t = tp[i];
                        pv[i] = fl.getChildAt(i);
                        if (pv[i].getWidth() == 0 || pv[i].getHeight() == 0) return true;
                        fin[i] = pv[i].getAlpha();
                        pv[i].setPivotX(0);
                        pv[i].setPivotY(0);
                        gh[i] = pass == 0 ? glyph(k, t, cnt[t], off[t] == cnt[t]) : glyph(k, t, 1, all.get(i).off);
                        gfin[i] = gh[i].getAlpha();
                        box.addView(gh[i], new android.widget.FrameLayout.LayoutParams(r[t][2], r[t][3]));
                    }
                }
                final Runnable clean = () -> {
                    for (int i = 0; i < n; i++) {
                        pv[i].setTranslationX(0);
                        pv[i].setTranslationY(0);
                        pv[i].setScaleX(1);
                        pv[i].setScaleY(1);
                        pv[i].setAlpha(fin[i]);
                        box.removeView(gh[i]);
                    }
                    for (int c = n; c < fl.getChildCount(); c++) fl.getChildAt(c).setAlpha(1f);
                };
                final ValueAnimator an = ValueAnimator.ofFloat(0f, 1f);
                an.setDuration(300);
                an.setInterpolator(new DecelerateInterpolator());
                an.addUpdateListener(a -> {
                    float f = (float) a.getAnimatedValue();
                    for (int i = 0; i < n; i++) {
                        int[] g = r[tp[i]];
                        float s = Math.max(0f, Math.min(1f, f * 1.4f - 0.1f * Math.min(j[i], 6)));
                        View v = pv[i];
                        float sx = g[2] / (float) v.getWidth(), sy = g[3] / (float) v.getHeight();
                        v.setTranslationX((g[0] - v.getLeft()) * (1 - s));
                        v.setTranslationY((g[1] - v.getTop()) * (1 - s));
                        v.setScaleX(sx + (1 - sx) * s);
                        v.setScaleY(sy + (1 - sy) * s);
                        v.setAlpha(fin[i] * Math.max(0f, Math.min(1f, (s - 0.4f) / 0.6f)));
                        gh[i].setTranslationX(fl.getLeft() + g[0] + (v.getLeft() - g[0]) * s);
                        gh[i].setTranslationY(fl.getTop() + g[1] + (v.getTop() - g[1]) * s);
                        gh[i].setAlpha(gfin[i] * Math.max(0f, 1f - s * 2.2f));
                    }
                    for (int c = n; c < fl.getChildCount(); c++) fl.getChildAt(c).setAlpha(Math.max(0f, Math.min(1f, (f - 0.5f) * 2f)));
                });
                an.addListener(new AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(Animator a) {
                        if (unfoldAnim == an) unfoldAnim = null;
                        clean.run();
                    }
                });
                unfoldAnim = an;
                an.start();
                an.setCurrentFraction(0f);
                return true;
            }
        });
    }

    /** True if the touch is on the open prayer's row or its pills. */
    boolean hitOpen(MotionEvent e, int k) {
        for (View v : k == 5 ? new View[]{l3Row, pBox[5]} : new View[]{pRows[k]}) {
            int[] xy = new int[2];
            v.getLocationOnScreen(xy);
            if (e.getRawX() >= xy[0] && e.getRawX() < xy[0] + v.getWidth() && e.getRawY() >= xy[1] && e.getRawY() < xy[1] + v.getHeight()) return true;
        }
        return false;
    }

    /**
     * (Re)draws prayer k's reminders, then the add button. Closed: a glyph (with a count) for each type; tap a glyph or the row to open them all. Tap a pill to edit it, hold it to
     * switch just that one off or on. Dimmed while the pill is off.
     */
    void fillPills(U.Flow fl, int k) {
        fillGen++;
        if (unfoldAnim != null) unfoldAnim.end();
        fl.removeAllViews();
        paintRow(k);
        boolean open = openK == k;
        List<Q> all = Q.get(this, k);
        int[] n = new int[4], offN = new int[4];
        for (int i = 0; i < all.size(); i++) {
            n[all.get(i).type]++;
            if (all.get(i).off) offN[all.get(i).type]++;
        }
        if (k == homeK) {                   // on Home: no controls, any pill leads to the table
            for (int t = 0; t < 4; t++) {
                if (n[t] == 0) continue;
                TextView g = glyph(k, t, n[t], offN[t] == n[t]);
                g.setOnClickListener(v -> { U.tap(v); toTable(k); });
                fl.addView(g);
            }
            if (all.isEmpty()) {
                TextView a = U.pill(this, "+ Add", col(k), col(k), U.CARD, 12.5f);
                a.setOnClickListener(v -> { U.tap(v); toTable(k); });
                fl.addView(a);
            }
            return;
        }
        for (int i = 0; i < all.size(); i++) {
            if (!open) break;
            final int at = i;
            Q q = all.get(i);
            TextView t = U.pill(this, q.label(k), U.CARD, col(k), U.TXT, 12.5f);
            t.setAlpha(q.off ? 0.45f : 1f);
            t.setOnClickListener(v -> { U.tap(v); remDlg(k, at); });
            t.setOnLongClickListener(v -> {
                U.tap(v);
                List<Q> l = Q.get(this, k);
                if (at < l.size()) {
                    l.set(at, l.get(at).off(!l.get(at).off));
                    Q.put(this, k, l);
                    fillPills(fl, k);
                    after(this);
                }
                return true;
            });
            fl.addView(t);
        }
        if (!open) {
            for (int t = 0; t < 4; t++) {
                if (n[t] == 0) continue;
                TextView g = glyph(k, t, n[t], offN[t] == n[t]);
                g.setOnClickListener(v -> { U.tap(v); setOpen(k); });
                fl.addView(g);
            }
        }
        TextView add = U.pill(this, "+", col(k), col(k), U.CARD, 14f);       // filled, to stand apart from the glyphs
        add.setOnClickListener(v -> { U.tap(v); remDlg(k, -1); });
        if (all.isEmpty()) addCopy(fl, k);
        else fl.addView(trash(k));
        fl.addView(add);                                    // always last
    }

    /** Clears all of prayer k's reminders, after asking. */
    TextView trash(int k) {
        TextView t = U.pill(this, "", col(k), col(k), U.CARD, 12.5f);
        android.graphics.drawable.Drawable d = getDrawable(R.drawable.ic_trash).mutate();
        d.setTint(U.CARD);
        d.setBounds(0, 0, U.dp(this, 16), U.dp(this, 16));
        t.setCompoundDrawablesRelative(d, null, null, null);
        t.setContentDescription("Clear all reminders");
        t.setOnClickListener(v -> { U.tap(v); clearDlg(k); });
        return t;
    }

    void clearDlg(int k) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(U.dp(this, 20), U.dp(this, 20), U.dp(this, 20), U.dp(this, 8));
        b.setBackground(U.round(U.CARD, U.STROKE, U.dp(this, 24)));
        TextView ttl = U.txt(this, "Clear reminders", 17f, U.TXT, true);
        ttl.setGravity(Gravity.CENTER);
        b.addView(ttl);
        TextView msg = U.txt(this, "Are you sure you want to clear all reminders for " + (k == 5 ? "Last 1/3 of night" : P.N[k]) + "?", 13f, U.TXT_MUTED, false);
        msg.setGravity(Gravity.CENTER);
        b.addView(msg, U.rowLp(this, 8));
        android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout btns = new LinearLayout(this);
        btns.setGravity(Gravity.END);
        TextView no = U.txt(this, "Cancel", 14f, U.TXT_MUTED, true), yes = U.txt(this, "Clear", 14f, U.ACCENT_TXT, true);
        for (TextView t : new TextView[]{no, yes}) {
            t.setPadding(U.dp(this, 16), U.dp(this, 12), U.dp(this, 16), U.dp(this, 12));
            t.setBackground(U.ripple(this, 0, 0, 10));
            btns.addView(t);
        }
        no.setOnClickListener(v -> { U.tap(v); dlg.dismiss(); });
        yes.setOnClickListener(v -> {
            U.tap(v);
            Q.put(this, k, new java.util.ArrayList<>());
            fillAllPills();
            after(this);
            dlg.dismiss();
        });
        b.addView(btns, new LinearLayout.LayoutParams(-1, -2));
        dlg.setContentView(b);
        dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        dlg.getWindow().setLayout(U.dp(this, 300), -2);
        dlg.getWindow().setGravity(Gravity.CENTER);
        dlg.show();
    }

    /** The prayer choosing what to copy, or -1. Any other action ends the choice. */
    int copyK = -1;

    /** For a prayer without reminders: "Copy from", which turns into one pill per prayer that has some. */
    void addCopy(U.Flow fl, int k) {
        List<Integer> from = new java.util.ArrayList<>();
        for (int j = 0; j < 6; j++) if (j != k && !Q.get(this, j).isEmpty()) from.add(j);
        if (from.isEmpty()) return;
        if (copyK != k) {
            TextView c = U.pill(this, "Copy from\u2026", col(k), col(k), U.CARD, 12.5f);
            c.setOnClickListener(v -> { U.tap(v); copyK = k; fillPills(fl, k); });
            fl.addView(c);
            return;
        }
        for (int j : from) {
            TextView c = U.pill(this, j == 5 ? "Last 1/3" : P.N[j], U.CARD, col(j), col(j), 12.5f);
            c.setContentDescription("Copy reminders from " + (j == 5 ? "Last 1/3 of night" : P.N[j]));
            c.setOnClickListener(v -> {
                U.tap(v);
                List<Q> l = Q.get(this, k);
                l.addAll(Q.get(this, j));                   // only adds; offered only while k has none
                Q.put(this, k, l);
                copyK = -1;
                fillAllPills();
                after(this);
            });
            fl.addView(c);
        }
    }

    void endCopy() {
        int k = copyK;
        copyK = -1;
        if (k >= 0 && mainSv != null) fillPills(flowOf(k), k);
    }

    /** One reminder type as a small pill: its icon, and the count when there is more than one. */
    TextView glyph(int k, int t, int count, boolean dim) {
        TextView g = U.pill(this, count > 1 ? String.valueOf(count) : "", U.CARD, col(k), U.TXT, 12.5f);
        android.graphics.drawable.Drawable d = getDrawable(GLYPH[t]).mutate();
        d.setTint(U.TXT);
        d.setBounds(0, 0, U.dp(this, 16), U.dp(this, 16));     // ic_bell is 24dp, the others 16dp
        g.setCompoundDrawablesRelative(d, null, null, null);
        g.setPadding(U.dp(this, 6), g.getPaddingTop(), U.dp(this, 6), g.getPaddingBottom());  // same on the row and below it
        g.setCompoundDrawablePadding(count > 1 ? U.dp(this, 4) : 0);
        g.setContentDescription(Q.TYPE[t] + (count > 1 ? " x" + count : ""));
        g.setAlpha(dim ? 0.45f : 1f);
        return g;
    }

    /** Prayer k's colour bar: filled if any of its reminders is on, else only an outline. */
    void paintRow(int k) {
        boolean on = false;
        for (Q q : Q.get(this, k)) on |= !q.off;
        boolean muted = on && Q.muted(this, k);
        bar(k, on && !muted);
        muteBtn[k].setVisibility(muted ? View.VISIBLE : View.GONE);
    }

    void bar(int k, boolean filled) {
        stateBar[k].setBackground(U.round(filled ? col(k) : 0, filled ? 0 : col(k), U.dp(this, 3)));
    }

    /** A crossed-out speaker, drawn here (no image asset); tapping it unmutes. Not a glyph of any reminder type. */
    View muteButton(int k) {
        final android.graphics.Paint pt = new android.graphics.Paint(1);
        View v = new View(this) {
            @Override protected void onDraw(android.graphics.Canvas c) {
                float u = U.dp(M.this, 16) / 16f;
                c.translate((getWidth() - 16 * u) / 2, (getHeight() - 16 * u) / 2);
                c.scale(u, u);
                pt.setColor(U.TXT);
                pt.setStyle(android.graphics.Paint.Style.FILL);
                android.graphics.Path s = new android.graphics.Path();
                s.moveTo(1, 5.5f); s.lineTo(4, 5.5f); s.lineTo(8, 2); s.lineTo(8, 14); s.lineTo(4, 10.5f); s.lineTo(1, 10.5f);
                s.close();
                c.drawPath(s, pt);
                pt.setStyle(android.graphics.Paint.Style.STROKE);
                pt.setStrokeWidth(1.5f);
                c.drawLine(10, 5.5f, 15, 10.5f, pt);
                c.drawLine(15, 5.5f, 10, 10.5f, pt);
            }
        };
        v.setLayoutParams(new LinearLayout.LayoutParams(U.dp(this, 40), U.dp(this, 30)));
        v.setContentDescription("Unmute");
        v.setVisibility(View.GONE);
        v.setOnClickListener(x -> { U.tap(x); toggleMute(k); });
        return v;
    }

    /** Long press on a Home row: mute or unmute it once; with nothing on to mute, open its reminders instead. */
    boolean holdRow(int k) {
        if (expP != 0f || viewIdx() != actIdx() || rowAt[k] == 0) return false;
        boolean any = false, on = false;
        for (Q q : Q.get(this, k)) { any = true; on |= !q.off; }
        if (on) toggleMute(k);
        else {
            expBegin();
            setOpen(k);
            settleExp(true);
            toast((any ? "All reminders for " + rowName(k) + " are off" : "No reminders for " + rowName(k) + " yet"));
        }
        return true;
    }

    /** Tap on a row: in the table it opens or closes the prayer; on Home it expands the table with that prayer open. */
    void tapRow(int k) {
        if (expP == 1f) setOpen(openK == k ? -1 : k);
        else if (expP == 0f && !swiping && viewIdx() == actIdx()) {
            if (homeK == k) homeShut(true);
            else homeOpen(k);
        }
    }

    /** Grows prayer k's count pills under its Home row, for looking only; one row at a time. */
    void homeOpen(int k) {
        homeShut(false);
        homeK = k;
        fillPills(flowOf(k), k);
        U.Grow g = pBox[k];
        g.extra = 0;
        g.setP(0f);
        g.setVisibility(View.VISIBLE);
        U.Fit fit = ((U.FitScroll) mainSv).fit;
        fit.free = true;                    // Home scrolls rather than shrinking to make room
        fit.requestLayout();
        homeSlide(g, 0f, 1f, () -> g.requestRectangleOnScreen(new android.graphics.Rect(0, 0, g.getWidth(), g.getHeight())));
    }

    void homeShut(boolean animate) {
        if (homeAnim != null) homeAnim.end();
        if (homeK < 0 || expP != 0f) return;
        final int k = homeK;
        U.Grow g = pBox[k];
        Runnable done = () -> {
            homeK = -1;
            g.setVisibility(View.GONE);
            fillPills(flowOf(k), k);
            U.Fit fit = ((U.FitScroll) mainSv).fit;
            fit.free = false;
            fit.requestLayout();
        };
        if (animate) homeSlide(g, 1f, 0f, done);
        else done.run();
    }

    void homeSlide(U.Grow g, float from, float to, Runnable then) {
        homeAnim = ValueAnimator.ofFloat(from, to);
        homeAnim.setDuration(150);
        homeAnim.setInterpolator(new DecelerateInterpolator());
        homeAnim.addUpdateListener(a -> g.setP((float) a.getAnimatedValue()));
        homeAnim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                homeAnim = null;
                then.run();
            }
        });
        homeAnim.start();
    }

    /** From a Home pill: expands the table, then opens that prayer in full. */
    void toTable(int k) {
        if (expP != 0f || swiping) return;
        expBegin();
        pendingK = k;
        finishExp(0f, true);
    }

    String rowName(int k) { return k == 5 ? "Last third" : pNames[k].getText().toString(); }

    /** Mutes prayer k's next occurrence, up to the last moment a pill can follow it (60 min after the iqamah). */
    void toggleMute(int k) {
        if (Q.muted(this, k)) {
            sp(this).edit().remove("mu" + k).apply();
            toast(rowName(k) + " unmuted");
        } else {
            long span = ((k == 5 ? 0 : iq(this, k)) + 61) * 60000L, at = rowAt[k];
            if (at + span <= System.currentTimeMillis()) at += 86400000L;
            sp(this).edit().putLong("mu" + k, at + span).apply();
            boolean today = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                    .equals(java.time.LocalDate.now());
            toast(rowName(k) + " muted for " + (today ? "today" : "tomorrow"));
        }
        paintRow(k);
    }

    /** A row of choices, one selected; sel[slot] holds the picked index. */
    View chips(String[] names, int[] sel, int slot, Runnable changed) {
        LinearLayout row = new LinearLayout(this);
        final TextView[] t = new TextView[names.length];
        Runnable paint = () -> {
            for (int i = 0; i < t.length; i++) {
                t[i].setBackground(sel[slot] == i ? U.round(U.ACCENT, 0, U.dp(this, 8)) : null);
                t[i].setTextColor(sel[slot] == i ? U.ON_ACCENT : U.TXT_DIM);
            }
        };
        for (int i = 0; i < t.length; i++) {
            final int n = i;
            t[i] = U.txt(this, names[i], 12.5f, U.TXT, true);
            t[i].setGravity(Gravity.CENTER);
            t[i].setMinWidth(U.dp(this, 76));
            t[i].setPadding(U.dp(this, 10), U.dp(this, 6), U.dp(this, 10), U.dp(this, 6));
            t[i].setOnClickListener(v -> { U.tog(v, true); sel[slot] = n; paint.run(); changed.run(); });
            row.addView(t[i]);
        }
        paint.run();
        return row;
    }

    /**
     * Add (idx -1) or edit a reminder on prayer k: type, before or after, azaan or iqamah, the minutes on the round
     * dial, and for a Notification before the prayer, Live countdown. Two steps: the type, then the timing
     * (editing opens on the timing). At most one Overlay and one Clock timer
     * before and one after per prayer, and no two with the same type, anchor and time.
     */
    void remDlg(int k, int idx) {
        final List<Q> all = Q.get(this, k);
        final Q old = idx >= 0 && idx < all.size() ? all.get(idx) : null;
        final int[] f = {old != null ? old.type : Q.NOTIF, old != null ? old.anchor : Q.AZAAN, old != null ? old.dir : Q.BEFORE, old != null ? old.min : 5};
        final boolean[] live = {old != null && old.live};
        if (k == 5) f[1] = Q.AZAAN;
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_HORIZONTAL);
        b.setPadding(U.dp(this, 20), U.dp(this, 20), U.dp(this, 20), U.dp(this, 8));
        b.setBackground(U.round(U.CARD, U.STROKE, U.dp(this, 24)));
        TextView ttl = U.txt(this, (old == null ? "Add reminder" : "Edit reminder") + " \u2022 " + (k == 5 ? "Last 1/3 of night" : P.N[k]), 17f, U.TXT, true);
        ttl.setGravity(Gravity.CENTER);
        b.addView(ttl, U.rowLp(this, 8));
        final LinearLayout what = new LinearLayout(this), when = new LinearLayout(this);   // step 1: the type; step 2: the timing
        what.setOrientation(LinearLayout.VERTICAL);
        when.setOrientation(LinearLayout.VERTICAL);
        when.setGravity(Gravity.CENTER_HORIZONTAL);
        final TextView back = U.txt(this, "", 13f, U.ACCENT_TXT, true);
        back.setGravity(Gravity.CENTER);
        back.setPadding(U.dp(this, 12), U.dp(this, 8), U.dp(this, 12), U.dp(this, 8));
        back.setBackground(U.ripple(this, 0, 0, 10));
        when.addView(back);
        final TextView sum = U.txt(this, "", 13f, U.TXT_MUTED, false), perm = U.txt(this, "Overlay needs \"Display over other apps\". Tap to allow.", 12.5f, U.ACCENT_TXT, false);
        sum.setGravity(Gravity.CENTER);
        perm.setGravity(Gravity.CENTER);
        perm.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        LinearLayout liveRow = new LinearLayout(this);
        liveRow.setGravity(Gravity.CENTER_VERTICAL);
        liveRow.addView(U.txt(this, "Live countdown", 14f, U.TXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        Switch sw = new Switch(this);
        U.styleSwitch(sw);
        sw.setChecked(live[0]);
        sw.setOnCheckedChangeListener((v, on) -> live[0] = on);
        liveRow.addView(sw);
        Runnable[] show = new Runnable[1];
        show[0] = () -> {
            sum.setText(new Q(f[0], f[1], f[2], f[3], false, false).label(k));
            liveRow.setVisibility(f[0] == Q.NOTIF && f[2] == Q.BEFORE && f[3] > 0 ? View.VISIBLE : View.GONE);
            perm.setVisibility(f[0] == Q.OVERLAY && !Settings.canDrawOverlays(this) ? View.VISIBLE : View.GONE);
        };
        boolean clock = clockTimer(this) || f[0] == Q.CLOCK;     // the Clock app timer is offered only when it is switched on in Settings
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-2, -2);
        cl.bottomMargin = U.dp(this, 4);
        when.addView(chips(new String[]{"Before", "After"}, f, 2, show[0]), cl);
        if (k != 5) when.addView(chips(new String[]{"Azaan", "Iqamah"}, f, 1, show[0]), new LinearLayout.LayoutParams(-2, -2));   // the last third has only its start
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-2, -2);
        dl.topMargin = U.dp(this, 4);
        when.addView(new U.Dial(this, f[3], n -> { f[3] = n; show[0].run(); }), dl);
        when.addView(sum);
        when.addView(perm);
        LinearLayout.LayoutParams ll = U.rowLp(this, 4);
        ll.topMargin = U.dp(this, 8);
        when.addView(liveRow, ll);
        LinearLayout.LayoutParams wl = U.rowLp(this, 0);
        wl.topMargin = U.dp(this, 4);
        b.addView(what, wl);
        b.addView(when, U.rowLp(this, 4));
        show[0].run();
        android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout btns = new LinearLayout(this);
        btns.setGravity(Gravity.END);
        TextView del = U.txt(this, "Delete", 14f, U.TXT_MUTED, true), no = U.txt(this, "Cancel", 14f, U.TXT_MUTED, true), yes = U.txt(this, "Save", 14f, U.ACCENT_TXT, true);
        for (TextView t : new TextView[]{del, no, yes}) {
            t.setPadding(U.dp(this, 16), U.dp(this, 12), U.dp(this, 16), U.dp(this, 12));
            t.setBackground(U.ripple(this, 0, 0, 10));
        }
        if (old != null) btns.addView(del);
        btns.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        btns.addView(no);
        btns.addView(yes);
        no.setOnClickListener(v -> { U.tap(v); dlg.dismiss(); });
        del.setOnClickListener(v -> {
            U.tap(v);
            all.remove(idx);
            Q.put(this, k, all);
            fillAllPills();
            after(this);
            dlg.dismiss();
        });
        yes.setOnClickListener(v -> {
            U.tap(v);
            Q nq = new Q(f[0], f[1], f[2], f[3], live[0] && f[0] == Q.NOTIF && f[2] == Q.BEFORE && f[3] > 0, old != null && old.off);
            if ((nq.type == Q.OVERLAY || nq.type == Q.CLOCK) && nq.min == 0) { toast("Set the minutes"); return; }   // they are a window of minutes
            int timers = 0;
            for (int i = 0; i < all.size(); i++) {
                if (i == idx) continue;
                Q o = all.get(i);
                if (o.type == nq.type && o.anchor == nq.anchor && o.min == nq.min && (o.min == 0 || o.dir == nq.dir)) { toast("Already added"); return; }
                if (o.type == nq.type && o.dir == nq.dir && (o.type == Q.OVERLAY || o.type == Q.CLOCK)) timers++;
            }
            if ((nq.type == Q.OVERLAY || nq.type == Q.CLOCK) && timers > 0) { toast("Only one " + Q.TYPE[nq.type] + (nq.dir == Q.BEFORE ? " before" : " after") + " per prayer"); return; }
            if (old != null) all.set(idx, nq);
            else all.add(nq);
            Q.put(this, k, all);
            fillAllPills();
            after(this);
            dlg.dismiss();
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.leftMargin = bl.rightMargin = -U.dp(this, 8);      // the buttons own 16dp padding would otherwise push Cancel/Save well inside the content edge
        b.addView(btns, bl);
        final java.util.function.Consumer<Boolean> step = timing -> {
            what.setVisibility(timing ? View.GONE : View.VISIBLE);
            when.setVisibility(timing ? View.VISIBLE : View.GONE);
            yes.setVisibility(timing ? View.VISIBLE : View.GONE);
            back.setText("\u2039 " + Q.TYPE[f[0]]);
            back.setContentDescription("Change type, now " + Q.TYPE[f[0]]);
        };
        for (int t = 0; t < (clock ? 4 : 3); t++) {
            final int type = t;
            TextView c = U.txt(this, Q.TYPE[t], 15f, U.TXT, true);
            c.setGravity(Gravity.CENTER_VERTICAL);
            c.setPadding(U.dp(this, 16), U.dp(this, 14), U.dp(this, 16), U.dp(this, 14));
            c.setBackground(U.ripple(this, U.CARD, U.STROKE, 12));
            android.graphics.drawable.Drawable icon = getDrawable(GLYPH[t]).mutate();
            icon.setTint(col(k));
            icon.setBounds(0, 0, U.dp(this, 20), U.dp(this, 20));
            c.setCompoundDrawablesRelative(icon, null, null, null);
            c.setCompoundDrawablePadding(U.dp(this, 14));
            c.setOnClickListener(v -> { U.tap(v); f[0] = type; show[0].run(); step.accept(true); });
            what.addView(c, U.rowLp(this, 8));
        }
        back.setOnClickListener(v -> { U.tap(v); step.accept(false); });
        dlg.setOnKeyListener((x, code, e) -> {                  // the system Back goes to step 1 first when adding
            if (old != null || code != android.view.KeyEvent.KEYCODE_BACK || when.getVisibility() != View.VISIBLE) return false;
            if (e.getAction() == android.view.KeyEvent.ACTION_UP) step.accept(false);
            return true;
        });
        step.accept(old != null);
        dlg.setContentView(b);
        dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
        dlg.getWindow().setLayout(U.dp(this, 300), -2);
        dlg.getWindow().setGravity(Gravity.CENTER);
        dlg.show();
    }

    /** Where v sits inside root, an ancestor of it (nothing scrolled). */
    static int[] at(View v, View root) {
        int x = 0, y = 0;
        for (View p = v; p != root; p = (View) p.getParent()) {
            x += p.getLeft();
            y += p.getTop();
        }
        return new int[]{x, y};
    }

    /**
     * Swipe up on Home grows the timetable in place until it fills the screen and Home scrolls to it, so the hero
     * and header are out of view; swipe down (with the table at the top) or Back shrinks it again. Only when Home
     * cannot scroll (a scrollable Home keeps its own swipe), and only for your own location: a friend's location
     * gets a toast. Returns true if it took the gesture.
     */
    boolean expStart(MotionEvent ev, boolean up) {
        if (inMenu || (expP == 0f ? !up : up || expP < 1f || mainSv.getScrollY() > expPivot + 1)) return false;
        if (expP == 0f) {
            if (homeK < 0 && (mainSv.canScrollVertically(1) || mainSv.canScrollVertically(-1))) return false;   // an open row makes Home scroll: a swipe up still expands
            if (viewIdx() != actIdx()) {
                if (!upTried) toast("Reminders are only supported for the current location for now");
                upTried = true;
                return false;
            }
        }
        MotionEvent c = MotionEvent.obtain(ev);
        c.setAction(MotionEvent.ACTION_CANCEL);
        super.dispatchTouchEvent(c);
        c.recycle();
        dragY = ev.getY();                                  // so the drag starts from where the table is now
        expP0 = expP;
        if (expP == 0f) expBegin();
        expDrag = true;
        return true;
    }

    /** Gets Home ready to grow: shows the pill areas, works out how far to scroll and how much room Home needs for it. */
    void expBegin() {
        if (homeAnim != null) homeAnim.end();
        U.Fit fit = ((U.FitScroll) mainSv).fit;
        View content = fit.getChildAt(0);
        int w = schedCard.getWidth() - schedCard.getPaddingLeft() - schedCard.getPaddingRight(), sum = 0;
        for (int k = 0; k < 6; k++) {
            boolean vis = k < 5 || l3Row.getVisibility() == View.VISIBLE;
            pBox[k].setVisibility(vis ? View.VISIBLE : View.GONE);
            pBox[k].extra = 0;
            if (vis) sum += pBox[k].full(w);
        }
        if (homeK >= 0) sum -= pBox[homeK].getHeight();    // already part of the card's height
        int vis = 0, vh0 = mainSv.getHeight() - mainSv.getPaddingTop() - mainSv.getPaddingBottom();
        for (U.Grow g : pBox) if (g.getVisibility() == View.VISIBLE) vis++;
        int spare = vh0 - U.dp(this, 14) - (schedCard.getHeight() + sum);   // the table fills the screen: the spare room goes to the pill areas
        if (spare > 0) {
            for (U.Grow g : pBox) if (g.getVisibility() == View.VISIBLE) { g.extra = spare / vis; g.full(w); }
            sum += spare / vis * vis;
        }
        int top = at(schedCard, content)[1], vh = mainSv.getHeight() - mainSv.getPaddingTop() - mainSv.getPaddingBottom();
        expPivot = top;
        exFill.getChildAt(0).getLayoutParams().height = Math.max(1, top + vh - (content.getHeight() + sum));   // room to scroll the table to the top
        exFill.setVisibility(View.VISIBLE);
        fit.free = true;
        fit.requestLayout();
    }

    /** Draws the table at progress p (0: Home, 1: expanded). */
    void applyExp(float p) {
        expP = p;
        for (int k = 0; k < 6; k++) {
            U.Grow g = pBox[k];
            if (k != homeK) {
                g.setP(p);
                U.Flow fl = flowOf(k);              // the pills slide in from the left, one after another
                for (int i = 0; i < fl.getChildCount(); i++) {
                    float q = Math.max(0f, Math.min(1f, p * 1.5f - 0.12f * Math.min(i, 6)));
                    fl.getChildAt(i).setTranslationX(-(1 - q) * U.dp(this, 28));
                }
                continue;
            }
            int h = g.getChildAt(0).getMeasuredHeight();        // open on Home: only its share of spare room grows
            float at0 = h + g.extra > 0 ? h / (float) (h + g.extra) : 0f;
            g.setP(at0 + (1 - at0) * p);
            g.getChildAt(0).setAlpha(1f);
        }
        exFill.setP(p);
        mainSv.scrollTo(0, Math.round(p * expPivot));
    }

    /** Lets go: eases to expanded or back to Home. */
    void finishExp(float p, boolean open) {
        expDrag = false;
        swiping = true;
        expAnim = ValueAnimator.ofFloat(p, open ? 1f : 0f);
        expAnim.setDuration(open ? 150 : 120);
        expAnim.setInterpolator(new DecelerateInterpolator());
        expAnim.addUpdateListener(a -> applyExp((float) a.getAnimatedValue()));
        expAnim.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) {
                expAnim = null;
                swiping = false;
                settleExp(open);
            }
        });
        expAnim.start();
    }

    /** Ends at once in the expanded or collapsed state. Collapsed puts Home back exactly as it was. */
    void settleExp(boolean open) {
        expDrag = false;
        applyExp(open ? 1f : 0f);
        if (homeK >= 0) {                   // Home's open row ends here: the table has its own, and Home returns closed
            int k = homeK;
            homeK = -1;
            fillPills(flowOf(k), k);
        }
        int then = pendingK;
        pendingK = -1;
        if (open) {
            if (then >= 0) setOpen(then);
            mainSv.post(() -> { if (expP == 1f) mainSv.scrollTo(0, Math.round(expPivot)); });   // after the table has been laid out at full size
            return;
        }
        endCopy();
        if (openK >= 0) setOpen(-1);
        for (U.Grow g : pBox) g.setVisibility(View.GONE);
        exFill.setVisibility(View.GONE);
        ((U.FitScroll) mainSv).fit.free = false;
        mainSv.requestLayout();
        mainSv.scrollTo(0, 0);
    }

    /** Takes the parked screen away and puts this one back in place. */
    void endPeek() {
        View v = cur();
        v.setTranslationX(0f);
        pvMenu = false;
        if (pvSnap == null) return;
        ((ViewGroup) v.getParent()).getOverlay().remove(pvSnap);
        pvSnap.getBitmap().recycle();
        pvSnap = null;
    }

    /** Slides this screen (and the parked one with it) to x, easing out, then runs done. Touches are ignored meanwhile. */
    void glide(float x, long ms, Runnable done) {
        swiping = true;
        cur().animate().translationX(x).setDuration(ms)
                .setInterpolator(new DecelerateInterpolator())
                .setUpdateListener(a -> moveSnap())
                .withEndAction(() -> {
                    swiping = false;
                    done.run();
                }).start();
    }

    /** Draws a screen that is not attached (laid out at w x h) into a bitmap. */
    BitmapDrawable snapOf(View v, int w, int h) {
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        return new BitmapDrawable(getResources(), b);
    }

    /** Home drag to the right: parks the Menu panel on the left; Home moves over by the panel's width. */
    void peekMenu() {
        int w = pvW = panelW(), h = ((View) mainSv.getParent()).getHeight();
        View m = buildPanel();
        m.setPadding(mainV.getPaddingLeft(), mainV.getPaddingTop(), mainV.getPaddingRight(), mainV.getPaddingBottom());
        pvSnap = snapOf(m, w, h);
        pvMenu = true;
        pvDir = -1;
        ((ViewGroup) mainSv.getParent()).getOverlay().add(pvSnap);
        place(0f);
    }

    /** Menu drag to the left: nothing to park, Home is already beside the panel; the Menu slides left by the panel's width. */
    void peekClose() {
        pvW = panelW();
        pvMenu = true;
        pvDir = 1;
    }

    /** Tap on Home beside the Menu: closes it the way a swipe left does. */
    void closeMenu() {
        if (swiping) return;
        peekClose();
        goMenu();
    }

    /** Finishes a Menu or Home drag: both screens slide on, then the other one is shown for real. */
    void goMenu() {
        if ((pvSnap == null && !inMenu) || swiping) return;
        final boolean toMenu = !inMenu;
        final float w = pvW;
        glide(-pvDir * w, Math.max(0L, (long) (220 * (w - Math.abs(cur().getTranslationX())) / w)), () -> {
            endPeek();
            showMenu(toMenu);
        });
    }

    /**
     * Swipe: look at another location. Both screens slide on until the other one fills the screen, then the content
     * is swapped in place. Changes no pref, alarm or widget.
     */
    void go() {
        if (pvSnap == null || swiping) return;
        final int to = viewIdx() + pvDir;
        final float w = mainSv.getWidth();
        pvRetryAt = 0;
        glide(-pvDir * w, Math.max(0L, (long) (220 * (w - Math.abs(mainSv.getTranslationX())) / w)), () -> {
            viewIdx = to;
            mainSv.scrollTo(0, 0);
            draw();
            endPeek();                              // same step as the swap: the bitmap gives way to the real screen
        });
    }

    /** A drag that was let go too early: both screens ease back and nothing changes. */
    void snapBack() {
        glide(0f, 160, this::endPeek);
    }

    /** Drops a slide or a drag half way (leaving the app, opening Settings) and puts the screen back in place. */
    void stopSwipeAnim() {
        swiping = false;
        dragging = false;
        if (vt != null) {
            vt.recycle();
            vt = null;
        }
        if (expAnim != null) {
            expAnim.removeAllListeners();
            expAnim.cancel();
            expAnim = null;
        }
        if (expDrag || (expP > 0f && expP < 1f)) settleExp(Math.round(expP) == 1);
        if (cur() == null) return;
        cur().animate().cancel();
        endPeek();
    }

    /**
     * The home screen for the other location: the same views, filled from that location's own times, shown in its
     * own time. The iqamah line of each row shows the azaan in your zone instead. Everything is worked out with
     * explicit zones: P.Z (which the alarms use) is never changed, and no pref, alarm or widget is touched.
     */
    void drawOther() {
        homeShut(false);
        schedTitle.setText("TODAY'S TIMETABLE");
        int vi = viewIdx(), me = actIdx();
        ZoneId z = ZoneId.of(LOC_ZONE[vi]);
        long now = System.currentTimeMillis();
        LocalDate d = Instant.ofEpochMilli(now).atZone(z).toLocalDate();
        List<String> l = previewLines(vi, d);
        String[] r = P.row(l, d), tom = P.row(l, d.plusDays(1)), yes = P.row(l, d.minusDays(1));

        for (int k = 0; k < 6; k++) { bar(k, true); muteBtn[k].setVisibility(View.GONE); }   // reminders belong to the active location
        hdrMode.setVisibility(getResources().getConfiguration().screenWidthDp < 360 ? View.GONE : View.VISIBLE); // narrow phones: keeps the date and time from clipping
        hdrLoc.setText(LOC_NAME[vi] + "  \u2022  " + LOC_ABBR[vi]);
        hdrDate.setText(d.format(DATE_FMT));
        Instant at = Instant.ofEpochMilli(now);
        String nowTxt = "  \u2022  " + fmt(this, at.atZone(z).toLocalTime().toString().substring(0, 5)); // the place's current time, at the end of the date; wraps with it
        android.text.SpannableString dn = new android.text.SpannableString(hdrDate.getText() + nowTxt);
        int ds = dn.length() - nowTxt.length();
        dn.setSpan(new android.text.style.ForegroundColorSpan(U.TXT_MUTED), ds, dn.length(), 0);
        dn.setSpan(new android.text.style.AbsoluteSizeSpan(13, true), ds, dn.length(), 0);
        hdrDate.setSingleLine(false);
        hdrDate.setMaxLines(2);
        hdrDate.setText(dn);
        hdrJumuah.setVisibility(d.getDayOfWeek() == DayOfWeek.FRIDAY ? View.VISIBLE : View.GONE);

        if (r == null) {
            boolean loading = vi == 0 && !YearMonth.from(d).toString().equals(pvDubaiYm);
            heroCard.setBackground(U.heroBg(this, U.ACCENT));
            heroBadge.setText((loading ? "LOADING TIMES" : "NO TIMES FOR TODAY") + "  \u2022  PREVIEW");
            heroBadge.setTextColor(U.ACCENT_TXT);
            heroBadge.setBackground(U.round(U.ACCENT_SOFT, 0, U.dp(this, 99)));
            heroName.setText(LOC_NAME[vi]);
            heroMeta.setText(YearMonth.from(d).toString());
            heroCountdown.setText("--:--");
            heroSub.setText(!pvErr.isEmpty() ? "  " + pvErr : loading ? "  fetching monthly times" : "  no timetable entry");
            heroIqamahPill.setVisibility(View.GONE);
            for (int i = 0; i < 5; i++) {
                pRows[i].setBackground(null);
                pRows[i].setAlpha(0.6f);
                pNames[i].setText(P.name(i, d));
                pTags[i].setVisibility(View.GONE);
                pAzaan[i].setText("--:--");
                pIqamah[i].setText("");
            }
            tomorrowDivider.setVisibility(View.GONE);
            tomorrowRow.setVisibility(View.GONE);
            l3Show(false);
            updateAlertBanner();
            return;
        }

        long[] t0 = dayAt(r, d, z);
        long[] tt = tom == null ? null : dayAt(tom, d.plusDays(1), z);
        long[] ty = yes == null ? null : dayAt(yes, d.minusDays(1), z);
        int nx = -1;
        for (int i = 0; i < 5 && nx < 0; i++) if (t0[i] > now) nx = i;
        boolean afterIsha = nx < 0;
        long target = nx >= 0 ? t0[nx] : tt != null ? tt[0] : 0;
        int idx = nx >= 0 ? nx : 0;                  // after Isha the next one is tomorrow's Fajr
        int accent = col(idx);

        heroCard.setBackground(U.heroBg(this, accent));
        heroBadge.setText((afterIsha && tt != null ? "TOMORROW \u2022 FAJR" : "NEXT PRAYER") + "  \u2022  PREVIEW");
        heroBadge.setTextColor(accent);
        heroBadge.setBackground(U.round(U.blend(U.CARD, accent, 0.22f), 0, U.dp(this, 99)));
        if (target == 0) {
            heroName.setText(P.name(4, d));
            heroMeta.setText("Azaan " + fmt(this, r[5]));
            heroCountdown.setText("Done");
            heroSub.setText("  for today");
            heroIqamahPill.setVisibility(View.GONE);
        } else {
            heroName.setText(P.name(idx, nx >= 0 ? d : d.plusDays(1)));
            heroMeta.setText("Azaan " + fmt(this, nx >= 0 ? r[nx + 1] : tom[1]));
            heroCountdown.setText(P.leftClock(target - now + 999));
            heroSub.setText("  until Azaan");
            heroIqamahPill.setVisibility(View.VISIBLE);
            heroIqamahPill.setText("Your time  \u2022  " + yours(target, z, me));

            heroProgFill.setBackground(U.round(accent, 0, U.dp(this, 3)));
            long from = nx > 0 ? t0[nx - 1] : nx == 0 ? (ty != null ? ty[4] : target - 6 * 3600000L) : t0[4];
            int trackW = heroProgTrack.getWidth();
            if (trackW > 0 && target > from) {
                float frac = Math.max(0.02f, Math.min(1f, (float) (now - from) / (float) (target - from)));
                ViewGroup.LayoutParams lp = heroProgFill.getLayoutParams();
                lp.width = Math.round(trackW * frac);
                heroProgFill.setLayoutParams(lp);
            } else if (trackW == 0) {
                heroProgTrack.post(this::draw);
            }
        }

        for (int i = 0; i < 5; i++) {
            boolean isNext = !afterIsha && i == nx;
            pRows[i].setBackground(isNext ? U.round(U.CARD_HI, U.blend(U.STROKE, col(i), 0.35f), U.dp(this, 14)) : null);
            pRows[i].setAlpha(t0[i] <= now ? 0.48f : 1f);
            pNames[i].setText(P.name(i, d));
            pNames[i].setTextColor(U.TXT);
            pNames[i].setTypeface(U.font(isNext));
            if (isNext) {
                pTags[i].setVisibility(View.VISIBLE);
                pTags[i].setText("NEXT");
                pTags[i].setTextColor(col(i));
                pTags[i].setBackground(U.round(U.blend(U.CARD, col(i), 0.20f), 0, U.dp(this, 99)));
            } else {
                pTags[i].setVisibility(View.GONE);
            }
            pAzaan[i].setText(fmt(this, r[i + 1]));
            pAzaan[i].setTextColor(isNext ? col(i) : U.TXT);
            pIqamah[i].setText(yours(t0[i], z, me));       // where home shows the iqamah time
            pIqamah[i].setVisibility(View.VISIBLE);
        }

        boolean showTom = afterIsha && tt != null;
        tomorrowDivider.setVisibility(showTom ? View.VISIBLE : View.GONE);
        tomorrowRow.setVisibility(showTom ? View.VISIBLE : View.GONE);
        if (showTom) tomorrowTime.setText(fmt(this, tom[1]) + "  (" + yours(tt[0], z, me) + ")");

        long q = 0;                                  // start of the last third of the night there
        if (on(this, "l3", false)) {
            if (ty != null && now < t0[0]) q = ty[3] + (t0[0] - ty[3]) * 2 / 3;
            else if (tt != null) q = t0[3] + (tt[0] - t0[3]) * 2 / 3;
        }
        l3Show(q != 0);
        if (q != 0) {
            l3Time.setText(fmt(this, hmAt(Instant.ofEpochMilli(q).atZone(z))));
            l3Time.setTextColor(U.TXT);              // look only: no highlight or countdown for the other location
            l3Left.setVisibility(View.GONE);
        }
        updateAlertBanner();
    }

    /** That instant on the clock of the active location, e.g. "3:33 AM GST", with -1d / +1d when it is another date there. */
    String yours(long ms, ZoneId there, int me) {
        ZonedDateTime t = Instant.ofEpochMilli(ms).atZone(there), m = t.withZoneSameInstant(ZoneId.of(LOC_ZONE[me]));
        String s = fmt(this, hmAt(m)) + " " + LOC_ABBR[me];
        int dd = m.toLocalDate().compareTo(t.toLocalDate());
        return dd == 0 ? s : s + (dd < 0 ? " -1d" : " +1d");
    }

    static String hmAt(ZonedDateTime t) { return String.format(Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute()); }

    /** The five azaan instants of one stored day, in the given zone. */
    static long[] dayAt(String[] row, LocalDate d, ZoneId z) {
        long[] t = new long[5];
        for (int i = 0; i < 5; i++) t[i] = ZonedDateTime.of(d, LocalTime.parse(row[i + 1]), z).toInstant().toEpochMilli();
        return t;
    }

    /** Shows or hides the last-third row and the line above it. */
    void l3Show(boolean v) {
        if (!v && homeK == 5) homeShut(false);
        l3Row.setVisibility(v ? View.VISIBLE : View.GONE);
        l3Divider.setVisibility(v ? View.VISIBLE : View.GONE);
        if (expP > 0f && pBox[5] != null) pBox[5].setVisibility(v ? View.VISIBLE : View.GONE);
    }

    /**
     * The bell on each prayer row: on rings that prayer's reminders (as far as the global switches allow), off
     * mutes them. Not shown while previewing the other location (look only) or when both reminders are off.
     */
    /** Timetable lines for a location that is not the active one. Adirampattinam is built in; Dubai is fetched. */
    List<String> previewLines(int vi, LocalDate d) {
        YearMonth ym = YearMonth.from(d);
        if (vi == 1) {
            if (!ym.toString().equals(pvAdiYm)) {
                List<String> l = A.lines(ym);
                l.addAll(A.lines(ym.plusMonths(1)));
                pvAdi = l;
                pvAdiYm = ym.toString();
            }
            return pvAdi;
        }
        if (ym.toString().equals(pvDubaiYm)) return pvDubai;
        if (!pvFetching && System.currentTimeMillis() >= pvRetryAt) fetchDubaiPreview(ym);
        return null;
    }

    /** Reads the same file the app uses for Dubai, into memory only. The prefs cache is not touched. */
    void fetchDubaiPreview(YearMonth ym) {
        pvFetching = true;
        pvErr = "";
        new Thread(() -> {
            List<String> x = null;
            String err = "";
            try {
                x = P.load(get(URL), ym);
                if (x == null) err = "Dubai's times for this month are not published yet.";
            } catch (Exception e) {
                err = "Could not load Dubai's times. Swipe away and back to retry.";
            }
            final List<String> fx = x;
            final String fe = err;
            runOnUiThread(() -> {
                pvFetching = false;
                pvErr = fe;
                if (fx != null) { pvDubai = fx; pvDubaiYm = ym.toString(); }
                else pvRetryAt = System.currentTimeMillis() + 30000;
            });
        }).start();
    }

    void updateAlertBanner() {
        boolean ringOn = has(this, Q.ALARM), remOn = ringOn || has(this, Q.NOTIF);
        boolean needNotif = Build.VERSION.SDK_INT >= 33
                && (remOn || on(this, "ka", false))
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED;
        boolean needExact = Build.VERSION.SDK_INT >= 31 && !getSystemService(AlarmManager.class).canScheduleExactAlarms();
        boolean needFsi = Build.VERSION.SDK_INT >= 34 && ringOn
                && !getSystemService(NotificationManager.class).canUseFullScreenIntent();
        boolean needOverlay = (ringOn || has(this, Q.CLOCK) || has(this, Q.OVERLAY)) && !Settings.canDrawOverlays(this);
        boolean needBattery = (remOn || has(this, Q.OVERLAY) || has(this, Q.CLOCK)) && !ignoring();
        boolean needDnd = on(this, "dnd", false) && !getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
        String fetchErr = sp(this).getString("e", "");
        String fetchWarn = sp(this).getString("w", "");
        String te = sp(this).getString("te", "");

        if (needNotif) {
            alertCard.setVisibility(View.VISIBLE);
            alertTitle.setText("Notifications disabled");
            alertBody.setText("Allow notifications so reminders can sound");
            alertAction.setText("Allow");
            pendingAlertClick = this::askNotif;
        } else if (needExact) {
            alertCard.setVisibility(View.VISIBLE);
            alertTitle.setText("Exact alarms restricted");
            alertBody.setText("Allow exact alarms so prayer reminders fire on time");
            alertAction.setText("Allow");
            pendingAlertClick = () -> {
                if (Build.VERSION.SDK_INT >= 31)
                    startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
            };
        } else if (needFsi) {
            alertCard.setVisibility(View.VISIBLE);
            alertTitle.setText("Lock-screen alarm blocked");
            alertBody.setText("Allow full-screen notifications so the alarm screen shows on lock screen");
            alertAction.setText("Allow");
            pendingAlertClick = () -> {
                if (Build.VERSION.SDK_INT >= 34)
                    startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
            };
        } else if (needOverlay) {
            alertCard.setVisibility(View.VISIBLE);
            alertTitle.setText("Alarm screen over other apps");
            alertBody.setText("Allow 'Display over other apps' so the alarm screen shows while using other apps");
            alertAction.setText("Allow");
            pendingAlertClick = () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        } else if (needBattery) {
            alertCard.setVisibility(View.VISIBLE);
            alertTitle.setText("Reminders may be missed");
            alertBody.setText("Remove the battery restriction so alarms still come after clearing apps");
            alertAction.setText("Fix");
            pendingAlertClick = () -> {
                keepOn();
                awaitingBattery = true;
                requestBattery();
            };
        } else if (needDnd) {
            alertCard.setVisibility(View.VISIBLE);
            alertTitle.setText("Do Not Disturb access needed");
            alertBody.setText("Grant access to silence your phone around prayer times");
            alertAction.setText("Allow");
            pendingAlertClick = () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        } else if (!fetchErr.isEmpty()) {
            alertCard.setVisibility(View.VISIBLE);
            alertTitle.setText("Could not fetch Dubai times");
            alertBody.setText(fetchErr);
            alertAction.setText("Retry");
            pendingAlertClick = () -> new Thread(() -> { refresh(this); after(this); runOnUiThread(this::draw); }).start();
        } else if (!fetchWarn.isEmpty()) {
            alertCard.setVisibility(View.VISIBLE);
            alertTitle.setText("Using fallback source");
            alertBody.setText(fetchWarn);
            alertAction.setText("Retry");
            pendingAlertClick = () -> new Thread(() -> { refresh(this); after(this); runOnUiThread(this::draw); }).start();
        } else if (!te.isEmpty()) {
            alertCard.setVisibility(View.VISIBLE);
            alertTitle.setText("Reminder notice");
            alertBody.setText(te);
            alertAction.setText("Clear");
            pendingAlertClick = () -> { sp(this).edit().putString("te", "").apply(); updateAlertBanner(); };
        } else {
            alertCard.setVisibility(View.GONE);
            pendingAlertClick = null;
        }
    }

    // ---------- settings screen UI ----------
    int confSub;    // which config screen confV is: 0 Settings, 1 Widget, 2 Backup, 3 Tools

    LinearLayout secBox() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(U.dp(this, 16), U.dp(this, 4), U.dp(this, 16), U.dp(this, 32));
        return b;
    }

    /** Opens Settings (0), Widget (1), Backup (2) or Tools (3). */
    void openConf(int sub) {
        if (sub != confSub || confV == null) { confSub = sub; confV = buildConfig(); }
        showConfig(true);
    }

    View buildConfig() {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(U.BG);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(U.CARD);
        topBar.setPadding(U.dp(this, 10), U.dp(this, 10), U.dp(this, 16), U.dp(this, 10));

        ImageView backBtn = new ImageView(this);
        backBtn.setImageResource(R.drawable.ic_back);
        backBtn.setColorFilter(U.TXT);
        backBtn.setPadding(U.dp(this, 10), U.dp(this, 10), U.dp(this, 10), U.dp(this, 10));
        backBtn.setBackground(U.ripple(this, 0, 0, 12));
        backBtn.setContentDescription("Back");
        backBtn.setOnClickListener(v -> { U.tap(v); showConfig(false); });
        topBar.addView(backBtn, new LinearLayout.LayoutParams(U.dp(this, 44), U.dp(this, 44)));

        TextView title = U.txt(this, confSub == 1 ? "Widget" : confSub == 2 ? "Backup" : confSub == 3 ? "Tools" : "Settings", 19f, U.TXT, true);
        title.setPadding(U.dp(this, 8), 0, 0, 0);
        topBar.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        cfgLocBadge = U.pill(this, adi(this) ? "Adirai • IST" : "Dubai • GST", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 11f);
        topBar.addView(cfgLocBadge);
        outer.addView(topBar);

        View topDiv = new View(this);
        topDiv.setBackgroundColor(U.STROKE);
        outer.addView(topDiv, new LinearLayout.LayoutParams(-1, Math.max(1, U.dp(this, 1))));

        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setPadding(U.dp(this, 16), U.dp(this, 4), U.dp(this, 16), U.dp(this, 32));

        LinearLayout wf = secBox(), bf = secBox(), tf = secBox();   // Widget, Backup, Tools: own screens, opened from the Menu

        // 0. Location & Profile
        f.addView(U.sectionLabel(this, "Location & Profile"));
        LinearLayout locCard = U.card(this);
        locCard.addView(locationRow());
        locCard.addView(U.divider(this));
        locCard.addView(nameRow("name", "Name (optional)"));
        f.addView(locCard);

        // Appearance
        f.addView(U.sectionLabel(this, "Appearance"));
        LinearLayout apCard = U.card(this);
        apCard.addView(switchRow("sys", false, "Follow system", "Match the phone’s light or dark mode"));
        apCard.addView(U.divider(this));
        apCard.addView(switchRow("hc", false, "High contrast", "Stronger outlines and text in your current theme"));
        apCard.addView(U.divider(this));
        apCard.addView(switchRow("hap", true, "Haptics", "Small taps when you press buttons and flip switches"));
        apCard.addView(U.divider(this));
        apCard.addView(themeRow("athm", "Dark mode theme"));
        apCard.addView(U.divider(this));
        apCard.addView(themeRow("lthm", "Light mode theme"));
        f.addView(apCard);

        // 1. Display
        f.addView(U.sectionLabel(this, "Display"));
        LinearLayout dispCard = U.card(this);
        dispCard.addView(segmentedRow("h12", true, "Time format", "12-hour", "24-hour"));
        dispCard.addView(U.divider(this));
        dispCard.addView(switchRow("tiq", false, "Show Iqamah in timetable", "Add iqamah times under each azaan"));
        dispCard.addView(U.divider(this));
        dispCard.addView(switchRow("l3", false, "Show Last 1/3 of Night", "Display Tahajjud start time on the main screen"));
        f.addView(dispCard);

        // 2. Alarm sound (which reminders ring, and when, is set on the main screen)
        f.addView(U.sectionLabel(this, "Alarm Sound"));
        LinearLayout sndCard = U.card(this);
        TextView sndHint = U.txt(this, "Reminders are added on the main screen: swipe up for the timetable and tap + on a prayer. "
                + "An Alarm rings on the alarm volume until you tap Stop (30 seconds at most, sound only, no vibration). "
                + "A Notification plays one notification sound.", 12f, U.TXT_DIM, false);
        sndHint.setPadding(U.dp(this, 16), U.dp(this, 13), U.dp(this, 16), U.dp(this, 13));
        sndCard.addView(sndHint);
        sndCard.addView(U.divider(this));
        sndCard.addView(soundPickRow());
        f.addView(sndCard);

        // 2b. Timer type: Clock app or built-in
        f.addView(U.sectionLabel(this, "Countdown Timer"));
        LinearLayout tmrCard = U.card(this);
        tmrCard.addView(segmentedRow("tmr", false, "Timer type", "Clock app", "In-app"));
        tmrCard.addView(U.divider(this));
        dtRow = switchRow("dt", true, "Auto-dismiss Clock timer", "Silences it at the azaan, clears it after the iqamah");
        tmrCard.addView(dtRow);
        TextView tmrHint = U.txt(this, "Clock app adds a Clock timer to the reminder types: it starts a timer in your phone's Clock app. "
                + "In-app hides that choice.", 12f, U.TXT_DIM, false);
        tmrHint.setPadding(U.dp(this, 16), 0, U.dp(this, 16), U.dp(this, 13));
        tmrCard.addView(tmrHint);
        f.addView(tmrCard);

        // 2c. Alarm screen
        f.addView(U.sectionLabel(this, "Alarm Screen"));
        LinearLayout snzCard = U.card(this);
        snzCard.addView(stepperRow("snz", 5, 1, 60, "Snooze time", "Minutes before the alarm rings again"));
        snzCard.addView(U.divider(this));
        snzCard.addView(switchRow("asn", false, "Auto-snooze", "If nobody acts, the alarm snoozes itself when it stops, until the iqamah"));
        f.addView(snzCard);

        // 3. Overlay (an Overlay reminder draws the countdown, or the count-up, over other apps)
        f.addView(U.sectionLabel(this, "Overlay"));
        LinearLayout preCard = U.card(this);
        TextView ovEdit = U.pill(this, "\u270E Edit", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 12f);
        preCard.addView(switchRow("ovc", false, "Compact overlay", "A small notch or pill; tap to expand, hold and drag to move. It takes taps where it sits"));
        preCard.addView(U.divider(this));
        preCard.addView(switchRow("ovm", true, "Meld into the edge", "Off: a floating pill that stays where the editor puts it"));
        preCard.addView(U.divider(this));
        preCard.addView(stepperRow("ovg", 12, 0, 200, "Camera gap", "Space between name and timer at the top centre, added to the cutout"));
        preCard.addView(U.divider(this));
        preCard.addView(stepperRow("ovcn", 16, 10, 32, "Notch size", "Text size of the compact overlay"));
        preCard.addView(U.divider(this));
        preCard.addView(stepperRow("ovcb", 88, 40, 140, "Expanded size", "Largest timer size; it shrinks to fit the screen"));
        preCard.addView(U.divider(this));
        preCard.addView(permRow("Overlay position and size", "Drag, pinch and snap on a preview", ovEdit,
                v -> startActivity(new Intent(this, V.class))));
        f.addView(preCard);

        // 4. Iqamah
        f.addView(U.sectionLabel(this, "Iqamah (After Azaan)"));
        LinearLayout iqCard = U.card(this);
        iqCard.addView(iqBox());
        f.addView(iqCard);

        // 5. Do Not Disturb
        f.addView(U.sectionLabel(this, "Auto Do Not Disturb"));
        LinearLayout dndCard = U.card(this);
        dndCard.addView(switchRow("dnd", false, "Silence phone around prayers", "Automatically turns DND on and off for each prayer"));
        dndCard.addView(U.divider(this));
        dndbRow = stepperRow("dndb", 5, 1, 120, "Turn on before Azaan", "Minutes before azaan");
        dndCard.addView(dndbRow);
        dndCard.addView(U.divider(this));
        dndaRow = stepperRow("dnda", 35, 1, 120, "Turn off after Azaan", "Minutes after azaan");
        dndCard.addView(dndaRow);
        dndCard.addView(U.divider(this));
        if (getSystemService(SensorManager.class).getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null) {   // hidden on phones without a step counter
            sdRow = switchRow("sd", false, "Smart DND off (experimental)", "Ends DND early once you have walked out of the masjid");
            dndCard.addView(sdRow);
            dndCard.addView(U.divider(this));
            sdtRow = stepperRow("sdt", 0, 0, 300, "Steps to confirm exit", "0 = still learning. About 0.75 m per step, so 60 steps is roughly 45 m");
            dndCard.addView(sdtRow);
            dndCard.addView(U.divider(this));
        }
        dndBadge = U.pill(this, "", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 11f);
        dndCard.addView(permRow("Do Not Disturb access", "System permission to toggle DND", dndBadge,
                v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))));
        f.addView(dndCard);

        // 6. Home Screen Widget
        wf.addView(U.sectionLabel(this, "Home Screen Widget"));
        LinearLayout widCard = U.card(this);
        widCard.addView(themeRow("wthm", "Widget theme"));
        widCard.addView(U.divider(this));
        widCard.addView(switchRow("wcd", true, "Show countdown on widget", "Live countdown under the next prayer"));
        widCard.addView(U.divider(this));
        widCard.addView(switchRow("wl3", false, "Show Last 1/3 on widget", "Appears when widget height has extra room"));
        wf.addView(widCard);

        // 7. Reliability & Permissions
        f.addView(U.sectionLabel(this, "Reliability & Background"));
        LinearLayout relCard = U.card(this);
        batBadge = U.pill(this, "", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 11f);
        relCard.addView(permRow("Battery optimization", "Set to Unrestricted so alarms aren't delayed", batBadge,
                v -> startActivity(ignoring()
                        ? new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        : new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())))));

        if (Build.VERSION.SDK_INT >= 33) {
            relCard.addView(U.divider(this));
            notifBadge = U.pill(this, "", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 11f);
            relCard.addView(permRow("Notifications", "Required for reminders and countdowns", notifBadge, v -> askNotif()));
        }
        if (Build.VERSION.SDK_INT >= 31) {
            relCard.addView(U.divider(this));
            exactBadge = U.pill(this, "", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 11f);
            relCard.addView(permRow("Exact alarms", "Ensures reminders fire at the exact second", exactBadge,
                    v -> startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())))));
        }
        if (Build.VERSION.SDK_INT >= 34) {
            relCard.addView(U.divider(this));
            fsiBadge = U.pill(this, "", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 11f);
            relCard.addView(permRow("Full-screen alarm", "Shows the alarm screen on your lock screen", fsiBadge,
                    v -> startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())))));
        }

        relCard.addView(U.divider(this));
        ovBadge = U.pill(this, "", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 11f);
        relCard.addView(permRow("Display over other apps", "Shows the alarm screen while you are in other apps", ovBadge,
                v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))));

        relCard.addView(U.divider(this));
        relCard.addView(permRow("Auto-start / background activity", "Needed on some phones so cleared apps can still remind you", null,
                v -> openAutoStart()));

        relCard.addView(U.divider(this));
        relCard.addView(switchRow("ka", false, "Keep-alive notification", "Low-priority service to keep Android from killing alarms"));
        relCard.addView(U.divider(this));
        kaBtn = permRow("Keep-alive notification settings", "Hide or customize the persistent notification channel", null, v -> {
            keepChannel(this);
            startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())
                    .putExtra(Settings.EXTRA_CHANNEL_ID, "keep"));
        });
        relCard.addView(kaBtn);
        f.addView(relCard);

        bf.addView(U.sectionLabel(this, "Backup"));
        LinearLayout bkCard = U.card(this);
        bkCard.addView(backupRow());
        bf.addView(bkCard);

        // 8. Test & Tools
        tf.addView(U.sectionLabel(this, "Tools & Timetable"));
        LinearLayout offCard = U.card(this);
        offCard.addView(switchRow("off", false, "Pause this app", "No alarms, reminders or Do Not Disturb. Times and widget still work."));
        tf.addView(offCard);
        LinearLayout testCard = U.card(this);
        testCard.setPadding(U.dp(this, 14), U.dp(this, 14), U.dp(this, 14), U.dp(this, 14));

        TextView btnTestCd = U.actionBtn(this, "Test Reminder (sounds in 10s)", true, v -> {
            askNotif();
            long at = System.currentTimeMillis() + 10000;
            note(this, "Test countdown", "Reminder sounds when this reaches zero", at, 10000, col(2));
            PendingIntent pi = PendingIntent.getBroadcast(this, 4, new Intent(this, T.class).setAction(TEST),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            AlarmManager am = getSystemService(AlarmManager.class);
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, open(this)), pi);
            else set(this, at, pi);
            testStatus.setVisibility(View.VISIBLE);
            testStatus.setText("Test armed. Lock your phone or open another app; it will show & sound in 10 seconds.");
        });
        testCard.addView(btnTestCd, U.rowLp(this, 10));

        TextView btnTestOv = U.actionBtn(this, "Test overlay (2 min)", false, v -> {
            String why = paused(this) ? "Turn off Pause this app first."
                    : !Settings.canDrawOverlays(this) ? "Allow Display over other apps first." : null;
            testStatus.setVisibility(View.VISIBLE);
            testStatus.setText(why != null ? why : "Overlay test running. Dismiss it from the overlay or its notification.");
            if (why != null) return;
            askNotif();
            note(this, "Test", "Overlay test", System.currentTimeMillis() + 120000, 120000, col(2), false, true);    // as an Overlay pill fires
            moveTaskToBack(true);       // the overlay stays hidden while the app is in front
        });
        testCard.addView(btnTestOv, U.rowLp(this, 10));

        TextView btnRefresh = U.actionBtn(this, "Refresh times now", false, v -> {
            testStatus.setVisibility(View.VISIBLE);
            testStatus.setText("Refreshing prayer times...");
            new Thread(() -> {
                refresh(this);
                after(this);
                runOnUiThread(() -> {
                    draw();
                    String err = sp(this).getString("e", "");
                    testStatus.setText(err.isEmpty() ? "Times refreshed for " + ym() + "." : "Fetch error: " + err);
                });
            }).start();
        });
        testCard.addView(btnRefresh);

        testStatus = U.txt(this, "", 12f, U.ACCENT_TXT, false);
        testStatus.setPadding(U.dp(this, 4), U.dp(this, 10), U.dp(this, 4), 0);
        testStatus.setVisibility(View.GONE);
        testCard.addView(testStatus);
        tf.addView(testCard);

        LinearLayout aboutCard = U.card(this);
        aboutCard.setPadding(U.dp(this, 16), U.dp(this, 14), U.dp(this, 16), U.dp(this, 14));
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(-1, -2);
        abLp.topMargin = U.dp(this, 12);
        aboutCard.addView(U.txt(this, "Timetable Sources", 14f, U.TXT, true));
        TextView abBody = U.txt(this,
                "• Dubai (GST): Monthly table from the data branch, or an offline calculation when it is behind (default 10m iqamah).\n"
                + "• Adirampattinam (IST): Built-in Siddiq Palli timetable (14-08-1972, 10.21°N 79.25°E; Dhuhr 12:30, Shafi'i Asr; iqamah 30/20/20/7/20m).",
                12.5f, U.TXT_DIM, false);
        abBody.setPadding(0, U.dp(this, 6), 0, 0);
        abBody.setLineSpacing(0, 1.25f);
        aboutCard.addView(abBody);
        tf.addView(aboutCard, abLp);

        collapsible(f);
        ScrollView sv = new ScrollView(this);
        cfgSv = sv;
        sv.addView(confSub == 1 ? wf : confSub == 2 ? bf : confSub == 3 ? tf : f);
        outer.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));

        applyInsets(outer);
        return outer;
    }

    /** Rebuilds both screens in the new colours and stays in Settings, at the same scroll position. */
    void themeChanged(boolean config) {
        loc(this);
        U.bars(getWindow());
        final int y = cfgSv != null ? cfgSv.getScrollY() : 0;
        mainV.removeCallbacks(tick);
        mainV = U.term ? buildTerm() : buildMain();
        confV = buildConfig();
        showConfig(config);
        mainV.postDelayed(tick, 1000);
        confV.post(() -> cfgSv.scrollTo(0, y));
    }

    void toast(String t) { android.widget.Toast.makeText(this, t, 1).show(); }

    static final List<String> SKIP = Arrays.asList("d", "m", "e", "w", "te", "tl", "dnduntil", "dndon", "setup", "sdb");

    /** Settings as JSON; transient state (times cache, errors, DND timers) is left out. */
    String bk() throws org.json.JSONException {
        org.json.JSONObject o = new org.json.JSONObject();
        for (java.util.Map.Entry<String, ?> e : sp(this).getAll().entrySet())
            if (!SKIP.contains(e.getKey())) o.put(e.getKey(), e.getValue());
        try { o.put("_v", getPackageManager().getPackageInfo(getPackageName(), 0).versionName); } catch (Exception e) { } // release number, or staging-<sha>
        return o.toString();
    }

    static String undo; // settings as they were before the last import

    void restore(String j, boolean keep) {
        try {
            String was = bk();
            org.json.JSONObject o = new org.json.JSONObject(j);
            SharedPreferences.Editor ed = sp(this).edit();
            String from = o.has("_v") ? " from " + o.optString("_v") : "";
            int kept = 0, added = 0;
            for (String k : sp(this).getAll().keySet())
                if (!o.has(k) && !SKIP.contains(k)) { if (keep) kept++; else ed.remove(k); } // only Undo is an exact restore
            for (java.util.Iterator<String> it = o.keys(); it.hasNext(); ) {
                String k = it.next();
                if (k.equals("_v")) continue;
                Object v = o.get(k), old = sp(this).getAll().get(k);
                if (old == null) added++;
                if (v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
                else if (v instanceof String) ed.putString(k, (String) v);
                else if (v instanceof Double || old instanceof Float) ed.putFloat(k, ((Number) v).floatValue());
                else if (v instanceof Long || old instanceof Long) ed.putLong(k, ((Number) v).longValue());
                else ed.putInt(k, ((Number) v).intValue());
            }
            ed.apply();
            undo = keep ? was : null;
            after(this);
            toast(!keep ? "Restored" : "Imported" + from + (added > 0 ? "; " + added + " new" : "") + (kept > 0 ? (added > 0 ? ", " : "; ") + kept + " not in backup, kept" : ""));
            themeChanged(true);
        } catch (Exception e) { toast("Not a valid backup"); }
    }

    /** Export and Import pills; the tapped one expands into File and Clipboard. */
    View backupRow() {
        LinearLayout r = new LinearLayout(this);
        r.setPadding(U.dp(this, 16), U.dp(this, 13), U.dp(this, 16), U.dp(this, 14));
        final U.Flow fl = new U.Flow(this);
        r.addView(fl, new LinearLayout.LayoutParams(-1, -2));
        final int[] m = {-1};
        new Runnable() {
            @Override public void run() {
                fl.removeAllViews();
                for (int i = 0; i < 2; i++) {
                    final int k = i;
                    fl.addView(bkPill((k == 0 ? "Export" : "Import") + (m[0] == k ? "" : " \u203A"), m[0] == k, v -> { m[0] = m[0] == k ? -1 : k; run(); }));
                }
                if (undo != null) fl.addView(bkPill("Undo", false, v -> { String u = undo; undo = null; restore(u, false); }));
                if (m[0] < 0) return;
                final boolean ex = m[0] == 0;
                fl.addView(bkPill("File", false, v -> startActivityForResult(ex
                        ? new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "weeprayer.json")
                        : new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), ex ? 7 : 8)));
                fl.addView(bkPill("Clipboard", false, v -> {
                    android.content.ClipboardManager cm = getSystemService(android.content.ClipboardManager.class);
                    try {
                        if (ex) { cm.setPrimaryClip(android.content.ClipData.newPlainText("weeprayer", bk())); toast("Copied"); }
                        else restore(cm.getPrimaryClip().getItemAt(0).coerceToText(M.this).toString(), true);
                    } catch (Exception e) { toast("Failed"); }
                }));
            }
        }.run();
        return r;
    }

    TextView bkPill(String s, boolean on, View.OnClickListener l) {
        TextView t = U.txt(this, s, 12.5f, on ? U.ACCENT_TXT : U.TXT_DIM, true);
        t.setPadding(U.dp(this, 12), U.dp(this, 7), U.dp(this, 12), U.dp(this, 7));
        t.setBackground(U.round(on ? U.ACCENT_SOFT : 0, on ? 0 : U.STROKE, U.dp(this, 99)));
        t.setOnClickListener(v -> { U.tap(v); l.onClick(v); });
        return t;
    }

    /** The selected theme and a "More" pill; More reveals three more at a time and moves itself to the end. Rebuilding the screen resets it. */
    View themeRow(final String key, String label) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(U.dp(this, 16), U.dp(this, 13), U.dp(this, 16), U.dp(this, 14));
        r.addView(U.txt(this, label, 14.5f, U.TXT, false));
        final U.Flow fl = new U.Flow(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = U.dp(this, 10);
        r.addView(fl, lp);
        final boolean lt = key.equals("lthm");
        final int lo = lt ? -1 : 0; // -1 is the light picker's Auto
        final int cur = val(this, key, lo, lo, U.PAL.length - 1);
        final int[] shown = {0};
        new Runnable() {
            @Override public void run() {
                fl.removeAllViews();
                fl.addView(themePill(key, cur, cur));
                int n = 0;
                if (lt && cur != -1 && shown[0] > 0) { fl.addView(themePill(key, -1, cur)); n++; }
                for (int j = 0; j < U.ORDER.length && n < shown[0]; j++) if (U.ORDER[j] != cur) { int i = U.ORDER[j]; fl.addView(themePill(key, i, cur)); n++; }
                if (shown[0] < U.PAL.length - 1 - lo) {
                    TextView more = U.txt(M.this, "More \u203A", 12.5f, U.TXT_DIM, true);
                    more.setPadding(U.dp(M.this, 12), U.dp(M.this, 7), U.dp(M.this, 12), U.dp(M.this, 7));
                    more.setBackground(U.round(0, U.STROKE, U.dp(M.this, 99)));
                    more.setOnClickListener(v -> { U.tap(v); shown[0] += 3; run(); });
                    fl.addView(more);
                }
            }
        }.run();
        return r;
    }

    TextView themePill(final String key, final int i, int cur) {
        final boolean sel = i == cur;
        final boolean lt = key.equals("lthm");
        // Each pill previews its own palette; Auto previews the light variant of the dark theme.
        int[] p = (lt ? U.PAL_L : U.PAL)[i >= 0 ? i : val(this, "athm", 0, 0, U.PAL.length - 1)];
        TextView t = U.txt(this, i < 0 ? "Auto" : U.THEME[i], 12.5f, sel ? (lt ? 0xFFFFFFFF : 0xFF06281E) : p[6], true);
        t.setPadding(U.dp(this, 12), U.dp(this, 7), U.dp(this, 12), U.dp(this, 7));
        t.setBackground(U.round(sel ? p[5] : p[0], sel ? 0 : U.STROKE, U.dp(this, 99)));
        t.setOnClickListener(v -> {
            if (sel) return;
            U.tap(v);
            sp(this).edit().putInt(key, i).apply();
            W.all(this);
            themeChanged(true);
        });
        return t;
    }

    /** Turns each section label into a tap target that shows or hides the cards under it. */
    void collapsible(LinearLayout f) {
        for (int i = 0; i < f.getChildCount(); i++) {
            final View h = f.getChildAt(i);
            if (!(h instanceof TextView) || !(h.getTag() instanceof String)) continue;
            final String ttl = (String) h.getTag();
            final List<View> body = new ArrayList<>();
            for (int j = i + 1; j < f.getChildCount(); j++) {
                View b = f.getChildAt(j);
                if (b instanceof TextView && b.getTag() instanceof String) break;
                body.add(b);
            }
            final Runnable paint = () -> {
                boolean o = openSecs.contains(ttl);
                ((TextView) h).setText((o ? "\u25BE  " : "\u25B8  ") + ttl.toUpperCase(Locale.ROOT));
                for (View b : body) b.setVisibility(o ? View.VISIBLE : View.GONE);
            };
            paint.run();
            h.setOnClickListener(v -> {
                U.tap(v);
                if (!openSecs.remove(ttl)) openSecs.add(ttl);
                paint.run();
            });
        }
    }

    // ---------- config row builders ----------
    LinearLayout locationRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(U.dp(this, 16), U.dp(this, 13), U.dp(this, 16), U.dp(this, 13));

        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(U.txt(this, "Location", 14.5f, U.TXT, false));
        TextView sub = U.txt(this, "Dubai (online) or Adirai (built-in)", 12f, U.TXT_DIM, false);
        sub.setPadding(0, U.dp(this, 2), U.dp(this, 8), 0);
        tx.addView(sub);
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setBackground(U.round(U.BG, U.STROKE, U.dp(this, 10)));
        seg.setPadding(U.dp(this, 3), U.dp(this, 3), U.dp(this, 3), U.dp(this, 3));

        TextView bDub = U.txt(this, "Dubai", 12.5f, U.TXT, true);
        TextView bAdi = U.txt(this, "Adirai", 12.5f, U.TXT_DIM, true);
        for (TextView b : new TextView[]{bDub, bAdi}) {
            b.setPadding(U.dp(this, 12), U.dp(this, 6), U.dp(this, 12), U.dp(this, 6));
            seg.addView(b);
        }

        Runnable paint = () -> {
            boolean isAdi = adi(this);
            bDub.setBackground(!isAdi ? U.round(U.ACCENT, 0, U.dp(this, 8)) : null);
            bDub.setTextColor(!isAdi ? U.ON_ACCENT : U.TXT_DIM);
            bAdi.setBackground(isAdi ? U.round(U.ACCENT, 0, U.dp(this, 8)) : null);
            bAdi.setTextColor(isAdi ? U.ON_ACCENT : U.TXT_DIM);
        };
        paint.run();

        View.OnClickListener pick = v -> {
            boolean wantAdi = (v == bAdi);
            if (wantAdi == adi(this)) return;
            U.tap(v);
            sp(this).edit().putBoolean("adi", wantAdi).remove("m").remove("d").putString("e", "").putString("w", "").apply();
            loc(this);
            paint.run();
            new Thread(() -> {
                refresh(this);
                after(this);
                runOnUiThread(() -> {
                    confV = buildConfig();
                    setContentView(confV);
                    gates();
                    updatePermBadges();
                    draw();
                });
            }).start();
        };
        bDub.setOnClickListener(pick);
        bAdi.setOnClickListener(pick);
        r.addView(seg);
        return r;
    }

    LinearLayout nameRow(final String key, String hint) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(U.dp(this, 16), U.dp(this, 8), U.dp(this, 16), U.dp(this, 8));

        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setHint(hint);
        e.setHintTextColor(U.TXT_MUTED);
        e.setTextColor(U.TXT);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        e.setBackground(null);
        e.setText(sp(this).getString(key, ""));
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void afterTextChanged(Editable s) {
                sp(M.this).edit().putString(key, s.toString().trim()).apply();
                if (dev(M.this)) askNotif();
            }
        });
        r.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    LinearLayout switchRow(final String key, boolean def, String title, String subtitle) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(U.dp(this, 16), U.dp(this, 13), U.dp(this, 16), U.dp(this, 13));

        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(U.txt(this, title, 14.5f, U.TXT, false));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = U.txt(this, subtitle, 12f, U.TXT_DIM, false);
            sub.setPadding(0, U.dp(this, 2), U.dp(this, 12), 0);
            tx.addView(sub);
        }
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1));

        Switch sw = new Switch(this);
        U.styleSwitch(sw);
        sw.setChecked(on(this, key, def));
        sw.setOnCheckedChangeListener((v, isOn) -> {
            if (key.equals("hap")) U.hap = isOn; // turning it off is silent
            U.tog(v, isOn);
            if (key.equals("sys") && !isOn) sp(this).edit().putBoolean("lm", U.light).apply(); // stay as shown
            sp(this).edit().putBoolean(key, isOn).apply();
            if (key.equals("sys") || key.equals("hc")) { v.post(() -> U.reveal(this, v, () -> themeChanged(true))); return; }
            if (key.equals("off")) { after(this); v.post(() -> themeChanged(true)); return; }
            if (key.equals("sd") && isOn) { sp(this).edit().putBoolean(key, false).apply(); v.post(this::sdAsk); return; }
            if (isOn && key.equals("ka")) askNotif();
            if (key.equals("ka")) keep(this);
            if (key.equals("dnd") && !isOn) {
                sp(this).edit().putLong("dnduntil", 0).apply();
                dndOff(this);
            }
            gates();
            if (inConf) W.all(this);
            else { after(this); draw(); }
        });
        r.setOnClickListener(v -> { if (r.isEnabled()) sw.toggle(); });
        r.addView(sw);
        return r;
    }

    /** Experimental-feature warning; the switch only turns on from here, like the alarm sound warning it follows. */
    void sdAsk() {
        new AlertDialog.Builder(this)
                .setTitle("Experimental feature")
                .setMessage("Smart DND off counts your steps after prayer and ends Do Not Disturb once you have walked away from the masjid. "
                        + "It first learns from you: for a few prayers it asks you to tap Left when you leave. It may not be accurate. "
                        + "If it ends DND too early or never does, turn it off.\n\n"
                        + "Android will ask for the Physical activity permission to read the step counter. Suggestions and bug reports are welcome; contact the developer.")
                .setPositiveButton("Turn on", (d, w) -> {
                    sp(this).edit().putBoolean("sd", true).apply();
                    if (Build.VERSION.SDK_INT >= 29 && checkSelfPermission("android.permission.ACTIVITY_RECOGNITION") != PackageManager.PERMISSION_GRANTED)
                        requestPermissions(new String[]{"android.permission.ACTIVITY_RECOGNITION"}, 2);
                })
                .setNegativeButton("Cancel", null)
                .setOnDismissListener(d -> themeChanged(true))
                .show();
    }

    /** The timer type changes what gets scheduled and which rows apply. */
    void changed(String key) {
        if (!key.equals("tmr")) return;
        gates();
        if (!inConf) { after(this); draw(); }
    }

    LinearLayout segmentedRow(final String key, boolean def, String label, String onLabel, String offLabel) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(U.dp(this, 16), U.dp(this, 13), U.dp(this, 16), U.dp(this, 13));
        r.addView(U.txt(this, label, 14.5f, U.TXT, false), new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setBackground(U.round(U.BG, U.STROKE, U.dp(this, 10)));
        seg.setPadding(U.dp(this, 3), U.dp(this, 3), U.dp(this, 3), U.dp(this, 3));

        TextView bOn = U.txt(this, onLabel, 12.5f, U.TXT, true);
        TextView bOff = U.txt(this, offLabel, 12.5f, U.TXT_DIM, true);
        for (TextView b : new TextView[]{bOn, bOff}) {
            b.setPadding(U.dp(this, 12), U.dp(this, 6), U.dp(this, 12), U.dp(this, 6));
            seg.addView(b);
        }

        Runnable paint = () -> {
            boolean isOn = on(this, key, def);
            bOn.setBackground(isOn ? U.round(U.ACCENT, 0, U.dp(this, 8)) : null);
            bOn.setTextColor(isOn ? U.ON_ACCENT : U.TXT_DIM);
            bOff.setBackground(!isOn ? U.round(U.ACCENT, 0, U.dp(this, 8)) : null);
            bOff.setTextColor(!isOn ? U.ON_ACCENT : U.TXT_DIM);
        };
        paint.run();

        bOn.setOnClickListener(v -> { U.tap(v); sp(this).edit().putBoolean(key, true).apply(); paint.run(); W.all(this); changed(key); });
        bOff.setOnClickListener(v -> { U.tap(v); sp(this).edit().putBoolean(key, false).apply(); paint.run(); W.all(this); changed(key); });
        r.addView(seg);
        return r;
    }

    /**
     * Off / Notification / Alarm for one reminder. Off is the reminder's on/off pref (enKey); Notification
     * vs Alarm is ringKey. Existing prefs are unchanged.
     */
    static final int PICK_SOUND = 7;

    static Uri alarmSound(Context c) {
        String s = sp(c).getString("snd", null);
        return s == null ? Settings.System.DEFAULT_ALARM_ALERT_URI : Uri.parse(s);
    }

    /** Current alarm sound; tapping warns about azaan audio, then opens the phone's own picker. */
    View soundPickRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(U.dp(this, 16), U.dp(this, 13), U.dp(this, 16), U.dp(this, 13));
        r.addView(U.txt(this, "Alarm sound", 14.5f, U.TXT, false));
        android.media.Ringtone t = android.media.RingtoneManager.getRingtone(this, alarmSound(this));
        r.addView(U.txt(this, (t == null ? "Default" : t.getTitle(this)) + "  \u203A", 12f, U.ACCENT_TXT, true));
        r.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Please avoid azaan sounds")
                .setMessage("The alarm may ring in places such as a restroom or inside a masjid, where playing the azaan is not recommended. Pick an ordinary alarm tone.")
                .setPositiveButton("Choose sound", (d, w) -> startActivityForResult(new Intent(android.media.RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_TYPE, android.media.RingtoneManager.TYPE_ALARM)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, Settings.System.DEFAULT_ALARM_ALERT_URI)
                        .putExtra(android.media.RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, alarmSound(this)), PICK_SOUND))
                .setNegativeButton("Cancel", null)
                .show());
        return r;
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if ((req == 7 || req == 8) && res == RESULT_OK && data != null && data.getData() != null) {
            try {
                if (req == 7) {
                    try (java.io.OutputStream o = getContentResolver().openOutputStream(data.getData())) { o.write(bk().getBytes("UTF-8")); }
                    toast("Exported");
                } else {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                        byte[] b = new byte[4096];
                        for (int n; (n = in.read(b)) > 0; ) bo.write(b, 0, n);
                    }
                    restore(bo.toString("UTF-8"), true);
                }
            } catch (Exception e) { toast("Failed"); }
            return;
        }
        if (req != PICK_SOUND || res != RESULT_OK || data == null) return;
        Uri u = data.getParcelableExtra(android.media.RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
        if (u == null) return;
        sp(this).edit().putString("snd", u.toString()).apply();
        themeChanged(true); // redraws the row with the new name, keeping the scroll position
    }

    LinearLayout stepperRow(final String key, int def, int min, int max, String label, String sub) {
        return stepperRow(key, def, min, max, label, sub, null, 0);
    }

    LinearLayout stepperRow(final String key, int def, int min, int max, String label, String sub, EditText[] holder, int holderIdx) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(U.dp(this, 16), U.dp(this, 11), U.dp(this, 14), U.dp(this, 11));

        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(U.txt(this, label, 14.5f, U.TXT, false));
        if (sub != null && !sub.isEmpty()) {
            TextView s = U.txt(this, sub, 12f, U.TXT_DIM, false);
            s.setPadding(0, U.dp(this, 2), 0, 0);
            tx.addView(s);
        }
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(U.round(U.BG, U.STROKE, U.dp(this, 12)));

        TextView minus = U.txt(this, "−", 16f, U.TXT, true);
        minus.setGravity(Gravity.CENTER);
        minus.setBackground(U.ripple(this, 0, 0, 10));

        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setTextColor(U.TXT);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        e.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        e.setGravity(Gravity.CENTER);
        e.setBackground(null);
        e.setPadding(U.dp(this, 4), U.dp(this, 6), U.dp(this, 4), U.dp(this, 6));
        e.setText(String.valueOf(val(this, key, def, min, max)));
        if (holder != null) holder[holderIdx] = e;

        TextView plus = U.txt(this, "+", 16f, U.TXT, true);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(U.ripple(this, 0, 0, 10));

        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) {}
            @Override public void afterTextChanged(Editable s) {
                try {
                    int v = Math.max(min, Math.min(max, Integer.parseInt(s.toString().trim())));
                    sp(M.this).edit().putInt(key, v).apply();
                } catch (NumberFormatException ignored) {}
            }
        });

        minus.setOnClickListener(v -> {
            if (!r.isEnabled()) return;
            U.tap(v);
            int cur = val(this, key, def, min, max);
            int next = Math.max(min, cur - 1);
            sp(this).edit().putInt(key, next).apply();
            e.setText(String.valueOf(next));
        });
        plus.setOnClickListener(v -> {
            if (!r.isEnabled()) return;
            U.tap(v);
            int cur = val(this, key, def, min, max);
            int next = Math.min(max, cur + 1);
            sp(this).edit().putInt(key, next).apply();
            e.setText(String.valueOf(next));
        });

        pill.addView(minus, new LinearLayout.LayoutParams(U.dp(this, 34), U.dp(this, 34)));
        pill.addView(e, new LinearLayout.LayoutParams(U.dp(this, 42), -2));
        pill.addView(plus, new LinearLayout.LayoutParams(U.dp(this, 34), U.dp(this, 34)));
        r.addView(pill);
        return r;
    }

    LinearLayout iqBox() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < 5; i++) {
            b.addView(stepperRow("iq" + i, iqDef(this, i), 1, 180, P.N[i] + " iqamah", "Minutes after azaan", iqEdits, i));
        }
        String resetLabel = adi(this) ? "Reset to Adirai defaults (30, 20, 20, 7, 20)" : "Reset to Dubai defaults (10 min each)";
        TextView reset = U.txt(this, resetLabel, 12.5f, U.ACCENT_TXT, true);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(U.dp(this, 12), U.dp(this, 10), U.dp(this, 12), U.dp(this, 14));
        reset.setBackground(U.ripple(this, 0, 0, 10));
        reset.setOnClickListener(v -> {
            if (!b.isEnabled()) return;
            U.tap(v);
            SharedPreferences.Editor ed = sp(this).edit();
            for (int i = 0; i < 5; i++) {
                int def = iqDef(this, i);
                ed.putInt("iq" + i, def);
                if (iqEdits[i] != null) iqEdits[i].setText(String.valueOf(def));
            }
            ed.apply();
        });
        b.addView(reset);
        return b;
    }

    LinearLayout permRow(String title, String sub, TextView badge, View.OnClickListener onClick) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(U.dp(this, 16), U.dp(this, 13), U.dp(this, 16), U.dp(this, 13));
        r.setBackground(U.ripple(this, 0, 0, 12));
        r.setOnClickListener(v -> { U.tap(v); onClick.onClick(v); });

        LinearLayout tx = new LinearLayout(this);
        tx.setOrientation(LinearLayout.VERTICAL);
        tx.addView(U.txt(this, title, 14.5f, U.TXT, false));
        if (sub != null && !sub.isEmpty()) {
            TextView s = U.txt(this, sub, 12f, U.TXT_DIM, false);
            s.setPadding(0, U.dp(this, 2), U.dp(this, 10), 0);
            tx.addView(s);
        }
        r.addView(tx, new LinearLayout.LayoutParams(0, -2, 1));
        if (badge != null) r.addView(badge);
        return r;
    }

    void gates() {
        boolean d = on(this, "dnd", false);
        en(dndbRow, d);
        en(dndaRow, d);
        if (sdRow != null) { en(sdRow, d); en(sdtRow, d && on(this, "sd", false)); }
        en(kaBtn, on(this, "ka", false));
        boolean clock = clockTimer(this);
        en(dtRow, clock);
    }

    void updatePermBadges() {
        boolean dndOk = getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted();
        setBadge(dndBadge, dndOk, "Allowed", "Tap to allow");
        setBadge(batBadge, ignoring(), "Unrestricted", "Tap to fix");
        if (notifBadge != null && Build.VERSION.SDK_INT >= 33) {
            setBadge(notifBadge, checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED,
                    "Allowed", "Tap to allow");
        }
        if (exactBadge != null && Build.VERSION.SDK_INT >= 31) {
            setBadge(exactBadge, getSystemService(AlarmManager.class).canScheduleExactAlarms(), "Allowed", "Tap to allow");
        }
        if (fsiBadge != null && Build.VERSION.SDK_INT >= 34) {
            setBadge(fsiBadge, getSystemService(NotificationManager.class).canUseFullScreenIntent(), "Allowed", "Tap to allow");
        }
        setBadge(ovBadge, Settings.canDrawOverlays(this), "Allowed", "Tap to allow");
    }

    void setBadge(TextView b, boolean ok, String okTxt, String warnTxt) {
        if (b == null) return;
        b.setText(ok ? okTxt : warnTxt);
        b.setTextColor(ok ? U.ACCENT_TXT : U.WARN_TXT);
        b.setBackground(U.round(ok ? U.ACCENT_SOFT : U.WARN_BG, ok ? 0 : U.WARN_STROKE, U.dp(this, 99)));
    }

    static void en(View v, boolean on) {
        v.setEnabled(on);
        v.setAlpha(on ? 1f : 0.38f);
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) en(((ViewGroup) v).getChildAt(i), on);
        }
    }

    boolean ignoring() { return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()); }

    void askNotif() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    void applyInsets(View root) {
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
    }
}
