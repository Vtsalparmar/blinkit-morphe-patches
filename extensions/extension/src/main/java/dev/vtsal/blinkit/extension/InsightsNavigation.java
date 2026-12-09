package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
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
            tab.setOnClickListener(v->open(c));
            bar.addView(tab);host=new WeakReference<>(bar);
            collapse(bar);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    public static void collapse(ViewGroup bar){
        if(bar==null||!RuntimePreferences.showDashboard())return;
        try{
            View local=bar.findViewWithTag(TAG);if(local==null)return;
            float progress=((Number)field(bar,"V0")).floatValue();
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
    public static void open(Context c){
        if(!RuntimePreferences.showDashboard())return;
        try{
            Intent i=new Intent(c,SpendingDashboardActivity.class);
            if(!(c instanceof Activity))i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        }catch(RuntimeException ignored){}
    }
    static boolean returnTo(Activity dashboard,int index){
        ViewGroup bar=host.get();
        if(bar==null||!bar.isAttachedToWindow()||index<0||index>=4||bar.getChildCount()<4)return false;
        View v=bar.getChildAt(index);
        try{if(!expected(v,index))return false;}catch(ReflectiveOperationException|RuntimeException|LinkageError e){return false;}
        dashboard.finish();
        // Only an explicit user tap returns to a stock tab. No network calls
        // or stock selection changes merely from opening Insights.
        v.postDelayed(()->{if(v.isAttachedToWindow()&&v.isEnabled())v.performClick();},180);
        return true;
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
