package dev.vtsal.blinkit.extension;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;

/** Read-only cart subtotal and exact native cart-label hooks. No new requests or checkout writes. */
public final class LiveCartValue {
    private static final String CART = "com.blinkit.quickdelivery.base.cart.f";
    private static final String ITEM = "com.blinkit.commons.core.cart.models.CartItemData";
    private static final String DB = "com.blinkit.quickdelivery.service.database.cart.b0";
    private static final String COMPOSE_TEXT = "com.blinkit.blink.elements.compose.elements.text.models.e";
    private static final WeakHashMap<View,Boolean> LABELS=new WeakHashMap<>();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final Runnable REFRESH=LiveCartValue::refresh;
    private static final View.OnAttachStateChangeListener ATTACH=new View.OnAttachStateChangeListener() {
        @Override public void onViewAttachedToWindow(View v) { changed(); }
        @Override public void onViewDetachedFromWindow(View v) {}
    };
    private static volatile String diagnostic="Waiting for cart";
    private static Object liveData, observer, composeState;
    private static Method getState, setState;
    private static Snapshot latest=Snapshot.EMPTY;
    private static Reader reader;
    private LiveCartValue(){}
    private static boolean enabled(){return RuntimePreferences.enabled("cart_value");}
    private static void report(String next){
        if(!next.equals(diagnostic)){diagnostic=next;android.util.Log.i("BlinkitCartValue",next);}
    }
    public static String status(){return enabled()?diagnostic:"Disabled";}
    private static final class Snapshot {
        static final Snapshot EMPTY=new Snapshot(null,0,0);
        final BigDecimal amount;
        final long quantity, distinct;
        Snapshot(BigDecimal amount,long quantity,long distinct){this.amount=amount;this.quantity=quantity;this.distinct=distinct;}
        BigDecimal forCount(int count){return count>0&&(count==quantity||count==distinct)?amount:null;}
        @Override public boolean equals(Object o){
            if(!(o instanceof Snapshot))return false;
            Snapshot x=(Snapshot)o;
            return quantity==x.quantity&&distinct==x.distinct&&java.util.Objects.equals(amount,x.amount);
        }
        @Override public int hashCode(){return java.util.Objects.hash(amount,quantity,distinct);}
    }
    private static boolean validPrice(Object value){
        if(!(value instanceof Number))return false;
        double d=((Number)value).doubleValue();
        return !Double.isNaN(d)&&!Double.isInfinite(d)&&d>=0;
    }
    private static final class Reader {
        final Class<?> item,db;
        final Method active,items,ui,amount,paid,quantity,unavailable,fullPriceCount,price,mrp,rawQuantity,convert;
        Reader() throws ReflectiveOperationException {
            active=Class.forName(CART).getMethod("q");
            items=active.getReturnType().getMethod("b");
            item=Class.forName(ITEM);db=Class.forName(DB);
            ui=item.getMethod("d");amount=item.getMethod("r");paid=item.getMethod("f");
            quantity=item.getMethod("g");unavailable=item.getMethod("s");convert=db.getMethod("b");
            Class<?> t=ui.getReturnType();
            fullPriceCount=t.getMethod("F");price=t.getMethod("U");mrp=t.getMethod("T");rawQuantity=t.getMethod("Y");
        }
        Snapshot sum(Object rows,boolean local) throws ReflectiveOperationException {
            if(!(rows instanceof List))return Snapshot.EMPTY;
            BigDecimal total=BigDecimal.ZERO;long count=0,distinct=0;
            for(Object raw:new ArrayList<>((List<?>)rows)){
                Object line=local&&db.isInstance(raw)?convert.invoke(raw):raw;
                if(!item.isInstance(line))return Snapshot.EMPTY;
                Object row=ui.invoke(line);
                if(row==null||rawQuantity.invoke(row)==null)return Snapshot.EMPTY;
                int n=(Integer)quantity.invoke(line),regular=(Integer)paid.invoke(line),
                    full=(Integer)fullPriceCount.invoke(row),missing=(Integer)unavailable.invoke(line);
                if(n<0||regular<0||full<0||missing!=0||(long)regular+full>n)return Snapshot.EMPTY;
                if(n==0)continue;
                if((regular>0&&!validPrice(price.invoke(row)))||(full>0&&!validPrice(mrp.invoke(row))))return Snapshot.EMPTY;
                Object value=amount.invoke(line);
                if(!(value instanceof Number))return Snapshot.EMPTY;
                total=CartValuePolicy.line(total,((Number)value).doubleValue());
                if(total==null)return Snapshot.EMPTY;
                count+=n;distinct++;
            }
            return count>0?new Snapshot(total,count,distinct):Snapshot.EMPTY;
        }
        Snapshot active() throws ReflectiveOperationException {
            Object c=active.invoke(null);
            return c==null?Snapshot.EMPTY:sum(items.invoke(c),false);
        }
        Snapshot local() throws ReflectiveOperationException {
            Object data=liveData;
            if(data==null)return Snapshot.EMPTY;
            return sum(Class.forName("androidx.lifecycle.f0").getMethod("d").invoke(data),true);
        }
    }
    // The app's own cart repository publishes its cached rows as LiveData. Observe
    // that existing publisher (no database query of our own). Detach when disabled.
    private static void watch(){
        if(observer!=null||!enabled())return;
        try{
            Object repository=Class.forName("com.blinkit.quickdelivery.init.a").getMethod("f1").invoke(null);
            if(repository==null)return;
            Field field=repository.getClass().getDeclaredField("c");field.setAccessible(true);
            Object source=field.get(repository);
            Class<?> obs=Class.forName("androidx.lifecycle.k0");
            Object callback=Proxy.newProxyInstance(obs.getClassLoader(),new Class<?>[]{obs},(proxy,method,args)->{
                switch(method.getName()){
                    case "b": changed();return null;
                    case "hashCode": return System.identityHashCode(proxy);
                    case "equals": return args!=null&&args.length==1&&proxy==args[0];
                    case "toString": return "LiveCartValueObserver";
                    default:return null;
                }
            });
            liveData=source;
            Class.forName("androidx.lifecycle.f0").getMethod("f",obs).invoke(source,callback);
            observer=callback;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){liveData=null;observer=null;}
    }
    private static void unwatch(){
        if(observer!=null&&liveData!=null)try{
            Class.forName("androidx.lifecycle.f0").getMethod("j",Class.forName("androidx.lifecycle.k0")).invoke(liveData,observer);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        observer=null;liveData=null;
    }
    private static Snapshot read(){
        if(!enabled())return Snapshot.EMPTY;
        watch();
        try{
            if(reader==null)reader=new Reader();
            Snapshot active;
            try{active=reader.active();}catch(ReflectiveOperationException|RuntimeException e){active=Snapshot.EMPTY;}
            Snapshot local;
            try{local=reader.local();}catch(ReflectiveOperationException|RuntimeException e){local=Snapshot.EMPTY;}
            // The checkout store can be absent or lag behind browsing. Native
            // local rows are the same source used for stock cart_value tracking.
            // Prefer the richer active model when quantity agrees; otherwise use
            // the current local native rows and verify against the displayed count.
            if(active.amount!=null&&(local.amount==null||active.quantity==local.quantity&&active.distinct==local.distinct)){
                report("Native cart ready");return active;
            }
            if(local.amount!=null){report("Live cart repository ready");return local;}
            report("Waiting for cart data");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){report("Cart model unavailable");}
        return Snapshot.EMPTY;
    }
    private static Object state(){
        if(composeState==null)try{
            Class<?> g=Class.forName("androidx.compose.runtime.g");
            composeState=g.getMethod("v",Object.class).invoke(null,latest);
            getState=Class.forName("androidx.compose.runtime.q2").getMethod("getValue");
            setState=Class.forName("androidx.compose.runtime.c1").getMethod("setValue",Object.class);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){
            composeState=null;getState=null;setState=null;
        }
        return composeState;
    }
    private static Snapshot observed(){
        try{
            Object st=state();
            if(st!=null){Object v=getState.invoke(st);if(v instanceof Snapshot)return (Snapshot)v;}
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        return latest;
    }
    public static void bind(View view){
        if(view==null)return;
        try{
            if(Looper.myLooper()!=Looper.getMainLooper()){view.post(()->bind(view));return;}
            Object value=view.getClass().getMethod("getText").invoke(view);
            if(!(value instanceof CharSequence)||CartValuePolicy.count(value.toString())<0)return;
            if(!LABELS.containsKey(view)){LABELS.put(view,Boolean.TRUE);view.addOnAttachStateChangeListener(ATTACH);}
            update(view,enabled()?read():Snapshot.EMPTY);changed();
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    private static void update(View view,Snapshot snapshot){
        try{
            Object value=view.getClass().getMethod("getText").invoke(view);
            if(!(value instanceof CharSequence))return;
            String old=value.toString();
            String next=CartValuePolicy.label(old,snapshot.forCount(CartValuePolicy.count(old)));
            if(!old.equals(next))view.getClass().getMethod("setText",CharSequence.class).invoke(view,next);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    private static void refresh(){
        if(!enabled())unwatch();
        Snapshot snapshot=read();
        latest=snapshot;
        try{
            if(composeState!=null)setState.invoke(composeState,snapshot);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        for(View label:new ArrayList<>(LABELS.keySet()))
            if(label!=null&&label.isAttachedToWindow())update(label,snapshot);
    }
    public static void changed(){
        try{
            MAIN.removeCallbacks(REFRESH);
            MAIN.postDelayed(REFRESH,40);
            MAIN.postDelayed(REFRESH,180);
            MAIN.postDelayed(REFRESH,650);
        }catch(RuntimeException|LinkageError ignored){}
    }
    public static Object composeSubtitle(Object stock){
        if(stock==null||!COMPOSE_TEXT.equals(stock.getClass().getName()))return stock;
        try{
            Class<?> type=stock.getClass();
            Field field=type.getDeclaredField("a");field.setAccessible(true);
            Object value=field.get(stock);
            if(!(value instanceof String))return stock;
            String old=(String)value;
            int count=CartValuePolicy.count(old);
            if(count<0)return stock;
            Snapshot snapshot=observed(); // read in this exact Compose scope
            if(enabled()&&observer==null)changed();
            String next=CartValuePolicy.label(old,enabled()?snapshot.forCount(count):null);
            if(old.equals(next))return stock;
            for(Method m:type.getDeclaredMethods()){
                Class<?>[] p=m.getParameterTypes();
                if("a".equals(m.getName())&&java.lang.reflect.Modifier.isStatic(m.getModifiers())&&
                    p.length==12&&p[0]==type&&p[1]==String.class&&p[11]==int.class&&m.getReturnType()==type)
                    return m.invoke(null,stock,next,null,null,0,null,null,null,null,null,null,0x3fffe);
            }
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        return stock;
    }
}
