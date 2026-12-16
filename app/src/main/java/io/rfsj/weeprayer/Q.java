package io.rfsj.weeprayer;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * One reminder on a prayer (a pill): what it does, what it counts from, and how long before or after. Stored per
 * prayer (0-4: Fajr..Isha, 5: Last 1/3 of night) as one pref string "rm0".."rm5", reminders separated by ';' and
 * fields by ',': type,anchor,direction,minutes,live,off (older entries without the last field are on). M.pills hands them to P.nextEvent, which schedules them.
 */
final class Q {
    static final int NOTIF = 0, ALARM = 1, OVERLAY = 2, CLOCK = 3;     // type
    static final int AZAAN = 0, IQAMAH = 1;                            // anchor
    static final int BEFORE = 0, AFTER = 1;                            // direction (0 minutes reads as "at")
    static final String[] TYPE = {"Notification", "Alarm", "Overlay", "Clock timer"};

    final int type, anchor, dir, min;
    final boolean live;                                                // Notification only: counts down until azaan
    final boolean off;                                                 // this pill alone is switched off (held)

    Q(int type, int anchor, int dir, int min, boolean live, boolean off) {
        this.type = type;
        this.anchor = anchor;
        this.dir = dir;
        this.min = min;
        this.live = live;
        this.off = off;
    }

    Q off(boolean o) { return new Q(type, anchor, dir, min, live, o); }

    /** The pill text, e.g. "Notification 5 min before azaan, live" or "Alarm at azaan". */
    String label() { return label(0); }

    /**
     * The same for prayer k: the last third (5) has only its start, no azaan or iqamah. An Overlay or Clock timer after
     * the anchor is a window that lasts its minutes: "Overlay for 40 min after iqamah".
     */
    String label(int k) {
        String a = k == 5 ? "start" : anchor == IQAMAH ? "iqamah" : "azaan";
        boolean window = type == OVERLAY || type == CLOCK;
        String t = window && dir == AFTER && min > 0 ? TYPE[type] + " for " + min + " min after " + a
                : TYPE[type] + (min == 0 ? " at " : " " + min + " min " + (dir == BEFORE ? "before " : "after ")) + a;
        return live ? t + ", live" : t;
    }

    String enc() { return type + "," + anchor + "," + dir + "," + min + "," + (live ? 1 : 0) + "," + (off ? 1 : 0); }

    /** Null for anything that does not read back (a damaged or future entry is skipped, not an error). */
    static Q dec(String s) {
        String[] f = s.split(",");
        if (f.length != 5 && f.length != 6) return null;
        try {
            int t = Integer.parseInt(f[0]), a = Integer.parseInt(f[1]), d = Integer.parseInt(f[2]), m = Integer.parseInt(f[3]);
            if (t < 0 || t >= TYPE.length || a < 0 || a > 1 || d < 0 || d > 1 || m < 0 || m > 1440) return null;
            return new Q(t, a, d, m, f[4].equals("1"), f.length == 6 && f[5].equals("1"));
        } catch (NumberFormatException e) { return null; }
    }

    static List<Q> get(Context c, int k) {
        List<Q> l = new ArrayList<>();
        for (String s : M.sp(c).getString("rm" + k, "").split(";")) {
            Q q = s.isEmpty() ? null : dec(s);
            if (q != null) l.add(q);
        }
        return l;
    }

    static void put(Context c, int k, List<Q> l) {
        StringBuilder b = new StringBuilder();
        for (Q q : l) b.append(b.length() > 0 ? ";" : "").append(q.enc());
        M.sp(c).edit().putString("rm" + k, b.toString()).apply();
    }

    /** All of a prayer's reminders switched off (the bell): they stay stored, and show dimmed. */
    static boolean muted(Context c, int k) { return M.on(c, "rmm" + k, false); }
}
