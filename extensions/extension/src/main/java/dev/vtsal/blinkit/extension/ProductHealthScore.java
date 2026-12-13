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
import android.graphics.Rect;
import android.view.ViewParent;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.Set;
import java.util.Collections;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.WeakHashMap;
import java.util.concurrent.*;
import android.os.SystemClock;

/** PDP-only, per native view-model state. No network, persistence, or product identifiers.
 * Reserve native RecyclerView item-decoration space below the actual visible
 * primary price row. No change to stock item hierarchy, price, or actions. */
public final class ProductHealthScore {
    private static final String VM="com.blinkit.quickdelivery.ui.screens.pdp.PDPViewModel";
    private static final String FRAGMENT="com.blinkit.quickdelivery.ui.screens.pdp.PdpFragment";
    private static final String BINDING="com.blinkit.commonwidgetized.ui.databinding.e";
    private static final String GRID="com.blinkit.commons.ui.ui.snippets.containers.snippets.grid.GridContainerView";
    private static final String VERTICAL="com.blinkit.commons.ui.ui.snippets.containers.snippets.vertical.VerticalContainerView";
    private static final String RV="androidx.recyclerview.widget.RecyclerView";
    private static final String LM="androidx.recyclerview.widget.LinearLayoutManager";
    private static final String GLM="androidx.recyclerview.widget.GridLayoutManager";
    private static final String BOX_VIEW="com.blinkit.commons.ui.ui.snippets.typeBoxPill.BoxPillSnippet";
    private static final String LP="androidx.recyclerview.widget.d1";
    private static final Pattern PRICE_TEXT=Pattern.compile("(?is)^\\s*(?:mrp\\s*[:]?\\s*)?(?:₹|rs\\.?|inr)\\s*[0-9][0-9,.]*(?:\\s.*)?$");
    private static final WeakHashMap<ViewGroup,State> DECORATIONS=new WeakHashMap<>();
    private static String responseStatus="No response yet";
    private static String layoutStatus="No PDP view yet";
    private static final String TAG="BlinkitHealthScore";
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final WeakHashMap<Object,State> STATES=new WeakHashMap<>();
    private static final ThreadPoolExecutor PARSER=new ThreadPoolExecutor(1,1,20,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(4),r->{Thread t=new Thread(r,"BlinkitNutrition");t.setDaemon(true);t.setPriority(Thread.MIN_PRIORITY);return t;});
    static { PARSER.allowCoreThreadTimeOut(true); }
    private static boolean background(Runnable work){
        try{PARSER.execute(work);return true;}catch(RejectedExecutionException ex){return false;}
    }
    private static volatile String lastCheck="Not checked yet";
    public static String status(){return "HS11 · "+layoutStatus+" · "+responseStatus+" · "+sheetStatus+" · "+headerStatus;}
    private static String sheetStatus="Native sheet not opened",headerStatus="Header not scanned";
    private ProductHealthScore(){}
    public static void captureRaw(Object json){if(RuntimePreferences.enabled("health_score"))HealthRawCapture.capture(json);}
    public static void bindRaw(Object page){HealthRawCapture.bind(page);}
    public static void carryRaw(Object from,Object to){HealthRawCapture.carry(from,to);}
    private static boolean exact(Object o,String s){return o!=null&&s.equals(o.getClass().getName());}
    private static void main(Runnable task){if(Looper.myLooper()==Looper.getMainLooper())task.run();else MAIN.post(task);}
    private static boolean fullRequest(Object mode){return mode instanceof Enum&&("DEFAULT".equals(((Enum<?>)mode).name())||"REFRESH".equals(((Enum<?>)mode).name()));}
    private static State state(Object vm){
        State s=STATES.get(vm);if(s==null){s=new State();STATES.put(vm,s);}return s;
    }
    public static void clear(Object vm,Object mode){
        if(!exact(vm,VM)||!fullRequest(mode))return;
        main(()->{State s=state(vm);s.info=null;s.resetProduct();s.schedule();responseStatus="Checking product";});
    }
    /** Enqueue optional work without blocking the native page delivery. */
    public static void receive(Object vm,Object mode,Object page){
        if(!exact(vm,VM)||!fullRequest(mode)||!RuntimePreferences.enabled("health_score"))return;
        main(()->state(vm).submit(page,false));
    }
    public static void receiveRendered(Object fragment,Object mode,Object response){
        if(!RuntimePreferences.enabled("health_score"))return;
        if(!exact(fragment,FRAGMENT)){
            if(inherits(fragment,"com.blinkit.commonwidgetized.ui.ui.view.dialog.fragment.CwFragmentForDialog"))receiveNativeDetails(fragment,response);
            return;
        }
        if(!fullRequest(mode))return;
        try{
            Object vm=fragment.getClass().getMethod("w5").invoke(fragment);
            if(exact(vm,VM))main(()->state(vm).submit(response,true));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    private static android.app.Activity activity(Context c){
        for(int i=0;i<12&&c!=null;i++){
            if(c instanceof android.app.Activity)return (android.app.Activity)c;
            if(!(c instanceof android.content.ContextWrapper))return null;
            Context next=((android.content.ContextWrapper)c).getBaseContext();if(next==c)return null;c=next;
        }
        return null;
    }
    /** Fallback for details loaded lazily by Blinkit itself. Never open or fetch
     * a sheet on the user's behalf. Match one existing visible food PDP, in
     * the same activity, by exact product header text and current price row. */
    public static void attachNutritionSheet(Object fragment){
        try{
            Field f=Class.forName("com.blinkit.commons.ui.base.ui.fragment.ViewBindingFragment").getDeclaredField("J1");f.setAccessible(true);
            Object binding=f.get(fragment),root=HealthScoreReader.field(binding,"a");
            if(!(root instanceof ViewGroup)){sheetStatus="Native nutrition view missing";return;}
            ViewGroup view=(ViewGroup)root;android.app.Activity owner=activity(view.getContext());
            if(owner!=null){sheetStatus="Native nutrition view attached";main(()->watchDetails(view,owner));}
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){sheetStatus="Native nutrition attach failed";}
    }
    private static void receiveNativeDetails(Object fragment,Object response){
        try{
            Field bindingField=Class.forName("com.blinkit.commons.ui.base.ui.fragment.ViewBindingFragment").getDeclaredField("J1");
            bindingField.setAccessible(true);
            Object binding=bindingField.get(fragment),root=HealthScoreReader.field(binding,"a");
            if(!(root instanceof ViewGroup))return;
            final ViewGroup view=(ViewGroup)root;
            final android.app.Activity owner=activity(view.getContext());if(owner==null)return;
            background(()->{
                try{
                    HealthScorePolicy.Result result=HealthDetailsReader.withIngredients(HealthDetailsReader.fromResponse(response),HealthDetailsReader.ingredients(response));
                    Set<String> names=HealthDetailsReader.headerNames(response);
                    if(result!=null&&!names.isEmpty())main(()->acceptDetails(owner,names,result));
                }catch(RuntimeException|LinkageError ignored){}
            });
            // Last-resort native view binding path: only on the actual nutrition
            // sheet, after its renderer binds the selected 100 g toggle.
            if(inherits(fragment,"com.blinkit.quickdelivery.ui.screens.nutritionalInfo.NutritionalInfoSheetPageFragment")){
                main(()->watchDetails(view,owner));
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    /** Passive observer of Blinkit's already-decoded nutrition action. No
     * request or UI launch here. The header-matched response path owns scoring. */
    public static void observeNativeSheet(Object context,Object sheet){
        try{
            if(!RuntimePreferences.enabled("health_score"))return;
            if(!(context instanceof Context))return;
            android.app.Activity owner=activity((Context)context);
            if(owner==null)return;
            background(()->{
                try{
                    HealthDetailsReader.Outcome out=HealthDetailsReader.fromTypedSheet(sheet);
                    if(!out.nutritionRoute)return;
                    main(()->sheetStatus=out.status+(out.params==null?" · inline":" · has native params"));
                    if(out.result==null)return;
                    Set<String> names=HealthDetailsReader.headerNames(HealthDetailsReader.get(sheet,"data"));
                    if(names.isEmpty())names=HealthDetailsReader.headerNames(HealthDetailsReader.get(sheet,"response"));
                    final Set<String> matched=names;
                    if(!matched.isEmpty())main(()->acceptDetails(owner,matched,out.result));
                }catch(RuntimeException|LinkageError ignored){}
            });
        }catch(RuntimeException|LinkageError ignored){sheetStatus="Native sheet read failed";}
    }
    private static void acceptDetails(android.app.Activity owner,Set<String> names,HealthScorePolicy.Result result){
        State match=null;
        for(State s:STATES.values()){
            ViewGroup l=s.list.get();
            if(l==null||!l.isAttachedToWindow()||!l.isShown()||activity(l.getContext())!=owner||!s.matchesPrimary(names))continue;
            if(match!=null)return;match=s;
        }
        if(match!=null){match.knownFood=true;match.detailResult=result;match.detailPrice=match.priceText;
            responseStatus="Native details table read";match.schedule();}
    }
    private static final WeakHashMap<ViewGroup,DetailsWatch> WATCHES=new WeakHashMap<>();
    private static void watchDetails(ViewGroup root,android.app.Activity owner){
        DetailsWatch previous=WATCHES.get(root);
        if(previous!=null)return;
        DetailsWatch w=new DetailsWatch(root,owner);WATCHES.put(root,w);
        if(root.getViewTreeObserver().isAlive())root.getViewTreeObserver().addOnGlobalLayoutListener(w);
        root.post(w);root.postDelayed(w,250);root.postDelayed(w,900);
        root.postDelayed(w::close,12000);
    }
    private static final class DetailsWatch implements ViewTreeObserver.OnGlobalLayoutListener,Runnable{
        final WeakReference<ViewGroup> root;final WeakReference<android.app.Activity> owner;
        boolean closed,queued;
        DetailsWatch(ViewGroup root,android.app.Activity owner){this.root=new WeakReference<>(root);this.owner=new WeakReference<>(owner);}
        @Override public void onGlobalLayout(){ViewGroup r=root.get();if(r!=null&&!closed&&!queued){queued=true;r.postDelayed(this,160);}}
        @Override public void run(){
            queued=false;ViewGroup r=root.get();android.app.Activity a=owner.get();
            if(closed||r==null||a==null||!r.isAttachedToWindow()){close();return;}
            VisibleNutrition n=new VisibleNutrition();n.visit(r,0);
            sheetStatus="Native view: 100 g "+n.selected+", rows "+n.pairs.size()+", header "+!n.names.isEmpty();
            if(!n.selected||n.invalid||n.names.isEmpty())return;
            HealthScorePolicy.Result value=HealthDetailsReader.visiblePairs(n.pairs);
            if(value!=null&&value.rated()){acceptDetails(a,n.names,value);close();}
        }
        void close(){
            if(closed)return;closed=true;ViewGroup r=root.get();if(r==null)return;
            if(r.getViewTreeObserver().isAlive())r.getViewTreeObserver().removeOnGlobalLayoutListener(this);
            WATCHES.remove(r);
        }
    }
    private static final class VisibleNutrition{
        final java.util.LinkedHashSet<String> names=new java.util.LinkedHashSet<>();
        final ArrayList<String[]> pairs=new ArrayList<>();
        boolean selected,invalid,stop;int budget=500,toggles;
        void visit(View v,int depth){
            if(v==null||stop||depth>18||--budget<0||!visible(v))return;
            if(exact(v,"com.blinkit.commons.ui.ui.snippets.bTextToggleSnippet.BTextToggleSnippetVH")){
                Object data=HealthScoreReader.field(v,"c");
                if(HealthDetailsReader.selectedHundred(data)){
                    if(++toggles!=1){invalid=true;stop=true;return;}
                    selected=true;
                }
            }
            String s=HealthScorePolicy.clean(text(v));
            if(!selected&&s.length()>=10&&s.length()<=180&&!s.matches(".*(?:all details|nutrition info|key information|view details|similar products).*")&&!s.startsWith("₹")&&names.size()<20)names.add(s);
            if(selected&&(s.equals("key information")||s.equals("info")||s.equals("ingredients")||s.equals("description")||s.equals("similar products"))){stop=true;return;}
            if(selected&&HealthDetailsReader.nutrientLabel(s)){
                View at=v;
                for(int i=0;i<4&&at.getParent() instanceof ViewGroup;i++){
                    at=(View)at.getParent();ArrayList<String> words=new ArrayList<>();collectText(at,words,0);
                    if(words.size()<2)continue;
                    if(words.size()>12)break;
                    for(int n=0;n+1<words.size();n++){
                        if(s.equals(HealthScorePolicy.clean(words.get(n)))&&HealthDetailsReader.nutrientAmount(words.get(n+1))){
                            pairs.add(new String[]{s,words.get(n+1)});return;
                        }
                    }
                }
            }
            if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount();n++)visit(g.getChildAt(n),depth+1);}
        }
    }
    public static void attach(Object fragment){
        if(!exact(fragment,FRAGMENT))return;
        try{
            Object vm=fragment.getClass().getMethod("w5").invoke(fragment);
            if(!exact(vm,VM))return;
            Field f=Class.forName("com.blinkit.commons.ui.base.ui.fragment.ViewBindingFragment").getDeclaredField("J1");f.setAccessible(true);
            Object binding=f.get(fragment);if(!exact(binding,BINDING))return;
            Object root=HealthScoreReader.field(binding,"a"),list=HealthScoreReader.field(binding,"d");
            if(!(root instanceof ViewGroup)||!(list instanceof ViewGroup)){layoutStatus="Product recycler unavailable";return;}
            main(()->{State s=state(vm);s.bind((ViewGroup)root,(ViewGroup)list);});
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){layoutStatus="PDP binding unavailable";}
    }
    public static void detach(Object fragment){
        if(!exact(fragment,FRAGMENT))return;
        try{
            Object vm=fragment.getClass().getMethod("w5").invoke(fragment);
            main(()->{State s=STATES.get(vm);if(s!=null)s.unbind();});
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    private static boolean inherits(Object o,String name){
        if(o==null)return false;
        for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass())if(name.equals(c.getName()))return true;
        return false;
    }
    private static Object inheritedField(Object o,String owner,String field)throws ReflectiveOperationException{
        if(!inherits(o,owner))return null;
        Field f=Class.forName(owner).getDeclaredField(field);f.setAccessible(true);return f.get(o);
    }
    private static String text(View v){
        try{
            Object x=null;
            if(v instanceof TextView)x=((TextView)v).getText();
            else if(inherits(v,"com.blinkit.blink.elements.ui.atoms.text.BlinkitTextView")||
                inherits(v,"com.zomato.ui.atomiclib.atom.staticviews.StaticTextView")){
                x=v.getClass().getMethod("getText").invoke(v);
            }
            if(x instanceof CharSequence&&((CharSequence)x).length()<=500)return x.toString().trim();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        return "";
    }
    private static boolean isPrice(String s){
        return s!=null&&PRICE_TEXT.matcher(s.replace('\u00a0',' ').replace('\u202f',' ')).matches();
    }
    private static boolean boundary(String s){
        String t=s.toLowerCase(Locale.ROOT);
        return t.equals("similar products")||t.equals("explore all products")||t.equals("you may also like")||
            t.equals("frequently bought together")||t.equals("recommended products")||t.equals("customers also bought");
    }
    private static int position(View v){
        try{return ((Number)Class.forName(RV).getMethod("R",View.class).invoke(null,v)).intValue();}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return -1;}
    }
    private static boolean vertical(ViewGroup v,ViewGroup root){
        if(v==root)return true;
        if(!inherits(v,RV))return false;
        try{
            Object m=v.getClass().getMethod("getLayoutManager").invoke(v);
            if(!inherits(m,LM))return false;
            Object direction=inheritedField(m,LM,"Z");
            if(!(direction instanceof Number)||((Number)direction).intValue()!=1)return false;
            if(inherits(m,GLM)){
                Object spans=inheritedField(m,GLM,"g1");
                if(!(spans instanceof Number)||((Number)spans).intValue()!=1)return false;
            }
            return true;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return false;}
    }
    private static boolean visible(View v){
        return v!=null&&v.getVisibility()==View.VISIBLE&&v.getAlpha()>.01f;
    }
    private static final class Target{
        final ViewGroup rv;final View row;final int pos,top;
        Target(ViewGroup rv,View row,int pos,int top){this.rv=rv;this.row=row;this.pos=pos;this.top=top;}
        boolean valid(){return row.getParent()==rv&&position(row)==pos&&pos>=0&&row.getWidth()>0;}
    }
    private static Object findBoundDetails(View v){
        View current=v;
        for(int i=0;i<5&&current!=null;i++){
            for(Class<?> c=current.getClass();c!=null&&c.getName().startsWith("com.");c=c.getSuperclass()){
                for(Field f:c.getDeclaredFields()){
                    if(java.lang.reflect.Modifier.isStatic(f.getModifiers()))continue;
                    String name=f.getType().getName();
                    if(!(name.startsWith("com.blinkit.")||name.startsWith("com.zomato.ui."))||!name.matches(".*(?:Data|Model|UniversalRvData)$"))continue;
                    try{
                        f.setAccessible(true);Object m=f.get(current);
                        if(m!=null&&(HealthDetailsReader.get(m,"clickAction")!=null||HealthDetailsReader.get(m,"actionItemData")!=null||HealthDetailsReader.get(m,"secondaryClickActions")!=null||HealthDetailsReader.get(m,"action")!=null||HealthDetailsReader.get(m,"actions")!=null))return m;
                    }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
                }
            }
            current=current.getParent() instanceof View?(View)current.getParent():null;
        }
        return null;
    }
    private static final class Scan{
        final ViewGroup root;final boolean modelFood;
        final int knownTop;int budget=650;boolean food,nonFood,stop,dietaryHint,edibleTitle,flavourHint,shelfHint,calorieHint,proteinHint,dietHint;Target price;
        String matchedPrice="";Object detailModel;
        Scan(ViewGroup root,boolean modelFood,int knownTop){this.root=root;this.modelFood=modelFood;this.knownTop=knownTop;}
        void visit(View v,Target candidate,int depth,int top){
            if(stop||price!=null||depth>16||--budget<0||!visible(v))return;
            if(exact(v,BOX_VIEW)){
                Object model=HealthScoreReader.field(v,"d");
                int category=HealthScoreReader.foodAttribute(model);
                ArrayList<String> visibleWords=new ArrayList<>();collectText(v,visibleWords,0);
                for(String word:visibleWords)if("view details".equals(HealthScorePolicy.clean(word).replaceAll("\\s+"," ")))detailModel=model;
                if(category>0)food=true;else if(category<0)nonFood=true;
                // Converted attribute data may use bottomTitle rather than subtitle.
                // Exact paired visible text is a secondary proof, never product-name inference.
                if(category==0&&v instanceof ViewGroup){
                    ArrayList<String> words=new ArrayList<>();collectText(v,words,0);
                    for(int n=0;n+1<words.size();n++){
                        String key=HealthScorePolicy.clean(words.get(n));
                        if(key.equals("type")||key.equals("category")||key.equals("product type")){
                            if(HealthScoreReader.foodType(words.get(n+1)))food=true;else nonFood=true;
                        }
                    }
                }
            }
            String s=text(v);
            if(boundary(s)){stop=true;return;}
            String key=HealthScorePolicy.clean(s).replaceAll("\\s+"," ");
            if(detailModel==null&&(key.equals("view details")||key.equals("view\ndetails")))detailModel=findBoundDetails(v);
            if(key.equals("gluten free")||key.equals("no palm oil")||key.equals("no maida"))dietaryHint=true;
            if(key.equals("calorie content"))calorieHint=true;
            if(key.equals("protein content"))proteinHint=true;
            if(key.equals("diet preference")||key.equals("sugar profile"))dietHint=true;
            if(key.equals("calorie content")||key.equals("protein content")||key.equals("no added sugar"))dietaryHint=true;
            if(key.equals("flavour")||key.equals("flavor"))flavourHint=true;
            if(key.equals("shelf life"))shelfHint=true;
            if(HealthScoreReader.foodTitle(s))edibleTitle=true;
            if(edibleTitle&&(dietaryHint||flavourHint&&shelfHint||dietHint)||calorieHint&&proteinHint||dietHint&&shelfHint)food=true;
            if(key.equals("type")||key.equals("category")||key.equals("product type")){
                // A small native attribute card may be implemented with a
                // different view class. Still require a paired visible label
                // and value in the same small ancestor, not a product name.
                View at=v;
                for(int n=0;n<3&&at.getParent() instanceof ViewGroup;n++){
                    at=(View)at.getParent();
                    ArrayList<String> words=new ArrayList<>();collectText(at,words,0);
                    if(words.size()<2)continue;
                    if(words.size()>4)break;
                    for(int a=0;a+1<words.size();a++)if(key.equals(HealthScorePolicy.clean(words.get(a)))){
                        if(HealthScoreReader.foodType(words.get(a+1)))food=true;else nonFood=true;
                        break;
                    }
                    break;
                }
            }
            if(candidate!=null&&isPrice(s)&&!nonFood&&top>=0&&top<=(food||modelFood?12:6)&&
                (knownTop<0||top==knownTop)&&candidate.valid()){
                price=candidate;matchedPrice=s;return;
            }
            if(!(v instanceof ViewGroup))return;
            ViewGroup g=(ViewGroup)v;
            boolean vr=vertical(g,root);
            for(int n=0;n<g.getChildCount();n++){
                View child=g.getChildAt(n);
                Target next=candidate;int rootPos=top;
                if(g==root){
                    rootPos=position(child);
                    if(rootPos<0||rootPos>12||knownTop>=0&&rootPos>knownTop)continue;
                }
                if(vr){
                    int pos=position(child);
                    if(pos>=0&&child.getWidth()>=g.getWidth()*.65f)next=new Target(g,child,pos,rootPos);
                }
                visit(child,next,depth+1,rootPos);
                if(stop||price!=null)return;
            }
        }
    }
    private static void collectText(View v,List<String> words,int depth){
        if(v==null||depth>5||words.size()>=12||!visible(v))return;
        String s=text(v);if(!s.isEmpty())words.add(s);
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount()&&n<12;n++)collectText(g.getChildAt(n),words,depth+1);}
    }
    private static boolean containsPrice(View v,String expected,int depth,int[] budget){
        if(v==null||depth>12||--budget[0]<0||!visible(v))return false;
        if(expected.equals(text(v)))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int n=0;n<g.getChildCount();n++)if(containsPrice(g.getChildAt(n),expected,depth+1,budget))return true;}
        return false;
    }
    private static void dirty(ViewGroup rv){
        if(rv==null)return;
        try{Class.forName(RV).getMethod("b0").invoke(rv);rv.requestLayout();rv.invalidate();}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    /** Hook runs only when the stock decoration cache is being recomputed.
     * Do not add offsets again on cached-return paths. */
    public static void reserve(ViewGroup rv,View row,Rect nativeInsets){
        State s=DECORATIONS.get(rv);
        if(s==null||s.targetRow.get()!=row||s.targetRv.get()!=rv||nativeInsets==null||
            s.cardHeight<=0||!RuntimePreferences.enabled("health_score"))return;
        if(position(row)!=s.targetPosition||!s.priceStillBound())return;
        s.baseBottom=nativeInsets.bottom;
        nativeInsets.bottom+=s.cardHeight;
    }
    /** Draw only inside the reserved native item-decoration space. */
    public static void drawRating(ViewGroup rv,Canvas canvas){
        State s=DECORATIONS.get(rv);
        if(s==null||s.targetRv.get()!=rv||s.card==null||!RuntimePreferences.enabled("health_score"))return;
        View row=s.targetRow.get();
        if(row==null||row.getParent()!=rv||position(row)!=s.targetPosition||
            !s.priceStillBound())return;
        try{
            Object lp=row.getLayoutParams(),rect=inheritedField(lp,LP,"b");
            if(!(rect instanceof Rect)||((Rect)rect).bottom<s.baseBottom+s.cardHeight)return;
            float left=row.getX(),top=row.getY()+row.getHeight()+s.baseBottom;
            int save=canvas.save();
            try{
                canvas.clipRect(left,top,left+s.card.getWidth(),top+s.cardHeight);
                canvas.translate(left,top);s.card.draw(canvas);
            }finally{canvas.restoreToCount(save);}
            layoutStatus=s.displayResult.rated()?"Rating visible below price":"Food confirmed; no score data";
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    /** Retained hook for legacy native container recycling; the row/position
     * identity and text guards prevent any stale decoration on a reused row. */
    public static void beforeContainerBind(Object view){
        if(!(view instanceof View))return;
        if(Looper.myLooper()!=Looper.getMainLooper()||DECORATIONS.isEmpty())return;
        for(State s:DECORATIONS.values())if(s.targetRow.get()==view){s.priceValidatedAt=0;s.schedule();break;}
    }
    private static final class State implements ViewTreeObserver.OnGlobalLayoutListener,ViewTreeObserver.OnScrollChangedListener{
        WeakReference<ViewGroup> root=new WeakReference<>(null),list=new WeakReference<>(null),targetRv=new WeakReference<>(null);
        WeakReference<View> targetRow=new WeakReference<>(null);
        HealthScoreReader.PageInfo info;
        HealthScorePolicy.Result displayResult,detailResult;
        String detailPrice="";
        View card;Ring ring;ValueAnimator ringAnimator;int cardHeight,baseBottom,targetPosition=-1,knownTop=-1;
        String priceText="",shown="";
        boolean queued,registered,knownFood;Object fetchedParams,boundParams;long generation;
        WeakReference<Object> examinedDetails=new WeakReference<>(null),lastResponse=new WeakReference<>(null);
        boolean parsing;Object pendingResponse;boolean pendingRendered;long priceValidatedAt,lastScanAt;boolean cachedPriceValid;
        void submit(Object response,boolean rendered){
            if(response==null||!RuntimePreferences.enabled("health_score"))return;
            Object key=rendered?response:HealthScoreReader.field(response,"response");
            if(key==null)key=response;
            if(lastResponse.get()==key)return;
            lastResponse=new WeakReference<>(key);
            pendingResponse=response;pendingRendered=rendered;
            if(!parsing)startParse();
        }
        void startParse(){
            if(pendingResponse==null)return;
            final Object value=pendingResponse;final boolean rendered=pendingRendered;final long token=generation;
            pendingResponse=null;parsing=true;
            if(!background(()->{
                HealthScoreReader.PageInfo data=null;
                try{data=rendered?HealthScoreReader.inspectResponse(value):HealthScoreReader.inspect(value);}
                catch(RuntimeException|LinkageError ignored){}
                final HealthScoreReader.PageInfo parsed=data;
                MAIN.post(()->{
                    if(token!=generation)return;
                    parsing=false;
                    if(parsed!=null){
                        if(info==null||!info.result.rated()||parsed.result.rated()){
                            if(info!=null&&info.detailsParams!=null&&parsed.detailsParams==null)boundParams=info.detailsParams;
                            info=parsed;
                        }
                        responseStatus=info.result.rated()?"Complete 100 g label":info.detailsStatus;
                    }
                    schedule();startParse();
                });
            })){
                parsing=false;lastResponse.clear();responseStatus="Nutrition worker busy";
                // Retry the latest pending response only while the same page is active.
                pendingResponse=value;pendingRendered=rendered;
                MAIN.postDelayed(()->{if(token==generation&&!parsing&&list.get()!=null)startParse();},500);
            }
        }
        boolean priceStillBound(){
            long now=SystemClock.uptimeMillis();
            if(priceValidatedAt!=0&&now-priceValidatedAt<250)return cachedPriceValid;
            View row=targetRow.get();
            cachedPriceValid=row!=null&&containsPrice(row,priceText,0,new int[]{160});
            priceValidatedAt=now;return cachedPriceValid;
        }
        final Runnable update=()->{queued=false;try{render();}catch(RuntimeException|LinkageError ignored){remove();layoutStatus="Price layout unsupported";}};
        void bind(ViewGroup r,ViewGroup l){
            if(root.get()!=r||list.get()!=l){
                // Initial bind may follow an already-delivered product response.
                // Do not invalidate that response or its in-flight parse.
                if(root.get()!=null||list.get()!=null)unbind();
                root=new WeakReference<>(r);list=new WeakReference<>(l);
            }
            if(!registered&&l.getViewTreeObserver().isAlive()){
                l.getViewTreeObserver().addOnGlobalLayoutListener(this);
                l.getViewTreeObserver().addOnScrollChangedListener(this);registered=true;
            }
            layoutStatus="PDP attached; locating price";
            if(!parsing)startParse();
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
            registered=false;queued=false;resetProduct();root.clear();list.clear();
        }
        @Override public void onGlobalLayout(){schedule();}
        @Override public void onScrollChanged(){schedule();}
        void schedule(){
            ViewGroup l=list.get();
            if(l==null||queued)return;
            queued=true;if(!l.postDelayed(update,Math.max(100,240-(SystemClock.uptimeMillis()-lastScanAt))))queued=false;
        }
        void resetProduct(){generation++;pendingResponse=null;parsing=false;lastResponse.clear();priceValidatedAt=0;lastScanAt=0;fetchedParams=null;boundParams=null;examinedDetails.clear();knownFood=false;knownTop=-1;detailResult=null;detailPrice="";remove();}
        void remove(){
            ViewGroup rv=targetRv.get();
            if(rv!=null&&DECORATIONS.get(rv)==this)DECORATIONS.remove(rv);
            if(ringAnimator!=null){ringAnimator.cancel();ringAnimator=null;}
            ring=null;targetRv.clear();targetRow.clear();card=null;displayResult=null;cardHeight=0;baseBottom=0;targetPosition=-1;priceText="";shown="";
            dirty(rv);
        }
        boolean matchesPrimary(Set<String> names){
            ViewGroup l=list.get();if(l==null)return false;
            for(int i=0;i<l.getChildCount();i++){
                View child=l.getChildAt(i);int p=position(child);if(p<0||p>(knownTop<0?6:knownTop))continue;
                if(matchesText(child,names,0,new int[]{220}))return true;
            }
            return false;
        }
        boolean matchesText(View v,Set<String> names,int depth,int[] budget){
            if(v==null||depth>12||--budget[0]<0||!visible(v))return false;
            if(names.contains(HealthScorePolicy.clean(text(v))))return true;
            if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(matchesText(g.getChildAt(i),names,depth+1,budget))return true;}
            return false;
        }
        void render(){
            ViewGroup l=list.get(),r=root.get();
            if(l==null||r==null||!l.isAttachedToWindow()||!RuntimePreferences.enabled("health_score")){remove();return;}
            lastScanAt=SystemClock.uptimeMillis();
            // Stable attached card: no full-tree scan on each layout or scroll.
            // New results, rebinds, or width changes still force a fresh scan.
            View old=targetRow.get();ViewGroup oldRv=targetRv.get();
            HealthScorePolicy.Result latest=detailResult!=null&&detailResult.rated()?detailResult:info!=null&&info.result!=null&&info.result.rated()?info.result:detailResult!=null?detailResult:info!=null&&info.result!=null?info.result:HealthScorePolicy.unavailable();
            if(old!=null&&oldRv!=null&&old.getParent()==oldRv&&position(old)==targetPosition&&card!=null&&old.getWidth()==card.getWidth()&&priceStillBound()&&
                shown.equals(latest.signature()+":"+SettingsStyle.dark(oldRv.getContext())+":"+old.getWidth()+":"+priceText)&&
                (fetchedParams!=null||(boundParams==null&&(info==null||info.detailsParams==null)))&&examinedDetails.get()!=null)return;
            boolean modelFood=info!=null&&info.food;
            Scan scan=new Scan(l,modelFood||knownFood,knownTop);
            scan.visit(l,null,0,-1);
            if(scan.nonFood){remove();knownFood=false;layoutStatus="Non-food or unsupported category";return;}
            if(scan.detailModel!=null&&examinedDetails.get()!=scan.detailModel){
                examinedDetails=new WeakReference<>(scan.detailModel);
                final Object model=scan.detailModel;final long token=generation;
                if(!background(()->{
                    HealthDetailsReader.Outcome out;
                    try{out=HealthDetailsReader.fromBoundDetails(model);}catch(RuntimeException|LinkageError ex){return;}
                    MAIN.post(()->{
                        if(token!=generation||examinedDetails.get()!=model)return;
                        if(out.nutritionRoute||out.result!=null&&out.result.rated())knownFood=true;
                        if(out.params!=null)boundParams=out.params;
                        if(out.result!=null&&(detailResult==null||!detailResult.rated()||out.result.rated())){detailResult=out.result;detailPrice="";}
                        responseStatus=out.status;schedule();
                    });
                }))examinedDetails.clear();
            }
            if(scan.food)knownFood=true;
            if(scan.price!=null||scan.food||scan.edibleTitle||scan.dietaryHint||scan.detailModel!=null)headerStatus="Food "+(scan.food||knownFood||modelFood?"yes":"unconfirmed")+", title "+scan.edibleTitle+", food attributes "+(scan.dietaryHint||scan.flavourHint&&scan.shelfHint)+", price "+(scan.price!=null)+", details model "+(scan.detailModel!=null);
            if(scan.price==null){
                // Keep the existing decoration while it is scrolled off-screen.
                // No new rating is mounted in recommendation rows.
                if(targetRow.get()!=null||l.getChildCount()==0||!l.isShown())return;
                layoutStatus=knownFood||modelFood?"Food confirmed; locating price":"Food type not confirmed";return;
            }
            Target t=scan.price;
            if(!knownFood&&!modelFood){layoutStatus="Price found; food not confirmed";return;}
            knownTop=t.top;
            Object params=boundParams!=null?boundParams:info==null?null:info.detailsParams;
            if(params!=null&&(detailResult==null||!detailResult.rated())&&(info==null||!info.result.rated())&&fetchedParams==null){
                fetchedParams=params;long token=generation;String requestedPrice=scan.matchedPrice;
                final Object requested=fetchedParams;
                MAIN.postDelayed(()->{
                    ViewGroup current=list.get();if(generation!=token||current==null||!current.isAttachedToWindow()||!RuntimePreferences.enabled("health_score"))return;
                    NativeNutritionFetch.fetch(requested,(result,status)->{
                    if(generation!=token||!RuntimePreferences.enabled("health_score"))return;
                    responseStatus=status;
                    if(result!=null&&result.rated()){if(detailResult!=null)for(String reason:detailResult.reasons)if(reason.startsWith("Ingredients: "))result=HealthDetailsReader.withIngredients(result,reason);detailResult=result;detailPrice=requestedPrice;}
                    schedule();
                    });
                },650);
            }
            // A visible food attribute may establish eligibility even when the
            // response reader cannot recognize it; it does not invent nutrition.
            if(detailResult!=null&&!detailPrice.isEmpty()&&!detailPrice.equals(scan.matchedPrice)){detailResult=null;detailPrice="";}
            HealthScorePolicy.Result result=detailResult!=null&&detailResult.rated()?detailResult:info!=null&&info.result!=null&&info.result.rated()?info.result:detailResult!=null?detailResult:info!=null&&info.result!=null?info.result:HealthScorePolicy.unavailable();
            String sig=result.signature()+":"+SettingsStyle.dark(t.rv.getContext())+":"+t.row.getWidth()+":"+scan.matchedPrice;
            if(targetRv.get()==t.rv&&targetRow.get()==t.row&&targetPosition==t.pos&&sig.equals(shown))return;
            remove();
            card=create(t.rv.getContext(),result);
            int w=t.row.getWidth();
            card.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
            cardHeight=card.getMeasuredHeight();
            if(cardHeight<=0){card=null;return;}
            card.layout(0,0,w,cardHeight);
            targetRv=new WeakReference<>(t.rv);targetRow=new WeakReference<>(t.row);
            targetPosition=t.pos;priceText=scan.matchedPrice;shown=sig;displayResult=result;priceValidatedAt=0;
            DECORATIONS.put(t.rv,this);
            if(result.rated()&&ValueAnimator.areAnimatorsEnabled()&&card instanceof ViewGroup){
                View row=((ViewGroup)card).getChildAt(1);
                if(row instanceof ViewGroup&&((ViewGroup)row).getChildAt(0) instanceof Ring){
                    ring=(Ring)((ViewGroup)row).getChildAt(0);
                    ring.progress=0f;ringAnimator=ValueAnimator.ofFloat(0f,result.score);
                    ringAnimator.setDuration(420);
                    ringAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
                    ringAnimator.addUpdateListener(a->{if(ring!=null){ring.progress=(Float)a.getAnimatedValue();ViewGroup current=targetRv.get();if(current!=null)current.invalidate();}});
                    ringAnimator.start();
                }
            }
            dirty(t.rv);
            layoutStatus="Food confirmed; reserved price row";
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
            TextView line=SettingsStyle.text(c,"• "+result.reasons[i],12,result.rated()&&result.levels[i]>=0?color(c,result.levels[i]):SettingsStyle.secondary(c),false);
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
            super(c);this.result=result;this.accent=accent;progress=result.rated()?result.score:0f;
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
