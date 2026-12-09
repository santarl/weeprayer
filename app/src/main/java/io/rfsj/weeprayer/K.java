package io.rfsj.weeprayer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;

/** Full-screen alarm page: shows over the lock screen or other apps with a clear Stop button. */
public class K extends Activity {
    private static WeakReference<K> current;

    private TextView badge, title, text, clock, stop;
    private boolean autoCloseWithService;

    static void closeCurrent() {
        WeakReference<K> ref = current;
        if (ref == null) return;
        K k = ref.get();
        if (k != null && !k.isFinishing()) {
            k.runOnUiThread(() -> {
                if (!k.isFinishing()) k.finishAndRemoveTask();
            });
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        M.loc(this);
        current = new WeakReference<>(this);
        wakeScreen();
        getWindow().setStatusBarColor(U.BG);
        getWindow().setNavigationBarColor(U.BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(U.BG);
        root.setPadding(U.dp(this, 24), U.dp(this, 28), U.dp(this, 24), U.dp(this, 28));

        LinearLayout card = U.card(this);
        card.setGravity(Gravity.CENTER);
        card.setPadding(U.dp(this, 24), U.dp(this, 32), U.dp(this, 24), U.dp(this, 28));

        badge = U.pill(this, "PRAYER REMINDER", U.ACCENT_SOFT, 0, U.ACCENT_TXT, 11f);
        badge.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(-2, -2);
        bLp.bottomMargin = U.dp(this, 18);
        card.addView(badge, bLp);

        clock = U.txt(this, "", 16f, U.TXT_MUTED, true);
        clock.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        clock.setGravity(Gravity.CENTER);
        clock.setPadding(0, 0, 0, U.dp(this, 10));
        card.addView(clock, new LinearLayout.LayoutParams(-1, -2));

        title = U.txt(this, "", 30f, U.TXT, true);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title, new LinearLayout.LayoutParams(-1, -2));

        text = U.txt(this, "", 17f, U.TXT_DIM, false);
        text.setGravity(Gravity.CENTER);
        text.setPadding(0, U.dp(this, 10), 0, U.dp(this, 36));
        card.addView(text, new LinearLayout.LayoutParams(-1, -2));

        stop = U.actionBtn(this, "STOP", true, v -> {
            M.stopAlert(this);
            finishAndRemoveTask();
        });
        stop.setTextSize(20f);
        stop.setPadding(0, U.dp(this, 20), 0, U.dp(this, 20));
        card.addView(stop, new LinearLayout.LayoutParams(-1, -2));

        root.addView(card, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        show(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        wakeScreen();
        show(i);
    }

    private void wakeScreen() {
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
    }

    private void show(Intent i) {
        if (i == null) return;
        int color = i.getIntExtra("c", U.TXT);
        boolean ring = i.getBooleanExtra("r", true);
        autoCloseWithService = i.getBooleanExtra("w", true);
        title.setText(i.getStringExtra("t"));
        text.setText(i.getStringExtra("x"));
        title.setTextColor(color);
        clock.setText(M.fmt(this, P.hm(System.currentTimeMillis())));
        stop.setText(ring ? "STOP" : "DISMISS");
    }

    final Runnable watch = new Runnable() {
        @Override public void run() {
            if (autoCloseWithService && !L.running) {
                finishAndRemoveTask();
                return;
            }
            clock.setText(M.fmt(K.this, P.hm(System.currentTimeMillis())));
            title.postDelayed(this, 500);
        }
    };

    @Override protected void onResume() {
        super.onResume();
        current = new WeakReference<>(this);
        title.removeCallbacks(watch);
        title.postDelayed(watch, 1000);
    }

    @Override protected void onPause() {
        super.onPause();
        title.removeCallbacks(watch);
    }

    @Override protected void onDestroy() {
        title.removeCallbacks(watch);
        if (current != null && current.get() == this) current = null;
        super.onDestroy();
    }
}
