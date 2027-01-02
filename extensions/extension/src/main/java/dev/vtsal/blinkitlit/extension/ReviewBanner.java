package dev.vtsal.blinkitlit.extension;

import android.app.Activity;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.List;

/** The home prompt is independent of the review dialog and the manual star widget. */
public final class ReviewBanner implements View.OnAttachStateChangeListener,
        ViewTreeObserver.OnGlobalLayoutListener,Runnable {
    private static final WeakHashMap<View,WeakReference<ReviewBanner>> watchers=new WeakHashMap<>();
    private final View bar;
    private final int[] point=new int[2];
    private ViewTreeObserver tree;
    private View hidden,title,action,footer;
    private long next;
    private boolean queued;
    private int low,high,budget,empty;

    private ReviewBanner(View bar){this.bar=bar;}
    public static void bind(View bar,Activity activity){
        if(bar==null||activity==null||!"com.blinkit.home.HomeActivity".equals(activity.getClass().getName()))return;
        WeakReference<ReviewBanner> ref=watchers.get(bar);
        if(ref!=null&&ref.get()!=null)return;
        ReviewBanner w=new ReviewBanner(bar);
        watchers.put(bar,new WeakReference<>(w));
        bar.addOnAttachStateChangeListener(w);
        if(bar.isAttachedToWindow())w.onViewAttachedToWindow(bar);
    }
    static void settingChanged(){
        for(WeakReference<ReviewBanner> ref:watchers.values()){
            ReviewBanner w=ref.get();
            if(w!=null)w.refresh();
        }
    }
    private void refresh(){
        if(tree!=null&&tree.isAlive())tree.removeOnGlobalLayoutListener(this);
        tree=null;bar.removeCallbacks(this);queued=false;next=0;empty=0;
        if(!bar.isAttachedToWindow()||!RuntimePreferences.enabled("post_delivery_review")){
            restore();return;
        }
        tree=bar.getViewTreeObserver();
        tree.addOnGlobalLayoutListener(this);
        onGlobalLayout();
    }
    public void onViewAttachedToWindow(View v){refresh();}
    public void onViewDetachedFromWindow(View v){
        if(tree!=null&&tree.isAlive())tree.removeOnGlobalLayoutListener(this);
        tree=null;bar.removeCallbacks(this);queued=false;restore();
    }
    public void onGlobalLayout(){
        if(!queued&&bar.isShown()){
            queued=true;bar.postDelayed(this,Math.max(0L,next-SystemClock.uptimeMillis()));
        }
    }
    private void restore(){
        if(hidden!=null&&hidden.getVisibility()==View.GONE)hidden.setVisibility(View.VISIBLE);
        hidden=title=action=footer=null;
    }
    private static boolean matches(View v,String expected){
        if(v==null)return false;
        CharSequence value=v.getContentDescription();
        if(value!=null&&expected.equalsIgnoreCase(value.toString().trim()))return true;
        if(v instanceof TextView)value=((TextView)v).getText();
        else if("com.blinkit.blink.elements.ui.atoms.text.BlinkitTextView".equals(v.getClass().getName())){
            try{value=(CharSequence)MemberCache.call(v,"getText");}
            catch(ReflectiveOperationException|RuntimeException ignored){return false;}
        }else return false;
        return value!=null&&expected.equalsIgnoreCase(value.toString().trim());
    }
    // Refresh before a recycled sticky footer is rebound to a different model.
    // Never suppress a replacement cart, tracking strip or unrelated sticky row.
    public static void beforeStickyBind(View view){
        if(view==null)return;
        for(WeakReference<ReviewBanner> ref:watchers.values()){
            ReviewBanner w=ref.get();
            if(w==null)continue;
            if(w.hidden!=null&&(inside(w.hidden,view)||inside(view,w.hidden)))w.restore();
            w.soon();
        }
    }
    /** The new footer may be the prompt, so do not wait for the slower interval. */
    private void soon(){
        if(tree==null)return;
        empty=0;next=Math.min(next,SystemClock.uptimeMillis()+350);
        bar.removeCallbacks(this);queued=false;onGlobalLayout();
    }
    private static final String FOOTER="com.blinkit.commons.ui.ui.customviews.stickyoverlay.suboverlays.";
    private static boolean isFooter(View v){
        String n=v.getClass().getName();return n.equals(FOOTER+"FloatingStickyFooterContainer")||n.equals(FOOTER+"StickyFooterContainer");
    }
    private static boolean singleFooterModel(View v){
        if(!(v instanceof ViewGroup)||!isFooter(v))return false;
        try{
            Object list=v.getClass().getMethod("getMergedStickyList").invoke(v);
            return list instanceof List&&((List<?>)list).size()==1;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return false;}
    }
    private static boolean singleFooterItem(View v){
        return singleFooterModel(v)&&((ViewGroup)v).getChildCount()==1;
    }
    private boolean promptBounds(View v){
        if(v==null||!(v instanceof ViewGroup)||inside(bar,v)||v.getWidth()<bar.getWidth()*.70f||
                v.getHeight()==0||v.getHeight()>bar.getHeight()*1.6f)return false;
        v.getLocationInWindow(point);
        return point[1]>=low&&point[1]+v.getHeight()<=high;
    }
    private static boolean onlyVisibleChild(ViewGroup parent,View child){
        for(int i=0;i<parent.getChildCount();i++){
            View v=parent.getChildAt(i);
            if(v!=child&&v.getVisibility()==View.VISIBLE&&v.getWidth()>0&&v.getHeight()>0)return false;
        }
        return true;
    }
    private View outerPrompt(View inner,View root){
        View candidate=inner;
        // A floating sticky footer paints its own background separately from
        // the child content. Collapse the complete footer only when it has
        // exactly one native model/item, proved to be the review prompt.
        boolean singleton=true;
        for(View v=inner;v.getParent() instanceof ViewGroup;){
            ViewGroup parent=(ViewGroup)v.getParent();
            if(parent==root||!promptBounds(parent))break;
            if(isFooter(parent)){
                footer=parent;
                if(singleFooterItem(parent))candidate=parent;
                break;
            }
            singleton=singleton&&!parent.getClass().getName().contains("RecyclerView")&&onlyVisibleChild(parent,v);
            if(singleton)candidate=parent;
            v=parent;
        }
        return candidate;
    }
    private static final String PROMPT="Rate your order experience";
    private static boolean inside(View v,View parent){
        for(;v!=null;v=v.getParent() instanceof View?(View)v.getParent():null)if(v==parent)return true;
        return false;
    }
    private void scan(View v,int depth){
        if(--budget<0||depth>48||v==bar||v.getVisibility()!=View.VISIBLE||v.getHeight()==0)return;
        v.getLocationInWindow(point);
        if(point[1]>=high||point[1]+v.getHeight()<=low)return;
        if(matches(v,PROMPT))title=v;
        else if(matches(v,"Rate"))action=v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=g.getChildCount()-1;i>=0&&budget>0&&(title==null||action==null);i--)
                scan(g.getChildAt(i),depth+1);
        }
    }
    public void run(){
        // Scrolling reports a layout for almost every frame. Look less often while there is no prompt.
        queued=false;next=SystemClock.uptimeMillis()+(350L<<Math.min(2,empty/3));
        if(tree==null||!bar.isShown()||bar.getWidth()==0||bar.getHeight()==0)return;
        if(hidden!=null){
            if(hidden.getVisibility()==View.GONE&&hidden.isAttachedToWindow()&&inside(title,hidden)&&inside(action,hidden)
                    &&matches(title,PROMPT)&&matches(action,"Rate")
                    &&(hidden!=footer||singleFooterModel(footer)))return;
            restore();
        }
        bar.getLocationInWindow(point);
        high=point[1]+bar.getHeight()/4;low=point[1]-2*bar.getHeight();
        budget=350;title=action=null;
        View root=bar.getRootView();
        scan(root,0);
        if(title!=null&&action!=null){
            for(View v=title;v!=null&&v!=root;v=v.getParent() instanceof View?(View)v.getParent():null){
                if(!inside(action,v)||v.getWidth()<bar.getWidth()*.70f)continue;
                if(promptBounds(v)){
                    empty=0;hidden=outerPrompt(v,root);hidden.setVisibility(View.GONE);return;
                }
                break;
            }
        }
        title=action=null;empty++;
    }
}
