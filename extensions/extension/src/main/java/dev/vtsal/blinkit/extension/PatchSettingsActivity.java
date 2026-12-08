package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.os.Bundle;
import android.content.pm.PackageManager;
import android.content.pm.ApplicationInfo;
import android.graphics.Color;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

public final class PatchSettingsActivity extends Activity {
    private static final String PREFIX = "dev.vtsal.blinkit.patch.";
    private Bundle applied;
    private LinearLayout content;
    private final String[][] details = {
        {"analytics","Reduce nonessential analytics","Filters five AppsFlyer browsing and advertising events."},
        {"advertising_id","Advertising identifier opt-out","Requests AppsFlyer identifier opt-out."},
        {"rating","Hide app-rating dialog","Skips the identified rating dialog branch."},
        {"optional_update","Disable optional update reminders","Only optional update prompts; mandatory updates unchanged."},
        {"haptics","Reduce app haptic feedback","Skips one app vibration helper."},
        {"name","Custom app name","Display label configured in Morphe Manager."},
        {"icon","Custom app icon","Custom colors or seasonal style configured in Morphe Manager."},
        {"themed_icon","Themed app icon","Completes monochrome support on bundled icons."},
        {"video_mute","Mute shopping videos by default","Supported videos start muted."},
        {"video_controls","Show shopping video controls","Requests mute and pause controls."},
        {"refresh","Prefer 120 Hz refresh rate","Requests supported high refresh rate; Android may override it."},
        {"settings","In-app patch settings","Central settings screen and bundled icon switcher."}
    };
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            ApplicationInfo info = getPackageManager().getApplicationInfo(getPackageName(), PackageManager.GET_META_DATA);
            applied = info.metaData;
        } catch (PackageManager.NameNotFoundException ignored) {}
        render();
    }
    private boolean installed(String key) { return applied != null && applied.getBoolean(PREFIX + key, false); }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private void label(String s, int size, int color) {
        TextView v = new TextView(this);
        v.setText(s); v.setTextSize(size); v.setTextColor(color);
        v.setPadding(0, dp(5), 0, dp(5)); content.addView(v);
    }
    private void rule() {
        View v = new View(this); v.setBackgroundColor(0xffdedede);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(1));
        p.topMargin = p.bottomMargin = dp(10); content.addView(v, p);
    }
    private void render() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(20), dp(20), dp(28));
        content.setBackgroundColor(Color.WHITE);
        scroll.addView(content);
        setContentView(scroll);
        Button back = new Button(this);
        back.setText("Back"); back.setAllCaps(false); back.setOnClickListener(v -> finish());
        content.addView(back);
        label("Settings", 28, 0xff171717);
        label("Blinkit Community Patches • Alpha 7", 14, 0xff666666);
        int count = 0; for (String[] d : details) if (installed(d[0])) count++;
        label(count + " of " + details.length + " patches applied", 16, 0xff333333);
        rule();
        label("Appearance", 20, 0xff171717);
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        content.addView(icon, new LinearLayout.LayoutParams(dp(56), dp(56)));
        label("Patch-time icon preview", 12, 0xff666666);
        label("App name: " + getApplicationInfo().loadLabel(getPackageManager()), 15, 0xff333333);
        Button picker = new Button(this);
        picker.setText("Change app icon"); picker.setAllCaps(false);
        picker.setOnClickListener(v -> ProfileIconPicker.choose(this)); content.addView(picker);
        label("Switch bundled icons without repatching. Custom name and HEX colors are patch-time options.", 14, 0xff666666);
        rule();
        label("Performance", 20, 0xff171717);
        Switch hz = new Switch(this);
        hz.setText("Prefer 120 Hz"); hz.setEnabled(installed("refresh"));
        hz.setChecked(installed("refresh") && RefreshPreference.isEnabled(this));
        hz.setOnCheckedChangeListener((v, checked) -> { if (installed("refresh")) RefreshPreference.setEnabled(this, checked); });
        content.addView(hz);
        label(installed("refresh") ? "Changes apply when screens resume. Actual refresh rate depends on Android." : "Not applied. Select this patch in Morphe Manager to enable the setting.", 14, 0xff666666);
        rule();
        label("Patch details", 20, 0xff171717);
        label("Applied means the patch was selected during patching, not that its effect has been device-verified. Other patches are changed in Morphe Manager.", 14, 0xff666666);
        for (String[] d : details) {
            label(d[1], 16, 0xff171717);
            label(installed(d[0]) ? "Applied" : "Not applied", 13, installed(d[0]) ? 0xff176b35 : 0xff666666);
            label(d[2], 14, 0xff555555);
            rule();
        }
        label("Unofficial community modification. Original animations and essential app functionality are preserved by design.", 13, 0xff666666);
    }
}
