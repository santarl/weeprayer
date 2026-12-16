package io.rfsj.weeprayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class T extends BroadcastReceiver {
    @Override public void onReceive(final Context c, Intent i) {
        M.loc(c);
        String a = i.getAction();
        if (M.STOP.equals(a)) { M.stopAlert(c); O.drop(); return; }
        if (M.paused(c)) {
            if (M.MINUTE.equals(a)) W.render(c); // the widget only displays times, so it stays live
            else M.after(c);
            return;
        }
        if (M.SNOOZE.equals(a)) {
            M.alert(c, i.getStringExtra("t"), i.getStringExtra("x"), i.getIntExtra("c", 0), i.getBooleanExtra("r", true), i.getLongExtra("m", 30000));
            return;
        }
        if (M.OVD.equals(a)) { O.end(); M.cancelNote(c); return; }
        if (M.DISMISS.equals(a)) { M.dismissTimers(c); return; }
        if (M.TEST.equals(a)) { M.cancelNote(c); M.alert(c, "Test reminder", "Your alarm reminder sounds like this", M.col(2), true, 30000); return; }
        if (M.SDU.equals(a)) { M.sdUndo(c, i); return; }
        if (M.SD.equals(a) || M.SDL.equals(a) || M.SDP.equals(a)) {
            final PendingResult r = goAsync();
            if (M.SD.equals(a)) M.sdOpen(c, r::finish); else if (M.SDP.equals(a)) M.sdPoll(c, r::finish); else M.sdLeft(c, r::finish);
            return;
        }
        if (M.MINUTE.equals(a)) { W.render(c); return; }

        if (M.EVT_RING.equals(a) || M.EVT.equals(a)) {
            long[] e = i.getLongArrayExtra("ev");           // see P.nextEvent
            if (e == null || e.length < 11) { M.after(c); return; }   // armed by an older version: arm it again
            int slot = (int) e[1], p = (int) e[2], type = (int) e[6], anchor = (int) e[7], dir = (int) e[8], min = (int) e[9];
            if (slot == P.SLOT_DAY) {
                final PendingResult r = goAsync();
                new Thread(() -> {
                    try { M.refresh(c); M.after(c); } finally { r.finish(); }
                }).start();
                return;
            }
            boolean third = p == 5;
            long fireAt = e[0], target = e[3], at = e[4], end = e[5], now = System.currentTimeMillis();
            long key = P.ekey(fireAt, slot);
            long iqAt = third ? 0 : target + M.iq(c, p) * 60000L;
            // late is fine inside its window, and an azaan-time reminder that arrives late still counts until the iqamah
            boolean fresh = (now - fireAt < M.STALE) || now < end
                    || (!third && anchor == Q.AZAAN && (min == 0 || dir == Q.AFTER) && now < iqAt);

            if (M.EVT_RING.equals(a)) {
                M.sp(c).edit().putLong("rk2", Math.max(key, M.sp(c).getLong("rk2", 0))).commit();
                M.scheduleRing(c);
            }

            if (slot >= P.SLOT_DND_ON) {
                if (slot < P.SLOT_DND_OFF) {
                    long until = target + M.val(c, "dnda", 35, 1, 120) * 60000L;
                    M.dndOn(c, until);
                    if (!third) M.sdArm(c, iqAt, until);
                } else {
                    M.dndOff(c);
                }
            } else if (fresh && !Q.muted(c, p)) {      // muted once from Home
                pill(c, p, type, anchor, dir, min, e[10] == 1, target, at, end, iqAt, now);
            }

            if (M.EVT_RING.equals(a)) {
                M.dndOff(c);
                W.all(c);
                M.keep(c);
            } else {
                M.afterSilent(c, key);
            }
            return;
        }

        M.after(c);
    }

    /** What a pill does when it fires. at = the anchor (azaan, iqamah or the last third's start), end = where its window ends. */
    private static void pill(Context c, int p, int type, int anchor, int dir, int min, boolean live,
                             long target, long at, long end, long iqAt, long now) {
        boolean third = p == 5, iqamah = anchor == Q.IQAMAH;
        String n = third ? "Last third" : P.nameAt(p, target);
        String head = iqamah ? n + " Iqamah" : n;                 // what a countdown is titled
        String when = (iqamah ? "Iqamah at " : third ? "Starts at " : "Azaan at ") + M.fmt(c, P.hm(at));
        long left = at - now;
        int col = M.col(p);
        if (type == Q.NOTIF && live) {
            if (left >= 10000) M.note(c, head, when, at, left, col, false, false);
        } else if (type == Q.NOTIF || type == Q.ALARM) {
            // the ring lasts until the next thing it announces: the iqamah for an azaan alarm, else 30 seconds
            long max = dir == Q.BEFORE && left > 0 ? left : !third && !iqamah && iqAt > now ? iqAt - now : 30000;
            String title, text;
            if (min == 0) {
                title = third ? "Last third of the night" : iqamah ? n + " Iqamah" : n + " Azaan";
                text = third ? "It has started" : iqamah ? "Iqamah is now" : "Iqamah at " + M.fmt(c, P.hm(iqAt));
            } else if (dir == Q.BEFORE) {
                title = head + (third ? " starts" : "") + " in " + Math.max(1, Math.round(left / 60000f)) + " min";
                text = when;
            } else {
                title = n + ": " + min + " min since " + (iqamah ? "iqamah" : third ? "start" : "azaan");
                text = when.replace(" at ", " was at ");
            }
            M.alert(c, title, text, col, type == Q.ALARM, max);
        } else if (type == Q.OVERLAY) {
            if (dir == Q.BEFORE) {
                if (left >= 10000) M.note(c, head, when, at, left, col, false, true);
            } else if (end > now) {
                O.showUp(c, target, end, col, n, L.running);          // an alarm that is ringing hides it until it ends
                M.note(c, "Since " + n + " azaan", "Counting up since the azaan", target, end - now, col, true, true);
            }
        } else if (type == Q.CLOCK) {
            int slot = iqamah ? 2 : 1;
            if (dir == Q.BEFORE) {
                if (left < 10000) return;
                M.timer(c, head, (int) (left / 1000), slot);
                // Clock apps that keep counting up after zero: clear it once the iqamah window ends
                if (!iqamah && M.on(c, "dt", true)) M.armDismiss(c, 2, target + (third ? 10 : M.iq(c, p)) * 60000L + 2500);
            } else if (end - now >= 10000) {
                M.timer(c, head, (int) ((end - now) / 1000), slot);
            }
        }
    }
}
