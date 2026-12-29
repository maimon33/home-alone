package dev.homealone.kiosk;

import java.text.SimpleDateFormat;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Reads Open-Meteo answers. */
final class Weather {
    static String now(JSONObject r) throws Exception {
        JSONObject c = r.getJSONObject("current");
        return Math.round(c.getDouble("temperature_2m")) + "\u00B0  " + describe(c.getInt("weather_code"));
    }

    static String days(JSONObject r) throws Exception {
        JSONObject d = r.getJSONObject("daily");
        JSONArray t = d.getJSONArray("time"), hi = d.getJSONArray("temperature_2m_max"),
            lo = d.getJSONArray("temperature_2m_min"), code = d.getJSONArray("weather_code");
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            String day = i == 0 ? "Today" : new SimpleDateFormat("EEE", Locale.US)
                .format(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(t.getString(i)));
            if (i > 0) b.append('\n');
            b.append(day).append("   ").append(Math.round(hi.getDouble(i))).append("\u00B0 / ")
                .append(Math.round(lo.getDouble(i))).append("\u00B0   ").append(describe(code.getInt(i)));
        }
        return b.toString();
    }

    static String describe(int c) {
        if (c == 0) return "Clear";
        if (c <= 2) return "Partly cloudy";
        if (c == 3) return "Cloudy";
        if (c <= 48) return "Fog";
        if (c <= 57) return "Drizzle";
        if (c <= 67) return "Rain";
        if (c <= 77) return "Snow";
        if (c <= 82) return "Showers";
        if (c <= 86) return "Snow showers";
        return "Thunderstorm";
    }
}
