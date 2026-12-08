package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

public final class ProfileSettingsEntry {
    private static final String PREFIX = "com.blinkit.consumerapp.ui.screens.profile.views.";
    private static final String TAG = "blinkit.community.settings.entry";
    // Exact LinearLayout ID in original res/layout/fragment_profile.xml.
    private static final int LEGACY_ROOT = 0x7f0b0c5b;
    private static boolean installed;
    private ProfileSettingsEntry() {}
    public static void install(Application app) {
        if (installed) return;
        installed = true;
        app.registerActivityLifecycleCallbacks(new ResumeCallback() {
            @Override public void onActivityResumed(Activity a) {
                if (isProfile(a)) schedule(a);
            }
        });
    }
    private static boolean isProfile(Activity a) {
        String name = a.getClass().getName();
        return name.equals(PREFIX + "ProfileActivity") || name.equals(PREFIX + "ProfileCwActivity");
    }
    private static int dp(View v, int n) {
        return Math.round(n * v.getResources().getDisplayMetrics().density);
    }
    private static Button button(View parent) {
        Button b = new Button(parent.getContext());
        b.setText("Settings");
        b.setAllCaps(false);
        b.setTag(TAG);
        b.setOnClickListener(v -> {
            Intent intent = new Intent(v.getContext(), PatchSettingsActivity.class);
            if (!(v.getContext() instanceof Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            v.getContext().startActivity(intent);
        });
        return b;
    }
    public static void attachFragment(Object fragment) {
        if (fragment == null) return;
        try {
            Object view = fragment.getClass().getMethod("w3").invoke(fragment);
            if (view instanceof View) attachLegacy((View) view);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // The view may not be available yet; the activity hook retries.
        }
    }
    public static void attachLegacy(View view) {
        if (view == null) return;
        View target = view.findViewById(LEGACY_ROOT);
        if (!(target instanceof LinearLayout)) return;
        LinearLayout root = (LinearLayout) target;
        if (root.findViewWithTag(TAG) != null) return;
        try {
            Button b = button(root);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(root, 48));
            p.leftMargin = p.rightMargin = dp(root, 16);
            root.addView(b, Math.min(2, root.getChildCount()), p);
        } catch (RuntimeException ignored) {}
    }
    public static void schedule(Activity a) {
        if (a == null || !isProfile(a)) return;
        try {
            View decor = a.getWindow().getDecorView();
            decor.post(() -> attach(a, 0));
        } catch (RuntimeException ignored) {}
    }
    private static void attach(Activity a, int attempt) {
        if (a.isFinishing() || a.isDestroyed() || !isProfile(a)) return;
        View content = a.findViewById(android.R.id.content);
        if (!(content instanceof ViewGroup)) return;
        if (content.findViewWithTag(TAG) != null) return;
        if (content.findViewById(LEGACY_ROOT) instanceof LinearLayout) {
            attachLegacy(content);
            return;
        }
        // Legacy fragment is installed asynchronously; wait briefly for its actual layout.
        if (a.getClass().getName().equals(PREFIX + "ProfileActivity") && attempt < 4) {
            content.postDelayed(() -> attach(a, attempt + 1), 200);
            return;
        }
        // Compose profile: reserve space in its activity's content frame, no single-child assumption.
        if (!(content instanceof FrameLayout)) return;
        FrameLayout root = (FrameLayout) content;
        if (root.getChildCount() == 0 && attempt < 4) {
            content.postDelayed(() -> attach(a, attempt + 1), 200);
            return;
        }
        try {
            int inset = 0;
            WindowInsets wi = root.getRootWindowInsets();
            if (Build.VERSION.SDK_INT >= 30 && wi != null) inset = wi.getInsets(WindowInsets.Type.navigationBars()).bottom;
            int reserve = dp(root, 56) + inset;
            // Reserve space on all full-height content children rather than requiring exactly one.
            for (int i = 0; i < root.getChildCount(); i++) {
                View child = root.getChildAt(i);
                if (child.getLayoutParams() instanceof FrameLayout.LayoutParams) {
                    FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) child.getLayoutParams();
                    if (p.height == ViewGroup.LayoutParams.MATCH_PARENT) {
                        FrameLayout.LayoutParams copy = new FrameLayout.LayoutParams(p);
                        copy.bottomMargin += reserve;
                        child.setLayoutParams(copy);
                    }
                }
            }
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, dp(root, 48), Gravity.BOTTOM);
            p.leftMargin = p.rightMargin = dp(root, 16);
            p.bottomMargin = inset + dp(root, 4);
            Button b = button(root);
            b.setElevation(dp(root, 8));
            root.addView(b, p);
        } catch (RuntimeException ignored) {}
    }
}
