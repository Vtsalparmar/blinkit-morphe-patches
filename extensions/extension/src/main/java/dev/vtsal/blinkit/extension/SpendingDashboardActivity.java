package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Alpha 5 layout foundation. No fake order data; unknown values are not zero. */
public final class SpendingDashboardActivity extends Activity {
    private static final int GOLD=0xffe4c265,GREEN=0xff194b37;
    private boolean dark;
    private int ink,muted,surface,bg;
    private LinearLayout main;
    private String period="6M";
    private TextView chartMessage;
    private TextView[] filters;
    @Override public void onCreate(Bundle saved){
        dark=SettingsStyle.dark(this);
        setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(saved);
        if(!RuntimePreferences.showDashboard()){finish();return;}
        if(saved!=null)period=saved.getString("period","6M");
        render();
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putString("period",period);super.onSaveInstanceState(b);}
    @Override protected void onResume(){super.onResume();if(!RuntimePreferences.showDashboard()){finish();return;}if(dark!=SettingsStyle.dark(this))recreate();}
    private int dp(int n){return SettingsStyle.dp(this,n);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView txt(String s,int sp,int color,boolean bold){TextView t=SettingsStyle.text(this,s,sp,color,bold);t.setIncludeFontPadding(false);return t;}
    private void text(LinearLayout p,String s,int sp,int c,boolean bold){p.addView(txt(s,sp,c,bold));}
    private LinearLayout card(int color,int padding){LinearLayout l=vertical();l.setBackground(SettingsStyle.rounded(this,color,18));l.setPadding(dp(padding),dp(padding),dp(padding),dp(padding));return l;}
    private void add(LinearLayout parent,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);parent.addView(v,p);}
    private void weight(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    private void gap(LinearLayout p,int w){p.addView(new View(this),new LinearLayout.LayoutParams(dp(w),dp(1)));}
    private void line(LinearLayout p,int c){View v=new View(this);v.setBackgroundColor(c);add(p,v,8);v.getLayoutParams().height=dp(1);}
    private void click(View v,Runnable action){v.setClickable(true);v.setFocusable(true);v.setOnClickListener(x->action.run());}
    private void render(){
        ink=dark?0xfff5f5f5:0xff242722;muted=dark?0xffaaaab2:0xff71776e;surface=dark?0xff242427:0xffffffff;bg=dark?0xff151517:0xfff4f5f2;
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT>=30&&getWindow().getInsetsController()!=null){
            int mask=android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(dark?0:mask,mask);
        }
        LinearLayout root=vertical();root.setBackgroundColor(bg);
        if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
        });
        setContentView(root);root.requestApplyInsets();
        LinearLayout toolbar=horizontal();toolbar.setPadding(dp(10),dp(8),dp(12),dp(8));
        DashboardGlyph back=new DashboardGlyph(this,10,ink);back.setContentDescription("Back");click(back,this::finish);
        toolbar.addView(back,new LinearLayout.LayoutParams(dp(36),dp(36)));
        weight(toolbar,txt("Spending insights",21,ink,true));
        DashboardGlyph cal=new DashboardGlyph(this,7,dark?GOLD:0xff357a3c);cal.setContentDescription("Calendar");click(cal,this::calendar);
        toolbar.addView(cal,new LinearLayout.LayoutParams(dp(32),dp(32)));root.addView(toolbar);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        main=vertical();main.setPadding(dp(12),0,dp(12),dp(10));scroll.addView(main,new ScrollView.LayoutParams(-1,-2));
        int heroInk=0xff262611,heroMuted=0xff645325;
        LinearLayout hero=card(GOLD,12),top=horizontal(),numbers=vertical();weight(top,numbers);
        text(numbers,"Spent this month",12,heroMuted,false);
        text(numbers,"—",39,heroInk,true);
        TextView unknown=txt("Order data not connected",11,0xfff0f8dc,true);unknown.setBackground(SettingsStyle.rounded(this,0xff315631,20));unknown.setPadding(dp(8),dp(5),dp(8),dp(5));numbers.addView(unknown,new LinearLayout.LayoutParams(-2,-2));
        top.addView(new DashboardGlyph(this,8,heroInk),new LinearLayout.LayoutParams(dp(65),dp(65)));
        hero.addView(top);line(hero,0xffc4a34f);
        LinearLayout sub=horizontal();sub.setPadding(0,dp(8),0,0);
        weight(sub,metric("Last month","—",heroMuted,heroInk));gap(sub,12);weight(sub,metric("This year","—",heroMuted,heroInk));hero.addView(sub);add(main,hero,0);
        LinearLayout stats=horizontal();
        weight(stats,stat("Orders this month",5,dark?0xff372c40:0xffefddf7,dark?0xffdbb7f2:0xff885ba0,dark?0xffead4fa:0xff583d6c));gap(stats,8);
        weight(stats,stat("Average order",6,dark?0xff234034:0xffd9efdf,dark?0xffabdcb8:0xff528560,dark?0xffd9f4df:0xff315c3e));add(main,stats,8);
        LinearLayout chart=card(surface,12),heading=horizontal();weight(heading,txt("Spending trend",15,ink,true));
        filters=new TextView[3];String[] choices={"3M","6M","All"};
        for(int i=0;i<3;i++){
            final String choice=choices[i];TextView t=txt(choice,11,muted,true);t.setGravity(Gravity.CENTER);
            t.setPadding(dp(7),dp(8),dp(7),dp(8));filters[i]=t;heading.addView(t);gap(heading,3);click(t,()->{period=choice;updateFilters();});
        }
        chart.addView(heading);
        chartMessage=txt("",12,muted,false);chartMessage.setGravity(Gravity.CENTER);chartMessage.setMinHeight(dp(70));add(chart,chartMessage,3);updateFilters();add(main,chart,8);
        LinearLayout life=card(GREEN,12),lifeRow=horizontal(),lifeText=vertical();
        text(lifeText,"Lifetime spending",12,0xffb3d6bd,false);text(lifeText,"—",28,0xfff1f8e9,true);text(lifeText,"Completed orders: —",12,0xffbfdfc6,false);
        weight(lifeRow,lifeText);lifeRow.addView(new DashboardGlyph(this,9,0xffbfdfc6),new LinearLayout.LayoutParams(dp(57),dp(57)));life.addView(lifeRow);add(main,life,8);
        LinearLayout actions=horizontal();weight(actions,action("Calendar",7,this::calendar));gap(actions,8);weight(actions,action("Order history",6,()->navigate(1)));add(main,actions,8);
        TextView note=txt("Alpha 5 preview · spending data unavailable",11,muted,false);note.setGravity(Gravity.CENTER);add(main,note,8);
        LinearLayout nav=horizontal();nav.setBackgroundColor(surface);
        String[] titles={"Home","Order Again","Categories","Print","Insights"};
        for(int i=0;i<5;i++){
            final int index=i;LinearLayout tab=InsightsNavigation.tab(this,titles[i],i,i==4);
            if(i!=4)click(tab,()->navigate(index));else{tab.setClickable(false);tab.setSelected(true);}
            nav.addView(tab,new LinearLayout.LayoutParams(0,-2,1));
        }
        root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
    }
    private LinearLayout metric(String label,String value,int sub,int color){LinearLayout v=vertical();text(v,label,11,sub,false);text(v,value,19,color,true);return v;}
    private LinearLayout stat(String label,int icon,int background,int color,int number){
        LinearLayout c=card(background,12),row=horizontal();row.addView(new DashboardGlyph(this,icon,color),new LinearLayout.LayoutParams(dp(25),dp(25)));
        TextView t=txt("—",26,number,true);t.setGravity(Gravity.END);weight(row,t);c.addView(row);text(c,label,12,color,false);return c;
    }
    private void updateFilters(){
        String[] opts={"3M","6M","All"};
        for(int i=0;i<filters.length;i++){boolean selected=opts[i].equals(period);filters[i].setBackground(SettingsStyle.rounded(this,selected?GOLD:surface,18));filters[i].setTextColor(selected?0xff31290e:muted);filters[i].setSelected(selected);}
        chartMessage.setText("No verified order data\n"+("All".equals(period)?"All-time history":"Last "+period.charAt(0)+" months")+" not available");
    }
    private View action(String title,int icon,Runnable run){
        LinearLayout r=horizontal();r.setPadding(dp(10),dp(10),dp(8),dp(10));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x20ffffff:0x12000000),SettingsStyle.rounded(this,surface,12),null));
        r.addView(new DashboardGlyph(this,icon,muted),new LinearLayout.LayoutParams(dp(20),dp(20)));gap(r,5);weight(r,txt(title,12,ink,true));text(r,"›",17,muted,false);click(r,run);return r;
    }
    private void calendar(){new AlertDialog.Builder(this).setTitle("Shopping calendar").setMessage("Dated, verified order history is not connected in this preview. No spending dates have been assumed.").setPositiveButton("OK",null).show();}
    private void navigate(int i){
        if(InsightsNavigation.returnTo(this,i))return;
        Toast.makeText(this,"Open the corresponding tab in Blinkit",Toast.LENGTH_SHORT).show();finish();
    }
}
