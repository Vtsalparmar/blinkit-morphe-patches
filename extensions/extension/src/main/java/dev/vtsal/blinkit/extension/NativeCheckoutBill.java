package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.SystemClock;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Passive quote capture, scoped to the same native request and current cart.
 * A checkout bill is a last confirmed bill, never a guaranteed live quote.
 * No new server requests, stock actions, credentials, or persistent storage. */
public final class NativeCheckoutBill {
    private static final String CART="com.blinkit.quickdelivery.base.cart.f";
    private static final String DB="com.blinkit.quickdelivery.service.database.cart.b0";
    private static final String ITEM="com.blinkit.commons.core.cart.models.CartItemData";
    private static final long TTL=60000L;
    private static final List<Ticket> pending=new ArrayList<>();
    private static long generation;
    private static Quote quote;
    private static final class Ticket {
        final WeakReference<Object> params;
        final String context;
        final long time,version;
        Ticket(Object p,String c,long t,long v){params=new WeakReference<>(p);context=c;time=t;version=v;}
    }
    private static final class Quote {
        final String context;
        final NativeBillSnapshot bill;
        final long time;
        Quote(String c,NativeBillSnapshot b,long t){context=c;bill=b;time=t;}
    }
    private NativeCheckoutBill(){}
    static boolean enabled(){return RuntimePreferences.enabled("cart_value");}
    private static Object call(Object o,String name)throws ReflectiveOperationException{
        return o==null?null:o.getClass().getMethod(name).invoke(o);
    }
    private static Object stat(String cls,String name)throws ReflectiveOperationException{
        return Class.forName(cls).getMethod(name).invoke(null);
    }
    private static Object field(Object o,String key)throws ReflectiveOperationException{
        for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass())try{
            Field f=c.getDeclaredField(key);f.setAccessible(true);return f.get(o);
        }catch(NoSuchFieldException ignored){}
        throw new NoSuchFieldException(key);
    }
    private static void part(MessageDigest d,Object o){
        String s=o==null?"null":o instanceof Enum<?>?((Enum<?>)o).name():o instanceof Number||o instanceof String||o instanceof Boolean?o.toString():null;
        if(s==null||s.length()>32768)throw new IllegalArgumentException();
        byte[] b=s.getBytes(StandardCharsets.UTF_8);
        d.update((byte)(o==null?0:1));
        d.update(new byte[]{(byte)(b.length>>>24),(byte)(b.length>>>16),(byte)(b.length>>>8),(byte)b.length});
        d.update(b);
    }
    private static String hex(MessageDigest d){
        return android.util.Base64.encodeToString(d.digest(),android.util.Base64.NO_WRAP);
    }
    private static String context()throws Exception{
        Object cartId=stat(CART,"l");
        if(!(cartId instanceof String)||((String)cartId).isEmpty())return null;
        Object pref=stat("com.google.android.gms.common.signatureverification.b","I");
        Object account=pref.getClass().getMethod("d",String.class,String.class).invoke(pref,"cell","");
        if(!(account instanceof String)||((String)account).isEmpty())return null;
        String helper="com.blinkit.commons.ui.utils.address.a";
        Object loc=stat(helper,"d"),address=stat(helper,"a");
        if(loc==null)return null;
        double lat=((Number)call(loc,"b")).doubleValue(),lon=((Number)call(loc,"d")).doubleValue();
        if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180||(lat==0&&lon==0))return null;
        Object repository=stat("com.blinkit.quickdelivery.init.a","f1");
        Object source=field(repository,"c");
        Object raw=Class.forName("androidx.lifecycle.f0").getMethod("d").invoke(source);
        if(!(raw instanceof List<?>)||((List<?>)raw).isEmpty()||((List<?>)raw).size()>128)return null;
        List<String> rows=new ArrayList<>();
        long count=0;
        for(Object row:new ArrayList<>((List<?>)raw)){
            if(row==null||!DB.equals(row.getClass().getName()))return null;
            Object line=call(row,"b");
            if(line==null||!ITEM.equals(line.getClass().getName()))return null;
            Object quantity=call(line,"g"),missing=call(line,"s");
            if(!(quantity instanceof Number)||!(missing instanceof Number)||((Number)missing).intValue()!=0)return null;
            int n=((Number)quantity).intValue();
            if(n<0)return null;
            if(n==0)continue;
            count+=n;
            // Exact persisted native DB row fields verified in 18.44.0 DEX.
            MessageDigest item=MessageDigest.getInstance("SHA-256");
            for(char c='a';c<='q';c++)part(item,field(row,String.valueOf(c)));
            rows.add(hex(item));
        }
        if(count<=0)return null;
        Collections.sort(rows);
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        part(digest,cartId);part(digest,account);part(digest,address==null?0:call(address,"a"));
        part(digest,Double.toHexString(lat));part(digest,Double.toHexString(lon));
        for(String row:rows)part(digest,row);
        return hex(digest);
    }
    private static boolean nativePatch(Object params)throws Exception{
        if(params==null||!"com.blinkit.commons.core.models.ApiParams".equals(params.getClass().getName()))return false;
        Object method=call(params,"v"),url=call(params,"getUrl");
        if(!(method instanceof Enum<?>)||!"PATCH".equals(((Enum<?>)method).name())||!(url instanceof String))return false;
        String path=(String)url;
        if(path.startsWith("/"))path=path.substring(1);
        Object id=stat(CART,"l");
        return "v1/layout/cart/{cart_id}".equals(path)||
            id instanceof String&&!((String)id).isEmpty()&&path.equals("v1/layout/cart/"+id);
    }
    public static synchronized void clear(){generation++;quote=null;pending.clear();}
    public static void mutation(Object action){
        if(action==null)return;
        String name=action.getClass().getName();
        String p="com.blinkit.quickdelivery.service.store.cart.actions.";
        if(name.startsWith(p+"CartItemsUpdateAction$")||name.startsWith(p+"CartStateAction$")||
           name.startsWith(p+"CartSessionMapAction$"))clear();
    }
    public static void request(Object params){
        if(!enabled())return;
        try{
            if(!nativePatch(params))return;
            String key=context();long now=SystemClock.elapsedRealtime();
            synchronized(NativeCheckoutBill.class){
                quote=null;generation++;
                // A reused request object cannot be correlated uniquely.
                boolean duplicate=false;
                for(Ticket t:pending)if(t.params.get()==params&&now-t.time<TTL)duplicate=true;
                pending.removeIf(t->t.params.get()==null||now-t.time>=TTL);
                if(key!=null&&!duplicate&&pending.size()<8)pending.add(new Ticket(params,key,now,generation));
            }
            LiveCartValue.changed();
        }catch(Exception|LinkageError ignored){clear();LiveCartValue.changed();}
    }
    public static void page(Object page,Object params){
        if(!enabled())return;
        try{
            if(!nativePatch(params))return;
            Ticket t=null;
            synchronized(NativeCheckoutBill.class){
                for(Ticket x:pending)if(x.params.get()==params){if(t!=null)return;t=x;}
                if(t==null)return;
                pending.remove(t);
                if(t.version!=generation)return;
            }
            long now=SystemClock.elapsedRealtime();
            if(now<t.time||now-t.time>=TTL||!t.context.equals(context()))return;
            NativeBillSnapshot b=NativeBillSnapshot.extract(page);
            if(b==null)return;
            synchronized(NativeCheckoutBill.class){
                if(t.version!=generation)return;
                quote=new Quote(t.context,b,now);
            }
            LiveCartValue.billChanged();
        }catch(Exception|LinkageError ignored){clear();}
    }
    static synchronized boolean validCached(NativeBillSnapshot b){
        if(b==null||quote==null||quote.bill!=b||!enabled())return false;
        long age=SystemClock.elapsedRealtime()-quote.time;
        return age>=0&&age<TTL;
    }
    static NativeBillSnapshot current(){
        Quote q;
        synchronized(NativeCheckoutBill.class){q=quote;}
        if(q==null)return null;
        try{
            long age=SystemClock.elapsedRealtime()-q.time;
            if(enabled()&&age>=0&&age<TTL&&q.context.equals(context())){
                synchronized(NativeCheckoutBill.class){return quote==q?q.bill:null;}
            }
        }catch(Exception|LinkageError ignored){}
        synchronized(NativeCheckoutBill.class){if(quote==q)quote=null;}
        return null;
    }
    static void show(Activity a){
        if(a==null||a.isFinishing()||a.isDestroyed())return;
        NativeBillSnapshot b=current();
        StringBuilder text=new StringBuilder();
        if(b==null)text.append("No matching recent checkout bill. Open Checkout to see current charges.");
        else{
            for(NativeBillSnapshot.Row row:b.rows)text.append(row.label).append(": ").append(row.value).append('\n');
            text.append("\nLast confirmed total: ₹").append(b.total.toPlainString());
            text.append("\n\nThis is the last checkout bill, not a new quote. Fees and discounts may change.");
        }
        new AlertDialog.Builder(a).setTitle("Cart bill details").setMessage(text.toString()).setPositiveButton("Close",null).show();
    }
}
