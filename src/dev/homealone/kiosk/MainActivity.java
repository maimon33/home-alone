package dev.homealone.kiosk;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Date;

/** The dashboard: clock and weather on the left, one big call button per person on the right. */
public class MainActivity extends Activity {
    private static final int BG = 0xFF0E1614, TEXT = 0xFFF4F1E8, DIM = 0xFF9DB0AA, ACCENT = 0xFF1F6F5C;
    private static int wrongPins;
    private static long pinBlockedUntil;

    private final App app = App.me;
    private final Button[] call = new Button[2];
    private TextView clock, date, now, days, notice;
    private int taps;
    private long lastTap, lastCall;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            Date d = new Date();
            clock.setText(DateFormat.getTimeFormat(MainActivity.this).format(d));
            date.setText(DateFormat.format("EEEE, d MMMM", d));
            app.main.postDelayed(this, 5000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(BG);
        root.setPadding(dp(28), dp(20), dp(28), dp(20));

        LinearLayout left = column();
        left.setGravity(Gravity.CENTER_VERTICAL);
        clock = text(left, 84, TEXT);
        clock.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                long t = SystemClock.elapsedRealtime();
                taps = t - lastTap < 800 ? taps + 1 : 1;
                lastTap = t;
                if (taps >= 7) { taps = 0; ownerEntry(); }
            }
        });
        date = text(left, 22, DIM);
        now = text(left, 34, TEXT);
        now.setPadding(0, dp(24), 0, dp(4));
        days = text(left, 19, DIM);
        days.setLineSpacing(dp(4), 1);
        notice = text(left, 16, TEXT);
        notice.setPadding(0, dp(18), dp(12), 0);
        root.addView(left, new LinearLayout.LayoutParams(0, -1, 1));

        LinearLayout right = column();
        for (int i = 0; i < 2; i++) {
            final int who = i;
            call[i] = button("", 34, new View.OnClickListener() {
                @Override public void onClick(View v) { call(who); }
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, 1);
            p.setMargins(0, i == 0 ? 0 : dp(8), 0, i == 0 ? dp(8) : 0);
            right.addView(call[i], p);
        }
        root.addView(right, new LinearLayout.LayoutParams(0, -1, 1));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        app.ui = this;
        app.unlocked = false; // coming back always locks again
        app.inMeet = false;
        GuardService.updateOverlay();
        hideBars();
        app.main.removeCallbacks(tick);
        tick.run();
        render();
    }

    @Override protected void onPause() {
        app.main.removeCallbacks(tick);
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (app.ui == this) app.ui = null;
        super.onDestroy();
    }

    @Override public void onBackPressed() { }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) hideBars();
    }

    private void hideBars() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    void render() {
        for (int i = 0; i < 2; i++) {
            String name = app.prefs.getString("name" + i, "");
            call[i].setText(name.isEmpty() ? "Not set" : "Call " + name);
            call[i].setEnabled(!name.isEmpty());
        }
        now.setText(app.weatherNow);
        days.setText(app.weatherDays);
        notice.setText(!app.prefs.contains("pin") ? "Tap the clock 7 times to set up."
            : !Meet.installed(this, Meet.PACKAGE) ? "Google Meet isn't installed on this tablet yet."
            : !app.guardOn() ? "The kiosk lock is off. Tap the clock 7 times to turn it on." : "");
    }

    private void call(int who) {
        long t = SystemClock.elapsedRealtime();
        if (t - lastCall < 3000) return; // a double tap must not start two calls
        lastCall = t;
        app.inMeet = true; // before Meet opens, so the guard lets its prompts through
        Meet.Result r = Meet.call(this, app.prefs.getString("address" + who, ""));
        if (r == Meet.Result.NOT_INSTALLED) {
            app.inMeet = false;
            toast("Google Meet isn't installed on this tablet.");
        } else {
            GuardService.updateOverlay();
            if (r == Meet.Result.OPENED) toast("Choose " + app.prefs.getString("name" + who, "") + " in Meet.");
        }
    }

    // ---- the owner's way in: seven taps on the clock, then the PIN ----

    private void ownerEntry() {
        final String pin = app.prefs.getString("pin", "");
        if (pin.isEmpty()) { openSettings(); return; }
        if (SystemClock.elapsedRealtime() < pinBlockedUntil) { toast("Too many wrong PINs. Wait a minute."); return; }
        final StringBuilder typed = new StringBuilder();
        LinearLayout box = column();
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        final TextView shown = text(box, 26, TEXT);
        shown.setText(" ");
        GridLayout keys = new GridLayout(this);
        keys.setColumnCount(3);
        box.addView(keys, new LinearLayout.LayoutParams(-2, -2));
        final AlertDialog d = new AlertDialog.Builder(this).setTitle("Enter the PIN").setView(box)
            .setNegativeButton("Cancel", null).create();
        for (final String k : new String[] {"1", "2", "3", "4", "5", "6", "7", "8", "9", "Clear", "0", "OK"}) {
            keys.addView(button(k, 18, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (k.equals("OK")) {
                        d.dismiss();
                        if (typed.toString().equals(pin)) { wrongPins = 0; openSettings(); return; }
                        if (++wrongPins >= 5) { wrongPins = 0; pinBlockedUntil = SystemClock.elapsedRealtime() + 60_000; }
                        toast("Wrong PIN");
                        return;
                    }
                    if (k.equals("Clear")) typed.setLength(0); else if (typed.length() < 12) typed.append(k);
                    shown.setText(typed.length() == 0 ? " " : typed.toString().replaceAll(".", "\u2022"));
                }
            }));
        }
        d.show();
    }

    private void openSettings() { startActivity(new Intent(this, SettingsActivity.class)); }

    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_LONG).show(); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(LinearLayout parent, int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        parent.addView(t);
        return t;
    }

    private Button button(String label, int sp, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(sp);
        b.setTextColor(TEXT);
        b.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        b.setOnClickListener(l);
        return b;
    }
}
