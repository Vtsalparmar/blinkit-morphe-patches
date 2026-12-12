package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.app.Application;
import android.os.Build;
import android.view.Display;
import android.view.Window;
import android.view.WindowManager;

public final class RefreshPreference {
    private static boolean installed;
    private static final java.util.WeakHashMap<Window,Preference> overrides=new java.util.WeakHashMap<>();
    private static final class Preference{
        final int originalMode,appliedMode;
        final float originalRate,appliedRate;
        Preference(int originalMode,float originalRate,int appliedMode,float appliedRate){
            this.originalMode=originalMode;this.originalRate=originalRate;this.appliedMode=appliedMode;this.appliedRate=appliedRate;
        }
        boolean owns(WindowManager.LayoutParams p){
            return p.preferredDisplayModeId==appliedMode&&p.preferredRefreshRate==appliedRate;
        }
    }
    private static void restore(Window w){
        Preference old=overrides.remove(w);
        if(old==null)return;
        WindowManager.LayoutParams p=w.getAttributes();
        if(!old.owns(p))return; // stock app has since changed its own preference
        p.preferredDisplayModeId=old.originalMode;p.preferredRefreshRate=old.originalRate;w.setAttributes(p);
    }
    private RefreshPreference() {}
    public static void install(Application app) {
        if (installed || Build.VERSION.SDK_INT < 23) return;
        installed = true;
        app.registerActivityLifecycleCallbacks(new ResumeCallback() {
            @Override public void onActivityResumed(Activity a) {
                try {
                    if (a.getWindow() != null) {
                        a.getWindow().getDecorView().post(() -> apply(a));
                    }
                } catch (RuntimeException ignored) {}
            }
        });
    }
    public static boolean isEnabled(Activity a) {
        return a.getSharedPreferences("blinkit_community_settings", 0).getBoolean("prefer_high_refresh", true);
    }
    public static void setEnabled(Activity a, boolean enabled) {
        a.getSharedPreferences("blinkit_community_settings", 0).edit().putBoolean("prefer_high_refresh", enabled).apply();
        apply(a);
    }
    private static void apply(Activity a) {
        try {
            if (a.isFinishing() || a.isDestroyed()) return;
            Window w = a.getWindow();
            Display display = a.getWindowManager().getDefaultDisplay();
            if (w == null || display == null) return;
            if (!isEnabled(a)) {
                restore(w);
                return;
            }
            Display.Mode current = display.getMode();
            Display.Mode best = null;
            for (Display.Mode mode : display.getSupportedModes()) {
                if (mode.getPhysicalWidth() != current.getPhysicalWidth() ||
                    mode.getPhysicalHeight() != current.getPhysicalHeight()) continue;
                float rate = mode.getRefreshRate();
                if (rate > 120.5f || rate <= 60.5f) continue;
                if (best == null || rate > best.getRefreshRate()) best = mode;
            }
            if (best == null) {restore(w);return;}
            WindowManager.LayoutParams params = w.getAttributes();
            if (params.preferredDisplayModeId == best.getModeId() &&
                params.preferredRefreshRate == best.getRefreshRate()) return;
            Preference previous=overrides.get(w);
            int originalMode=previous!=null&&previous.owns(params)?previous.originalMode:params.preferredDisplayModeId;
            float originalRate=previous!=null&&previous.owns(params)?previous.originalRate:params.preferredRefreshRate;
            int selectedMode=best.getModeId();float selectedRate=best.getRefreshRate();
            params.preferredDisplayModeId = selectedMode;
            params.preferredRefreshRate = selectedRate;
            w.setAttributes(params);
            overrides.put(w,new Preference(originalMode,originalRate,selectedMode,selectedRate));
        } catch (RuntimeException ignored) {
            // A vendor may reject the preference; preserve ordinary display behavior.
        }
    }
}
