package dev.vtsal.blinkitlit.extension;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.os.SystemClock;
import android.view.*;
import android.view.animation.*;
import android.widget.ImageView;
import java.lang.ref.WeakReference;

/** Match only a still-live, identical native bitmap. Never copy or retain Glide's pooled pixels. */
final class ProductMotion {
    private static WeakReference<ImageView> source;
    private static long stamp;
    private static int generation;
    private static WeakReference<ImageView> outgoing,origin;
    private static WeakReference<Activity> detail;
    private static int originalGeneration;
    static void close(Activity a){
        if(detail==null||detail.get()!=a)return;
        ImageView target=outgoing.get(),first=origin.get();
        detail=null;outgoing=null;origin=null;
        if(target==null||first==null||!first.isAttachedToWindow()||!target.isShown()||target.getAnimation()!=null)return;
        Bitmap current=bitmap(target);
        if(current==null||current.isRecycled()||bitmap(first)!=current||current.getGenerationId()!=originalGeneration)return;
        Rect card=new Rect(),large=new Rect();
        if(!first.getGlobalVisibleRect(card)||!target.getGlobalVisibleRect(large)||large.width()<=card.width())return;
        float scale=Math.max(.4f,(float)card.width()/large.width());
        AnimationSet set=new AnimationSet(true);
        set.addAnimation(new ScaleAnimation(1,scale,1,scale,large.width()/2f,large.height()/2f));
        set.addAnimation(new TranslateAnimation(0,card.centerX()-large.centerX(),0,card.centerY()-large.centerY()));
        set.setInterpolator(new DecelerateInterpolator());set.setDuration(FluidMotion.duration(145));target.startAnimation(set);
    }
    private static final Rect from=new Rect();
    static void clear(){source=null;}
    private static Bitmap bitmap(ImageView image){
        return image.getDrawable() instanceof BitmapDrawable?((BitmapDrawable)image.getDrawable()).getBitmap():null;
    }
    static void capture(View card){
        if(card==null||card.getHeight()<card.getResources().getDisplayMetrics().density*64)return;
        ImageView image=find(card,null,new int[]{40},0);
        if(image==null||!image.getGlobalVisibleRect(from)||from.width()!=image.getWidth()||from.height()!=image.getHeight())return;
        generation=bitmap(image).getGenerationId();
        source=new WeakReference<>(image);stamp=SystemClock.uptimeMillis();
    }
    private static ImageView find(View v,Bitmap match,int[] budget,int depth){
        if(--budget[0]<0||depth>16||v.getVisibility()!=View.VISIBLE||v.getAlpha()==0)return null;
        if(v instanceof ImageView){
            ImageView i=(ImageView)v;Bitmap b=bitmap(i);
            if(b!=null&&!b.isRecycled()&&b.getWidth()>=96&&i.getWidth()>48*i.getResources().getDisplayMetrics().density&&(match==null||match==b))return i;
        }else if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int k=0;k<g.getChildCount()&&budget[0]>0;k++){
                ImageView image=find(g.getChildAt(k),match,budget,depth+1);
                if(image!=null)return image;
            }
        }
        return null;
    }
    static void open(Activity a){
        View root=a.findViewById(android.R.id.content);
        if(root==null)return;
        ImageView image=source==null?null:source.get();clear();
        if(image==null||SystemClock.uptimeMillis()-stamp>650)return;
        Bitmap b=bitmap(image);if(b==null||b.isRecycled()||generation!=b.getGenerationId())return;
        Rect rect=new Rect(from);int expected=generation;
        // Two bounded attempts only. Native rendering never waits for the animation.
        Runnable step=new Runnable(){
            int tries;
            public void run(){
                if(!root.isAttachedToWindow()||a.isFinishing()||!FluidMotion.active()||FluidMotion.busy()
                        ||b.isRecycled()||b.getGenerationId()!=expected||bitmap(image)!=b)return;
                ImageView target=find(root,b,new int[]{100},0);
                if(target==null){if(tries++==0)root.postDelayed(this,85);return;}
                Rect to=new Rect();
                if(!target.getGlobalVisibleRect(to)||to.width()<=rect.width()||target.getAnimation()!=null)return;
                detail=new WeakReference<>(a);origin=new WeakReference<>(image);
                outgoing=new WeakReference<>(target);originalGeneration=expected;
                AnimationSet set=new AnimationSet(true);
                float scale=Math.max(.4f,(float)rect.width()/to.width());
                set.addAnimation(new ScaleAnimation(scale,1,scale,1,to.width()/2f,to.height()/2f));
                set.addAnimation(new TranslateAnimation(rect.centerX()-to.centerX(),0,rect.centerY()-to.centerY(),0));
                set.setInterpolator(new DecelerateInterpolator());
                set.setDuration(FluidMotion.duration(180));target.startAnimation(set);
            }
        };
        root.postOnAnimation(step);
    }
}
