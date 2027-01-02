package dev.vtsal.blinkitlit.extension;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.WeakHashMap;

/** Open the chosen native tab once per launch, through its stock click handler. */
public final class StartupPage implements Runnable {
    private static final String HANDLED="dev.vtsal.blinkitlit.startup_handled";
    private static final WeakHashMap<Activity,Boolean> handled=new WeakHashMap<>();
    private final WeakReference<ViewGroup> bar;
    private final WeakReference<Activity> activity;
    private final int page;
    private int attempts;
    private StartupPage(ViewGroup bar,Activity activity,int page){
        this.bar=new WeakReference<>(bar);this.activity=new WeakReference<>(activity);this.page=page;
    }
    /** Called before the stock binder builds its tabs, so the switch is posted. */
    public static void bind(View bar,Activity activity){
        if(!(bar instanceof ViewGroup)||activity==null||!"com.blinkit.home.HomeActivity".equals(activity.getClass().getName()))return;
        try{
            // The bar rebinds when its config refreshes. Never move the user twice.
            if(handled.put(activity,true)!=null)return;
            int page=RuntimePreferences.startupPage();
            Intent intent=activity.getIntent();
            if(intent==null)return;
            Bundle extras=intent.getExtras();
            // The extra survives a rotation or theme recreation of this launch.
            if(extras!=null&&extras.getBoolean(HANDLED,false))return;
            boolean plain=StartupPolicy.plainLaunch(intent.getAction(),intent.hasCategory(Intent.CATEGORY_LAUNCHER),
                intent.getData()!=null,extras==null?Collections.<String>emptySet():extras.keySet());
            intent.putExtra(HANDLED,true);
            if(page!=0&&plain)bar.post(new StartupPage((ViewGroup)bar,activity,page));
        }catch(RuntimeException|LinkageError ignored){}
    }
    @Override public void run(){
        ViewGroup b=bar.get();Activity a=activity.get();
        if(b==null||a==null||a.isFinishing()||a.isDestroyed())return;
        // Tabs can arrive slightly later. Give up after about a second and stay on Home.
        if(!InsightsNavigation.selectStock(b,page)&&++attempts<12)b.postDelayed(this,80);
    }
}
