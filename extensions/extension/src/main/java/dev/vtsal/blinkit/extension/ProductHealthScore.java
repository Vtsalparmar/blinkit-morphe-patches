package dev.vtsal.blinkit.extension;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.WeakHashMap;

/** PDP-only, per native view-model state. No network, persistence, or product identifiers.
 * Card is inserted immediately below the toolbar, not over native content. */
public final class ProductHealthScore {
    private static final String VM="com.blinkit.quickdelivery.ui.screens.pdp.PDPViewModel";
    private static final String FRAGMENT="com.blinkit.quickdelivery.ui.screens.pdp.PdpFragment";
    private static final String BINDING="com.blinkit.commonwidgetized.ui.databinding.e";
    private static final String PARAMS="androidx.constraintlayout.widget.d";
    private static final String TAG="BlinkitHealthScore";
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final WeakHashMap<Object,State> STATES=new WeakHashMap<>();
    private static volatile String lastCheck="Not checked yet";
    public static String status(){return lastCheck;}
    private ProductHealthScore(){}
    private static boolean exact(Object o,String s){return o!=null&&s.equals(o.getClass().getName());}
    private static void main(Runnable task){if(Looper.myLooper()==Looper.getMainLooper())task.run();else MAIN.post(task);}
    private static boolean fullRequest(Object mode){return mode instanceof Enum&&("DEFAULT".equals(((Enum<?>)mode).name())||"REFRESH".equals(((Enum<?>)mode).name()));}
    private static State state(Object vm){
        State s=STATES.get(vm);if(s==null){s=new State();STATES.put(vm,s);}return s;
    }
    public static void clear(Object vm,Object mode){
        if(!exact(vm,VM)||!fullRequest(mode))return;
        main(()->{State s=state(vm);s.result=null;s.render();});
    }
    /** Called only on the stock base response delivery, including deferred carousel pages. */
    public static void receive(Object vm,Object mode,Object page){
        if(!exact(vm,VM)||!fullRequest(mode))return;
        HealthScorePolicy.Result r=null;
        try{r=HealthScoreReader.read(page);}
        catch(RuntimeException|LinkageError ignored){}
        final HealthScorePolicy.Result result=r;
        main(()->{State s=state(vm);s.result=result;s.render();
            lastCheck=result==null?"No supported nutrition section":result.rated()?"Complete nutrition label":"Incomplete or ambiguous nutrition label";
            Log.d(TAG,lastCheck);});
    }
    public static void attach(Object fragment){
        if(!exact(fragment,FRAGMENT))return;
        try{
            Object vm=fragment.getClass().getMethod("w5").invoke(fragment);
            if(!exact(vm,VM))return;
            Field f=Class.forName("com.blinkit.commons.ui.base.ui.fragment.ViewBindingFragment").getDeclaredField("J1");f.setAccessible(true);
            Object binding=f.get(fragment);if(!exact(binding,BINDING))return;
            Object root=HealthScoreReader.field(binding,"a"),wrap=HealthScoreReader.field(binding,"j"),toolbar=HealthScoreReader.field(binding,"k");
            if(!(root instanceof ViewGroup)||!(wrap instanceof View)||!(toolbar instanceof View))return;
            main(()->{State s=state(vm);s.bind((ViewGroup)root,(View)wrap,(View)toolbar);});
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    public static void detach(Object fragment){
        if(!exact(fragment,FRAGMENT))return;
        try{
            Object vm=fragment.getClass().getMethod("w5").invoke(fragment);
            main(()->{State s=STATES.get(vm);if(s!=null){s.remove();s.root.clear();s.wrap.clear();s.toolbar.clear();}});
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    private static final class State{
        WeakReference<ViewGroup> root=new WeakReference<>(null);
        WeakReference<View> wrap=new WeakReference<>(null),toolbar=new WeakReference<>(null),card=new WeakReference<>(null);
        HealthScorePolicy.Result result;
        String shown="";
        void bind(ViewGroup r,View w,View t){
            if(root.get()!=r||wrap.get()!=w){remove();root=new WeakReference<>(r);wrap=new WeakReference<>(w);toolbar=new WeakReference<>(t);}
            render();
        }
        void remove(){
            View c=card.get(),w=wrap.get(),t=toolbar.get();ViewGroup r=root.get();
            try{
                if(c!=null&&w!=null&&t!=null&&exact(w.getLayoutParams(),PARAMS)){
                    Field top=w.getLayoutParams().getClass().getField("j");
                    if(top.getInt(w.getLayoutParams())==c.getId()){
                        top.setInt(w.getLayoutParams(),t.getId());w.requestLayout();
                    }
                }
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            if(c!=null&&r!=null&&c.getParent()==r)r.removeView(c);
            card.clear();shown="";
        }
        void render(){
            ViewGroup r=root.get();View w=wrap.get(),t=toolbar.get();
            if(r==null||w==null||t==null||w.getParent()!=r||t.getParent()!=r){remove();return;}
            if(!RuntimePreferences.enabled("health_score")||result==null){remove();return;}
            String sig=result.signature()+":"+SettingsStyle.dark(r.getContext());
            if(sig.equals(shown)&&card.get()!=null&&card.get().getParent()==r)return;
            remove();
            if(r.getId()!=0x7f0b05aa||w.getId()!=0x7f0b1508||t.getId()!=0x7f0b16aa||!exact(w.getLayoutParams(),PARAMS))return;
            View newCard=null;
            try{
                // DEX ConstraintLayout.z0 verifies j is TOP-to-BOTTOM.
                // Refuse unknown layout or an already altered top anchor.
                Field top=w.getLayoutParams().getClass().getField("j");
                if(top.getInt(w.getLayoutParams())!=t.getId()){lastCheck="Product layout not supported";return;}
                newCard=create(r.getContext(),result);newCard.setId(View.generateViewId());
                ViewGroup.LayoutParams p=(ViewGroup.LayoutParams)w.getLayoutParams().getClass().getConstructor(int.class,int.class).newInstance(-1,-2);
                top.setInt(p,t.getId());
                r.addView(newCard,r.indexOfChild(w),p);
                card=new WeakReference<>(newCard);
                top.setInt(w.getLayoutParams(),newCard.getId());w.requestLayout();
                shown=sig;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
                remove();
                if(newCard!=null&&newCard.getParent()==r)r.removeView(newCard);
                lastCheck="Product layout not supported";Log.d(TAG,"PDP layout unsupported");
            }
        }
    }
    private static int dp(Context c,int n){return SettingsStyle.dp(c,n);}
    private static int color(Context c,int level){
        boolean dark=SettingsStyle.dark(c);
        return level==0?(dark?0xff79d78b:0xff16823c):level==1?(dark?0xffffd45d:0xff9c6900):(dark?0xffff8e87:0xffb83232);
    }
    private static View create(Context c,HealthScorePolicy.Result result){
        LinearLayout card=new LinearLayout(c);card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(c,16),dp(c,8),dp(c,16),dp(c,10));
        card.setBackgroundColor(SettingsStyle.surface(c));
        TextView title=SettingsStyle.text(c,"Product health score",15,SettingsStyle.ink(c),true);
        title.setAccessibilityHeading(true);
        card.addView(title,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams=new LinearLayout.LayoutParams(-1,-2);rowParams.topMargin=dp(c,6);card.addView(row,rowParams);
        int level="Better".equals(result.label)?0:"Limit".equals(result.label)?2:1;
        int accent=result.rated()?color(c,level):SettingsStyle.secondary(c);
        Ring ring=new Ring(c,result,accent);
        row.addView(ring,new LinearLayout.LayoutParams(dp(c,100),dp(c,100)));
        LinearLayout reason=new LinearLayout(c);reason.setOrientation(LinearLayout.VERTICAL);
        reason.setPadding(dp(c,10),dp(c,6),dp(c,8),dp(c,6));
        reason.setBackground(SettingsStyle.rounded(c,(accent&0x00ffffff)|0x16000000,12));
        LinearLayout.LayoutParams reasonParams=new LinearLayout.LayoutParams(0,-2,1f);reasonParams.leftMargin=dp(c,12);row.addView(reason,reasonParams);
        String heading=!result.rated()?"Not enough data":level==0?"Why better?":level==2?"Why limit?":"Why mixed?";
        reason.addView(SettingsStyle.text(c,heading,13,accent,true));
        for(int i=0;i<result.reasons.length;i++){
            TextView line=SettingsStyle.text(c,"• "+result.reasons[i],12,result.rated()?color(c,result.levels[i]):SettingsStyle.secondary(c),false);
            reason.addView(line,new LinearLayout.LayoutParams(-1,-2));
        }
        TextView note=SettingsStyle.text(c,"Per 100 g · 4-nutrient estimate, not overall health",11,SettingsStyle.secondary(c),false);
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,-2);np.topMargin=dp(c,5);card.addView(note,np);
        return card;
    }
    private static final class Ring extends View{
        final HealthScorePolicy.Result result;final int accent;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final RectF bounds=new RectF();
        float progress=0f;ValueAnimator anim;
        Ring(Context c,HealthScorePolicy.Result result,int accent){
            super(c);this.result=result;this.accent=accent;
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            setContentDescription(result.rated()?result.score+" out of 100, "+result.label:"Not enough data");
        }
        @Override protected void onAttachedToWindow(){
            super.onAttachedToWindow();
            if(!result.rated())return;
            if(!ValueAnimator.areAnimatorsEnabled()){progress=result.score;invalidate();return;}
            anim=ValueAnimator.ofFloat(0,result.score);anim.setDuration(420);
            anim.setInterpolator(new android.view.animation.DecelerateInterpolator());
            anim.addUpdateListener(a->{progress=(Float)a.getAnimatedValue();invalidate();});anim.start();
        }
        @Override protected void onDetachedFromWindow(){if(anim!=null){anim.cancel();anim=null;}super.onDetachedFromWindow();}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            float d=Math.min(getWidth(),getHeight()),cx=getWidth()/2f,cy=getHeight()/2f,stroke=d*.09f,r=(d-stroke)/2-d*.035f;
            bounds.set(cx-r,cy-r,cx+r,cy+r);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);p.setStrokeCap(Paint.Cap.ROUND);p.setColor(SettingsStyle.line(getContext()));canvas.drawCircle(cx,cy,r,p);
            if(result.rated()&&progress>0){p.setColor(accent);canvas.drawArc(bounds,-90,progress*3.6f,false,p);}
            p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(SettingsStyle.font(getContext(),true));p.setColor(SettingsStyle.ink(getContext()));p.setTextSize(d*.30f);
            canvas.drawText(result.rated()?Integer.toString(result.score):"—",cx,cy+d*.025f,p);
            p.setTextSize(d*.115f);p.setColor(accent);canvas.drawText(result.rated()?result.label:"No score",cx,cy+d*.19f,p);
        }
    }
}
