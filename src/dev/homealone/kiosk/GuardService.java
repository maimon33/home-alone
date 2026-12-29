package dev.homealone.kiosk;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;

/**
 * The kiosk lock. Fire OS doesn't allow real device-owner kiosk mode or a replacement home screen,
 * so this watches which app comes to the front and puts the dashboard back when it isn't an allowed one.
 */
public class GuardService extends AccessibilityService {
    private static GuardService running;
    private View overlay;

    @Override protected void onServiceConnected() {
        running = this;
        App.me.showDashboard(); // also covers start-up after a reboot
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        App app = App.me;
        if (app.unlocked || e.getPackageName() == null) return;
        String pkg = e.getPackageName().toString();
        if (pkg.equals(getPackageName()) || pkg.equals("android") || pkg.equals(keyboard())) return;
        if (pkg.equals("com.android.systemui")) {
            // Notification shade, quick settings, recent apps.
            sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS));
            return;
        }
        if (pkg.equals(Meet.PACKAGE)) { // our call, or an incoming one
            app.inMeet = true;
            updateOverlay();
            return;
        }
        if (app.inMeet && (pkg.equals("com.google.android.gms") || pkg.endsWith(".packageinstaller")
            || pkg.endsWith(".permissioncontroller"))) return;
        app.showDashboard();
    }

    private String keyboard() {
        String id = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return id == null ? "" : id.split("/")[0];
    }

    /** While Meet is in front, floats a button that leads back to the dashboard. */
    static void updateOverlay() {
        GuardService s = running;
        if (s == null) return;
        WindowManager wm = (WindowManager) s.getSystemService(WINDOW_SERVICE);
        if (App.me.inMeet && s.overlay == null) {
            Button b = new Button(s);
            b.setText("Back");
            b.setAlpha(0.8f);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { App.me.showDashboard(); }
            });
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
            p.gravity = Gravity.TOP | Gravity.START;
            wm.addView(b, p);
            s.overlay = b;
        } else if (!App.me.inMeet && s.overlay != null) {
            wm.removeView(s.overlay);
            s.overlay = null;
        }
    }

    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(Intent i) {
        if (overlay != null) ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(overlay);
        overlay = null;
        running = null;
        return super.onUnbind(i);
    }
}
