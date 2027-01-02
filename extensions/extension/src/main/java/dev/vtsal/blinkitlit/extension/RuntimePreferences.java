package dev.vtsal.blinkitlit.extension;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;

public final class RuntimePreferences {
    private static volatile SharedPreferences prefs;
    private static volatile Bundle installed;
    // Read on every event, list bind or frame, so they are kept ready.
    private static volatile boolean trackers,smooth,cartValue;
    private static final String PREFIX="dev.vtsal.blinkitlit.patch.";
    private RuntimePreferences() {}
    public static synchronized void install(Application a) {
        if (prefs != null) return;
        try {
            Bundle metadata=a.getPackageManager().getApplicationInfo(a.getPackageName(),PackageManager.GET_META_DATA).metaData;
            installed=metadata==null?new Bundle():new Bundle(metadata);
        } catch(PackageManager.NameNotFoundException | RuntimeException e) {installed=new Bundle();}
        prefs=a.getSharedPreferences("blinkit_community_runtime", Context.MODE_PRIVATE);
        refresh();
    }
    private static void refresh(){trackers=enabled("trackers");smooth=enabled("smooth");cartValue=enabled("cart_value");}
    public static boolean enabled(String key) {
        SharedPreferences p=prefs;
        Bundle applied=installed;
        // New installs default ON only for an actually applied patch.
        // A saved false remains false after update.
        return p!=null&&applied!=null&&applied.getBoolean(PREFIX+key,false)&&p.getBoolean(key,true);
    }
    public static boolean amoledEnabled(){
        SharedPreferences p=prefs;
        Bundle applied=installed;
        // On by default. A saved choice, including off, is kept after update.
        return p!=null&&applied!=null&&applied.getBoolean(PREFIX+"amoled",false)&&p.getBoolean("amoled",true);
    }
    public static void set(Context c,String key,boolean value) {
        if(prefs==null&&c.getApplicationContext() instanceof Application)install((Application)c.getApplicationContext());
        SharedPreferences p=prefs;
        Bundle applied=installed;
        if(p==null||applied==null||!applied.getBoolean(PREFIX+key,false))return;
        p.edit().putBoolean(key,value).apply();
        refresh();
        if("post_delivery_review".equals(key))ReviewBanner.settingChanged();
        if("cart_value".equals(key))LiveCartValue.changed();
        if("spending_dashboard".equals(key)){
            if(!value)SpendingHistoryCapture.reset();
            NativeHistorySync.preferenceChanged(value);
        }
    }
    static int startupPage(){
        SharedPreferences p=prefs;
        if(!enabled("startup_page"))return 0;
        try{return StartupPolicy.page(p.getInt("startup_page_index",0));}catch(ClassCastException e){return 0;}
    }
    static void setStartupPage(int page){
        SharedPreferences p=prefs;
        if(p!=null)p.edit().putInt("startup_page_index",StartupPolicy.page(page)).apply();
    }
    /** Monthly limit in rupees, 0 when off. It counts the orders Insights has synced. */
    static int budget(){
        SharedPreferences p=prefs;
        if(!showDashboard())return 0;
        try{return Math.max(0,p.getInt("budget_limit",0));}catch(ClassCastException e){return 0;}
    }
    static void setBudget(int limit){
        SharedPreferences p=prefs;
        if(p==null)return;
        if(limit>0)p.edit().putInt("budget_limit",limit).apply();else p.edit().remove("budget_limit").apply();
        BudgetAlerts.limitChanged();
    }
    static String budgetSeen(){
        SharedPreferences p=prefs;
        try{return p==null?"":p.getString("budget_seen","");}catch(ClassCastException e){return "";}
    }
    static void budgetSeen(String mark){
        SharedPreferences p=prefs;
        if(p!=null)p.edit().putString("budget_seen",mark).apply();
    }
    public static void filterHome(Object vm,Object page){
        if(page==null||!enabled("home_promotions"))return;
        // Any failure leaves the stock page as it was.
        try{HomePromotionPolicy.filterPage(vm,page);}catch(RuntimeException|LinkageError ignored){}
    }
    public static void filterListing(Object vm,Object params,Object page){
        if(page==null||!enabled("listing_ads"))return;
        try{ListingAdPolicy.filterPage(vm,params,page);}catch(RuntimeException|LinkageError ignored){}
    }
    public static void filterCart(Object vm,Object page){
        if(page==null||!enabled("cart_cleanup"))return;
        try{CartCleanupPolicy.filterPage(vm,page);}catch(RuntimeException|LinkageError ignored){}
    }
    /** Advertising and viewing analytics. Login, orders, payments and notifications do not pass through here. */
    public static boolean blockTrackers(){return trackers;}
    public static boolean dropEvent(String table){return trackers&&TrackerPolicy.drop(table);}
    /** Without these two values an event looks like one from a phone that has location switched off. */
    public static void trimHeader(org.json.JSONObject header){
        if(!trackers||header==null)return;
        org.json.JSONObject place=header.optJSONObject("location_info");
        if(place!=null){place.remove("current_latitude");place.remove("current_longitude");}
    }
    /** Less background work and Blinkit's own faster drawing. What the screens show stays the same. */
    public static boolean smooth(){return smooth;}
    /** Null keeps the answer from Blinkit's server. */
    public static Boolean smoothFlag(String key){return smooth?SmoothPolicy.flag(key):null;}
    /** Blinkit waits for the disk after every change. Apply shows the new value at once and writes it in the same order. */
    public static void save(SharedPreferences.Editor change){if(smooth)change.apply();else change.commit();}
    static boolean cartValue(){return cartValue;}
    public static boolean haptics(){return enabled("haptics");}
    public static boolean allowPostDeliveryReview(boolean eligible){return eligible&&!enabled("post_delivery_review");}
    public static boolean skipPostDeliveryReview(boolean finishing){return finishing||enabled("post_delivery_review");}
    public static boolean hideDistrict(){return enabled("hide_district")||showDashboard();}
    public static boolean showDashboard(){return enabled("spending_dashboard");}
}
