package tv.sassyweather;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;
import java.util.TimeZone;

/** Persisted native-TV settings and the time-aware lighting policy. */
final class DashboardPrefs {
    /** The one time zone for the clock and the Auto lighting schedule, so the two can never disagree. */
    static final TimeZone ZONE = TimeZone.getTimeZone("Asia/Kolkata");
    static final String FILE = "dashboard";
    static final String MODE = "lightingMode", AUTO = "auto", DAY = "day", EVENING = "evening", NIGHT = "night", SLEEP = "sleep";
    static final String INTENSITY = "intensity", CLOCK = "clock", SPEED = "speed", GLASS = "glass";
    static final String RANDOM = "random", ANIMATION = "animation", HIDE_SLEEP = "hideSleep";

    static SharedPreferences get(Context c) {
        SharedPreferences prefs = c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        // One-time migration: discard a stale Day/Evening/Night value from builds made before
        // Automatic scheduling had an explicit manual-override flag.
        if (!prefs.getBoolean("scheduleV3", false)) {
            prefs.edit().putBoolean("scheduleV3", true).putBoolean("manualLighting", false)
                    .putString(MODE, AUTO).commit();
        }
        return prefs;
    }
    /** Old installs have no manual flag: deliberately default those back to Automatic. */
    static String mode(Context c) {
        SharedPreferences p = get(c);
        return p.getBoolean("manualLighting", false) ? p.getString(MODE, AUTO) : AUTO;
    }
    static String resolvedMode(Context c) {
        String selected = mode(c);
        if (!AUTO.equals(selected)) return selected;
        Calendar now = Calendar.getInstance(ZONE);
        int hour = now.get(Calendar.HOUR_OF_DAY);
        if (hour >= 6 && hour < 18) return DAY;      // 06:00-17:59
        if (hour >= 18 && hour < 21) return EVENING; // 18:00-20:59
        if (hour >= 21 && hour < 23) return NIGHT;   // 21:00-22:59
        return SLEEP;                                // 23:00-05:59
    }
    static float intensity(Context c) { return get(c).getFloat(INTENSITY, 1f); }
    static float clock(Context c) { return get(c).getFloat(CLOCK, 1f); }
    static float speed(Context c) { return get(c).getFloat(SPEED, 1f); }
    static float glass(Context c) { return get(c).getFloat(GLASS, 1f); }
}
