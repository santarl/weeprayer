package io.rfsj.weeprayer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;

/**
 * Plays a prayer reminder sound (no vibration) and opens the full-screen alarm page (K).
 * Uses both setFullScreenIntent (for lock screen / screen off) and direct startActivity when
 * "Display over other apps" is allowed (so the reminder page also appears over other apps).
 */
public class L extends Service {
    static volatile boolean running;

    private final Handler h = new Handler(Looper.getMainLooper());
    private MediaPlayer mp;
    private Intent page;                   // the alert as it was shown, so the auto-snooze can ring it again
    private PowerManager.WakeLock wl;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (i == null) { stopSelf(); return START_NOT_STICKY; }
        M.loc(this);
        String title = i.getStringExtra("t"), text = i.getStringExtra("x");
        int color = i.getIntExtra("c", U.ACCENT);
        boolean ring = i.getBooleanExtra("r", true);
        long max = i.getLongExtra("m", 30000);
        long len = ring ? Math.min(30000, max) : Math.min(10000, max);
        if (len < 1000) { stopSelf(); return START_NOT_STICKY; }

        silence();
        h.removeCallbacksAndMessages(null);
        running = true;
        O.hold();

        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.deleteNotificationChannel("ringing");
        nm.cancel(M.ALERT); // clear any prior alert so fullScreenIntent always re-triggers cleanly

        page = new Intent(this, K.class)
                .putExtra("t", title)
                .putExtra("x", text)
                .putExtra("c", color)
                .putExtra("r", ring)
                .putExtra("m", max)
                .putExtra("s", System.currentTimeMillis())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION);

        try {
            Notification n = notification(nm, title, text, color, ring, page);
            if (Build.VERSION.SDK_INT >= 34) startForeground(M.ALERT, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED);
            else startForeground(M.ALERT, n);
        } catch (RuntimeException e) {
            running = false;
            M.alertNote(this, title, text, color, ring, max);
            stopSelf();
            return START_NOT_STICKY;
        }

        PowerManager pm = getSystemService(PowerManager.class);
        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "weeprayer:ring");
        wl.acquire(len + 5000);

        if (Settings.canDrawOverlays(this)) {
            try { startActivity(page); } catch (Exception ignored) {}
        }

        play(ring);
        h.postDelayed(this::finishAlert, len);
        return START_NOT_STICKY;
    }

    private Notification notification(NotificationManager nm, String title, String text, int color, boolean ring, Intent page) {
        NotificationChannel ch = new NotificationChannel("ringing_nv", "Prayer reminder (sound only)", NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null);
        ch.enableVibration(false);
        ch.setVibrationPattern(null);
        ch.setBypassDnd(true);
        nm.createNotificationChannel(ch);

        int reqCode = (int) (System.currentTimeMillis() & 0x7FFF);
        PendingIntent full = PendingIntent.getActivity(this, reqCode, page, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = M.stopIntent(this);
        return new Notification.Builder(this, "ringing_nv")
                .setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(title)
                .setContentText(text)
                .setColor(color)
                .setCategory(ring ? Notification.CATEGORY_ALARM : Notification.CATEGORY_REMINDER)
                .setOngoing(true)
                .setContentIntent(full)
                .setFullScreenIntent(full, true)
                .addAction(new Notification.Action.Builder((Icon) null, ring ? "Stop" : "Dismiss", stop).build())
                .build();
    }

    private void play(boolean ring) {
        Uri u = ring ? M.alarmSound(this) : Settings.System.DEFAULT_NOTIFICATION_URI;
        for (int attempt = 0; attempt < 3 && mp == null; attempt++) {
            try {
                MediaPlayer m = new MediaPlayer();
                m.setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(ring ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
                m.setDataSource(this, u != null ? u : Settings.System.DEFAULT_RINGTONE_URI);
                m.setLooping(ring);
                m.prepare();
                m.start();
                mp = m;
            } catch (Exception e) {
                // A picked sound that no longer plays falls back to the default alarm, then the ringtone.
                u = ring && attempt == 0 ? Settings.System.DEFAULT_ALARM_ALERT_URI : Settings.System.DEFAULT_RINGTONE_URI;
            }
        }
    }

    private void silence() {
        if (mp != null) { try { mp.stop(); } catch (Exception ignored) {} mp.release(); mp = null; }
        if (wl != null && wl.isHeld()) wl.release();
        running = false;
    }

    private void finishAlert() {
        if (M.on(this, "asn", false) && page != null) { M.snooze(this, page); return; } // nobody acted: snooze like the slide does
        silence();
        O.release();
        K.closeCurrent();
        stopForeground(Service.STOP_FOREGROUND_REMOVE);
        getSystemService(NotificationManager.class).cancel(M.ALERT);
        stopSelf();
    }

    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        silence();
        K.closeCurrent();
        super.onDestroy();
    }
}
