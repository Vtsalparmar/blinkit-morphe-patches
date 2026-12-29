package dev.vtsal.blinkitlit.extension;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.CharacterStyle;
import android.text.style.ReplacementSpan;
import android.view.animation.PathInterpolator;
import android.view.View;
import java.util.WeakHashMap;

/** Animation is draw-only. The underlying label always has its real final price. */
public final class RollingTotal extends ReplacementSpan {
    private static final PathInterpolator EASE=new PathInterpolator(.2f,0f,.15f,1f);
    private final String label,previous;
    private final int start,direction;
    private final float[] edges;
    private float progress;
    private TextPaint ink;
    private Layout measured;
    // Set only inside the cart subtitle's drawContent call, never across frames.
    static RollingTotal drawing;

    private RollingTotal(String old,String next,int index,int sign){
        label=next;start=index;direction=sign;
        previous=old.substring(old.lastIndexOf('₹')+1);
        edges=new float[next.length()-index+1];
    }
    static RollingTotal create(String old,String next){
        if(!FluidMotion.active()||FluidMotion.scrolling())return null;
        int index=MotionPolicy.rollStart(old,next);
        if(index<0||index>=next.length())return null;
        int sign=MotionPolicy.direction(old,next);
        return sign==0?null:new RollingTotal(old,next,index,sign);
    }
    ValueAnimator animate(){
        ValueAnimator a=ValueAnimator.ofFloat(0,1);
        a.setInterpolator(EASE);a.setDuration(FluidMotion.duration(225));
        a.addUpdateListener(v->progress=(float)v.getAnimatedValue());
        return a;
    }
    private static final WeakHashMap<View,RollingTotal> views=new WeakHashMap<>();
    static CharSequence change(View view,String old,String next){
        views.remove(view);
        if(!view.isShown()||!view.isLaidOut())return next;
        RollingTotal span=create(old,next);if(span==null)return next;
        SpannableString text=new SpannableString(next);
        text.setSpan(span,span.start,next.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        views.put(view,span);
        ValueAnimator animator=span.animate();
        animator.addUpdateListener(a->{
            if(!view.isAttachedToWindow()||views.get(view)!=span){
                span.progress=1f;a.cancel();return;
            }
            if(span.progress>=1)views.remove(view);
            view.invalidate();
        });
        animator.start();return text;
    }
    @Override public int getSize(Paint paint,CharSequence text,int begin,int end,Paint.FontMetricsInt fm){
        if(fm!=null)paint.getFontMetricsInt(fm);
        return (int)Math.ceil(paint.measureText(text,begin,end));
    }
    @Override public void draw(Canvas c,CharSequence text,int begin,int end,float x,int top,int baseline,int bottom,Paint paint){
        if(progress>=1||!FluidMotion.active()){c.drawText(text,begin,end,x,baseline,paint);return;}
        for(int i=0;i<edges.length;i++)edges[i]=x+paint.measureText(label,start,start+i);
        digits(c,paint,top,baseline,bottom);
    }
    private void digits(Canvas c,Paint paint,int top,int baseline,int bottom){
        float h=bottom-top;
        for(int i=0;i<edges.length-1;i++){
            int pos=start+i;
            int old=MotionPolicy.oldPlace(previous,label,pos);
            float x=edges[i];
            if(old>=0&&previous.charAt(old)==label.charAt(pos)){
                c.drawText(label,pos,pos+1,x,baseline,paint);continue;
            }
            int save=c.save();
            try{
                c.clipRect(x,top,edges[i+1],bottom);
                if(old>=0)c.drawText(previous,old,old+1,x,baseline-direction*h*progress,paint);
                c.drawText(label,pos,pos+1,x,baseline+direction*h*(1-progress),paint);
            }finally{c.restoreToCount(save);}
        }
    }
    private boolean measure(Layout layout){
        CharSequence actual=layout.getText();
        if(!label.contentEquals(actual)||layout.getLineCount()!=1||layout.getEllipsisCount(0)!=0
                ||layout.getParagraphDirection(0)!=1)return false;
        if(layout==measured)return true;
        TextPaint p=new TextPaint();p.set(layout.getPaint());
        if(actual instanceof Spanned){
            Spanned s=(Spanned)actual;
            for(CharacterStyle span:s.getSpans(start,start+1,CharacterStyle.class)){
                if(span instanceof ReplacementSpan)return false;
                span.updateDrawState(p);
            }
        }
        for(int i=0;i<edges.length;i++){
            edges[i]=layout.getPrimaryHorizontal(start+i);
            if(i>0&&!(edges[i]>edges[i-1]))return false;
        }
        ink=p;measured=layout;return true;
    }
    /** Preserve the stock forwarding canvas for native glyphs. Only the verified
     * cart subtree supplies a drawing context, and only while its amount changes. */
    public static void drawPrice(Layout layout,Canvas forwarding,Canvas canvas){
        RollingTotal frame=drawing;
        if(frame==null||frame.progress>=1){layout.draw(forwarding);return;}
        try{
            if(!frame.measure(layout)){layout.draw(forwarding);return;}
            int top=layout.getLineTop(0),bottom=layout.getLineBottom(0);
            int save=canvas.save();
            try{
                canvas.clipRect(0,top,frame.edges[0],bottom);
                layout.draw(forwarding);
            }finally{canvas.restoreToCount(save);}
            frame.digits(canvas,frame.ink,top,layout.getLineBaseline(0),bottom);
        }catch(RuntimeException ignored){layout.draw(forwarding);}
    }
}
