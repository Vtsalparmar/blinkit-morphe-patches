package dev.vtsal.blinkit.extension;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
public final class RuntimePreferences {
    private static volatile SharedPreferences prefs;
    private RuntimePreferences() {}
    public static void install(Application a) {
        if (prefs == null) prefs = a.getSharedPreferences("blinkit_community_runtime", Context.MODE_PRIVATE);
    }
    public static boolean enabled(String key) {
        SharedPreferences p = prefs;
        boolean defaultValue = !"cart_value".equals(key) && !"hide_district".equals(key) && !"spending_dashboard".equals(key);
        return p == null ? defaultValue : p.getBoolean(key, defaultValue);
    }
    public static void set(Context c, String key, boolean value) {
        SharedPreferences p = c.getSharedPreferences("blinkit_community_runtime", Context.MODE_PRIVATE);
        p.edit().putBoolean(key, value).apply(); prefs = p;
        if ("cart_value".equals(key)) LiveCartValue.changed();
        if ("spending_dashboard".equals(key)) {
            if(!value)SpendingHistoryCapture.reset();
            NativeHistorySync.preferenceChanged(value);
        }
    }
    public static boolean haptics() { return enabled("haptics"); }
    public static boolean hideDistrict() { return enabled("hide_district") || showDashboard(); }
    public static boolean showDashboard() { return enabled("spending_dashboard"); }
}
