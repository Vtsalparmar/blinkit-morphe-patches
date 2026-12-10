package dev.vtsal.blinkit.extension;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;
import java.lang.ref.WeakReference;
import java.lang.reflect.*;
import java.util.*;

/** Border-only decoration of the exact stock cart pill. Never redraw its content. */
public final class CartPillGlow {
    private static final String PREFIX="com.blinkit.commons.ui.ui.snippets.cartStrip.";
    private static final WeakHashMap<View,Legacy> legacy=new WeakHashMap<>();
    private static final long PULSE_MS=520;
    // Original cart_strip_v3.xml and cart_strip_3d.xml share this exact inner container.
    private static final int NATIVE_PILL_ID=0x7f0b05aa;
    private static String composeStage="Not bound",legacyStage="Not bound";
    static String diagnostic(){return "Compose: "+composeStage+" · Views: "+legacyStage;}
    private static void composeReport(String stage){if(!stage.equals(composeStage)){composeStage=stage;android.util.Log.i("BlinkitCartGlow","Compose: "+stage);}}
    private static void legacyReport(String stage){if(!stage.equals(legacyStage)){legacyStage=stage;android.util.Log.i("BlinkitCartGlow","Views: "+stage);}}
    private static long changedAt,lastComposeDraw;
    private static Object frameState,drawCallback,unit;
    private static Method modifierFactory,drawContent,scopeSize,density,drawContext,canvasGetter,nativeCanvas,stateGet,stateSet;
    private static boolean framePending;
    private CartPillGlow(){}
    static void valueChanged(){
        changedAt=SystemClock.uptimeMillis();
        // Wake only an existing draw observer, not a screen or window overlay.
        if(frameState!=null&&lastComposeDraw>0&&changedAt-lastComposeDraw<150)
            try{stateSet.invoke(frameState,changedAt);}catch(ReflectiveOperationException|RuntimeException ignored){}
    }
    private static boolean animating(long now){return changedAt>0&&now>=changedAt&&now-changedAt<PULSE_MS&&ValueAnimator.areAnimatorsEnabled();}
    private static float pulse(long now){return animating(now)?(float)Math.sin(Math.PI*(now-changedAt)/PULSE_MS):0f;}
    private static boolean dimensions(float w,float h,float d){
        return d>0&&Float.isFinite(w)&&Float.isFinite(h)&&h>=24*d&&h<=104*d&&w>=h*1.65f;
    }
    // All strokes are confined to approximately the outermost 3dp inside the pill.
    // Preserve original background, layout, clip, thumbnails and hit target.
    private static void paint(Canvas canvas,float w,float h,float d,float pulse){
        if(!dimensions(w,h,d))return;
        int save=canvas.save();
        try{
            canvas.clipRect(0,0,w,h);
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setStyle(Paint.Style.STROKE);
            p.setShader(new LinearGradient(0,0,w,h,new int[]{0xff65f5c2,0xff9df6aa,0xffffef9f},null,Shader.TileMode.CLAMP));
            RectF r=new RectF();
            for(int i=3;i>=1;i--){
                float inset=(.45f+i*.55f)*d;
                r.set(inset,inset,w-inset,h-inset);
                p.setStrokeWidth((.65f+i*.40f)*d);p.setAlpha(Math.round(16+(3-i)*9+pulse*18));
                canvas.drawRoundRect(r,r.height()/2,r.height()/2,p);
            }
            float inset=.9f*d;r.set(inset,inset,w-inset,h-inset);
            p.setStrokeWidth(1.35f*d);p.setAlpha(Math.round(185+pulse*65));
            canvas.drawRoundRect(r,r.height()/2,r.height()/2,p);
        }finally{canvas.restoreToCount(save);}
    }
    private static void prepareCompose()throws ReflectiveOperationException{
        if(drawCallback!=null)return;
        Class<?> modifier=Class.forName("androidx.compose.ui.n"),fn=Class.forName("kotlin.jvm.functions.Function1");
        Class<?> scope=Class.forName("androidx.compose.ui.node.d0");
        modifierFactory=Class.forName("androidx.compose.ui.draw.h").getMethod("f",modifier,fn);
        drawContent=scope.getMethod("a");scopeSize=scope.getMethod("h");density=scope.getMethod("getDensity");
        drawContext=scope.getMethod("s0");canvasGetter=drawContext.getReturnType().getMethod("R");
        nativeCanvas=Class.forName("androidx.compose.ui.graphics.c").getMethod("b",canvasGetter.getReturnType());
        // Obfuscated original APK uses Unit.a, not Unit.INSTANCE.
        unit=Class.forName("kotlin.Unit").getField("a").get(null);
        frameState=Class.forName("androidx.compose.runtime.g").getMethod("v",Object.class).invoke(null,0L);
        stateGet=Class.forName("androidx.compose.runtime.q2").getMethod("getValue");
        stateSet=Class.forName("androidx.compose.runtime.c1").getMethod("setValue",Object.class);
        drawCallback=Proxy.newProxyInstance(fn.getClassLoader(),new Class<?>[]{fn},(proxy,method,args)->{
            switch(method.getName()){
                case "invoke":
                    Object draw=args[0];
                    // Preserve stock content exactly once before decoration.
                    drawContent.invoke(draw);
                    try{
                        if(!LiveCartValue.glowEnabled())return unit;
                        stateGet.invoke(frameState);
                        long packed=((Number)scopeSize.invoke(draw)).longValue();
                        float w=Float.intBitsToFloat((int)(packed>>>32)),h=Float.intBitsToFloat((int)packed);
                        float d=((Number)density.invoke(draw)).floatValue();
                        if(!dimensions(w,h,d)){composeReport("Unsupported pill bounds");return unit;}
                        Canvas canvas=(Canvas)nativeCanvas.invoke(null,canvasGetter.invoke(drawContext.invoke(draw)));
                        long now=SystemClock.uptimeMillis();lastComposeDraw=now;
                        paint(canvas,w,h,d,pulse(now));
                        composeReport("Border drawn");
                        if(animating(now))requestFrame();
                    }catch(ReflectiveOperationException|RuntimeException|LinkageError e){composeReport("Draw failed: "+e.getClass().getSimpleName());}
                    return unit;
                case "hashCode":return System.identityHashCode(proxy);
                case "equals":return args!=null&&args.length==1&&proxy==args[0];
                case "toString":return "CartPillGlow";
                default:return null;
            }
        });
    }
    public static Object composeModifier(Object stock){
        if(stock==null)return stock;
        try{prepareCompose();Object modified=modifierFactory.invoke(null,stock,drawCallback);if(!"Border drawn".equals(composeStage))composeReport("Modifier attached");return modified;}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){composeReport("Modifier failed: "+e.getClass().getSimpleName());return stock;}
    }
    private static void requestFrame(){
        if(framePending)return;framePending=true;
        android.view.Choreographer.getInstance().postFrameCallback(t->{
            framePending=false;
            long now=SystemClock.uptimeMillis();
            if(now-lastComposeDraw>90||!LiveCartValue.glowEnabled())return;
            try{stateSet.invoke(frameState,now);}catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        });
    }
    private static Object field(Object o,String name)throws ReflectiveOperationException{
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    static void bindLegacy(View label){
        if(label==null)return;
        try{
            View owner=label;
            for(int i=0;i<12&&owner!=null;i++){
                String name=owner.getClass().getName();
                boolean v2=name.equals(PREFIX+"cartStripV2.CartStripV2");
                boolean v3=name.equals(PREFIX+"cartStripV3.CartStripV3");
                boolean threeD=name.equals(PREFIX+"cartStrip3D.CartStrip3D");
                if(v2||v3||threeD){
                    // V3 j.d is the arrow view; 3D h.r is also the arrow.
                    // Use the verified XML container ID, not recycled binding fields.
                    Object candidate=v2?field(field(owner,"a"),"d"):owner.findViewById(NATIVE_PILL_ID);
                    if(!(candidate instanceof android.view.ViewGroup)){legacyReport("Pill container unavailable");return;}
                    View target=(View)candidate;
                    View walk=label;
                    while(walk!=null&&walk!=target)walk=walk.getParent() instanceof View?(View)walk.getParent():null;
                    if(walk!=target){legacyReport("Label outside verified pill");return;}
                    Legacy watch=legacy.get(target);
                    if(watch==null){watch=new Legacy(target,label);legacy.put(target,watch);target.addOnAttachStateChangeListener(watch);legacyReport(v2?"V2 pill bound":v3?"V3 pill bound":"3D pill bound");}
                    else watch.label=new WeakReference<>(label);
                    if(target.isAttachedToWindow())watch.attach(target);
                    watch.update();return;
                }
                owner=owner.getParent() instanceof View?(View)owner.getParent():null;
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    static void refreshLegacy(){for(Legacy w:new ArrayList<>(legacy.values()))if(w!=null)w.update();}
    private static final class Legacy implements View.OnAttachStateChangeListener,ViewTreeObserver.OnPreDrawListener{
        final WeakReference<View> pill;
        WeakReference<View> label;
        ViewTreeObserver tree;
        final Halo halo;
        final Rect visibleRect=new Rect();
        boolean added;
        Legacy(View v,View l){pill=new WeakReference<>(v);label=new WeakReference<>(l);halo=new Halo(this);}
        void attach(View v){if(tree!=null&&tree.isAlive())return;tree=v.getViewTreeObserver();tree.addOnPreDrawListener(this);}
        boolean visible(){
            View v=pill.get(),l=label.get();
            if(v==null||l==null||!LiveCartValue.glowEnabled()||!v.isAttachedToWindow()||!l.isShown()||!v.isShown()||v.getWindowVisibility()!=View.VISIBLE||!v.getGlobalVisibleRect(visibleRect))return false;
            if(!dimensions(v.getWidth(),v.getHeight(),v.getResources().getDisplayMetrics().density))return false;
            for(View a=v;a!=null;a=a.getParent() instanceof View?(View)a.getParent():null)if(a.getAlpha()<.03f)return false;
            try{Object text=l.getClass().getMethod("getText").invoke(l);return text instanceof CharSequence&&CartValuePolicy.count(text.toString())>0;}
            catch(ReflectiveOperationException|RuntimeException e){return false;}
        }
        void update(){
            View v=pill.get();if(v==null)return;
            try{
                boolean show=visible();
                if(show&&!added){v.getOverlay().add(halo);added=true;legacyReport("Border attached");}
                if(!show&&added){v.getOverlay().remove(halo);added=false;legacyReport("Pill hidden");}
                if(show){
                    if(halo.getBounds().width()!=v.getWidth()||halo.getBounds().height()!=v.getHeight())halo.setBounds(0,0,v.getWidth(),v.getHeight());
                    if(animating(SystemClock.uptimeMillis())){halo.invalidateSelf();v.postInvalidateOnAnimation();}
                }
            }catch(RuntimeException ignored){}
        }
        @Override public boolean onPreDraw(){update();return true;}
        @Override public void onViewAttachedToWindow(View v){attach(v);update();}
        @Override public void onViewDetachedFromWindow(View v){
            if(tree!=null&&tree.isAlive())tree.removeOnPreDrawListener(this);
            tree=null;if(added){v.getOverlay().remove(halo);added=false;}
        }
    }
    private static final class Halo extends Drawable{
        final Legacy watch;
        Halo(Legacy watch){this.watch=watch;}
        @Override public void draw(Canvas c){
            View v=watch.pill.get();if(v==null||!watch.visible())return;
            long now=SystemClock.uptimeMillis();
            paint(c,getBounds().width(),getBounds().height(),v.getResources().getDisplayMetrics().density,pulse(now));
            legacyReport("Border drawn");
            if(animating(now))v.postInvalidateOnAnimation();
        }
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
