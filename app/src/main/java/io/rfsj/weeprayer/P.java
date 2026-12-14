package io.rfsj.weeprayer;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure logic (no Android classes): read the monthly table, find the next event. */
final class P {
    static final String[] N = {"Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"};
    static ZoneId Z = ZoneId.of("Asia/Dubai"); // follows the chosen location, see M.loc

    private static final Pattern LINE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}(,\\d{2}:\\d{2}){5}");

    /**
     * Reads the file the workflow publishes: one line per day, "yyyy-MM-dd,fajr,dhuhr,asr,maghrib,isha"
     * (24h). Null unless it holds exactly the days of ym.
     */
    static List<String> load(String text, YearMonth ym) {
        List<String> out = new ArrayList<>();
        for (String l : text.split("\n")) {
            l = l.trim();
            if (l.isEmpty()) continue;
            if (!LINE.matcher(l).matches() || !l.startsWith(ym.toString())) return null;
            out.add(l);
        }
        return out.size() == ym.lengthOfMonth() ? out : null;
    }

    private static final String MON = "JanFebMarAprMayJunJulAugSepOctNovDec";
    private static final Pattern D = Pattern.compile("\\b(\\d{1,2}) (Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\\b");
    private static final Pattern T = Pattern.compile("\\b(\\d{1,2}):(\\d{2})\\s?([AaPp][Mm])");

    /**
     * Fallback for when the data branch is behind: read Khaleej Times' own page.
     */
    static List<String> parse(String html, YearMonth ym) {
        String s = html.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
                .replaceAll("<[^>]+>", " ").replace("&nbsp;", " ").replaceAll("\\s+", " ");
        List<int[]> pos = new ArrayList<>();
        Matcher d = D.matcher(s);
        while (d.find()) pos.add(new int[]{d.start(), d.end(), Integer.parseInt(d.group(1)), MON.indexOf(d.group(2)) / 3 + 1});
        TreeMap<Integer, String> days = new TreeMap<>();
        for (int i = 0; i < pos.size(); i++) {
            int[] p = pos.get(i);
            if (p[3] != ym.getMonthValue() || p[2] < 1 || p[2] > ym.lengthOfMonth() || days.containsKey(p[2])) continue;
            String seg = s.substring(p[1], i + 1 < pos.size() ? pos.get(i + 1)[0] : s.length());
            Matcher t = T.matcher(seg);
            String[] v = new String[6];
            int n = 0;
            while (n < 6 && t.find()) {
                int h = Integer.parseInt(t.group(1)) % 12 + (t.group(3).equalsIgnoreCase("PM") ? 12 : 0);
                v[n++] = String.format(Locale.ROOT, "%02d:%s", h, t.group(2));
            }
            if (n < 6) continue;
            String[] row = {v[0], v[2], v[3], v[4], v[5]};
            if (!java.util.Arrays.equals(row, java.util.Arrays.stream(row).sorted().toArray(String[]::new))) continue;
            days.put(p[2], ym.atDay(p[2]) + "," + String.join(",", row));
        }
        return days.size() == ym.lengthOfMonth() ? new ArrayList<>(days.values()) : null;
    }

    /** The stored line of day d split into {date, fajr, dhuhr, asr, maghrib, isha}, or null. */
    static String[] row(List<String> lines, LocalDate d) {
        if (lines == null) return null;
        String k = d.toString();
        for (String l : lines) if (l.startsWith(k)) return l.split(",");
        return null;
    }

    static long at(LocalDate d, String hhmm) {
        return d.atTime(LocalTime.parse(hhmm)).atZone(Z).toInstant().toEpochMilli();
    }

    static String hm(long ms) {
        return Instant.ofEpochMilli(ms).atZone(Z).format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT));
    }

    static String addMinutesHm(String hhmm, int mins) {
        return LocalTime.parse(hhmm).plusMinutes(mins).format(DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT));
    }

    private static String p2(long x) { return x < 10 ? "0" + x : "" + x; }

    /** Time left with seconds: "1h 12m 05s", "12m 05s", "05s". */
    static String left(long ms) {
        long s = Math.max(0, ms / 1000), h = s / 3600, m = s / 60 % 60;
        if (h > 0) return h + "h " + p2(m) + "m " + p2(s % 60) + "s";
        if (m > 0) return m + "m " + p2(s % 60) + "s";
        return p2(s) + "s";
    }

    /** Clock-style countdown: "01:12:05" or "12:05". */
    static String leftClock(long ms) {
        long s = Math.max(0, ms / 1000), h = s / 3600, m = s / 60 % 60, sec = s % 60;
        if (h > 0) return p2(h) + ":" + p2(m) + ":" + p2(sec);
        return p2(m) + ":" + p2(sec);
    }

    /** Prayer name; Dhuhr is Jumu'ah on Fridays. */
    static String name(int i, LocalDate d) {
        return i == 1 && d.getDayOfWeek() == DayOfWeek.FRIDAY ? "Jumu'ah" : N[i];
    }

    static String nameAt(int i, long ms) {
        return name(i, Instant.ofEpochMilli(ms).atZone(Z).toLocalDate());
    }

    /**
     * Start of the last third of the night (maghrib to fajr) for the night that is under way or
     * next. Uses neighbouring days when stored, else today's times. 0 if today is unknown.
     */
    static long lastThird(List<String> lines, long now) {
        LocalDate d = Instant.ofEpochMilli(now).atZone(Z).toLocalDate();
        String[] y = row(lines, d.minusDays(1)), t = row(lines, d), n = row(lines, d.plusDays(1));
        if (t == null) return 0;
        long fajr = at(d, t[1]), m, f;
        if (now < fajr) {
            m = at(d.minusDays(1), (y != null ? y : t)[4]);
            f = fajr;
        } else {
            m = at(d, t[4]);
            f = at(d.plusDays(1), (n != null ? n : t)[1]);
        }
        return m + (f - m) * 2 / 3;
    }

    /**
     * Offline Dubai timetable, one line per day like the data branch. Dubai Awqaf: Fajr and Isha at 18.2 degrees, Dhuhr 2 min
     * after the sun crosses the meridian, Maghrib 3 min after sunset, standard Asr. Lands within a minute of the published
     * table (checked against December and the year's extremes), so it is a fallback, not a replacement.
     */
    static List<String> compute(YearMonth ym) {
        final double lat = Math.toRadians(25.2048), lng = 55.2708;
        List<String> out = new ArrayList<>();
        for (int i = 1; i <= ym.lengthOfMonth(); i++) {
            LocalDate d = ym.atDay(i);
            double n = d.toEpochDay() - 10957;                      // days since J2000 at noon UT
            double g = Math.toRadians((357.529 + 0.98560028 * n) % 360), q = (280.459 + 0.98564736 * n) % 360;
            double sl = Math.toRadians((q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g)) % 360), ob = Math.toRadians(23.439 - 0.00000036 * n);
            double ra = Math.toDegrees(Math.atan2(Math.cos(ob) * Math.sin(sl), Math.cos(sl))) / 15;
            if (ra < 0) ra += 24;
            double eq = q / 15 - ra;
            if (eq > 12) eq -= 24; else if (eq < -12) eq += 24;
            double dec = Math.asin(Math.sin(ob) * Math.sin(sl));
            double noon = (16 - eq - lng / 15) * 60;                // minutes after midnight, UTC+4
            double asr = Math.atan(1 / (1 + Math.tan(Math.abs(lat - dec))));
            out.add(d + "," + hmOf((int) Math.floor(noon - ha(lat, dec, -18.2)))
                    + "," + hmOf((int) Math.ceil(noon) + 2)
                    + "," + hmOf((int) Math.ceil(noon + ha(lat, dec, Math.toDegrees(asr))))
                    + "," + hmOf((int) Math.ceil(noon + ha(lat, dec, -0.833)) + 3)
                    + "," + hmOf((int) Math.floor(noon + ha(lat, dec, -18.2))));
        }
        return out;
    }

    /** Minutes the sun takes from the meridian to reach the given altitude (degrees), at this latitude and declination. */
    private static double ha(double lat, double dec, double altDeg) {
        double c = (Math.sin(Math.toRadians(altDeg)) - Math.sin(lat) * Math.sin(dec)) / (Math.cos(lat) * Math.cos(dec));
        return Math.toDegrees(Math.acos(c)) * 4;
    }

    private static String hmOf(int m) { return String.format(Locale.ROOT, "%02d:%02d", m / 60, m % 60); }

    /** True overnight (after Isha or before Fajr), when the last third is the next thing to happen. */
    static boolean nightNow(List<String> lines, long now) {
        LocalDate d = Instant.ofEpochMilli(now).atZone(Z).toLocalDate();
        String[] t = row(lines, d);
        return t != null && (now < at(d, t[1]) || now >= at(d, t[5]));
    }

    /**
     * Display state for today: {current prayer, next prayer (-1 if tomorrow unknown), next time, current prayer start}, or null.
     */
    static long[] state(List<String> lines, long now) {
        LocalDate d = Instant.ofEpochMilli(now).atZone(Z).toLocalDate();
        String[] r = row(lines, d);
        if (r == null) return null;
        int cur = 4, nx = -1;
        long nt = 0, pt = 0;
        for (int i = 0; i < 5; i++) {
            long t = at(d, r[i + 1]);
            if (t <= now) { cur = i; pt = t; }
            else if (nx < 0) { nx = i; nt = t; }
        }
        if (nx == 0) {
            String[] y = row(lines, d.minusDays(1));
            pt = y != null ? at(d.minusDays(1), y[5]) : d.atStartOfDay(Z).toInstant().toEpochMilli();
        }
        if (nx < 0) {
            String[] n = row(lines, d.plusDays(1));
            if (n != null) { nx = 0; nt = at(d.plusDays(1), n[1]); }
        }
        return new long[]{cur, nx, nt, pt};
    }

    /** What the big countdown on screen is counting to. */
    static final class Phase {
        boolean iqamah;     // true between an azaan and its iqamah
        int idx;            // prayer being counted to
        long azaan, iqamahAt;
        int nextIdx;        // the next azaan (-1 if tomorrow isn't stored yet)
        long nextAzaan;
        long from;          // start of current interval for progress bar

        long target() { return iqamah ? iqamahAt : (nextIdx >= 0 ? azaan : iqamahAt); }
    }

    /** After an azaan the countdown goes to its iqamah; after the iqamah it goes to the next azaan. Null if today is unknown. */
    static Phase phase(List<String> lines, long now, int[] iq) {
        long[] s = state(lines, now);
        if (s == null) return null;
        int cur = (int) s[0], nx = (int) s[1];
        long curAt = s[3];
        long curIqamah = curAt + iq[cur] * 60000L;
        Phase p = new Phase();
        p.nextIdx = nx;
        p.nextAzaan = s[2];
        p.iqamah = now >= curAt && now < curIqamah;
        p.idx = p.iqamah ? cur : (nx >= 0 ? nx : cur);
        p.azaan = p.iqamah ? curAt : (nx >= 0 ? s[2] : curAt);
        p.iqamahAt = p.azaan + iq[p.idx] * 60000L;
        p.from = p.iqamah ? curAt : Math.min(curIqamah, now);
        return p;
    }

    /** When the "before iqamah" reminder fires: never earlier than the azaan itself. */
    static long beforeIqamah(long azaan, int iqMins, int before) {
        return azaan + Math.max(0, iqMins - before) * 60000L;
    }

    /** Start of the last third of the night that ends at Fajr on day d (0 if d is not stored). */
    static long third(List<String> lines, LocalDate d) {
        String[] t = row(lines, d), y = row(lines, d.minusDays(1));
        if (t == null) return 0;
        long m = at(d.minusDays(1), (y != null ? y : t)[4]), f = at(d, t[1]);
        return m + (f - m) * 2 / 3;
    }

    /** Countdown without seconds: "1h 12m", "12m", "<1m". */
    static String leftMin(long ms) {
        long m = Math.max(0, ms / 60000);
        return m < 1 ? "<1m" : m < 60 ? m + "m" : m / 60 + "h " + m % 60 + "m";
    }

    /** Text size (sp) for a widget list row so it fits comfortably. */
    static float lineSize(int wDp) { return Math.max(10f, Math.min(14f, Math.max(40, wDp - 24) / 11.5f)); }

    /** For a widget w x h dp: {prayers shown, text lines that fit}. */
    static int[] fit(int wDp, int hDp, boolean countdown) {
        int lines = Math.max(1, (int) ((hDp - 20) / (lineSize(wDp) * 1.45f)));
        return new int[]{wDp >= 130 ? count(lines, countdown) : 1, lines};
    }

    /** How many prayers a widget with this many text lines shows. */
    static int count(int lines, boolean countdown) { return lines < 4 ? 1 : Math.min(5, lines - (countdown ? 2 : 1)); }

    /** What a widget shows, as {name, "HH:mm", target millis, "1" if it is the next prayer}. Empty only if today is unknown. */
    static List<String[]> upcoming(List<String> lines, long now, int n) {
        LocalDate d = Instant.ofEpochMilli(now).atZone(Z).toLocalDate();
        String[] r = row(lines, d), t = row(lines, d.plusDays(1));
        List<String[]> out = new ArrayList<>();
        if (r == null) return out;
        List<String[]> seq = new ArrayList<>();
        for (int i = 0; i < 5; i++) seq.add(new String[]{name(i, d), r[i + 1], "" + at(d, r[i + 1])});
        if (t != null) for (int i = 0; i < 5; i++) seq.add(new String[]{name(i, d.plusDays(1)), t[i + 1], "" + at(d.plusDays(1), t[i + 1])});
        int nx = 5;
        for (int i = 4; i >= 0; i--) if (at(d, r[i + 1]) > now) nx = i;
        boolean roll = n >= 5 && nx == 5 && t != null;   // after Isha the full list moves on to tomorrow
        int from = roll ? 5 : n >= 5 ? 0 : nx, to = roll ? 10 : n >= 5 ? 5 : Math.min(seq.size(), nx + n);
        for (int k = from; k < to; k++) out.add(new String[]{seq.get(k)[0], seq.get(k)[1], seq.get(k)[2], k == nx ? "1" : "0"});
        if (out.isEmpty()) out.add(new String[]{seq.get(4)[0], seq.get(4)[1], seq.get(4)[2], "0"});
        return out;
    }

    /** Orders events: by time, then kind (so two events at the same time are both handled, in order). */
    static long key(long time, int kind) { return time * 8 + kind; }

    private static long[] pick(long[] best, long time, int kind, int idx, long target, long afterKey) {
        if (key(time, kind) <= afterKey) return best;
        if (best != null && key(best[0], (int) best[1]) <= key(time, kind)) return best;
        return new long[]{time, kind, idx, target};
    }

    /**
     * The first event after `afterKey` (see key): {fireAt, kind, prayer index (5 = last third), prayer time}, or null.
     * Kinds: 0 countdown starts, 1 azaan, 3 daily refresh, 4 reminder before iqamah, 5 iqamah, 6 DND on, 7 DND off.
     */
    static long[] next(List<String> lines, long afterKey, long pre, boolean third, long dndB, long dndA, int[] iq, int before) {
        long[] best = null;
        for (String l : lines) {
            String[] f = l.split(",");
            LocalDate d = LocalDate.parse(f[0]);
            best = pick(best, d.atStartOfDay(Z).toInstant().toEpochMilli() + 5000, 3, 0, 0, afterKey);
            if (third) {
                long q = third(lines, d);
                if (q != 0) {
                    best = pick(best, q - pre, 0, 5, q, afterKey);
                    best = pick(best, q, 1, 5, q, afterKey);
                }
            }
            for (int i = 0; i < 5; i++) {
                long t = at(d, f[i + 1]);
                best = pick(best, t - pre, 0, i, t, afterKey);
                best = pick(best, t, 1, i, t, afterKey);
                if (before > 0) best = pick(best, beforeIqamah(t, iq[i], before), 4, i, t, afterKey);
                best = pick(best, t + iq[i] * 60000L, 5, i, t, afterKey);
                if (dndB > 0) {
                    best = pick(best, t - dndB, 6, i, t, afterKey);
                    best = pick(best, t + dndA, 7, i, t, afterKey);
                }
            }
        }
        return best;
    }

    /**
     * Next audible reminder event after `afterKey`: {fireAt, kind (1=azaan/last-third, 4=before-iqamah, 5=iqamah), idx, prayerTime}, or null.
     * `azMask`, `iqMask`, and `beforeMask` are 5-bit prayer masks (bit i = prayer i enabled).
     */
    static long[] nextRing(List<String> lines, long afterKey, int azMask, boolean ringL3, int iqMask, int[] iq, int before, int beforeMask) {
        long[] best = null;
        for (String l : lines) {
            String[] f = l.split(",");
            LocalDate d = LocalDate.parse(f[0]);
            if (ringL3) {
                long q = third(lines, d);
                if (q != 0) best = pick(best, q, 1, 5, q, afterKey);
            }
            for (int i = 0; i < 5; i++) {
                long t = at(d, f[i + 1]);
                if ((azMask >> i & 1) == 1) best = pick(best, t, 1, i, t, afterKey);
                if (before > 0 && (beforeMask >> i & 1) == 1) best = pick(best, beforeIqamah(t, iq[i], before), 4, i, t, afterKey);
                if ((iqMask >> i & 1) == 1) best = pick(best, t + iq[i] * 60000L, 5, i, t, afterKey);
            }
        }
        return best;
    }

    /** Returns up to `limit` upcoming audible reminder events after `afterKey`. */
    static List<long[]> upcomingRings(List<String> lines, long afterKey, int azMask, boolean ringL3, int iqMask, int[] iq, int before, int beforeMask, int limit) {
        List<long[]> out = new ArrayList<>();
        long k = afterKey;
        for (int n = 0; n < limit; n++) {
            long[] e = nextRing(lines, k, azMask, ringL3, iqMask, iq, before, beforeMask);
            if (e == null) break;
            out.add(e);
            k = key(e[0], (int) e[1]);
        }
        return out;
    }

    /**
     * Next silent/maintenance event after `afterKey`: {fireAt, kind (0=countdown, 1=silent azaan/last-third, 3=daily refresh, 5=silent iqamah, 6/7=DND), idx, prayerTime}, or null.
     * Prayers masked off in `azMask` or `iqMask` still run silently here (countdown notifications, Clock iqamah timer, count-up overlay),
     * and `silentL3` keeps kind 1 at last-third start in Clock-timer mode so the "Starts at..." notification is cleared cleanly.
     */
    static long[] nextSilent(List<String> lines, long afterKey, long pre, boolean third, boolean silentL3, int azMask, int iqMask, long dndB, long dndA, int[] iq) {
        long[] best = null;
        for (String l : lines) {
            String[] f = l.split(",");
            LocalDate d = LocalDate.parse(f[0]);
            best = pick(best, d.atStartOfDay(Z).toInstant().toEpochMilli() + 5000, 3, 0, 0, afterKey);
            if (third) {
                long q = third(lines, d);
                if (q != 0) {
                    best = pick(best, q - pre, 0, 5, q, afterKey);
                    if (silentL3) best = pick(best, q, 1, 5, q, afterKey);
                }
            }
            for (int i = 0; i < 5; i++) {
                long t = at(d, f[i + 1]);
                best = pick(best, t - pre, 0, i, t, afterKey);
                if ((azMask >> i & 1) == 0) best = pick(best, t, 1, i, t, afterKey);
                if ((iqMask >> i & 1) == 0) best = pick(best, t + iq[i] * 60000L, 5, i, t, afterKey);
                if (dndB > 0) {
                    best = pick(best, t - dndB, 6, i, t, afterKey);
                    best = pick(best, t + dndA, 7, i, t, afterKey);
                }
            }
        }
        return best;
    }
}
