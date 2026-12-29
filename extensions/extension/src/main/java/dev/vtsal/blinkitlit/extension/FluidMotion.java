package dev.vtsal.blinkitlit.extension;

import android.animation.*;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/** UI-thread only. No global window proxy, input consumption or idle frame loop. */
public final class FluidMotion extends ResumeCallback {
    private static boolean installed,enabled;
    private static long rapidUntil,lastTouch,busyUntil;
    private static int frame=17;
    private static final WeakHashMap<View,Boolean> scrolling=new WeakHashMap<>();
    private static final WeakHashMap<Activity,Integer> positions=new WeakHashMap<>();
    private static final WeakHashMap<Activity,Long> epochs=new WeakHashMap<>();
    private static final PathInterpolator ease=new PathInterpolator(.2f,0f,0f,1f);
    private static WeakReference<View> pressed=new WeakReference<>(null);
    private static ValueAnimator feedback;
    private static float downX,downY;
    private static int slop;
    private static long gesture;
    private static boolean sampled;
    private static final String PDP="com.blinkit.quickdelivery.ui.screens.pdp.PdpActivity";

    public static void install(Application app){
        RuntimePreferences.install(app);
        if(installed)return;
        installed=true;reload();app.registerActivityLifecycleCallbacks(new FluidMotion());
    }
    static void reload(){
        enabled=RuntimePreferences.enabled("fluid_motion");
        if(!enabled){reset();positions.clear();epochs.clear();}
    }
    static boolean active(){return enabled&&ValueAnimator.areAnimatorsEnabled();}
    static boolean busy(){return enabled&&(!scrolling.isEmpty()||SystemClock.uptimeMillis()<busyUntil);}
    static int duration(int ms){return MotionPolicy.duration(ms,SystemClock.uptimeMillis()<rapidUntil,busy());}
    static long glowDelay(){
        if(!enabled)return 24L;
        return busy()?110L:Math.max(16,Math.round(33f/frame)*frame-2);
    }
    static void save(Activity a,int y,long epoch){if(enabled){positions.put(a,y);epochs.put(a,epoch);}}
    static int restore(Activity a,long epoch){
        Long old=epochs.get(a);
        return enabled&&old!=null&&old==epoch?positions.get(a):0;
    }
    private static void reset(){
        release(true);clearScrolling();gesture=0;busyUntil=rapidUntil=lastTouch=0;
        ProductMotion.clear();
    }
    @Override public void onActivityPaused(Activity a){
        release(true);clearScrolling();
        if(active()&&a.isFinishing()&&PDP.equals(a.getClass().getName()))ProductMotion.close(a);
    }
    @Override public void onActivityDestroyed(Activity a){positions.remove(a);epochs.remove(a);}
    @Override public void onActivityResumed(Activity a){
        if(!enabled)return;
        Display d=a.getWindowManager().getDefaultDisplay();
        if(d!=null)frame=MotionPolicy.interval(d.getRefreshRate());
        transitions(a);
    }
    private static int anim(Activity a,String name){return a.getResources().getIdentifier(name,"anim",a.getPackageName());}
    private static boolean page(Activity a){
        String name=a.getClass().getName();
        return name.startsWith("com.blinkit.")&&!name.contains(".payment")&&!name.contains(".checkout")
            &&!name.contains(".auth")&&!name.contains(".splash")&&!name.contains(".login");
    }
    static void transitions(Activity a){
        if(!active()||!page(a)||a.isTaskRoot()||Build.VERSION.SDK_INT<34)return;
        try{
            int enter=anim(a,"slide_in_right"),behind=anim(a,"slide_out_left"),back=anim(a,"slide_in_left"),leave=anim(a,"slide_out_right");
            if(enter!=0&&behind!=0&&back!=0&&leave!=0){
                a.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN,enter,behind);
                a.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE,back,leave);
            }
        }catch(RuntimeException ignored){}
    }
    @Override public void onActivityCreated(Activity a,Bundle state){
        if(!active()||state!=null||!page(a)||a.isTaskRoot())return;
        if(Build.VERSION.SDK_INT>=34)transitions(a);
        else {
            int enter=anim(a,"slide_in_right"),behind=anim(a,"slide_out_left");
            if(enter!=0&&behind!=0)a.overridePendingTransition(enter,behind);
        }
        if(PDP.equals(a.getClass().getName())){
            // Run after the app has created its window and installed its own content.
            new Handler(Looper.getMainLooper()).post(()->{
                if(!a.isFinishing()&&!a.isDestroyed()&&active())ProductMotion.open(a);
            });
        }
    }
    public static void sheet(Dialog dialog){
        if(!active())return;
        try{
            Context c=dialog.getContext();
            // Both 18.49.1 APKs already register this style and its enter/exit pair.
            // Keep the dialog's original animation if the app drops it in a future build.
            int style=c.getResources().getIdentifier("BottomSheetSlideAnimation","style",c.getPackageName());
            Window w=dialog.getWindow();
            if(w!=null&&style!=0)w.setWindowAnimations(style);
        }catch(RuntimeException ignored){}
    }
    public static int velocity(View list,int x,int y){
        return active()&&list.isShown()?MotionPolicy.fling(x,y,list.getResources().getDisplayMetrics().density):y;
    }
    private static final View.OnAttachStateChangeListener detach=new View.OnAttachStateChangeListener(){
        public void onViewAttachedToWindow(View v){}
        public void onViewDetachedFromWindow(View v){scrolling.remove(v);v.removeOnAttachStateChangeListener(this);}
    };
    private static void clearScrolling(){
        for(View v:scrolling.keySet())v.removeOnAttachStateChangeListener(detach);
        scrolling.clear();
    }
    public static void scroll(View v,int state){
        if(!enabled)return;
        if(state==0){
            if(scrolling.remove(v)!=null)v.removeOnAttachStateChangeListener(detach);
        }else{
            if(scrolling.put(v,true)==null)v.addOnAttachStateChangeListener(detach);
            release(true);ProductMotion.clear();
        }
    }
    // Three vsync samples on interaction only. Back off decorative work after a missed frame.
    private static final class Sample implements Choreographer.FrameCallback{
        long last;int left=3;
        public void doFrame(long t){
            if(last!=0&&t-last>frame*1700000L)busyUntil=SystemClock.uptimeMillis()+450;
            last=t;
            if(enabled&&--left>0)Choreographer.getInstance().postFrameCallback(this);else sampled=false;
        }
    }
    private static View hit(View v,float x,float y,int depth){
        if(!v.isShown()||!v.isEnabled()||v.getAlpha()<.5f)return null;
        if(depth<10&&v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=g.getChildCount()-1;i>=0;i--){
                View child=g.getChildAt(i);
                float dx=x+g.getScrollX()-child.getX(),dy=y+g.getScrollY()-child.getY();
                if(dx<0||dy<0||dx>=child.getWidth()||dy>=child.getHeight())continue;
                View target=hit(child,dx,dy,depth+1);
                if(target!=null)return target;
            }
        }
        return v.isClickable()&&!(v instanceof EditText)&&!(v instanceof CompoundButton)?v:null;
    }
    public static void press(ViewGroup list,MotionEvent event){
        if(!enabled||event==null)return;
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            if(event.getDownTime()==gesture||!active())return;
            release(true);ProductMotion.clear();
            gesture=event.getDownTime();
            if(gesture-lastTouch<220)rapidUntil=gesture+260;
            lastTouch=gesture;
            if(!sampled){sampled=true;Choreographer.getInstance().postFrameCallback(new Sample());}
            if(busy())return;
            downX=event.getRawX();downY=event.getRawY();
            slop=ViewConfiguration.get(list.getContext()).getScaledTouchSlop();
            View v=hit(list,event.getX(),event.getY(),0);
            if(v==null||v==list||v.getHeight()==0||v.getWidth()>=list.getWidth()*.98f&&v.getHeight()>list.getHeight()*.6f
                    ||v.getScaleX()!=1f||v.getScaleY()!=1f||v.getAnimation()!=null)return;
            pressed=new WeakReference<>(v);scale(v,.982f,70);
            v.postDelayed(timeout,450);
        }else if(gesture==event.getDownTime()&&pressed.get()!=null){
            if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN||
               Math.abs(event.getRawX()-downX)>slop||Math.abs(event.getRawY()-downY)>slop)release(true);
            else if(action==MotionEvent.ACTION_UP){ProductMotion.capture(pressed.get());release(false);}
        }
    }
    private static final Runnable timeout=()->release(false);
    private static void scale(View v,float end,int ms){
        if(feedback!=null){ValueAnimator old=feedback;feedback=null;old.cancel();}
        feedback=ValueAnimator.ofFloat(v.getScaleX(),end);
        feedback.setDuration(ms);feedback.setInterpolator(ease);
        feedback.addUpdateListener(a->{float s=(float)a.getAnimatedValue();v.setScaleX(s);v.setScaleY(s);});
        feedback.addListener(new AnimatorListenerAdapter(){
            public void onAnimationEnd(Animator a){if(a==feedback){feedback=null;if(end==1f)pressed.clear();}}
        });
        feedback.start();
    }
    private static void release(boolean immediate){
        View v=pressed.get();if(v==null)return;
        v.removeCallbacks(timeout);
        if(immediate||!active()){
            if(feedback!=null){ValueAnimator old=feedback;feedback=null;old.cancel();}
            v.setScaleX(1);v.setScaleY(1);pressed.clear();
        }else scale(v,1,105);
    }
}
