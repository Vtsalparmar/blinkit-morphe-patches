package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.os.Bundle;
import android.os.Build;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

public final class PatchSettingsActivity extends Activity {
    private static final String PREFIX="dev.vtsal.blinkit.patch.";
    private Bundle applied;
    private boolean detailsOpen, renderedDark;
    private LinearLayout content,root,card;
    private final String[][] details={
        {"analytics","Reduce nonessential analytics","Filters five AppsFlyer browsing and advertising events."},
        {"advertising_id","Advertising identifier opt-out","Requests AppsFlyer identifier opt-out."},
        {"rating","Hide app-rating dialog","Skips the identified rating dialog branch."},
        {"optional_update","Disable optional update reminders","Mandatory updates unchanged."},
        {"haptics","Reduce app haptic feedback","Skips one vibration helper."},
        {"icon","Custom app icon","Patch-time custom colors or seasonal style."},
        {"themed_icon","Themed app icon","Completes monochrome icon support."},
        {"refresh","Prefer 120 Hz refresh rate","Requests a supported high refresh rate."},
        {"settings","In-app patch settings","Local controls, adaptive icon gallery and patch details."},
        {"system_appearance","Default to system appearance","Fresh installations follow the system unless a theme is explicitly selected."},
        {"order_history","Order history inside Order Again","Uses the original authenticated history fragment inside the native tab."}
    };
    @Override public void onCreate(Bundle b){
        renderedDark=SettingsStyle.dark(this);
        setTheme(renderedDark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);
        CommunityTransitions.configure(this);
        try { applied=getPackageManager().getApplicationInfo(getPackageName(),PackageManager.GET_META_DATA).metaData; }
        catch(PackageManager.NameNotFoundException ignored){}
        render(b!=null && b.getBoolean("detailsOpen",false));
    }
    @Override protected void onResume(){
        super.onResume();
        if(renderedDark!=SettingsStyle.dark(this))recreate();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        b.putBoolean("detailsOpen",detailsOpen);super.onSaveInstanceState(b);
    }
    private boolean installed(String k){return applied!=null && applied.getBoolean(PREFIX+k,false);}
    private int dp(int n){return SettingsStyle.dp(this,n);}
    @Override public void finish(){super.finish();CommunityTransitions.onFinish(this);}
    @Override public void onBackPressed(){ if(detailsOpen)render(false);else super.onBackPressed(); }
    private void render(boolean showDetails){
        boolean animate=root!=null && detailsOpen!=showDetails && android.animation.ValueAnimator.areAnimatorsEnabled();
        detailsOpen=showDetails;
        getWindow().setStatusBarColor(SettingsStyle.surface(this));getWindow().setNavigationBarColor(SettingsStyle.surface(this));
        getWindow().getDecorView().setSystemUiVisibility(renderedDark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT>=30 && getWindow().getInsetsController()!=null){
            int flags=android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(renderedDark?0:flags,flags);
        }
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(SettingsStyle.background(this));
        if(Build.VERSION.SDK_INT>=30) root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
        });
        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);toolbar.setBackgroundColor(SettingsStyle.surface(this));
        TextView back=SettingsStyle.text(this,"‹",32,SettingsStyle.ink(this),false);
        back.setGravity(Gravity.CENTER);back.setContentDescription("Back");
        toolbar.addView(back,new LinearLayout.LayoutParams(dp(52),dp(56)));
        back.setOnClickListener(v->{if(showDetails)render(false);else finish();});
        toolbar.addView(SettingsStyle.text(this,showDetails?"Patch details":"Settings",19,SettingsStyle.ink(this),true));
        root.addView(toolbar,new LinearLayout.LayoutParams(-1,dp(56)));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(16),dp(16),dp(16),dp(24));
        scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);root.requestApplyInsets();
        if(animate){content.setAlpha(0f);content.setTranslationX(dp(showDetails?12:-12));content.animate().alpha(1f).translationX(0f).setDuration(180).start();}
        if(showDetails){
            section("Installed patches");
            for(String[] d:details) addRow(d[1],(installed(d[0])?"Applied":"Not applied")+" · "+d[2],null);
            if(installed("order_history"))addRow("Order Again diagnostics",OrderHistoryNavigation.status(),null);
            return;
        }
        section("Appearance");
        addRow("Custom icon",ProfileIconPicker.currentLabel(this)+" · View icon gallery",()->ProfileIconPicker.choose(this,()->render(false)));
        section("Performance");
        toggle("Prefer 120 Hz","Uses the highest supported rate up to 120 Hz","refresh");
        section("Feedback");
        toggle("Reduce haptic feedback","App vibration helper only","haptics");
        section("Patch information");
        int count=0;for(String[] d:details)if(installed(d[0]))count++;
        addRow("Patch details",count+" of "+details.length+" patches applied",()->render(true));
        addRow("Community patches","Alpha 13.1 · Unofficial Blinkit modification",null);
        TextView foot=SettingsStyle.text(this,"Other patch-time options, including custom icon colors, remain in Morphe Manager.",12,SettingsStyle.secondary(this),false);
        foot.setPadding(dp(4),dp(12),dp(4),0);content.addView(foot);
    }
    private void section(String title){
        TextView t=SettingsStyle.text(this,title,16,SettingsStyle.ink(this),true);
        t.setPadding(dp(3),dp(12),0,dp(8));content.addView(t);
        card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setBackground(SettingsStyle.rounded(this,SettingsStyle.surface(this),12));card.setClipToOutline(true);
        content.addView(card,new LinearLayout.LayoutParams(-1,-2));
    }
    private void divider(){
        if(card.getChildCount()==0)return;
        View v=new View(this);v.setBackgroundColor(SettingsStyle.line(this));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(1));p.leftMargin=p.rightMargin=dp(16);card.addView(v,p);
    }
    private void addRow(String title,String sub,Runnable action){
        divider();LinearLayout r=SettingsStyle.row(this,title,sub,action!=null);
        if(action!=null)r.setOnClickListener(v->action.run());card.addView(r);
    }
    private void toggle(String title,String sub,String key){
        divider();
        boolean applied=installed(key);
        LinearLayout r=SettingsStyle.row(this,title,applied?sub:"Not applied · enable in Morphe Manager",false);
        Switch s=new Switch(this);s.setEnabled(applied);
        s.setContentDescription(title);s.setChecked(applied&&("refresh".equals(key)?RefreshPreference.isEnabled(this):RuntimePreferences.enabled(key)));
        s.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{SettingsStyle.green(this),SettingsStyle.inactive(this)}));
        s.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{SettingsStyle.selected(this),SettingsStyle.line(this)}));
        s.setOnCheckedChangeListener((button,checked)->{if(applied){if("refresh".equals(key))RefreshPreference.setEnabled(this,checked);else RuntimePreferences.set(this,key,checked);}});
        r.addView(s);if(applied)r.setOnClickListener(v->s.setChecked(!s.isChecked()));card.addView(r);
    }
}
