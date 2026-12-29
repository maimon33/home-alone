package dev.homealone.kiosk;

import org.json.JSONObject;

/** Plain checks for the parts that need no tablet. Run with ./build.sh. */
public class LogicTest {
    public static void main(String[] a) throws Exception {
        JSONObject r = new JSONObject("{\"current\":{\"temperature_2m\":17.6,\"weather_code\":2},\"daily\":{"
            + "\"time\":[\"2026-12-29\",\"2026-12-30\"],\"weather_code\":[61,0],"
            + "\"temperature_2m_max\":[18.4,20.5],\"temperature_2m_min\":[9.5,-0.6]}}");
        eq("18\u00B0  Partly cloudy", Weather.now(r));
        eq("Today   18\u00B0 / 10\u00B0   Rain\nWed   21\u00B0 / -1\u00B0   Clear", Weather.days(r));
        eq(true, Meet.isPhone("+1 (212) 555-0100"));
        eq("+12125550100", Meet.digits("+1 (212) 555-0100"));
        eq(false, Meet.isPhone("someone@example.com"));
        eq(true, Meet.isEmail("someone@example.com"));
        eq(false, Meet.isEmail("someone"));
        System.out.println("LogicTest passed");
    }
    private static void eq(Object want, Object got) {
        if (!want.equals(got)) throw new AssertionError("wanted " + want + " but got " + got);
    }
}
