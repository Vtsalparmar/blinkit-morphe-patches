package dev.vtsal.blinkitlit.extension;

import android.animation.*;
import android.graphics.*;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.widget.TextView;

/** Keep the final amount accessible from the first frame. Never publish an intermediate price. */
final class RollingTotal extends ReplacementSpan {
    private final String previous;
    private float progress;
    private RollingTotal(String old){previous=old;}
    static CharSequence change(TextView view,String old,String next){
        if(!FluidMotion.active()||FluidMotion.busy()||!view.isShown()||!view.isLaidOut())return next;
        int start=MotionPolicy.rollStart(old,next);
        if(start<0)return next;
        RollingTotal span=new RollingTotal(old.substring(old.lastIndexOf('₹')+start-next.lastIndexOf('₹')));
        SpannableString text=new SpannableString(next);
        text.setSpan(span,start,next.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ValueAnimator animator=ValueAnimator.ofFloat(0,1);
        animator.setDuration(FluidMotion.duration(160));
        animator.addUpdateListener(a->{
            span.progress=(float)a.getAnimatedValue();
            if(span.progress>0&&(!(view.getText() instanceof Spanned)||((Spanned)view.getText()).getSpanStart(span)<0)){
                a.cancel();return;
            }
            view.invalidate();
        });
        animator.start();return text;
    }
    @Override public int getSize(Paint p,CharSequence text,int start,int end,Paint.FontMetricsInt fm){
        return (int)Math.ceil(p.measureText(text,start,end));
    }
    @Override public void draw(Canvas c,CharSequence text,int start,int end,float x,int top,int y,int bottom,Paint p){
        if(progress>=1){c.drawText(text,start,end,x,y,p);return;}
        int save=c.save();float h=bottom-top;
        c.clipRect(x,top,x+getSize(p,text,start,end,null),bottom);
        c.drawText(previous,x,y-h*progress,p);c.drawText(text,start,end,x,y+h*(1-progress),p);
        c.restoreToCount(save);
    }
}
