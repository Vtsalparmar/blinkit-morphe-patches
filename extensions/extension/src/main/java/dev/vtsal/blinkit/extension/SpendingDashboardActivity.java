package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.drawable.ColorDrawable;
import android.view.Window;
import android.view.WindowManager;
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
import android.widget.Button;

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
    private LocalDate asOf;
    private boolean scanComplete,allDated,monthZero,previousZero,yearZero;
    private ScrollView dashboardScroll;
    private LinearLayout calendarCard,calendarBody;
    private YearMonth calendarMonth;
    private LocalDate selectedDay;
    private SpendingCalendar calendarModel;
    private SpendingLedger.Totals month,previous,year,loaded;
    private LocalDate today;
    private boolean initialResume=true;
    private final Runnable syncListener=()->{if(!isFinishing()&&!isDestroyed())render();};
    private TextView[] filters;
    private Dialog periodDialog;
    @Override public void onCreate(Bundle saved){
        dark=SettingsStyle.dark(this);
        setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(saved);
        if(!RuntimePreferences.showDashboard()){finish();return;}
        if(saved!=null)period=saved.getString("period","6M");
        if(saved!=null){
            try{calendarMonth=YearMonth.parse(saved.getString("calendar_month",""));}catch(DateTimeException ignored){}
            try{selectedDay=LocalDate.parse(saved.getString("calendar_day",""));}catch(DateTimeException ignored){}
        }
        render();
    }
    @Override protected void onSaveInstanceState(Bundle b){b.putString("period",period);if(calendarMonth!=null)b.putString("calendar_month",calendarMonth.toString());if(selectedDay!=null)b.putString("calendar_day",selectedDay.toString());super.onSaveInstanceState(b);}
    @Override protected void onResume(){
        super.onResume();if(!RuntimePreferences.showDashboard()){finish();return;}
        if(dark!=SettingsStyle.dark(this)){recreate();return;}
        NativeHistorySync.addListener(syncListener);
        if(initialResume)initialResume=false;else render();
    }
    @Override protected void onPause(){NativeHistorySync.removeListener(syncListener);if(periodDialog!=null)periodDialog.dismiss();super.onPause();}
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
        int restoreScroll=dashboardScroll==null?0:dashboardScroll.getScrollY();
        records=NativeHistorySync.rows();
        if(records.isEmpty())records=SpendingHistoryCapture.rows();
        today=LocalDate.now(SpendingLedger.ZONE);
        missingYears=SpendingLedger.missingYears(records);
        asOf=NativeHistorySync.snapshotDate();
        dated=SpendingLedger.estimateDates(records,asOf);
        scanComplete=NativeHistorySync.scannedWithoutUnparsed();
        allDated=SpendingLedger.missingYears(dated)==0;
        calendarModel=new SpendingCalendar(dated,asOf,scanComplete);
        YearMonth current=YearMonth.from(today),earliest=calendarModel.firstMonth(current);
        if(calendarMonth==null||calendarMonth.isAfter(current))calendarMonth=current;
        if(calendarMonth.isBefore(earliest))calendarMonth=earliest;
        if(selectedDay!=null&&!YearMonth.from(selectedDay).equals(calendarMonth))selectedDay=null;
        LocalDate first=today.withDayOfMonth(1);
        month=SpendingLedger.totals(dated,first,first.plusMonths(1));
        previous=SpendingLedger.totals(dated,first.minusMonths(1),first);
        year=SpendingLedger.totals(dated,today.withDayOfYear(1),today.plusDays(1));
        loaded=SpendingLedger.totals(records,null,null);
        monthZero=zero(first,first.plusMonths(1));previousZero=zero(first.minusMonths(1),first);yearZero=zero(today.withDayOfYear(1),today.plusDays(1));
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
        ScrollView scroll=new ScrollView(this);dashboardScroll=scroll;scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        main=vertical();main.setPadding(dp(12),0,dp(12),dp(10));scroll.addView(main,new ScrollView.LayoutParams(-1,-2));
        int heroInk=0xff262611,heroMuted=0xff645325;
        LinearLayout hero=card(GOLD,12),top=horizontal(),numbers=vertical();weight(top,numbers);
        text(numbers,"This month",12,heroMuted,false);
        text(numbers,display(month,monthZero),36,heroInk,true);

        top.addView(new DashboardGlyph(this,8,heroInk),new LinearLayout.LayoutParams(dp(65),dp(65)));
        hero.addView(top);
        if(loaded.count>0){
            BigDecimal mv=SpendingPresentation.visible(month,monthZero),pv=SpendingPresentation.visible(previous,previousZero);
            String comparison=SpendingPresentation.difference(mv,pv),pct=SpendingPresentation.percentage(mv,pv);
            TextView compare=txt(comparison+(pct.isEmpty()?"":" ("+pct+")")+" · vs last month",12,heroInk,true);
            compare.setPadding(0,dp(8),0,0);hero.addView(compare);
            text(hero,"This month so far vs previous full month",10,heroMuted,false);
        }
        line(hero,0xffc4a34f);
        LinearLayout sub=horizontal();sub.setPadding(0,dp(8),0,0);
        weight(sub,metric("Last month",display(previous,previousZero),heroMuted,heroInk));gap(sub,12);weight(sub,metric("This year",display(year,yearZero),heroMuted,heroInk));hero.addView(sub);add(main,hero,0);
        LinearLayout stats=horizontal();
        weight(stats,stat("Orders this month",SpendingPresentation.count(month,monthZero),5,dark?0xff372c40:0xffefddf7,dark?0xffdbb7f2:0xff885ba0,dark?0xffead4fa:0xff583d6c));gap(stats,8);
        weight(stats,stat("Average order",SpendingPresentation.average(month,monthZero),6,dark?0xff234034:0xffd9efdf,dark?0xffabdcb8:0xff528560,dark?0xffd9f4df:0xff315c3e));add(main,stats,8);
        LinearLayout chart=card(surface,12),heading=horizontal();weight(heading,txt("Spending trend",15,ink,true));
        filters=new TextView[3];String[] choices={"3M","6M","All"};
        for(int i=0;i<3;i++){
            final String choice=choices[i];TextView t=txt(choice,11,muted,true);t.setGravity(Gravity.CENTER);
            t.setPadding(dp(7),dp(8),dp(7),dp(8));filters[i]=t;heading.addView(t);gap(heading,3);click(t,()->{period=choice;updateFilters();});
        }
        chart.addView(heading);
        chartBody=vertical();add(chart,chartBody,3);updateFilters();add(main,chart,8);
        LinearLayout life=card(GREEN,12),lifeRow=horizontal(),lifeText=vertical();
        text(lifeText,"Lifetime spending",12,0xffb3d6bd,false);text(lifeText,display(loaded,false),28,0xfff1f8e9,true);text(lifeText,loaded.count==0?"Waiting for order history":loaded.count+" delivered orders",12,0xffbfdfc6,false);
        if(loaded.count>0)text(lifeText,"Average order: "+loaded.average(),11,0xffbfdfc6,false);
        if(loaded.count>0&&!scanComplete)text(lifeText,"History sync incomplete",10,0xffbfdfc6,false);
        weight(lifeRow,lifeText);lifeRow.addView(new DashboardGlyph(this,9,0xffbfdfc6),new LinearLayout.LayoutParams(dp(57),dp(57)));life.addView(lifeRow);add(main,life,8);
        calendarCard=card(surface,12);text(calendarCard,"Spending calendar",16,ink,true);
        calendarBody=vertical();add(calendarCard,calendarBody,8);renderCalendar();add(main,calendarCard,8);
        add(main,action("Sync now",6,NativeHistorySync::request),8);
        TextView note=txt(NativeHistorySync.status()+"\nTap for sync details"+(missingYears>0?(allDated?"\nYears inferred from order sequence":"\nSome order dates unavailable"):""),11,muted,false);note.setGravity(Gravity.CENTER);click(note,this::diagnostics);add(main,note,8);
        LinearLayout nav=horizontal();nav.setBackgroundColor(surface);
        String[] titles={"Home","Order Again","Categories","Print","Insights"};
        for(int i=0;i<5;i++){
            final int index=i;LinearLayout tab=InsightsNavigation.tab(this,titles[i],i,i==4);
            if(i!=4)click(tab,()->navigate(index));else{tab.setClickable(false);tab.setSelected(true);}
            nav.addView(tab,new LinearLayout.LayoutParams(0,-2,1));
        }
        root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
        if(restoreScroll>0)scroll.post(()->scroll.scrollTo(0,restoreScroll));
    }
    private boolean zero(LocalDate from,LocalDate until){return SpendingPresentation.zeroSupported(dated,from,until,asOf,scanComplete,allDated);}
    private String display(SpendingLedger.Totals t,boolean zero){return SpendingPresentation.money(SpendingPresentation.visible(t,zero));}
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
        List<Bucket> buckets=new ArrayList<>();
        if(all){
            TreeSet<Integer> years=new TreeSet<>();
            for(SpendingLedger.Row r:dated)if(r.date!=null)years.add(r.date.getYear());
            for(int y:years){LocalDate from=LocalDate.of(y,1,1);buckets.add(bucket(String.valueOf(y),from,from.plusYears(1),true));}
        }else for(int i=n-1;i>=0;i--){
            LocalDate from=last.minusMonths(i);buckets.add(bucket(from.format(DateTimeFormatter.ofPattern("MMM",Locale.ENGLISH)),from,from.plusMonths(1),false));
        }
        if(buckets.isEmpty()){text(chartBody,"No dated orders available",12,muted,false);return;}
        Trend trend=new Trend(buckets);chartBody.addView(trend,new LinearLayout.LayoutParams(-1,dp(126)));
        text(chartBody,"Tap a bar for details",10,muted,false);
    }
    private static final class Bucket{
        final String label,title,priorTitle;final BigDecimal amount,prior;final SpendingLedger.Totals total;final boolean zero,yearly,current;
        Bucket(String label,String title,String priorTitle,BigDecimal amount,BigDecimal prior,SpendingLedger.Totals total,boolean zero,boolean yearly,boolean current){this.label=label;this.title=title;this.priorTitle=priorTitle;this.amount=amount;this.prior=prior;this.total=total;this.zero=zero;this.yearly=yearly;this.current=current;}
    }
    private Bucket bucket(String label,LocalDate from,LocalDate until,boolean yearly){
        SpendingLedger.Totals t=SpendingLedger.totals(dated,from,until);
        boolean z=zero(from,until);
        LocalDate priorStart=yearly?from.minusYears(1):from.minusMonths(1);
        SpendingLedger.Totals p=SpendingLedger.totals(dated,priorStart,from);
        String title=from.format(DateTimeFormatter.ofPattern(yearly?"uuuu":"MMMM uuuu",Locale.ENGLISH));
        String priorTitle=priorStart.format(DateTimeFormatter.ofPattern(yearly?"uuuu":"MMMM uuuu",Locale.ENGLISH));
        return new Bucket(label,title,priorTitle,SpendingPresentation.visible(t,z),SpendingPresentation.visible(p,zero(priorStart,from)),t,z,yearly,!today.isBefore(from)&&today.isBefore(until));
    }
    private void bucketDetails(Bucket b){
        if(isFinishing()||isDestroyed())return;
        if(periodDialog!=null)periodDialog.dismiss();
        final Dialog dialog=new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        periodDialog=dialog;
        dialog.setOnDismissListener(v->{if(periodDialog==dialog)periodDialog=null;});
        // The detail card follows Blinkit's theme and typography, just like
        // the dashboard. Scroll only when the available window is small.
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout outer=vertical();outer.setPadding(dp(16),dp(12),dp(16),dp(12));
        scroll.addView(outer,new ScrollView.LayoutParams(-1,-2));
        LinearLayout panel=card(surface,16);outer.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout header=horizontal();
        LinearLayout title=vertical();text(title,b.title,21,ink,true);
        text(title,b.yearly?"Yearly breakdown":"Monthly breakdown",12,muted,false);
        weight(header,title);
        TextView close=txt("×",25,ink,true);close.setGravity(Gravity.CENTER);
        close.setContentDescription("Close spending details");
        close.setBackground(SettingsStyle.rounded(this,bg,12));click(close,dialog::dismiss);
        header.addView(close,new LinearLayout.LayoutParams(dp(44),dp(44)));
        panel.addView(header);

        LinearLayout hero=card(GOLD,13);
        text(hero,b.current?"Total spent so far":"Total spent",12,0xff645325,false);
        text(hero,SpendingPresentation.money(b.amount),32,0xff262611,true);
        add(panel,hero,12);

        LinearLayout stats=horizontal();
        weight(stats,detailMetric("Delivered orders",SpendingPresentation.count(b.total,b.zero),5,
            dark?0xff372c40:0xffefddf7,dark?0xffead4fa:0xff583d6c));
        gap(stats,8);
        weight(stats,detailMetric("Average order",b.total.count>0?b.total.average():b.zero?"No orders":"N/A",6,
            dark?0xff234034:0xffd9efdf,dark?0xffd9f4df:0xff315c3e));
        add(panel,stats,8);

        LinearLayout comparison=card(bg,12);
        text(comparison,b.yearly?"Year-over-year":"Month-over-month",14,ink,true);
        BigDecimal scale=BigDecimal.ONE;
        if(b.amount!=null)scale=scale.max(b.amount);
        if(b.prior!=null)scale=scale.max(b.prior);
        comparisonRow(comparison,b.title,b.amount,scale,dark?GOLD:0xffc69e34);
        comparisonRow(comparison,b.priorTitle,b.prior,scale,dark?0xff77746b:0xffa4a69d);
        String diff=SpendingPresentation.difference(b.amount,b.prior);
        String pct=SpendingPresentation.percentage(b.amount,b.prior);
        if(b.amount!=null&&b.prior!=null){
            boolean higher=b.amount.compareTo(b.prior)>0;
            int deltaColor=higher?(dark?0xffffcb92:0xff8f4b1e):SettingsStyle.green(this);
            TextView change=txt(diff+(pct.isEmpty()?"":" ("+pct+")"),15,deltaColor,true);
            change.setPadding(0,dp(12),0,0);comparison.addView(change);
            if(b.current)text(comparison,"Current period so far vs previous full period",10,muted,false);
        }else{
            TextView unavailable=txt("Comparison unavailable",12,muted,false);
            unavailable.setPadding(0,dp(10),0,0);comparison.addView(unavailable);
        }
        add(panel,comparison,8);
        TextView done=txt("Done",15,0xff262611,true);done.setGravity(Gravity.CENTER);
        done.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),SettingsStyle.rounded(this,GOLD,12),null));
        click(done,dialog::dismiss);
        LinearLayout.LayoutParams buttonParams=new LinearLayout.LayoutParams(-1,dp(46));
        buttonParams.topMargin=dp(14);panel.addView(done,buttonParams);
        dialog.setContentView(scroll);dialog.setCancelable(true);dialog.setCanceledOnTouchOutside(true);
        Window window=dialog.getWindow();
        if(window!=null){window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setDimAmount(.62f);}
        dialog.show();
        if(window!=null)window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.WRAP_CONTENT);
    }
    private LinearLayout detailMetric(String label,String value,int icon,int color,int foreground){
        LinearLayout box=card(color,11);
        box.addView(new DashboardGlyph(this,icon,foreground),new LinearLayout.LayoutParams(dp(22),dp(22)));
        TextView amount=txt(value,21,foreground,true);amount.setPadding(0,dp(7),0,0);
        if(Build.VERSION.SDK_INT>=26){amount.setSingleLine(true);amount.setAutoSizeTextTypeUniformWithConfiguration(12,21,1,android.util.TypedValue.COMPLEX_UNIT_SP);}
        box.addView(amount,new LinearLayout.LayoutParams(-1,dp(32)));
        text(box,label,11,foreground,false);return box;
    }
    private void comparisonRow(LinearLayout parent,String label,BigDecimal amount,BigDecimal max,int fill){
        LinearLayout header=horizontal();weight(header,txt(label,12,muted,false));
        header.addView(txt(SpendingPresentation.money(amount),13,ink,true));add(parent,header,9);
        if(amount==null)return;
        View track=new View(this){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas){
                float h=getHeight(),w=getWidth();
                paint.setColor(dark?0xff414144:0xffe0e3dc);
                canvas.drawRoundRect(new RectF(0,0,w,h),h/2,h/2,paint);
                if(amount.signum()>0){
                    float fraction=amount.divide(max,6,java.math.RoundingMode.HALF_UP).floatValue();
                    float bar=Math.min(w,Math.max(h,w*fraction));
                    paint.setColor(fill);canvas.drawRoundRect(new RectF(0,0,bar,h),h/2,h/2,paint);
                }
            }
        };
        track.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(7));lp.topMargin=dp(4);parent.addView(track,lp);
    }
    private View action(String title,int icon,Runnable run){
        LinearLayout r=horizontal();r.setPadding(dp(10),dp(10),dp(8),dp(10));
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x20ffffff:0x12000000),SettingsStyle.rounded(this,surface,12),null));
        r.addView(new DashboardGlyph(this,icon,muted),new LinearLayout.LayoutParams(dp(20),dp(20)));gap(r,5);weight(r,txt(title,12,ink,true));text(r,"›",17,muted,false);click(r,run);return r;
    }
    private void loadOrders(){
        new AlertDialog.Builder(this).setTitle("Sync order history")
            .setMessage("Insights automatically syncs on app opening. You can retry now or open native history as a fallback. Totals update from the available order history.")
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
        if(dashboardScroll!=null&&calendarCard!=null){
            final ScrollView scroll=dashboardScroll;final View card=calendarCard;
            scroll.post(()->scroll.smoothScrollTo(0,card.getTop()));
        }
    }
    private void moveMonth(int delta){
        YearMonth target=calendarMonth.plusMonths(delta);
        if(target.isBefore(calendarModel.firstMonth(YearMonth.from(today)))||target.isAfter(YearMonth.from(today)))return;
        calendarMonth=target;selectedDay=null;renderCalendar();
    }
    private TextView calendarArrow(String glyph,String description,boolean enabled,Runnable run){
        TextView t=txt(glyph,24,enabled?ink:muted,true);t.setGravity(Gravity.CENTER);
        t.setAlpha(enabled?1f:.35f);t.setContentDescription(description);t.setEnabled(enabled);
        t.setBackground(SettingsStyle.rounded(this,bg,12));if(enabled)click(t,run);return t;
    }
    private void renderCalendar(){
        calendarBody.removeAllViews();
        YearMonth current=YearMonth.from(today),first=calendarModel.firstMonth(current);
        LinearLayout heading=horizontal();
        heading.addView(calendarArrow("‹","Previous month",calendarMonth.isAfter(first),()->moveMonth(-1)),new LinearLayout.LayoutParams(dp(38),dp(38)));
        TextView monthTitle=txt(calendarMonth.format(DateTimeFormatter.ofPattern("MMMM uuuu",Locale.ENGLISH)),16,ink,true);
        monthTitle.setGravity(Gravity.CENTER);weight(heading,monthTitle);
        heading.addView(calendarArrow("›","Next month",calendarMonth.isBefore(current),()->moveMonth(1)),new LinearLayout.LayoutParams(dp(38),dp(38)));
        calendarBody.addView(heading);
        LocalDate begin=calendarMonth.atDay(1),end=begin.plusMonths(1);
        SpendingLedger.Totals sum=SpendingLedger.totals(dated,begin,end);
        boolean zeroMonth=zero(begin,end);
        LinearLayout summary=horizontal();summary.setGravity(Gravity.CENTER_VERTICAL);
        TextView amount=txt(display(sum,zeroMonth),23,ink,true);weight(summary,amount);
        TextView count=txt(SpendingPresentation.count(sum,zeroMonth)+" orders",12,muted,false);summary.addView(count);
        add(calendarBody,summary,10);
        LinearLayout weekdays=horizontal();
        for(String day:new String[]{"M","T","W","T","F","S","S"}){
            TextView t=txt(day,11,muted,true);t.setGravity(Gravity.CENTER);
            weekdays.addView(t,new LinearLayout.LayoutParams(0,dp(24),1));
        }
        add(calendarBody,weekdays,5);
        int offset=SpendingCalendar.offset(calendarMonth);
        for(int week=0;week<SpendingCalendar.weeks(calendarMonth);week++){
            LinearLayout row=horizontal();
            for(int column=0;column<7;column++){
                int day=week*7+column-offset+1;
                View cell=day<1||day>calendarMonth.lengthOfMonth()?new View(this):calendarCell(calendarMonth.atDay(day));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(49),1);
                lp.setMargins(dp(1),dp(1),dp(1),dp(1));row.addView(cell,lp);
            }
            calendarBody.addView(row);
        }
        text(calendarBody,"Green = ordered   ·   ₹0 = no orders",10,muted,false);
        if(selectedDay!=null)renderSelectedDay();
        else {
            TextView hint=txt("Tap any date to see its orders",11,muted,false);
            hint.setPadding(0,dp(6),0,0);calendarBody.addView(hint);
        }
    }
    private View calendarCell(LocalDate day){
        List<SpendingLedger.Row> orders=calendarModel.orders(day);
        BigDecimal value=calendarModel.amount(day);
        boolean has=!orders.isEmpty(),selected=day.equals(selectedDay),future=day.isAfter(today);
        int green=dark?0xff284b38:0xffdcefdc,greenInk=dark?0xffc6e9c8:0xff225c32;
        int cellBg=selected?GOLD:has?green:bg,number=selected?0xff30280e:has?greenInk:future?muted:ink;
        LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER);cell.setPadding(dp(1),0,dp(1),0);
        cell.setBackground(SettingsStyle.rounded(this,cellBg,8));
        TextView dayText=txt(String.valueOf(day.getDayOfMonth()),13,number,true);dayText.setGravity(Gravity.CENTER);
        cell.addView(dayText,new LinearLayout.LayoutParams(-1,-2));
        String label=value==null?"":SpendingLedger.money(value);
        if(!label.isEmpty()){
            TextView price=txt(label,10,selected?0xff30280e:has?greenInk:muted,has);
            price.setGravity(Gravity.CENTER);price.setSingleLine(true);
            if(Build.VERSION.SDK_INT>=26)price.setAutoSizeTextTypeUniformWithConfiguration(7,10,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            cell.addView(price,new LinearLayout.LayoutParams(-1,dp(15)));
        }else cell.addView(new View(this),new LinearLayout.LayoutParams(-1,dp(15)));
        cell.setContentDescription(day.format(DateTimeFormatter.ofPattern("d MMMM uuuu",Locale.ENGLISH))+", "+(future?"future date":has?orders.size()+" orders, "+SpendingLedger.money(value):value==null?"no history available":"no orders"));
        if(future)cell.setAlpha(.45f);
        else click(cell,()->{selectedDay=day;renderCalendar();});
        return cell;
    }
    private void renderSelectedDay(){
        LinearLayout detail=card(bg,10);
        text(detail,selectedDay.format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Locale.ENGLISH)),14,ink,true);
        List<SpendingLedger.Row> orders=calendarModel.orders(selectedDay);
        BigDecimal amount=calendarModel.amount(selectedDay);
        if(orders.isEmpty())text(detail,amount==null?"No history available for this date":"No orders · ₹0",12,muted,false);
        else {
            text(detail,SpendingLedger.money(amount)+" total · "+orders.size()+(orders.size()==1?" order":" orders"),13,ink,true);
            if(orders.size()>1)for(int i=0;i<orders.size();i++){
                LinearLayout r=horizontal();TextView label=txt("Order "+(i+1),12,muted,false);weight(r,label);
                r.addView(txt(SpendingLedger.money(orders.get(i).amount),12,ink,true));add(detail,r,5);
            }
        }
        add(calendarBody,detail,8);
    }
    private final class Trend extends LinearLayout{
        Trend(List<Bucket> buckets){
            super(SpendingDashboardActivity.this);setOrientation(HORIZONTAL);
            float max=1;for(Bucket b:buckets)if(b.amount!=null)max=Math.max(max,b.amount.floatValue());
            for(int i=0;i<buckets.size();i++){
                Bucket b=buckets.get(i);Bar bar=new Bar(b,max,i==buckets.size()-1);
                addView(bar,new LinearLayout.LayoutParams(0,-1,1));
                bar.setContentDescription(b.title+", "+SpendingPresentation.money(b.amount)+", "+SpendingPresentation.count(b.total,b.zero)+" delivered orders. Tap for details.");
                click(bar,()->bucketDetails(b));
            }
        }
    }
    private final class Bar extends View{
        final Bucket bucket;final float max;final boolean latest;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        Bar(Bucket b,float max,boolean latest){super(SpendingDashboardActivity.this);bucket=b;this.max=max;this.latest=latest;}
        private void fitted(Canvas c,String s,float x,float y,float size,int color){
            paint.setTextSize(size);paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            float available=Math.max(1,getWidth()-dp(2)),actual=paint.measureText(s);
            if(actual>available)paint.setTextSize(size*available/actual);
            paint.setColor(color);paint.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,paint);
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            float w=getWidth(),h=getHeight(),center=w/2,base=h-dp(20),top=dp(22);
            BigDecimal v=bucket.amount;
            if(v!=null){
                float barHeight=v.signum()==0?dp(2):Math.max(dp(3),(base-top)*v.floatValue()/max);
                float y=base-barHeight;
                paint.setColor(latest?GOLD:(dark?0xff9d8950:0xffe1cd81));
                canvas.drawRoundRect(new RectF(center-w*.31f,y,center+w*.31f,base),dp(5),dp(5),paint);
                fitted(canvas,SpendingPresentation.money(v),center,y-dp(5),dp(12),ink);
            }else fitted(canvas,"N/A",center,base-dp(5),dp(11),muted);
            fitted(canvas,bucket.label,center,h-dp(4),dp(11),muted);
        }
    }
    private void navigate(int i){
        if(InsightsNavigation.returnTo(this,i))return;
        Toast.makeText(this,"Open the corresponding tab in Blinkit",Toast.LENGTH_SHORT).show();finish();
    }
}
