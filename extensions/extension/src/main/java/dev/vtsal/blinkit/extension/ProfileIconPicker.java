package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Uses only the app's own launcher aliases. No external activity or overlay permission. */
public final class ProfileIconPicker {
    private static final String PROFILE = "com.blinkit.consumerapp.ui.screens.profile.views.";
    private static final String TAG = "blinkit.community.icon.picker";
    private static final String[] ALIASES = {"DEFAULT", "HFS", "DIWALI", "PATCH_HFS", "PATCH_DIWALI"};
    private static final String[] LABELS = {"Automatic (Blinkit)", "Patch-selected icon", "HFS icon", "Diwali icon"};
    private static boolean installed;
    private ProfileIconPicker() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("blinkit_community_icon", Context.MODE_PRIVATE);
    }
    public static boolean hasManualChoice(Context c) {
        try { return Build.VERSION.SDK_INT >= 33 && c != null && prefs(c).getInt("choice", 0) > 0; }
        catch (RuntimeException ignored) { return false; }
    }
    public static void install(Application app) {
        if (installed || Build.VERSION.SDK_INT < 33) return;
        installed = true;
        app.registerActivityLifecycleCallbacks(new ResumeCallback() {
            @Override public void onActivityResumed(Activity a) {
                String name = a.getClass().getName();
                if (!name.equals(PROFILE + "ProfileActivity") && !name.equals(PROFILE + "ProfileCwActivity")) return;
                try { a.getWindow().getDecorView().post(() -> attach(a)); }
                catch (RuntimeException ignored) {}
            }
        });
    }
    private static int dp(Activity a, int n) {
        return Math.round(n * a.getResources().getDisplayMetrics().density);
    }
    private static void attach(Activity a) {
        if (a.isFinishing() || a.isDestroyed()) return;
        try {
            View content = a.findViewById(android.R.id.content);
            if (!(content instanceof FrameLayout)) return;
            FrameLayout root = (FrameLayout) content;
            if (root.findViewWithTag(TAG) != null || root.getChildCount() != 1) return;
            View original = root.getChildAt(0);
            if (!(original.getLayoutParams() instanceof FrameLayout.LayoutParams)) return;
            FrameLayout.LayoutParams old = (FrameLayout.LayoutParams) original.getLayoutParams();
            if (old.height != ViewGroup.LayoutParams.MATCH_PARENT) return;
            int inset = 0;
            WindowInsets wi = root.getRootWindowInsets();
            if (wi != null) inset = wi.getInsets(WindowInsets.Type.navigationBars()).bottom;
            int reserve = dp(a, 56) + inset;
            Button button = new Button(a);
            button.setTag(TAG);
            button.setText("Change app icon");
            button.setAllCaps(false);
            button.setOnClickListener(v -> choose(a));
            FrameLayout.LayoutParams slot = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(a, 48), Gravity.BOTTOM);
            slot.leftMargin = dp(a, 16);
            slot.rightMargin = dp(a, 16);
            slot.bottomMargin = inset + dp(a, 4);
            FrameLayout.LayoutParams adjusted = new FrameLayout.LayoutParams(old);
            adjusted.bottomMargin += reserve;
            root.addView(button, slot);
            original.setLayoutParams(adjusted);
        } catch (RuntimeException ignored) {
            // Non-matching profile layouts remain untouched.
        }
    }
    private static void choose(Activity a) {
        int saved = prefs(a).getInt("choice", 0);
        if (saved < 0 || saved >= LABELS.length) saved = 0;
        final int[] selected = {saved};
        new AlertDialog.Builder(a)
            .setTitle("Change app icon")
            .setSingleChoiceItems(LABELS, saved, (dialog, which) -> selected[0] = which)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Apply", (dialog, which) -> apply(a, selected[0]))
            .show();
    }
    private static void apply(Activity a, int choice) {
        if (Build.VERSION.SDK_INT < 33 || choice < 0 || choice >= LABELS.length) return;
        SharedPreferences p = prefs(a);
        int prior = p.getInt("choice", 0);
        try {
            PackageManager pm = a.getPackageManager();
            String pkg = a.getPackageName();
            String enabled = choice == 2 ? "PATCH_HFS" : choice == 3 ? "PATCH_DIWALI" : "DEFAULT";
            List<PackageManager.ComponentEnabledSetting> changes = new ArrayList<>();
            for (String alias : ALIASES) {
                ComponentName component = new ComponentName(pkg, pkg + "." + alias);
                // Validate every target before any changes are applied.
                pm.getActivityInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS);
                int state = alias.equals(enabled) ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED :
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
                if (choice == 0 && !alias.startsWith("PATCH_")) state = PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
                changes.add(new PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP));
            }
            if (!p.edit().putInt("choice", choice).commit()) throw new IllegalStateException("Preference write failed");
            // Atomic update: never leave all launcher aliases disabled during the switch.
            pm.setComponentEnabledSettings(changes);
            Toast.makeText(a, "Icon selected. Launcher may take a moment to refresh.", Toast.LENGTH_SHORT).show();
        } catch (Exception ignored) {
            p.edit().putInt("choice", prior).commit();
            Toast.makeText(a, "Could not change icon. Previous choice retained.", Toast.LENGTH_SHORT).show();
        }
    }
}
