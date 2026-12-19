package dev.vtsal.blinkitlit.extension;

import android.content.res.ColorStateList;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import java.util.ArrayDeque;
import java.util.WeakHashMap;

/** Native backgrounds of the verified embedded order-history root only. */
final class OrderHistoryAppearance implements View.OnAttachStateChangeListener,
        ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnScrollChangedListener {
    private final View root;
    private ViewTreeObserver observer;
    private boolean pending;
    private final WeakHashMap<Drawable,Integer> originals=new WeakHashMap<>();
    private final WeakHashMap<View,Integer> originalTints=new WeakHashMap<>();
    private OrderHistoryAppearance(View view){root=view;}
    static void attach(View root){
        if(!AmoledTheme.active())return;
        OrderHistoryAppearance appearance=new OrderHistoryAppearance(root);
        root.addOnAttachStateChangeListener(appearance);
        if(root.isAttachedToWindow())appearance.onViewAttachedToWindow(root);
    }
    @Override public void onViewAttachedToWindow(View view){
        observer=view.getViewTreeObserver();
        if(observer.isAlive()){
            observer.addOnGlobalLayoutListener(this);
            observer.addOnScrollChangedListener(this);
        }
        schedule();
    }
    @Override public void onViewDetachedFromWindow(View view){
        if(observer!=null&&observer.isAlive()){
            observer.removeOnGlobalLayoutListener(this);
            observer.removeOnScrollChangedListener(this);
        }
        observer=null;
    }
    @Override public void onGlobalLayout(){schedule();}
    @Override public void onScrollChanged(){schedule();}
    private void schedule(){
        if(pending||!root.isAttachedToWindow()||!root.isShown())return;
        pending=true;
        root.postOnAnimation(()->{
            pending=false;
            if(root.isAttachedToWindow()&&root.isShown())refresh();
        });
    }
    private void refresh(){
        boolean dark=AmoledTheme.darkActive();
        ArrayDeque<View> queue=new ArrayDeque<>();
        queue.add(root);
        int budget=1024;
        while(!queue.isEmpty()&&budget-->0){
            View view=queue.removeFirst();
            if(view.getVisibility()!=View.VISIBLE)continue;
            // No product-image, status-icon or foreground drawables.
            if(!(view instanceof ImageView)){
                try{
                    tint(view,dark);
                    Drawable bg=view.getBackground();
                    if(bg!=null&&needsChange(bg,dark,0))color(bg.mutate(),dark,0);
                }catch(RuntimeException|LinkageError ignored){}
            }
            if(view instanceof ViewGroup){
                ViewGroup group=(ViewGroup)view;
                for(int i=0;i<group.getChildCount()&&queue.size()<1024;i++)queue.addLast(group.getChildAt(i));
            }
        }
    }
    private void tint(View view,boolean dark){
        ColorStateList tint=view.getBackgroundTintList();
        if(tint==null||tint.isStateful())return;
        int stock=tint.getDefaultColor();
        Integer original=originalTints.get(view);
        int target=dark?AmoledPalette.historySurface(stock,true,true):
                original!=null&&stock==AmoledPalette.historySurface(original,true,true)?original:stock;
        if(target!=stock){
            if(dark)originalTints.put(view,stock);else originalTints.remove(view);
            view.setBackgroundTintList(ColorStateList.valueOf(target));
        }
    }
    private static Integer solid(Drawable d){
        if(d instanceof ColorDrawable&&!d.isStateful())return ((ColorDrawable)d).getColor();
        if(d instanceof GradientDrawable&&!d.isStateful()){
            GradientDrawable g=(GradientDrawable)d;
            ColorStateList c=g.getColor();
            if(g.getColors()==null&&c!=null&&!c.isStateful())return c.getDefaultColor();
        }
        return null;
    }
    private int target(Drawable d,int stock,boolean dark){
        if(dark)return AmoledPalette.historySurface(stock,true,true);
        Integer old=originals.get(d);
        return old!=null&&stock==AmoledPalette.historySurface(old,true,true)?old:stock;
    }
    private boolean needsChange(Drawable d,boolean dark,int depth){
        if(d==null||depth>6)return false;
        Integer stock=solid(d);
        if(stock!=null)return target(d,stock,dark)!=stock;
        if(d instanceof InsetDrawable)return needsChange(((InsetDrawable)d).getDrawable(),dark,depth+1);
        if(d instanceof LayerDrawable){
            LayerDrawable layers=(LayerDrawable)d;
            for(int i=0;i<layers.getNumberOfLayers();i++)
                if(layers.getId(i)!=android.R.id.mask&&needsChange(layers.getDrawable(i),dark,depth+1))return true;
        }
        return false;
    }
    private void color(Drawable d,boolean dark,int depth){
        if(d==null||depth>6)return;
        Integer stock=solid(d);
        if(stock!=null){
            int target=target(d,stock,dark);
            if(stock==target)return;
            if(dark)originals.put(d,stock);else originals.remove(d);
            if(d instanceof ColorDrawable)((ColorDrawable)d).setColor(target);
            else ((GradientDrawable)d).setColor(target);
        }else if(d instanceof InsetDrawable){
            color(((InsetDrawable)d).getDrawable(),dark,depth+1);
        }else if(d instanceof LayerDrawable){
            LayerDrawable layers=(LayerDrawable)d;
            for(int i=0;i<layers.getNumberOfLayers();i++)
                if(layers.getId(i)!=android.R.id.mask)color(layers.getDrawable(i),dark,depth+1);
        }
    }
}
