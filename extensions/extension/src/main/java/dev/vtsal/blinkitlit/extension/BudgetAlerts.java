package dev.vtsal.blinkitlit.extension;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Application;
import android.content.res.ColorStateList;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The budget warning inside the app. Reads the orders Insights has synced and the cart value already
 * on screen: no request, no system notification, and nothing in the cart or checkout changes. */
final class BudgetAlerts {
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    // Shopping pages only. Payment, login, address and order tracking are never covered.
    private static final Set<String> PAGES=new HashSet<>(Arrays.asList(
        "com.blinkit.home.HomeActivity",
        "com.blinkit.quickdelivery.ui.screens.search.views.SearchActivity",
        "com.blinkit.quickdelivery.ui.screens.splitScreen.listing.ui.screen.activity.SplitListingActivity",
        "com.blinkit.quickdelivery.ui.screens.pdp.PdpActivity",
        "com.blinkit.quickdelivery.ui.screens.cart.views.CartActivity",
        "com.blinkit.quickdelivery.ui.screens.cart.views.cwCart.CwCartActivity",
        "com.blinkit.commonwidgetized.ui.ui.view.activity.CwActivity",
        "com.blinkit.commonwidgetized.compose.screens.activity.ComposeCwActivity"));
    private static final long VISIBLE_MS=8000,SEEN_MS=1500;
    private static final Set<String> cartSeen=new HashSet<>();
    private static WeakReference<Activity> screen=new WeakReference<>(null);
    private static boolean installed;
    private static Object examined;
    private static LocalDate examinedOn;
    private static BigDecimal spent,cart;
    private static View banner;
    private static Runnable seen;
    private static final Runnable SEEN=()->{Runnable r=seen;seen=null;if(r!=null)r.run();};
    private static final Runnable TIMEOUT=()->{hide(true);check();};
    private BudgetAlerts(){}

    static void install(Application app){
        if(installed)return;installed=true;
        app.registerActivityLifecycleCallbacks(new ResumeCallback(){
            @Override public void onActivityResumed(Activity a){
                if(!PAGES.contains(a.getClass().getName()))return;
                screen=new WeakReference<>(a);
                View content=a.findViewById(android.R.id.content);
                if(content!=null&&RuntimePreferences.budget()>0)content.post(BudgetAlerts::check);
            }
            @Override public void onActivityPaused(Activity a){
                if(screen.get()!=a)return;
                screen=new WeakReference<>(null);hide(false);
            }
        });
        NativeHistorySync.addListener(BudgetAlerts::check);
    }
    static void limitChanged(){if(Looper.myLooper()==Looper.getMainLooper())hide(false);MAIN.post(BudgetAlerts::check);}
    /** Value of the current cart, or null when it is empty or unknown. */
    static void cartChanged(BigDecimal amount){cart=amount;check();}

    /** Delivered orders of this month, or null until some history is known. */
    private static BigDecimal spent(LocalDate today){
        Object snapshot=NativeHistorySync.snapshotIdentity();
        if(snapshot!=examined||!today.equals(examinedOn)){
            examined=snapshot;examinedOn=today;
            List<SpendingLedger.Row> rows=NativeHistorySync.rows();
            LocalDate first=today.withDayOfMonth(1);
            spent=rows.isEmpty()?null:SpendingLedger.totals(
                SpendingLedger.estimateDates(rows,NativeHistorySync.snapshotDate()),first,first.plusMonths(1)).amount;
        }
        return spent;
    }
    private static void check(){
        try{
            int limit=RuntimePreferences.budget();
            if(limit<=0){examined=null;spent=null;if(banner!=null)hide(false);return;}
            Activity a=screen.get();
            if(a==null||banner!=null)return; // the next one follows when this one closes
            LocalDate today=LocalDate.now(SpendingLedger.ZONE);YearMonth month=YearMonth.from(today);
            BigDecimal used=spent(today);
            int level=BudgetPolicy.due(used,limit,month,RuntimePreferences.budgetSeen());
            if(level>0){
                String mark=BudgetPolicy.mark(month,limit,level);
                show(a,BudgetPolicy.spentNotice(used,limit,month),level,()->RuntimePreferences.budgetSeen(mark));return;
            }
            level=BudgetPolicy.cartLevel(used,cart,limit);
            String scope=today+":"+limit+":",mark=scope+level;
            if(level>0&&!cartSeen.contains(mark)&&!cartSeen.contains(scope+BudgetPolicy.FULL))
                show(a,BudgetPolicy.cartNotice(used,cart,limit,month),level,()->cartSeen.add(mark));
        }catch(RuntimeException|LinkageError ignored){}
    }
    private static void hide(boolean animate){
        MAIN.removeCallbacks(SEEN);MAIN.removeCallbacks(TIMEOUT);seen=null;
        View old=banner;banner=null;
        if(old==null)return;
        Runnable remove=()->{if(old.getParent() instanceof ViewGroup)((ViewGroup)old.getParent()).removeView(old);};
        old.animate().cancel();
        if(animate&&ValueAnimator.areAnimatorsEnabled())old.animate().alpha(0f).translationY(-old.getHeight()/2f).setDuration(160).withEndAction(remove).start();
        else remove.run();
    }
    private static void close(){SEEN.run();hide(true);}
    private static void show(Activity a,String[] text,int level,Runnable remember){
        View root=a.findViewById(android.R.id.content);
        if(!(root instanceof FrameLayout)||!root.isAttachedToWindow()||root.getWidth()==0||a.isFinishing())return;
        FrameLayout host=(FrameLayout)root;
        boolean dark=SettingsStyle.dark(a),over=level>=BudgetPolicy.FULL;
        int back=over?dark?0xff3b201d:0xffffe6e2:dark?0xff342c16:0xfffff4d6;
        int ink=over?dark?0xffffdad5:0xff6a1c13:dark?0xffffeab8:0xff4f3d09;
        int soft=over?dark?0xffe2b4ae:0xff8b463c:dark?0xffd8c58d:0xff77622a;
        LinearLayout box=new LinearLayout(a);box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(dp(a,12),dp(a,10),dp(a,2),dp(a,10));
        box.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x20ffffff:0x14000000),SettingsStyle.rounded(a,back,16),null));
        TextView badge=SettingsStyle.text(a,"₹",17,over?0xffffffff:0xff31290e,true);badge.setGravity(Gravity.CENTER);
        badge.setIncludeFontPadding(false);badge.setBackground(SettingsStyle.rounded(a,over?0xffc8402f:0xffe4c265,18));
        box.addView(badge,new LinearLayout.LayoutParams(dp(a,36),dp(a,36)));
        LinearLayout words=new LinearLayout(a);words.setOrientation(LinearLayout.VERTICAL);
        words.addView(SettingsStyle.text(a,text[0],14,ink,true));
        TextView detail=SettingsStyle.text(a,text[1],12,soft,false);detail.setPadding(0,dp(a,2),0,0);words.addView(detail);
        LinearLayout.LayoutParams middle=new LinearLayout.LayoutParams(0,-2,1);middle.leftMargin=dp(a,12);box.addView(words,middle);
        TextView close=SettingsStyle.text(a,"×",22,soft,true);close.setGravity(Gravity.CENTER);close.setContentDescription("Close budget warning");
        close.setOnClickListener(v->{close();check();});box.addView(close,new LinearLayout.LayoutParams(dp(a,44),dp(a,44)));
        box.setContentDescription(text[0]+". "+text[1]+". Tap to change the budget");
        box.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.setOnClickListener(v->{close();if(!a.isFinishing())BudgetDialog.show(a,text[1],()->{});});

        int[] at=new int[2];host.getLocationInWindow(at);
        WindowInsets insets=host.getRootWindowInsets();
        int top=Math.max(0,(insets==null?0:insets.getSystemWindowInsetTop())-at[1])+dp(a,8);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Math.min(host.getWidth()-dp(a,24),dp(a,520)),-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        lp.topMargin=top;
        float z=dp(a,6);for(int i=0;i<host.getChildCount();i++)z=Math.max(z,host.getChildAt(i).getZ());
        box.setElevation(z+1);
        host.addView(box,lp);banner=box;seen=remember;
        if(ValueAnimator.areAnimatorsEnabled()){
            box.setAlpha(0f);box.setTranslationY(-dp(a,28));
            box.animate().alpha(1f).translationY(0f).setDuration(220).start();
        }
        MAIN.postDelayed(SEEN,SEEN_MS);MAIN.postDelayed(TIMEOUT,VISIBLE_MS);
    }
    private static int dp(Activity a,int n){return SettingsStyle.dp(a,n);}
}
