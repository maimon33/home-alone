package dev.homealone.kiosk;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** The owner's screen, behind the PIN. */
public class SettingsActivity extends Activity {
    private final App app = App.me;
    private final EditText[] name = new EditText[2], address = new EditText[2];
    private LinearLayout form;
    private EditText city, pin;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        form.setPadding(pad, pad / 2, pad, pad);
        for (int i = 0; i < 2; i++) {
            name[i] = field("Person " + (i + 1) + ": name", "name" + i, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
            address[i] = field("Person " + (i + 1) + ": phone number with country code, or Google email", "address" + i,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        }
        city = field("City, for the weather", "city", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        pin = field("PIN for this screen, 4 to 12 digits", "pin", InputType.TYPE_CLASS_NUMBER);
        button("Save", new View.OnClickListener() { @Override public void onClick(View v) { save(); } });
        status = label("");
        button("Allow access to contacts", new View.OnClickListener() {
            @Override public void onClick(View v) {
                app.unlocked = true;
                requestPermissions(new String[] {Manifest.permission.READ_CONTACTS}, 1);
            }
        });
        button("Kiosk lock on or off", new View.OnClickListener() {
            @Override public void onClick(View v) { leave(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        });
        button("Tablet settings", new View.OnClickListener() {
            @Override public void onClick(View v) { leave(new Intent(Settings.ACTION_SETTINGS)); }
        });
        button("Leave to the Fire home screen", new View.OnClickListener() {
            @Override public void onClick(View v) { leave(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); }
        });
        ScrollView s = new ScrollView(this);
        s.addView(form);
        setContentView(s);
    }

    @Override protected void onResume() {
        super.onResume();
        status.setText("Google Play services: " + yes(Meet.installed(this, "com.google.android.gms"))
            + "\nGoogle Meet: " + yes(Meet.installed(this, Meet.PACKAGE))
            + "\nContacts access: " + (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED ? "allowed" : "not allowed")
            + "\nKiosk lock: " + (app.guardOn() ? "on" : "off"));
    }

    private static String yes(boolean b) { return b ? "installed" : "not installed"; }

    private void save() {
        SharedPreferences.Editor e = app.prefs.edit();
        for (int i = 0; i < 2; i++) {
            String n = value(name[i]), a = value(address[i]);
            if (n.isEmpty() != a.isEmpty()) { toast("Person " + (i + 1) + " needs both a name and a phone number or email."); return; }
            if (!a.isEmpty() && !Meet.isPhone(a) && !Meet.isEmail(a)) { toast("Person " + (i + 1) + ": that isn't a phone number or email."); return; }
            e.putString("name" + i, n).putString("address" + i, a);
        }
        if (!value(pin).matches("[0-9]{4,12}")) { toast("The PIN needs 4 to 12 digits."); return; }
        e.putString("pin", value(pin)).apply();
        final String c = value(city);
        if (c.isEmpty() || c.equals(app.prefs.getString("city", ""))) { toast("Saved"); return; }
        new Thread("city") {
            @Override public void run() {
                final String error = app.setCity(c);
                app.main.post(new Runnable() { @Override public void run() { toast(error == null ? "Saved" : error); } });
            }
        }.start();
    }

    private void leave(Intent i) {
        app.unlocked = true;
        startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private static String value(EditText t) { return t.getText().toString().trim(); }

    private void toast(String m) { Toast.makeText(app, m, Toast.LENGTH_LONG).show(); }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setPadding(0, 24, 0, 0);
        form.addView(t);
        return t;
    }

    private EditText field(String label, String key, int type) {
        label(label);
        EditText t = new EditText(this);
        t.setInputType(type);
        t.setText(app.prefs.getString(key, ""));
        form.addView(t);
        return t;
    }

    private void button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        form.addView(b);
    }
}
