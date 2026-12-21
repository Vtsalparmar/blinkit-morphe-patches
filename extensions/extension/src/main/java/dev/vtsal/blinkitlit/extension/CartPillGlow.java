package dev.vtsal.blinkitlit.extension;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;
import java.lang.ref.WeakReference;
import java.lang.reflect.*;
import java.util.*;

/** Visual replacement on the exact cart pill. Native gestures and semantics remain attached. */
public final class CartPillGlow {
    private static final String PREFIX="com.blinkit.commons.ui.ui.snippets.cartStrip.";
    private static final WeakHashMap<View,Legacy> legacy=new WeakHashMap<>();
    private static final long PULSE_MS=520;
    private static final float HALO_DP=24f;
    private static final long seed=new Random().nextLong();
    private static final long FRAME_DELAY_MS=24L;
    private static WeakReference<android.app.Activity> foreground=new WeakReference<>(null);
    static void resumed(android.app.Activity a){
        foreground=new WeakReference<>(a);
        for(Legacy l:new ArrayList<>(legacy.values()))if(l!=null&&l.visible())l.bloom.invalidateSelf();
        if(frameState!=null)try{stateSet.invoke(frameState,SystemClock.uptimeMillis());}catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    static void paused(android.app.Activity a){
        if(foreground.get()!=a)return;
        foreground=new WeakReference<>(null);
        for(Legacy l:new ArrayList<>(legacy.values()))if(l!=null)l.bloom.stopFrames();
    }
    private static boolean flowEnabled(){return foreground.get()!=null&&LiveCartValue.glowEnabled()&&ValueAnimator.areAnimatorsEnabled();}
    private static WeakReference<android.content.Context> appContext=new WeakReference<>(null);
    private static final int[] LIGHT_HALO={0xffc4a300,0xff12a94b,0xff00aaa6,0xff098bdc,0xffc03abb,0xffc4a300};
    private static final int[] DARK_HALO={0xffffe600,0xff41ff42,0xff00ffc1,0xff16caff,0xffff39de,0xffffe600};
    static void install(android.content.Context c){appContext=new WeakReference<>(c.getApplicationContext());}
    private static boolean dark(){android.content.Context c=appContext.get();return c==null||SettingsStyle.dark(c);}
    // Original cart_strip_v3.xml and cart_strip_3d.xml share this exact inner container.
    private static final int NATIVE_PILL_ID=0x7f0b05aa;
    private static String composeStage="Not bound",legacyStage="Not bound";
    static String diagnostic(){return "Compose: "+composeStage+" · Views: "+legacyStage;}
    private static void composeReport(String stage){if(!stage.equals(composeStage)){composeStage=stage;android.util.Log.i("BlinkitCartGlow","Compose: "+stage);}}
    private static void legacyReport(String stage){if(!stage.equals(legacyStage)){legacyStage=stage;android.util.Log.i("BlinkitCartGlow","Views: "+stage);}}
    private static long changedAt,lastComposeDraw;
    private static Object frameState,outerCallback,unit;
    private static Method modifierFactory,drawContent,scopeSize,density,drawContext,canvasGetter,nativeCanvas,stateGet,stateSet;
    private static boolean framePending;
    private CartPillGlow(){}
    static void valueChanged(){
        changedAt=SystemClock.uptimeMillis();
        // Wake only an existing draw observer, not a screen or window overlay.
        if(frameState!=null&&lastComposeDraw>0&&changedAt-lastComposeDraw<150)
            try{stateSet.invoke(frameState,changedAt);}catch(ReflectiveOperationException|RuntimeException ignored){}
    }
    private static boolean animating(long now){return changedAt>0&&now>=changedAt&&now-changedAt<PULSE_MS&&flowEnabled();}
    private static float pulse(long now){return animating(now)?(float)Math.sin(Math.PI*(now-changedAt)/PULSE_MS):0f;}
    private static boolean dimensions(float w,float h,float d){
        return d>0&&Float.isFinite(w)&&Float.isFinite(h)&&h>=24*d&&h<=104*d&&w>=h*1.65f;
    }
    // Main-thread renderer shared by Compose, native strips and local tab pills.
    // Shader coordinates use the measured pill, never a fixed screenshot size.
    private static final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Matrix matrix=new Matrix();
    private static final RectF bounds=new RectF();
    private static final Path orbit=new Path();
    private static final PathMeasure measure=new PathMeasure();
    private static final float[] point=new float[2];
    private static float lastW,lastH,lastD;
    private static boolean lastDark;
    private static final RadialGradient[] lights=new RadialGradient[10];
    private static void geometry(float w,float h,float d,boolean dark){
        if(lastW==w&&lastH==h&&lastD==d&&lastDark==dark)return;
        bounds.set(0,0,w,h);
        orbit.rewind();orbit.addRoundRect(bounds,h/2,h/2,Path.Direction.CW);
        measure.setPath(orbit,true);
        int[] colors=dark?DARK_HALO:LIGHT_HALO;
        int base=dark?5:0;
        for(int i=0;i<5;i++){
            int color=colors[i],rgb=color&0xffffff;
            if(lights[base+i]==null)lights[base+i]=new RadialGradient(0,0,1,
                new int[]{color,0xcc000000|rgb,0x58000000|rgb,0x13000000|rgb,rgb},
                new float[]{0,.2f,.46f,.74f,1},Shader.TileMode.CLAMP);
        }
        lastW=w;lastH=h;lastD=d;lastDark=dark;
    }
    private static float sample(long key){
        long x=(key^seed)*0x9e3779b97f4a7c15L;
        x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;
        x=(x^(x>>>27))*0x94d049bb133111ebL;
        return ((x^(x>>>31))>>>40)/16777216f;
    }
    private static float drift(long time,int channel,int period){
        long key=time/period+channel*1000000007L;
        float u=(time%period)/(float)period;
        u=u*u*(3-2*u);
        return sample(key)*(1-u)+sample(key+1)*u;
    }
    private static final Paint facePaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Typeface bold=Typeface.create("sans-serif-medium",Typeface.BOLD);
    private static final Path thumbClip=new Path();
    private static final android.widget.ImageView[] thumbs=new android.widget.ImageView[3];
    private static List<String> boundImages=Collections.emptyList();
    private static String previousLabel="";
    private static long lastValidAt;
    private static void bindPictures(List<String> images){
        if(boundImages.equals(images))return;
        boundImages=images;
        android.content.Context context=appContext.get();
        Arrays.fill(thumbs,null);
        if(context==null||images.isEmpty())return;
        try{
            Object manager=Class.forName("com.bumptech.glide.c").getMethod("d",android.content.Context.class).invoke(null,context);
            for(int i=0;i<Math.min(3,images.size());i++){
                android.widget.ImageView image=new android.widget.ImageView(context);
                image.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                image.layout(0,0,112,112);
                Object request=manager.getClass().getMethod("o",String.class).invoke(manager,images.get(i));
                request.getClass().getMethod("I",android.widget.ImageView.class).invoke(request,image);
                thumbs[i]=image;
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    private static void face(Canvas c,float w,float h,float opacity,boolean night){
        String label=LiveCartValue.localLabel();
        long now=SystemClock.uptimeMillis();
        if(label!=null){
            previousLabel=label;
            lastValidAt=now;
            if(!boundImages.equals(LiveCartValue.localImages())) bindPictures(LiveCartValue.localImages());
        }else if(now-lastValidAt>750){
            previousLabel="";
            bindPictures(Collections.emptyList());
        }
        Paint ink=facePaint;
        int save=c.save();
        try{
            if(opacity<.999f)c.saveLayerAlpha(0,0,w,h,Math.round(255*opacity));
            float r=h/2;
            ink.setStyle(Paint.Style.FILL);ink.setColor(night?0xff070e0c:0xfffafffc);
            c.drawRoundRect(0,0,w,h,r,r,ink);
            float side=Math.min(.62f*h,w*.185f),left=.15f*h;
            int n=Math.min(w/h>=3.8f?2:1,boundImages.size());
            float offset=side*.32f;
            for(int i=n-1;i>=0;i--){
                android.widget.ImageView img=thumbs[i];
                if(img==null||img.getDrawable()==null)continue;
                int layer=c.save();
                try{
                    c.translate(left+i*offset,(h-side)/2-i*side*.065f);
                    thumbClip.rewind();thumbClip.addRoundRect(0,0,side,side,side*.22f,side*.22f,Path.Direction.CW);
                    c.clipPath(thumbClip);c.drawColor(Color.WHITE);c.scale(side/112f,side/112f);img.draw(c);
                }finally{c.restoreToCount(layer);}
            }
            boolean ready=n>0&&thumbs[0]!=null&&thumbs[0].getDrawable()!=null;
            float start=ready?left+side+(n-1)*offset+.17f*h:.29f*h;
            float space=Math.max(1,w-start-.61f*h);
            ink.setColor(night?0xfff7fffb:0xff102219);
            ink.setTypeface(bold);
            ink.setTextSize(.30f*h);
            ink.setTextSize(ink.getTextSize()*Math.min(1f,space/ink.measureText("View cart")));
            c.drawText("View cart",start,previousLabel.isEmpty()?r-(ink.ascent()+ink.descent())*.5f:.465f*h,ink);
            ink.setTypeface(Typeface.DEFAULT);
            ink.setTextSize(.215f*h);
            ink.setTextSize(ink.getTextSize()*Math.min(1f,space/Math.max(1,ink.measureText(previousLabel))));
            c.drawText(previousLabel,start,.755f*h,ink);
            float arrow=w-.36f*h;
            ink.setStrokeWidth(h*.024f);ink.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(arrow,r-.052f*h,arrow+.045f*h,r,ink);
            c.drawLine(arrow,r+.052f*h,arrow+.045f*h,r,ink);
        }finally{c.restoreToCount(save);}
    }
    private static void outer(Canvas c,float w,float h,float d,float pulse,float opacity,boolean dark){
        if(!dimensions(w,h,d)||opacity<=0)return;
        face(c,w,h,opacity,dark);
        border(c,w,h,d,pulse,opacity,dark);
    }
    private static void border(Canvas c,float w,float h,float d,float pulse,float opacity,boolean dark){
        geometry(w,h,d,dark);
        long time=flowEnabled()?SystemClock.uptimeMillis():0L;
        float length=measure.getLength();
        float reach=Math.min(HALO_DP*d,.46f*h);
        float shift=.52f*drift(time,70,5243)+.15f*drift(time,71,2347);
        rim.setStyle(Paint.Style.FILL);
        try{
            // Diffuse overlapping light across the actual edge, without an outline.
            for(int i=0;i<10;i++){
                float center=i*.1f+shift+.14f*(drift(time,i,1987+137*i)-.5f);
                float power=drift(time,10+i,1049+113*i);
                float radius=reach*(.55f+.45f*drift(time,20+i,1571+89*i));
                int steps=Math.max(2,Math.min(12,(int)Math.ceil(.10f*length/(radius*.56f))));
                RadialGradient light=lights[(dark?5:0)+(i/2)];
                rim.setShader(light);
                for(int j=0;j<steps;j++){
                    float pos=center+((j+.5f)/steps-.5f)*.1f;
                    if(!measure.getPosTan((pos-(float)Math.floor(pos))*length,point,null))continue;
                    matrix.setScale(radius,radius);
                    matrix.postTranslate(point[0],point[1]);
                    light.setLocalMatrix(matrix);
                    rim.setAlpha(Math.round((dark?99:75)*opacity*(.22f+.78f*power)*(1+.15f*pulse)));
                    c.drawCircle(point[0],point[1],radius,rim);
                }
            }
        }finally{rim.setShader(null);}
    }
    private static void prepareCompose()throws ReflectiveOperationException{
        if(outerCallback!=null)return;
        Class<?> modifier=Class.forName("androidx.compose.ui.n"),fn=Class.forName("kotlin.jvm.functions.Function1");
        Class<?> scope=Class.forName("androidx.compose.ui.node.d0");
        modifierFactory=Class.forName("androidx.compose.ui.draw.h").getMethod("f",modifier,fn);
        drawContent=scope.getMethod("a");scopeSize=scope.getMethod("h");density=scope.getMethod("getDensity");
        drawContext=scope.getMethod("s0");canvasGetter=drawContext.getReturnType().getMethod("w");
        nativeCanvas=Class.forName("androidx.compose.ui.graphics.c").getMethod("b",canvasGetter.getReturnType());
        // Obfuscated original APK uses Unit.a, not Unit.INSTANCE.
        unit=Class.forName("kotlin.Unit").getField("a").get(null);
        frameState=Class.forName("androidx.compose.runtime.g").getMethod("v",Object.class).invoke(null,0L);
        stateGet=Class.forName("androidx.compose.runtime.q2").getMethod("getValue");
        stateSet=Class.forName("androidx.compose.runtime.c1").getMethod("setValue",Object.class);
        // Separate parent draw pass outside the native shadow and graphics
        // layers. No new layout node, padding, click target or global overlay.
        outerCallback=Proxy.newProxyInstance(fn.getClassLoader(),new Class<?>[]{fn},(proxy,method,args)->{
            switch(method.getName()){
                case "invoke":
                    Object draw=args[0];
                    boolean painted=false;
                    try{
                        if(!LiveCartValue.glowEnabled()||InsightsNavigation.coveringStockCart())return unit;
                        stateGet.invoke(frameState);
                        long packed=((Number)scopeSize.invoke(draw)).longValue();
                        float w=Float.intBitsToFloat((int)(packed>>>32)),h=Float.intBitsToFloat((int)packed);
                        float d=((Number)density.invoke(draw)).floatValue();
                        if(!(w>0&&h>0&&d>0)||h>104*d)return unit;
                        
                        Canvas c=(Canvas)nativeCanvas.invoke(null,canvasGetter.invoke(drawContext.invoke(draw)));
                        long now=SystemClock.uptimeMillis();lastComposeDraw=now;LiveCartValue.composePillDrawn();
                        if(dimensions(w,h,d))outer(c,w,h,d,pulse(now),1f,dark());
                        else {
                            float fullH=Math.max(h,42*d),fullW=Math.max(w,fullH*3.3f);
                            int save=c.save();
                            try{
                                c.scale(w/fullW,h/fullH);
                                outer(c,fullW,fullH,d,pulse(now),1f,dark());
                            }finally{c.restoreToCount(save);}
                        }
                        painted=true;
                        composeReport("External halo drawn");
                        if(flowEnabled())requestFrame();
                    }catch(ReflectiveOperationException|RuntimeException|LinkageError e){composeReport("Outer draw failed: "+e.getClass().getSimpleName());}finally{if(!painted)drawContent.invoke(draw);}
                    return unit;
                case "hashCode":return System.identityHashCode(proxy);
                case "equals":return args!=null&&args.length==1&&proxy==args[0];
                case "toString":return "CartPillOuterGlow";
                default:return null;
            }
        });
    }
    public static Object composeOuterModifier(Object stock){
        if(stock==null)return stock;
        try{prepareCompose();return modifierFactory.invoke(null,stock,outerCallback);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){composeReport("Outer modifier failed: "+e.getClass().getSimpleName());return stock;}
    }
    private static void requestFrame(){
        if(framePending||!flowEnabled())return;framePending=true;
        android.view.Choreographer.getInstance().postFrameCallbackDelayed(t->{
            framePending=false;
            long now=SystemClock.uptimeMillis();
            if(now-lastComposeDraw>1000||!flowEnabled())return;
            try{stateSet.invoke(frameState,now);}catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        },FRAME_DELAY_MS);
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
        final OuterHalo bloom;
        final Rect visibleRect=new Rect();
        final int[] pillPos=new int[2],hostPos=new int[2];
        WeakReference<View> haloHost=new WeakReference<>(null);
        Legacy(View v,View l){pill=new WeakReference<>(v);label=new WeakReference<>(l);bloom=new OuterHalo(this);}
        void attach(View v){if(tree!=null&&tree.isAlive())return;tree=v.getViewTreeObserver();tree.addOnPreDrawListener(this);}
        boolean visible(){
            View v=pill.get(),l=label.get();
            if(v==null||!LiveCartValue.glowEnabled()||InsightsNavigation.coveringStockCart()||!v.isAttachedToWindow()||!v.isShown()||v.getWindowVisibility()!=View.VISIBLE||!v.getGlobalVisibleRect(visibleRect))return false;
            if(!dimensions(v.getWidth(),v.getHeight(),v.getResources().getDisplayMetrics().density))return false;
            for(View a=v;a!=null;a=a.getParent() instanceof View?(View)a.getParent():null)if(a.getAlpha()<.03f)return false;
            try{Object text=l.getClass().getMethod("getText").invoke(l);return text instanceof CharSequence&&CartValuePolicy.count(text.toString())>0;}
            catch(ReflectiveOperationException|RuntimeException e){return false;}
        }
        // Find the nearest local ancestor with room for the halo. Never
        // alter clipChildren, layout, or use the window/decor content root.
        View hostFor(View v){
            int pad=(int)Math.ceil(HALO_DP*v.getResources().getDisplayMetrics().density);
            v.getLocationInWindow(pillPos);
            View best=null;
            View full=null;
            Rect visible=new Rect();
            for(View a=v.getParent() instanceof View?(View)v.getParent():null;
                a!=null&&a!=v.getRootView()&&a.getId()!=android.R.id.content;
                a=a.getParent() instanceof View?(View)a.getParent():null){
                if(!a.isAttachedToWindow()||!a.isShown())break;
                a.getLocationInWindow(hostPos);
                int x=pillPos[0]-hostPos[0],y=pillPos[1]-hostPos[1];
                if(x>=0&&y>=0&&x+v.getWidth()<=a.getWidth()&&y+v.getHeight()<=a.getHeight()){
                    best=a;
                    if(a.getGlobalVisibleRect(visible)&&x>=pad&&y>=pad&&x+v.getWidth()+pad<=a.getWidth()&&y+v.getHeight()+pad<=a.getHeight()){
                        // Verify available on-screen area too; an ancestor may
                        // have a large measured box but be clipped by its parent.
                        int[] screen=new int[2];v.getLocationOnScreen(screen);
                        if(visible.left<=screen[0]-pad&&visible.top<=screen[1]-pad&&visible.right>=screen[0]+v.getWidth()+pad&&visible.bottom>=screen[1]+v.getHeight()+pad)full=a;
                    }
                }
                // Do not traverse into unrelated windows or global overlays.
                if(a.getParent()==v.getRootView())break;
            }
            return full!=null?full:best;
        }
        void removeBloom(){
            bloom.stopFrames();
            View h=haloHost.get();if(h!=null)h.getOverlay().remove(bloom);
            haloHost=new WeakReference<>(null);
        }
        void updateBloom(View v){
            View h=hostFor(v),previous=haloHost.get();
            if(h!=previous){
                removeBloom();
                if(h!=null){h.getOverlay().add(bloom);haloHost=new WeakReference<>(h);}
            }
            if(h==null)return;
            v.getLocationInWindow(pillPos);h.getLocationInWindow(hostPos);
            int pad=(int)Math.ceil(HALO_DP*v.getResources().getDisplayMetrics().density);
            int x=pillPos[0]-hostPos[0],y=pillPos[1]-hostPos[1];
            Rect b=bloom.getBounds();
            if(b.left!=x-pad||b.top!=y-pad||b.right!=x+v.getWidth()+pad||b.bottom!=y+v.getHeight()+pad)
                bloom.setBounds(x-pad,y-pad,x+v.getWidth()+pad,y+v.getHeight()+pad);
            if(animating(SystemClock.uptimeMillis()))bloom.invalidateSelf();
        }
        final Drawable skin=new Drawable(){
            @Override public void draw(Canvas c){
                View v=pill.get();
                if(v!=null&&LiveCartValue.glowEnabled()&&v.getHeight()>0&&v.getWidth()>0)
                    face(c,v.getWidth(),v.getHeight(),1f,SettingsStyle.dark(v.getContext()));
            }
            @Override public void setAlpha(int a){}
            @Override public void setColorFilter(ColorFilter f){}
            @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        };
        boolean mounted;
        void update(){
            View v=pill.get();if(v==null){removeBloom();return;}
            try{
                boolean show=visible();
                boolean want=LiveCartValue.glowEnabled()&&v.isAttachedToWindow();
                if(want!=mounted){
                    if(want)v.getOverlay().add(skin);else v.getOverlay().remove(skin);
                    mounted=want;
                }
                if(mounted)skin.setBounds(0,0,v.getWidth(),v.getHeight());
                if(!show){if(haloHost.get()!=null){removeBloom();legacyReport("Pill hidden");}}
                else updateBloom(v);
            }catch(RuntimeException ignored){}
        }
        @Override public boolean onPreDraw(){update();return true;}
        @Override public void onViewAttachedToWindow(View v){attach(v);update();}
        @Override public void onViewDetachedFromWindow(View v){
            if(tree!=null&&tree.isAlive())tree.removeOnPreDrawListener(this);
            tree=null;removeBloom();v.getOverlay().remove(skin);mounted=false;
        }
    }
    private static final class OuterHalo extends Drawable{
        final Legacy watch;
        private final Runnable tick=()->{
            if(flowEnabled()&&watchVisible()){invalidateSelf();refreshSkin();}
        };
        OuterHalo(Legacy watch){this.watch=watch;}
        private void refreshSkin(){watch.skin.invalidateSelf();}
        private boolean watchVisible(){View h=watch.haloHost.get();return h!=null&&h.isAttachedToWindow()&&watch.visible();}
        void stopFrames(){unscheduleSelf(tick);}
        @Override public void draw(Canvas c){
            View v=watch.pill.get(),h=watch.haloHost.get();
            if(v==null||h==null||!h.isAttachedToWindow()||!watch.visible())return;
            // Revalidate ancestry and propagate alpha from any intervening
            // native animation. No glow can survive a detached/hidden pill.
            float alpha=1f;View a=v;
            while(a!=null&&a!=h){alpha*=a.getAlpha();a=a.getParent() instanceof View?(View)a.getParent():null;}
            if(a!=h||alpha<.03f)return;
            v.getLocationInWindow(watch.pillPos);h.getLocationInWindow(watch.hostPos);
            int x=watch.pillPos[0]-watch.hostPos[0],y=watch.pillPos[1]-watch.hostPos[1];
            float d=v.getResources().getDisplayMetrics().density;
            long now=SystemClock.uptimeMillis();
            int save=c.save();
            try{c.translate(x,y);border(c,v.getWidth(),v.getHeight(),d,pulse(now),alpha,SettingsStyle.dark(v.getContext()));}
            finally{c.restoreToCount(save);}
            legacyReport("Outer halo drawn");
            stopFrames();
            if(flowEnabled()&&watchVisible())scheduleSelf(tick,now+FRAME_DELAY_MS);
        }
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    // The two local tab instances share exactly the same exterior renderer.
    static void drawLocal(Canvas c,View pill){
        if(pill==null||!pill.isShown()||!LiveCartValue.glowEnabled())return;
        outer(c,pill.getWidth(),pill.getHeight(),pill.getResources().getDisplayMetrics().density,
            pulse(SystemClock.uptimeMillis()),1f,SettingsStyle.dark(pill.getContext()));
    }
    static boolean localMotion(android.app.Activity a){return foreground.get()==a&&flowEnabled();}
}
