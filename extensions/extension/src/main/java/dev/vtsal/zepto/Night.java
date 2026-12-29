package dev.vtsal.zepto;

import android.app.Activity;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import android.text.Spanned;
import java.lang.reflect.Field;
import java.util.*;

final class Night {
 static boolean system(){
  return (Resources.getSystem().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
 }
 static int surface(int c){
  int r=c>>16&255,g=c>>8&255,b=c&255;
  int min=Math.min(r,Math.min(g,b)),max=Math.max(r,Math.max(g,b));
  if((c>>>24)<90||min<192||max-min>54)return c;
  return (c&0xff000000)|(min>=237?0:0x18151e);
 }
 static int foreground(int c){
  int r=c>>16&255,g=c>>8&255,b=c&255;
  if((c>>>24)<24||Math.max(r,Math.max(g,b))>152)return c;
  return (c&0xff000000)|((Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))>65)?0xc6a0ff:(g<74?0xf6f4fb:0xbdb8c8));
 }
 static final class Change {
  int orig,now;
  Change(int old,int replacement){orig=old;now=replacement;}
 }
 final WeakHashMap<Drawable,Change> fills=new WeakHashMap<>();
 final WeakHashMap<TextView,ColorStateList> texts=new WeakHashMap<>();
 final WeakHashMap<TextView,Integer> replacements=new WeakHashMap<>();
 final WeakHashMap<View,Boolean> icons=new WeakHashMap<>();
 final Activity a;
 final int iconMax;
 Field brush;
 boolean enabled;
 int bars,nav,status;
 Night(Activity a){this.a=a;iconMax=Math.round(42*a.getResources().getDisplayMetrics().density);}
 Paint paint(Drawable d)throws Exception{
  if(brush==null){brush=d.getClass().getDeclaredField("k");brush.setAccessible(true);}
  return (Paint)brush.get(d);
 }
 void background(Drawable d,int depth){
  if(d==null||depth>4)return;
  if(d instanceof LayerDrawable){
   LayerDrawable l=(LayerDrawable)d;
   for(int i=0;i<l.getNumberOfLayers();i++)background(l.getDrawable(i),depth+1);
   return;
  }
  try{
   boolean plain=d instanceof ColorDrawable;
   if(!plain&&!d.getClass().getName().equals("xs"))return;
   Paint p=plain?null:paint(d);
   int c=plain?((ColorDrawable)d).getColor():p.getColor();
   Change last=fills.get(d);
   if(last!=null&&last.now==c)return;
   int next=surface(c);
   if(c==next){if(last!=null)fills.remove(d);return;}
   fills.put(d,new Change(c,next));
   if(plain)((ColorDrawable)d).setColor(next);else{p.setColor(next);d.invalidateSelf();}
  }catch(Exception ignored){}
 }
 void apply(View v){
  if(!enabled)return;
  background(v.getBackground(),0);
  if(v instanceof TextView){
   TextView t=(TextView)v;
   int c=t.getCurrentTextColor(),next=foreground(c);
   if(next!=c){
    texts.put(t,t.getTextColors());replacements.put(t,next);t.setTextColor(next);
   }
   if(!(v instanceof EditText)&&t.getText() instanceof Spanned&&Build.VERSION.SDK_INT>=33)lightInk(v);
  }else if(Build.VERSION.SDK_INT>=33&&v.getWidth()<=iconMax&&v.getHeight()<=iconMax&&v.getClass().getName().equals("com.horcrux.svg.SvgView"))lightInk(v);
 }
 void lightInk(View v){
  if(icons.containsKey(v))return;
  try{if(Ink.set(v))icons.put(v,true);}catch(RuntimeException ignored){}
 }
 static final class Ink {
  static RenderEffect effect;
  static boolean tried;
  static boolean set(View v){
   if(!tried){
    tried=true;
    RuntimeShader shader=new RuntimeShader("uniform shader layer; half4 main(float2 pos){half4 c=layer.eval(pos); if(c.a<0.005)return c; half3 x=c.rgb/c.a; half hi=max(x.r,max(x.g,x.b)); half lo=min(x.r,min(x.g,x.b)); if(hi<0.61 && hi-lo<0.29){x=half3(0.97,0.96,0.99)-x*0.36;}else if(hi<0.61 && x.b>x.r && x.b>x.g){x=half3(0.78,0.63,1.0);} return half4(x*c.a,c.a);}");
    effect=RenderEffect.createRuntimeShaderEffect(shader,"layer");
   }
   if(effect==null)return false;
   v.setRenderEffect(effect);return true;
  }
 }
 void mode(boolean dark){
  if(enabled==dark)return;
  enabled=dark;
  Window win=a.getWindow();View decor=win.getDecorView();
  int mask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
  if(dark){
   bars=decor.getSystemUiVisibility()&mask;nav=win.getNavigationBarColor();status=win.getStatusBarColor();
   win.setNavigationBarColor(Color.BLACK);win.setStatusBarColor(Color.BLACK);
   decor.setSystemUiVisibility(decor.getSystemUiVisibility()&~mask);
  }else{
   for(Map.Entry<Drawable,Change> e:fills.entrySet())try{
    Drawable d=e.getKey();Change x=e.getValue();
    if(d instanceof ColorDrawable){if(((ColorDrawable)d).getColor()==x.now)((ColorDrawable)d).setColor(x.orig);}
    else{Paint p=paint(d);if(p.getColor()==x.now){p.setColor(x.orig);d.invalidateSelf();}}
   }catch(Exception ignored){}
   fills.clear();
   for(TextView v:texts.keySet())if(Objects.equals(replacements.get(v),v.getCurrentTextColor()))v.setTextColor(texts.get(v));
   texts.clear();replacements.clear();
   if(Build.VERSION.SDK_INT>=33)for(View v:icons.keySet())v.setRenderEffect(null);
   icons.clear();
   win.setNavigationBarColor(nav);win.setStatusBarColor(status);
   decor.setSystemUiVisibility((decor.getSystemUiVisibility()&~mask)|bars);
  }
 }
}
