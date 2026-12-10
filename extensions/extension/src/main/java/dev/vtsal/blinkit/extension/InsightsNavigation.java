package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.content.Context;
import android.app.Application;
import android.content.ContextWrapper;
import android.os.Bundle;
import android.os.Build;
import android.graphics.Rect;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import java.util.IdentityHashMap;
import java.util.Map;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;

/** Native bar child only; no fake tab model, analytics, deeplink or fragment identity. */
public final class InsightsNavigation {
    private static final String BAR="com.blinkit.consumerapp.ui.bottomnavbar.BottomNavBar";
    private static final String TAB="com.blinkit.consumerapp.ui.bottomnavbar.tabs.BottomNavTabView";
    private static final String TAG="community_local_insights";
    private static final String[] TITLES={"Home","Order Again","Categories","Print"};
    private static WeakReference<ViewGroup> host=new WeakReference<>(null);
    private static Session active;
    private InsightsNavigation(){}
    private static Object field(Object obj,String name)throws ReflectiveOperationException{
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    private static boolean expected(View v,int i)throws ReflectiveOperationException{
        if(!TAB.equals(v.getClass().getName()))return false;
        Object model=field(v,"c");
        if(model==null)return false;
        for(String method:new String[]{"u2","w2"}){
            Object state=model.getClass().getMethod(method).invoke(model);
            if(state==null)continue;
            Object text=state.getClass().getMethod("getTitle").invoke(state);
            if(text!=null&&TITLES[i].equalsIgnoreCase(String.valueOf(text.getClass().getMethod("d3").invoke(text)).trim()))return true;
        }
        return false;
    }
    public static void bind(ViewGroup bar){
        if(!RuntimePreferences.showDashboard()||bar==null||!BAR.equals(bar.getClass().getName()))return;
        try{
            if(!(bar instanceof LinearLayout)||bar.findViewWithTag(TAG)!=null||bar.getChildCount()!=4)return;
            // Match the exact four native tabs instead of shifting unknown configs.
            for(int i=0;i<4;i++)if(!expected(bar.getChildAt(i),i))return;
            Context c=bar.getContext();
            LinearLayout tab=tab(c,"Insights",4,false);
            tab.setTag(TAG);tab.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1f));
            View original=bar.getChildAt(3);
            ViewGroup.LayoutParams p=original.getLayoutParams();
            if(p instanceof LinearLayout.LayoutParams){
                LinearLayout.LayoutParams copy=new LinearLayout.LayoutParams((LinearLayout.LayoutParams)p);
                tab.setLayoutParams(copy);
            }
            tab.setPadding(original.getPaddingLeft(),original.getPaddingTop(),original.getPaddingRight(),original.getPaddingBottom());
            tab.setOnClickListener(v->open(bar));
            bar.addView(tab);host=new WeakReference<>(bar);
            collapse(bar);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    public static void collapse(ViewGroup bar){
        if(bar==null||!RuntimePreferences.showDashboard())return;
        try{
            View local=bar.findViewWithTag(TAG);if(local==null)return;
            float progress=((Number)field(bar,"V0")).floatValue();
            if(active!=null&&active.bar==bar&&progress>.01f)close();
            float alpha=Math.max(0f,Math.min(1f,1f-progress));
            local.setAlpha(alpha);local.setClickable(progress<.01f);
            local.setImportantForAccessibility(progress<.01f?View.IMPORTANT_FOR_ACCESSIBILITY_YES:View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    public static boolean localTouch(ViewGroup bar,MotionEvent e){
        if(!RuntimePreferences.showDashboard()||bar==null||e==null)return false;
        View local=bar.findViewWithTag(TAG);
        if(!(local instanceof LocalTab))return false;
        LocalTab t=(LocalTab)local;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN)t.localGesture=t.isClickable()&&e.getX()>=t.getLeft()&&e.getX()<t.getRight()&&e.getY()>=t.getTop()&&e.getY()<t.getBottom();
        boolean result=t.localGesture;
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)t.localGesture=false;
        return result;
    }
    private static Activity owner(Context c){
        for(int i=0;i<12&&c!=null;i++){
            if(c instanceof Activity)return (Activity)c;
            if(!(c instanceof ContextWrapper))return null;
            Context next=((ContextWrapper)c).getBaseContext();if(next==c)return null;c=next;
        }return null;
    }
    private static boolean descendant(View v,ViewGroup root){
        for(int i=0;i<64&&v!=null;i++){if(v==root)return true;v=v.getParent() instanceof View?(View)v.getParent():null;}
        return false;
    }
    private static void open(ViewGroup bar){
        if(!RuntimePreferences.showDashboard())return;
        if(active!=null){if(active.bar==bar)return;close();}
        Activity activity=owner(bar.getContext());
        if(activity==null||activity.isFinishing()||activity.isDestroyed())return;
        View content=activity.findViewById(android.R.id.content);
        if(!(content instanceof FrameLayout)||!descendant(bar,(FrameLayout)content)||!bar.isShown()||bar.getChildCount()!=5)return;
        Session session=new Session(activity,(FrameLayout)content,bar);
        active=session;
        try{if(!session.attach())close();}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){close();Toast.makeText(activity,"Insights unavailable on this screen",Toast.LENGTH_SHORT).show();}
    }
    /** Called before the verified stock tab click and before native rebind. */
    public static void beforeNativeTab(ViewGroup bar){
        if(active!=null&&active.bar==bar)close();
    }
    /** Legacy navigation-event dispatch hook. Ignore all other windows. */
    public static boolean consumeBack(){
        Session s=active;
        if(s==null||!s.activity.hasWindowFocus())return false;
        close();return true;
    }
    private static void close(){
        Session s=active;if(s==null)return;active=null;s.detach();
    }
    static boolean returnTo(Activity activity,int index){
        ViewGroup bar=host.get();
        if(bar==null||owner(bar.getContext())!=activity||!bar.isAttachedToWindow()||index<0||index>=4||bar.getChildCount()<4)return false;
        View v=bar.getChildAt(index);
        try{if(!expected(v,index))return false;}catch(ReflectiveOperationException|RuntimeException|LinkageError e){return false;}
        close();
        return v.isAttachedToWindow()&&v.isEnabled()&&v.performClick();
    }
    private static final class Session implements ViewTreeObserver.OnPreDrawListener,Application.ActivityLifecycleCallbacks{
        final Activity activity;final FrameLayout content,mount;final ViewGroup bar;
        final View[] original=new View[4];final boolean[] selected=new boolean[4];
        final Map<View,Integer> accessibility=new IdentityHashMap<>();
        SpendingDashboardActivity dashboard;View local;Object backCallback;
        boolean lifecycleRegistered,drawRegistered,selectionChanged,stockSelected;
        Session(Activity activity,FrameLayout content,ViewGroup bar){
            this.activity=activity;this.content=content;this.bar=bar;mount=new FrameLayout(activity);
            mount.setClickable(true);mount.setFocusable(true);
        }
        boolean attach()throws ReflectiveOperationException{
            local=bar.findViewWithTag(TAG);if(!(local instanceof LocalTab))return false;
            for(int i=0;i<4;i++){original[i]=bar.getChildAt(i);if(!expected(original[i],i))return false;selected[i]=original[i].isSelected();}
            FrameLayout.LayoutParams lp=geometry();if(lp==null)return false;
            // Keep the original native bar in its original hierarchy. Only
            // the content region above it is covered by a local view.
            float z=0;for(int i=0;i<content.getChildCount();i++)z=Math.max(z,content.getChildAt(i).getZ());
            mount.setElevation(z+1f);
            hideUnderlying();
            content.addView(mount,lp);
            selectionChanged=true;
            for(int i=0;i<4;i++)if(selected[i])original[i].setSelected(false);
            styleLocal((LocalTab)local,true);
            dashboard=new SpendingDashboardActivity(activity,mount,InsightsNavigation::close);dashboard.attach();
            content.getViewTreeObserver().addOnPreDrawListener(this);drawRegistered=true;
            activity.getApplication().registerActivityLifecycleCallbacks(this);lifecycleRegistered=true;
            if(Build.VERSION.SDK_INT>=33)try{backCallback=Back33.register(activity);}catch(RuntimeException|LinkageError ignored){}
            return true;
        }
        FrameLayout.LayoutParams geometry(){
            if(!bar.isAttachedToWindow()||!bar.isShown()||!content.isAttachedToWindow()||!descendant(bar,content))return null;
            if(content.getWidth()<=0||content.getHeight()<=0||bar.getHeight()<=0)return null;
            int[] root=new int[2],bottom=new int[2];content.getLocationInWindow(root);bar.getLocationInWindow(bottom);
            int top=0;
            if(Build.VERSION.SDK_INT>=30&&content.getRootWindowInsets()!=null){
                int inset=content.getRootWindowInsets().getInsets(android.view.WindowInsets.Type.statusBars()|android.view.WindowInsets.Type.displayCutout()).top;
                int[] decor=new int[2];activity.getWindow().getDecorView().getLocationInWindow(decor);
                top=Math.max(0,decor[1]+inset-root[1]);
            }else{
                Rect visible=new Rect();content.getWindowVisibleDisplayFrame(visible);
                int[] screen=new int[2];content.getLocationOnScreen(screen);top=Math.max(0,visible.top-screen[1]);
            }
            int end=bottom[1]-root[1];
            if(end<=top+SettingsStyle.dp(activity,100)||end>content.getHeight())return null;
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-1);
            lp.topMargin=top;lp.bottomMargin=content.getHeight()-end;return lp;
        }
        void hideUnderlying(){
            // Hide sibling content from accessibility without hiding the
            // ancestor path that contains the real navigation bar.
            View child=bar;
            while(child!=content&&child.getParent() instanceof ViewGroup){
                ViewGroup parent=(ViewGroup)child.getParent();
                for(int i=0;i<parent.getChildCount();i++){View sibling=parent.getChildAt(i);if(sibling==child||sibling==mount)continue;
                    accessibility.put(sibling,sibling.getImportantForAccessibility());
                    sibling.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);}
                child=parent;
            }
        }
        @Override public boolean onPreDraw(){
            if(active!=this)return true;
            try{
                if(!RuntimePreferences.showDashboard()||bar.findViewWithTag(TAG)!=local||activity.isFinishing()||activity.isDestroyed()){close();return true;}
                FrameLayout.LayoutParams next=geometry();if(next==null){close();return true;}
                for(int i=0;i<4;i++){
                    if(bar.getChildAt(i)!=original[i]){selectionChanged=false;close();return true;}
                    if(original[i].isSelected()){stockSelected=true;close();return true;}
                }
                FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)mount.getLayoutParams();
                if(lp.topMargin!=next.topMargin||lp.bottomMargin!=next.bottomMargin){mount.setLayoutParams(next);return false;}
            }catch(RuntimeException|LinkageError e){close();}
            return true;
        }
        void detach(){
            if(drawRegistered&&content.getViewTreeObserver().isAlive())content.getViewTreeObserver().removeOnPreDrawListener(this);
            if(lifecycleRegistered)activity.getApplication().unregisterActivityLifecycleCallbacks(this);
            if(Build.VERSION.SDK_INT>=33&&backCallback!=null)try{Back33.unregister(activity,backCallback);}catch(RuntimeException ignored){}
            if(dashboard!=null)dashboard.dispose();
            if(mount.getParent()==content)content.removeView(mount);
            for(Map.Entry<View,Integer> entry:accessibility.entrySet())entry.getKey().setImportantForAccessibility(entry.getValue());
            if(selectionChanged&&!stockSelected){
                for(int i=0;i<4;i++)if(original[i]!=null&&original[i].getParent()==bar)try{original[i].setSelected(selected[i]);}catch(RuntimeException ignored){}
            }
            if(local instanceof LocalTab)styleLocal((LocalTab)local,false);
        }
        @Override public void onActivityPaused(Activity a){if(a==activity&&active==this)close();}
        @Override public void onActivityDestroyed(Activity a){if(a==activity&&active==this)close();}
        @Override public void onActivityCreated(Activity a,Bundle b){}
        @Override public void onActivityStarted(Activity a){}
        @Override public void onActivityResumed(Activity a){}
        @Override public void onActivityStopped(Activity a){}
        @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
    }
    private static final class Back33{
        static Object register(Activity activity){
            OnBackInvokedCallback callback=InsightsNavigation::close;
            activity.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY,callback);
            return callback;
        }
        static void unregister(Activity activity,Object callback){activity.getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback)callback);}
    }
    private static void styleLocal(LocalTab tab,boolean selected){
        Context c=tab.getContext();
        int color=selected?(SettingsStyle.dark(c)?0xffe4c265:0xff328042):SettingsStyle.secondary(c);
        tab.setSelected(selected);
        if(tab.getChildCount()==2){
            View old=tab.getChildAt(0);ViewGroup.LayoutParams lp=old.getLayoutParams();
            tab.removeViewAt(0);tab.addView(new DashboardGlyph(c,4,color),0,lp);
            TextView text=(TextView)tab.getChildAt(1);text.setTextColor(color);text.setTypeface(SettingsStyle.font(c,selected));
        }
    }
    static final class LocalTab extends LinearLayout{
        boolean localGesture;
        LocalTab(Context c){super(c);}
    }
    static LinearLayout tab(Context c,String name,int kind,boolean selected){
        LocalTab l=new LocalTab(c);l.setOrientation(LinearLayout.VERTICAL);l.setGravity(Gravity.CENTER);
        l.setMinimumHeight(SettingsStyle.dp(c,48));l.setPadding(0,SettingsStyle.dp(c,4),0,SettingsStyle.dp(c,4));
        int color=selected?(SettingsStyle.dark(c)?0xffe4c265:0xff328042):SettingsStyle.secondary(c);
        l.addView(new DashboardGlyph(c,kind,color),new LinearLayout.LayoutParams(SettingsStyle.dp(c,26),SettingsStyle.dp(c,26)));
        TextView label=SettingsStyle.text(c,name,10,color,selected);label.setGravity(Gravity.CENTER);label.setSingleLine(true);
        l.addView(label,new LinearLayout.LayoutParams(-1,-2));
        l.setContentDescription(name);l.setFocusable(true);l.setClickable(true);
        l.setBackground(new RippleDrawable(ColorStateList.valueOf(0x18000000),null,SettingsStyle.rounded(c,Color.WHITE,10)));
        return l;
    }
}
