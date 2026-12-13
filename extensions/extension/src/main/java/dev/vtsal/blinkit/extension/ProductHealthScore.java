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
import android.view.ViewTreeObserver;
import java.util.Set;
import java.util.Collections;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.WeakHashMap;

/** PDP-only, per native view-model state. No network, persistence, or product identifiers.
 * Card is inserted in the verified native price group, within scrolling content. */
public final class ProductHealthScore {
    private static final String VM="com.blinkit.quickdelivery.ui.screens.pdp.PDPViewModel";
    private static final String FRAGMENT="com.blinkit.quickdelivery.ui.screens.pdp.PdpFragment";
    private static final String BINDING="com.blinkit.commonwidgetized.ui.databinding.e";
    private static final String GRID="com.blinkit.commons.ui.ui.snippets.containers.snippets.grid.GridContainerView";
    private static final String VERTICAL="com.blinkit.commons.ui.ui.snippets.containers.snippets.vertical.VerticalContainerView";
    private static final String CARD_TAG="dev.vtsal.blinkit.local.health_score";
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
        main(()->{State s=state(vm);s.info=null;s.remove();s.schedule();lastCheck="Checking product";});
    }
    /** Called only on the stock base response delivery, including deferred carousel pages. */
    public static void receive(Object vm,Object mode,Object page){
        if(!exact(vm,VM)||!fullRequest(mode))return;
        HealthScoreReader.PageInfo parsed=null;
        try{parsed=HealthScoreReader.inspect(page);}
        catch(RuntimeException|LinkageError ignored){}
        final HealthScoreReader.PageInfo info=parsed;
        main(()->{State s=state(vm);s.remove();s.info=info;
            lastCheck=info==null?"Product response not supported":!info.food?"Food type not confirmed":
                info.priceIds.isEmpty()?"Food confirmed; price group not recognized":
                info.result.rated()?"Food confirmed; nutrition label found":"Food confirmed; nutrition data incomplete";
            s.schedule();Log.d(TAG,lastCheck);});
    }
    public static void attach(Object fragment){
        if(!exact(fragment,FRAGMENT))return;
        try{
            Object vm=fragment.getClass().getMethod("w5").invoke(fragment);
            if(!exact(vm,VM))return;
            Field f=Class.forName("com.blinkit.commons.ui.base.ui.fragment.ViewBindingFragment").getDeclaredField("J1");f.setAccessible(true);
            Object binding=f.get(fragment);if(!exact(binding,BINDING))return;
            Object root=HealthScoreReader.field(binding,"a"),list=HealthScoreReader.field(binding,"d");
            if(!(root instanceof ViewGroup)||!(list instanceof ViewGroup)){lastCheck="Product recycler unavailable";return;}
            main(()->{State s=state(vm);s.bind((ViewGroup)root,(ViewGroup)list);});
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    public static void detach(Object fragment){
        if(!exact(fragment,FRAGMENT))return;
        try{
            Object vm=fragment.getClass().getMethod("w5").invoke(fragment);
            main(()->{State s=STATES.get(vm);if(s!=null)s.unbind();});
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    /** Recycled native containers must never retain an earlier product's card. */
    public static void beforeContainerBind(Object view){
        if(!(view instanceof LinearLayout)||(!exact(view,GRID)&&!exact(view,VERTICAL)))return;
        LinearLayout group=(LinearLayout)view;
        View child=group.findViewWithTag(CARD_TAG);
        if(child==null||child.getParent()!=group)return;
        try{
            for(State s:STATES.values())if(s.card.get()==child){s.remove();s.schedule();return;}
            group.removeView(child);
        }catch(RuntimeException|LinkageError ignored){}
    }
    private static final class State implements ViewTreeObserver.OnGlobalLayoutListener,ViewTreeObserver.OnScrollChangedListener{
        WeakReference<ViewGroup> root=new WeakReference<>(null),list=new WeakReference<>(null);
        WeakReference<LinearLayout> anchor=new WeakReference<>(null);
        WeakReference<View> card=new WeakReference<>(null);
        HealthScoreReader.PageInfo info;
        String shown="";
        boolean queued,registered,changedOrientation;
        final Runnable update=()->{queued=false;try{render();}catch(RuntimeException|LinkageError ignored){remove();}};
        void bind(ViewGroup r,ViewGroup l){
            if(root.get()!=r||list.get()!=l){unbind();root=new WeakReference<>(r);list=new WeakReference<>(l);}
            if(!registered&&l.getViewTreeObserver().isAlive()){
                l.getViewTreeObserver().addOnGlobalLayoutListener(this);
                l.getViewTreeObserver().addOnScrollChangedListener(this);registered=true;
            }
            schedule();
        }
        void unbind(){
            ViewGroup l=list.get();
            if(l!=null){
                l.removeCallbacks(update);
                if(registered&&l.getViewTreeObserver().isAlive()){
                    l.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    l.getViewTreeObserver().removeOnScrollChangedListener(this);
                }
            }
            registered=false;queued=false;remove();root.clear();list.clear();
        }
        @Override public void onGlobalLayout(){schedule();}
        @Override public void onScrollChanged(){schedule();}
        void schedule(){
            ViewGroup l=list.get();
            if(l==null||queued)return;
            queued=true;if(!l.post(update))queued=false;
        }
        void remove(){
            View c=card.get();LinearLayout a=anchor.get();
            if(c!=null&&a!=null&&c.getParent()==a)a.removeView(c);
            if(changedOrientation&&a!=null)a.setOrientation(LinearLayout.HORIZONTAL);
            changedOrientation=false;card.clear();anchor.clear();shown="";
        }
        private LinearLayout find(View v,int depth,int[] budget){
            if(v==null||depth>12||--budget[0]<0||!v.isShown())return null;
            if(v instanceof LinearLayout&&(exact(v,GRID)||exact(v,VERTICAL))){
                try{
                    Object data=v.getClass().getMethod("getCurrentData").invoke(v);
                    Set<Integer> ids=HealthScoreReader.priceGroup(data);
                    if(!ids.isEmpty()&&ids.equals(info.priceIds))return (LinearLayout)v;
                }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            }
            if(v instanceof ViewGroup){
                ViewGroup g=(ViewGroup)v;
                for(int n=0;n<g.getChildCount();n++){
                    View child=g.getChildAt(n);if(CARD_TAG.equals(child.getTag()))continue;
                    LinearLayout found=find(child,depth+1,budget);if(found!=null)return found;
                }
            }
            return null;
        }
        void render(){
            ViewGroup l=list.get(),r=root.get();
            if(l==null||r==null||!l.isAttachedToWindow()||info==null||!info.food||
                info.priceIds.isEmpty()||!RuntimePreferences.enabled("health_score")){remove();return;}
            LinearLayout a=find(l,0,new int[]{250});
            if(a==null){remove();lastCheck="Food confirmed; waiting for matching price view";return;}
            String sig=info.result.signature()+":"+SettingsStyle.dark(a.getContext());
            if(a==anchor.get()&&sig.equals(shown)&&card.get()!=null&&card.get().getParent()==a)return;
            remove();
            if(a.getOrientation()!=LinearLayout.VERTICAL){
                // Exact grid host has one full-width stock layout child. Only
                // change orientation for that verified single-child structure.
                if(a.getChildCount()!=1||a.getChildAt(0).getLayoutParams().width!=ViewGroup.LayoutParams.MATCH_PARENT){
                    lastCheck="Price container layout not supported";return;
                }
                a.setOrientation(LinearLayout.VERTICAL);changedOrientation=true;
            }
            anchor=new WeakReference<>(a);
            try{
                View c=create(a.getContext(),info.result);c.setTag(CARD_TAG);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
                lp.topMargin=dp(a.getContext(),6);a.addView(c,lp);card=new WeakReference<>(c);shown=sig;
                lastCheck=info.result.rated()?"Rating shown below price":"Food shown; nutrition data unavailable";
            }catch(RuntimeException|LinkageError ignored){remove();lastCheck="Price container layout not supported";}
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
        card.setBackground(SettingsStyle.rounded(c,SettingsStyle.surface(c),12));
        TextView title=SettingsStyle.text(c,"Product health score",15,SettingsStyle.ink(c),true);
        if(android.os.Build.VERSION.SDK_INT>=28)title.setAccessibilityHeading(true);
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
