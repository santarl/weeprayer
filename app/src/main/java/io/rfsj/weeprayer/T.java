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
        if (M.TEST.equals(a)) { M.cancelNote(c); M.alert(c, "Test reminder", "Your before-iqamah reminder sounds like this", M.col(2), M.rings(c, "rir"), 30000); return; }
        if (M.SDU.equals(a)) { M.sdUndo(c, i); return; }
        if (M.SD.equals(a) || M.SDL.equals(a) || M.SDP.equals(a)) {
            final PendingResult r = goAsync();
            if (M.SD.equals(a)) M.sdOpen(c, r::finish); else if (M.SDP.equals(a)) M.sdPoll(c, r::finish); else M.sdLeft(c, r::finish);
            return;
        }
        if (M.MINUTE.equals(a)) { W.render(c); return; }

        if (M.EVT_RING.equals(a) || M.EVT.equals(a)) {
            int k = i.getIntExtra("k", 2);
            if (k == 2) {
                final PendingResult r = goAsync();
                new Thread(() -> {
                    try { M.refresh(c); M.after(c); } finally { r.finish(); }
                }).start();
                return;
            }
            String n = i.getStringExtra("n");
            int p = i.getIntExtra("p", 0);
            boolean third = p == 5;
            long target = i.getLongExtra("t", 0), now = System.currentTimeMillis();
            long fireAt = i.getLongExtra("e", now);
            long key = P.key(fireAt, k);
            long iqAt = third ? 0 : target + M.iq(c, p) * 60000L;
            boolean fresh = (now - fireAt < M.STALE) || (k == 1 && !third && now < iqAt);

            if (M.EVT_RING.equals(a)) {
                M.sp(c).edit().putLong("rk", Math.max(key, M.sp(c).getLong("rk", 0))).commit();
                M.scheduleRing(c);
            }

            if (k == 0) {
                long left = target - now;
                if (left >= 10000) {
                    if (M.clockTimer(c)) {
                        M.timer(c, n, (int) (left / 1000), 1);
                        // Clock apps that keep counting up after zero: clear it once the iqamah window ends
                        if (M.on(c, "dt", true)) M.armDismiss(c, 2, target + (third ? 10 : M.iq(c, p)) * 60000L + 2500);
                    }
                    if (third || M.on(c, "np", true))
                        M.note(c, n, (third ? "Starts at " : "Azaan at ") + M.fmt(c, P.hm(target)), target, left, M.col(p));
                }
            } else if (k == 1) {
                if (!third && M.on(c, "ti", true) && iqAt > now)
                    M.note(c, n + " Iqamah", "Iqamah at " + M.fmt(c, P.hm(iqAt)), iqAt, iqAt - now, M.col(p));
                else M.cancelNote(c);
                if (!third && M.clockTimer(c) && M.on(c, "ip", false) && iqAt - now >= 10000)
                    M.timer(c, n + " Iqamah", (int) ((iqAt - now) / 1000), 2);
                if (fresh && !M.clockTimer(c) && (third ? M.on(c, "l3r", false) : M.on(c, "az", true) && M.prayerOn(c, p)))
                    M.alert(c, third ? "Last third of the night" : n + " Azaan",
                            third ? "It has started" : "Iqamah at " + M.fmt(c, P.hm(iqAt)), M.col(p),
                            M.rings(c, "azr"), third ? 30000 : iqAt - now);
            } else if (k == 4) {
                long left = iqAt - now;
                if (fresh && left > 0 && M.beforeIq(c) > 0 && M.prayerOn(c, p))
                    M.alert(c, n + " Iqamah in " + Math.max(1, Math.round(left / 60000f)) + " min",
                            "Iqamah at " + M.fmt(c, P.hm(iqAt)), M.col(p), M.rings(c, "rir"), left);
            } else if (k == 5) {
                M.stopAlert(c);
                if (fresh && !third && M.on(c, "iqa", false) && M.prayerOn(c, p))
                    M.alert(c, n + " Iqamah", "Iqamah is now", M.col(p), M.rings(c, "iqar"), 30000);
                long upEnd = iqAt + M.val(c, "cum", 40, 1, 180) * 60000L;
                if (!third && M.on(c, "cu", true) && now < upEnd) {   // the alarm, if any, hides the overlay while it rings
                    O.showUp(c, target, upEnd, M.col(p), n, M.on(c, "iqa", false) && M.prayerOn(c, p) && fresh);
                    if (M.on(c, "ti", true) || M.on(c, "ov", false))   // replaces the iqamah countdown notification; carries the overlay's Dismiss
                        M.note(c, "Since " + n + " azaan", "Counting up since the azaan", target, upEnd - now, M.col(p), true);
                }
            } else if (k == 6) {
                long until = target + M.val(c, "dnda", 35, 1, 120) * 60000L;
                M.dndOn(c, until);
                if (!third) M.sdArm(c, iqAt, until);
            } else if (k == 7) {
                M.dndOff(c);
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
}
