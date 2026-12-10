package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.math.BigDecimal;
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
    private LinearLayout chartBody;
    private List<SpendingLedger.Row> records=Collections.emptyList(),dated=Collections.emptyList();
    private int missingYears;
    private boolean estimateYears;
    private SpendingLedger.Totals month,previous,year,loaded;
    private LocalDate today;
    private boolean initialResume=true;
    private final Runnable syncListener=()->{if(!isFinishing()&&!isDestroyed())render();};
    private TextView[] filters;
    @Override public void onCreate(Bundle saved){
        dark=SettingsStyle.dark(this);
        setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(saved);
        if(!RuntimePreferences.showDashboard()){finish();return;}
        if(saved!=null)period=saved.getString("period","6M");
        estimateYears=getPreferences(MODE_PRIVATE).getBoolean("estimate_order_years",true);
        render();
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putString("period",period);super.onSaveInstanceState(b);}
    @Override protected void onResume(){
        super.onResume();if(!RuntimePreferences.showDashboard()){finish();return;}
        if(dark!=SettingsStyle.dark(this)){recreate();return;}
        NativeHistorySync.addListener(syncListener);
        if(initialResume)initialResume=false;else render();
    }
    @Override protected void onPause(){NativeHistorySync.removeListener(syncListener);super.onPause();}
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
        records=NativeHistorySync.rows();
        if(records.isEmpty())records=SpendingHistoryCapture.rows();
        today=LocalDate.now(SpendingLedger.ZONE);
        missingYears=SpendingLedger.missingYears(records);
        dated=estimateYears?SpendingLedger.estimateDates(records,NativeHistorySync.snapshotDate()):records;
        LocalDate first=today.withDayOfMonth(1);
        month=SpendingLedger.totals(dated,first,first.plusMonths(1));
        previous=SpendingLedger.totals(dated,first.minusMonths(1),first);
        year=SpendingLedger.totals(dated,today.withDayOfYear(1),today.plusDays(1));
        loaded=SpendingLedger.totals(records,null,null);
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
        text(numbers,missingYears>0?(estimateYears?"This month · estimated":"This month · dated only"):"This month · loaded",12,heroMuted,false);
        text(numbers,periodValue(month.value()),36,heroInk,true);
        TextView unknown=txt(loaded.count==0?"Automatic sync":missingYears>0?(estimateYears?"Year estimated · tap":"Year missing · tap"):"Partial · before refunds",11,0xfff0f8dc,true);unknown.setBackground(SettingsStyle.rounded(this,0xff315631,20));unknown.setPadding(dp(8),dp(5),dp(8),dp(5));numbers.addView(unknown,new LinearLayout.LayoutParams(-2,-2));if(missingYears>0)click(unknown,this::yearOptions);
        top.addView(new DashboardGlyph(this,8,heroInk),new LinearLayout.LayoutParams(dp(65),dp(65)));
        hero.addView(top);line(hero,0xffc4a34f);
        LinearLayout sub=horizontal();sub.setPadding(0,dp(8),0,0);
        weight(sub,metric("Last month",periodValue(previous.value()),heroMuted,heroInk));gap(sub,12);weight(sub,metric("This year",periodValue(year.value()),heroMuted,heroInk));hero.addView(sub);add(main,hero,0);
        LinearLayout stats=horizontal();
        weight(stats,stat("Orders this month",month.count==0?"—":periodValue(String.valueOf(month.count)),5,dark?0xff372c40:0xffefddf7,dark?0xffdbb7f2:0xff885ba0,dark?0xffead4fa:0xff583d6c));gap(stats,8);
        weight(stats,stat("Average order",periodValue(month.average()),6,dark?0xff234034:0xffd9efdf,dark?0xffabdcb8:0xff528560,dark?0xffd9f4df:0xff315c3e));add(main,stats,8);
        LinearLayout chart=card(surface,12),heading=horizontal();weight(heading,txt("Spending trend",15,ink,true));
        filters=new TextView[3];String[] choices={"3M","6M","All"};
        for(int i=0;i<3;i++){
            final String choice=choices[i];TextView t=txt(choice,11,muted,true);t.setGravity(Gravity.CENTER);
            t.setPadding(dp(7),dp(8),dp(7),dp(8));filters[i]=t;heading.addView(t);gap(heading,3);click(t,()->{period=choice;updateFilters();});
        }
        chart.addView(heading);
        chartBody=vertical();add(chart,chartBody,3);updateFilters();add(main,chart,8);
        LinearLayout life=card(GREEN,12),lifeRow=horizontal(),lifeText=vertical();
        text(lifeText,"Loaded order value",12,0xffb3d6bd,false);text(lifeText,loaded.value(),28,0xfff1f8e9,true);text(lifeText,loaded.count==0?"Lifetime total not verified":loaded.count+" delivered orders · before refunds",12,0xffbfdfc6,false);
        weight(lifeRow,lifeText);lifeRow.addView(new DashboardGlyph(this,9,0xffbfdfc6),new LinearLayout.LayoutParams(dp(57),dp(57)));life.addView(lifeRow);add(main,life,8);
        LinearLayout actions=horizontal();weight(actions,action("Calendar",7,this::calendar));gap(actions,8);weight(actions,action("Sync now",6,NativeHistorySync::request));add(main,actions,8);
        TextView note=txt(NativeHistorySync.status()+"\nTap for sync details",11,muted,false);note.setGravity(Gravity.CENTER);click(note,this::diagnostics);add(main,note,8);
        LinearLayout nav=horizontal();nav.setBackgroundColor(surface);
        String[] titles={"Home","Order Again","Categories","Print","Insights"};
        for(int i=0;i<5;i++){
            final int index=i;LinearLayout tab=InsightsNavigation.tab(this,titles[i],i,i==4);
            if(i!=4)click(tab,()->navigate(index));else{tab.setClickable(false);tab.setSelected(true);}
            nav.addView(tab,new LinearLayout.LayoutParams(0,-2,1));
        }
        root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
    }
    private String periodValue(String v){return missingYears>0&&estimateYears&&!"—".equals(v)?"~"+v:v;}
    private void yearOptions(){
        new AlertDialog.Builder(this).setTitle("Order years missing")
            .setMessage("Blinkit omits the year for "+missingYears+" loaded orders. Estimated mode assigns each day/month its most recent occurrence before the sync date. Older orders may belong to another year. The ~ amounts, counts, chart and calendar are estimates, not verified period totals. Loaded order value is unaffected and does not deduct unverified refunds.")
            .setPositiveButton(estimateYears?"Use dated orders only":"Show estimated years",(dialog,which)->{
                estimateYears=!estimateYears;getPreferences(MODE_PRIVATE).edit().putBoolean("estimate_order_years",estimateYears).apply();render();
            }).setNegativeButton("Close",null).show();
    }
    private LinearLayout metric(String label,String value,int sub,int color){LinearLayout v=vertical();text(v,label,11,sub,false);text(v,value,19,color,true);return v;}
    private LinearLayout stat(String label,String value,int icon,int background,int color,int number){
        LinearLayout c=card(background,12),row=horizontal();row.addView(new DashboardGlyph(this,icon,color),new LinearLayout.LayoutParams(dp(25),dp(25)));
        TextView t=txt(value,26,number,true);t.setGravity(Gravity.END);weight(row,t);c.addView(row);text(c,label,12,color,false);return c;
    }
    private void updateFilters(){
        String[] opts={"3M","6M","All"};
        for(int i=0;i<filters.length;i++){boolean selected=opts[i].equals(period);filters[i].setBackground(SettingsStyle.rounded(this,selected?GOLD:surface,18));filters[i].setTextColor(selected?0xff31290e:muted);filters[i].setSelected(selected);}
        chartBody.removeAllViews();
        if(records.isEmpty()){
            chartMessage=txt(NativeHistorySync.status(),12,muted,false);chartMessage.setGravity(Gravity.CENTER);chartMessage.setMinHeight(dp(70));chartBody.addView(chartMessage);return;
        }
        boolean all="All".equals(period);int n="3M".equals(period)?3:6;
        LocalDate last=today.withDayOfMonth(1);
        List<String> labels=new ArrayList<>();List<BigDecimal> values=new ArrayList<>();
        if(all){
            TreeMap<Integer,BigDecimal> totals=new TreeMap<>();
            for(SpendingLedger.Row r:dated)if(r.date!=null)totals.merge(r.date.getYear(),r.amount,BigDecimal::add);
            for(Map.Entry<Integer,BigDecimal> e:totals.entrySet()){labels.add(String.valueOf(e.getKey()));values.add(e.getValue());}
        }else for(int i=n-1;i>=0;i--){
            LocalDate d=last.minusMonths(i);SpendingLedger.Totals t=SpendingLedger.totals(dated,d,d.plusMonths(1));
            labels.add(d.format(DateTimeFormatter.ofPattern("MMM",Locale.ENGLISH)));values.add(t.count==0?null:t.amount);
        }
        if(labels.isEmpty()){text(chartBody,"No full dates available · tap year option above",12,muted,false);return;}
        Trend trend=new Trend(labels,values);chartBody.addView(trend,new LinearLayout.LayoutParams(-1,dp(105)));
        text(chartBody,missingYears>0?(estimateYears?"Estimated years · gaps = unknown":"Dated orders only · gaps = unknown"):"Loaded order amounts · gaps = unknown",10,muted,false);
    }
    private View action(String title,int icon,Runnable run){
        LinearLayout r=horizontal();r.setPadding(dp(10),dp(10),dp(8),dp(10));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x20ffffff:0x12000000),SettingsStyle.rounded(this,surface,12),null));
        r.addView(new DashboardGlyph(this,icon,muted),new LinearLayout.LayoutParams(dp(20),dp(20)));gap(r,5);weight(r,txt(title,12,ink,true));text(r,"›",17,muted,false);click(r,run);return r;
    }
    private void loadOrders(){
        new AlertDialog.Builder(this).setTitle("Sync order history")
            .setMessage("Insights automatically syncs on app opening. You can retry now or open native history as a fallback. Loaded amounts may be partial and do not account for unverified refunds.")
            .setPositiveButton("Sync now",(d,w)->NativeHistorySync.request())
            .setNeutralButton("Open history",(d,w)->navigate(1)).setNegativeButton("Cancel",null).show();
    }
    private void diagnostics(){
        new AlertDialog.Builder(this).setTitle("History sync").setMessage(NativeHistorySync.details()+"\n\nManual history: "+SpendingHistoryCapture.details())
            .setPositiveButton("OK",null).setNeutralButton("Copy details",(d,w)->{
                android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                cb.setPrimaryClip(android.content.ClipData.newPlainText("History sync",NativeHistorySync.details()+"\n\n"+SpendingHistoryCapture.details()));
            }).show();
    }
    private void calendar(){
        if(records.isEmpty()){loadOrders();return;}
        TreeMap<LocalDate,BigDecimal> days=new TreeMap<>(Comparator.reverseOrder());
        for(SpendingLedger.Row r:dated)if(r.date!=null)days.merge(r.date,r.amount,BigDecimal::add);
        List<String> labels=new ArrayList<>();
        for(Map.Entry<LocalDate,BigDecimal> e:days.entrySet())labels.add(e.getKey().format(DateTimeFormatter.ofPattern("d MMM uuuu",Locale.ENGLISH))+"    "+SpendingLedger.money(e.getValue()));
                if(!estimateYears&&missingYears>0){
            TreeMap<MonthDay,BigDecimal> undated=new TreeMap<>(Comparator.reverseOrder());
            for(SpendingLedger.Row r:records)if(r.date==null&&r.monthDay!=null)undated.merge(r.monthDay,r.amount,BigDecimal::add);
            for(Map.Entry<MonthDay,BigDecimal> e:undated.entrySet())labels.add(e.getKey().format(DateTimeFormatter.ofPattern("d MMM",Locale.ENGLISH))+" (year unknown)    "+SpendingLedger.money(e.getValue()));
        }
        new AlertDialog.Builder(this).setTitle(missingYears>0&&estimateYears?"Shopping days · estimated years":"Shopping days · loaded history").setItems(labels.toArray(new String[0]),null).setPositiveButton("OK",null).show();
    }
    private final class Trend extends View{
        final List<String> labels;final List<BigDecimal> values;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Trend(List<String> labels,List<BigDecimal> values){super(SpendingDashboardActivity.this);this.labels=labels;this.values=values;setContentDescription("Bar chart of loaded order values");}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);int n=labels.size();if(n==0)return;float w=getWidth(),h=getHeight(),base=h-dp(17),step=w/n,max=1;
            for(BigDecimal v:values)if(v!=null)max=Math.max(max,v.floatValue());
            paint.setTextSize(dp(10));paint.setTextAlign(Paint.Align.CENTER);
            for(int i=0;i<n;i++){
                float center=step*(i+.5f);BigDecimal v=values.get(i);
                if(v!=null){float bh=Math.max(dp(2),(base-dp(16))*v.floatValue()/max);paint.setColor(i==n-1?GOLD:(dark?0xff676149:0xffe8dba3));canvas.drawRoundRect(new RectF(center-step*.3f,base-bh,center+step*.3f,base),dp(5),dp(5),paint);}
                paint.setColor(muted);canvas.drawText(labels.get(i),center,h-dp(3),paint);
                if(v==null)canvas.drawText("—",center,base-dp(3),paint);
            }
        }
    }
    private void navigate(int i){
        if(InsightsNavigation.returnTo(this,i))return;
        Toast.makeText(this,"Open the corresponding tab in Blinkit",Toast.LENGTH_SHORT).show();finish();
    }
}
