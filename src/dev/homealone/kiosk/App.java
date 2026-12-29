package dev.homealone.kiosk;

import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import org.json.JSONArray;
import org.json.JSONObject;

/** Settings, weather and kiosk state: everything that must outlive the screen. */
public class App extends Application {
    static App me;
    final Handler main = new Handler(Looper.getMainLooper());
    SharedPreferences prefs;
    MainActivity ui;
    /** The owner has left the kiosk on purpose. Returning to the dashboard locks it again. */
    boolean unlocked;
    /** Google Meet is in front, for a call made here or one that came in. */
    boolean inMeet;
    volatile String weatherNow = "", weatherDays = "";
    private Thread weather;

    @Override public void onCreate() {
        super.onCreate();
        me = this;
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        weather = new Thread("weather") {
            @Override public void run() {
                while (true) {
                    boolean ok = loadWeather();
                    try { Thread.sleep(ok ? 30 * 60_000L : 60_000L); } catch (InterruptedException wakeUp) { }
                }
            }
        };
        weather.setDaemon(true);
        weather.start();
    }

    /** Called off the main thread. Returns null, or a message for the person. */
    String setCity(String name) {
        try {
            JSONArray found = new JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=1&name="
                + URLEncoder.encode(name, "UTF-8"))).optJSONArray("results");
            if (found == null || found.length() == 0) return "Couldn't find that city. The other settings are saved.";
            JSONObject p = found.getJSONObject(0);
            prefs.edit().putString("city", p.getString("name"))
                .putString("lat", String.valueOf(p.getDouble("latitude")))
                .putString("lon", String.valueOf(p.getDouble("longitude"))).apply();
            weather.interrupt();
            return null;
        } catch (Exception e) {
            return "Couldn't look up the city. Check the internet connection. The other settings are saved.";
        }
    }

    private boolean loadWeather() {
        String lat = prefs.getString("lat", null), lon = prefs.getString("lon", null);
        if (lat == null || lon == null) return true;
        try {
            JSONObject r = new JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=4"));
            String now = Weather.now(r), days = Weather.days(r);
            weatherNow = now;
            weatherDays = days;
            main.post(new Runnable() { @Override public void run() { if (ui != null) ui.render(); } });
            return true;
        } catch (Exception e) {
            return false; // the last known weather stays on screen
        }
    }

    void showDashboard() {
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    boolean guardOn() {
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName us = new ComponentName(this, GuardService.class);
        return on != null && (on.contains(us.flattenToString()) || on.contains(us.flattenToShortString()));
    }

    private static String get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(15_000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0 && b.size() < 1 << 20) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }
}
