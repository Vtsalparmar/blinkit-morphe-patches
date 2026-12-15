package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.SystemClock;
import android.view.View;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Use only the native parsed checkout response already returned to Blinkit.
 * No request replay, cart mutation, synthetic charges or persisted customer data. */
public final class NativeCartQuote {
    private static final String ITEM="com.blinkit.commons.core.cart.models.CartItemData";
    private static final String DB="com.blinkit.quickdelivery.service.database.cart.b0";
    private static final String ACTIONS="com.blinkit.quickdelivery.service.store.cart.actions.";
    private static final Object LOCK=new Object();
    private static long revision;
    private static Pending pending;
    private static volatile Quote latest;
    private NativeCartQuote(){}
    private static final class Key {
        final String digest;final BigDecimal subtotal;
        Key(String d,BigDecimal s){digest=d;subtotal=s;}
        boolean matches(Key k){return k!=null&&digest.equals(k.digest)&&subtotal.compareTo(k.subtotal)==0;}
    }
    private static final class Pending {
        final WeakReference<Object> request;final Key key;final long revision,started;
        Pending(Object request,Key key,long revision,long started){
            this.request=new WeakReference<>(request);this.key=key;this.revision=revision;this.started=started;
        }
    }
    private static final class Quote {
        final Key key;final CartBillPolicy.Bill bill;final long revision;
        Quote(Key k,CartBillPolicy.Bill b,long r){key=k;bill=b;revision=r;}
    }
    private static boolean type(Object o,String name){return o!=null&&name.equals(o.getClass().getName());}
    private static Object call(Object o,String name)throws ReflectiveOperationException{
        return o==null?null:o.getClass().getMethod(name).invoke(o);
    }
    private static Object field(Object o,String name)throws ReflectiveOperationException{
        if(o==null)return null;
        for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass())try{
            Field f=c.getDeclaredField(name);f.setAccessible(true);return f.get(o);
        }catch(NoSuchFieldException ignored){}
        throw new NoSuchFieldException(name);
    }
    private static String hash(String value)throws Exception{
        byte[] digest=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        return android.util.Base64.encodeToString(digest,android.util.Base64.NO_WRAP);
    }
    // Length prefixes make concatenation unambiguous. Never retain account or
    // address identifiers in the displayed quote or persist them to disk.
    private static void part(StringBuilder b,String v){
        if(v==null){b.append("-1:");return;}
        b.append(v.length()).append(':').append(v);
    }
    private static String scalar(Object o){
        if(o==null)return null;
        if(o instanceof Enum<?>)return ((Enum<?>)o).name();
        if(o instanceof Number)try{return new BigDecimal(o.toString()).stripTrailingZeros().toPlainString();}catch(NumberFormatException e){throw new IllegalArgumentException();}
        if(o instanceof String||o instanceof Boolean)return o.toString();
        throw new IllegalArgumentException("Unsupported cart field");
    }
    private static String canonical(Object o,int depth){
        if(depth>4)throw new IllegalArgumentException();
        if(o instanceof Map){
            Map<?,?> m=(Map<?,?>)o;
            if(m.size()>64)throw new IllegalArgumentException();
            TreeMap<String,String> sorted=new TreeMap<>();
            for(Map.Entry<?,?> e:m.entrySet()){
                if(!(e.getKey() instanceof String))throw new IllegalArgumentException();
                sorted.put((String)e.getKey(),canonical(e.getValue(),depth+1));
            }
            StringBuilder b=new StringBuilder("M");
            for(Map.Entry<String,String> e:sorted.entrySet()){part(b,e.getKey());part(b,e.getValue());}
            return b.toString();
        }
        if(o instanceof List){
            List<?> list=(List<?>)o;
            if(list.size()>64)throw new IllegalArgumentException();
            StringBuilder b=new StringBuilder("L");
            for(Object v:list)part(b,canonical(v,depth+1));
            return b.toString();
        }
        String s=scalar(o);
        if(s!=null&&s.length()>2048)throw new IllegalArgumentException();
        return s==null?"N":"S"+s;
    }
    private static boolean empty(Object o){
        return o==null||(o instanceof String&&((String)o).trim().isEmpty())||(o instanceof List&&((List<?>)o).isEmpty())||
            (o instanceof Map&&((Map<?,?>)o).isEmpty());
    }
    private static String basket(Object source)throws Exception{
        if(!(source instanceof List)||((List<?>)source).size()>128)return null;
        Class<?> db=Class.forName(DB);
        Method toItem=db.getMethod("b");
        List<String> keys=new ArrayList<>();
        for(Object raw:new ArrayList<>((List<?>)source)){
            Object line=db.isInstance(raw)?toItem.invoke(raw):raw;
            if(!type(line,ITEM))return null;
            Object ui=call(line,"d");
            if(ui==null)return null;
            Object qty=field(ui,"quantity");
            if(!(qty instanceof Number))return null;
            int count=((Number)qty).intValue();
            int unavailable=((Number)field(ui,"unavailableQuantity")).intValue();
            if(count<0||unavailable<0)return null;
            if(count==0)continue;
            // Do not assume how bundled/customised or unavailable items are
            // priced. If the exact same basket cannot be proven, show subtotal.
            if(unavailable!=0)return null;
            Object attrs=field(ui,"attributes");
            if(attrs!=null&&(!empty(field(attrs,"customisations"))||
                !empty(field(attrs,"offerIdToBundleDataMap"))||!empty(field(attrs,"receiverDetails"))))return null;
            StringBuilder b=new StringBuilder();
            for(String name:new String[]{"productId","merchantId","groupId","cartType","quantity","price","mrp",
                "freeItemCount","itemCountAtMrp","appliedTag","isCampaignItem","merchantType"})
                part(b,scalar(field(ui,name)));
            part(b,canonical(field(ui,"meta"),0));
            BigDecimal linePrice=CartBillPolicy.money(call(line,"r"));
            if(linePrice==null)return null;
            part(b,linePrice.toPlainString());
            keys.add(hash(b.toString()));
        }
        if(keys.isEmpty())return null;
        Collections.sort(keys);
        StringBuilder joined=new StringBuilder();for(String key:keys)part(joined,key);
        return hash(joined.toString());
    }

    private static Key currentKey() throws Exception {
        Class<?> cart=Class.forName("com.blinkit.quickdelivery.base.cart.f");
        Object cartId=cart.getMethod("l").invoke(null);
        if(!(cartId instanceof String)||((String)cartId).isEmpty())return null;
        Object repo=Class.forName("com.blinkit.quickdelivery.init.a").getMethod("f1").invoke(null);
        if(repo==null)return null;
        Object source=field(repo,"c");
        if(source==null)return null;
        Object data=Class.forName("androidx.lifecycle.f0").getMethod("d").invoke(source);
        if(!(data instanceof List<?>))return null;
        List<?> rows=new ArrayList<>((List<?>)data);
        String basket=basket(rows);
        if(basket==null)return null;
        Class<?> db=Class.forName(DB);
        BigDecimal subtotal=BigDecimal.ZERO;
        for(Object raw:rows){
            Object line=db.isInstance(raw)?call(raw,"b"):raw;
            if(!type(line,ITEM))return null;
            Object quantity=field(call(line,"d"),"quantity");
            if(!(quantity instanceof Number))return null;
            if(((Number)quantity).intValue()==0)continue;
            Object value=call(line,"r");
            if(!(value instanceof Number))return null;
            subtotal=CartValuePolicy.line(subtotal,((Number)value).doubleValue());
            if(subtotal==null)return null;
        }
        Object pref=Class.forName("com.google.android.gms.common.signatureverification.b").getMethod("I").invoke(null);
        Object account=pref.getClass().getMethod("d",String.class,String.class).invoke(pref,"cell","");
        if(!(account instanceof String)||((String)account).trim().isEmpty())return null;
        Class<?> helper=Class.forName("com.blinkit.commons.ui.utils.address.a");
        Object selected=helper.getMethod("a").invoke(null),loc=helper.getMethod("d").invoke(null);
        if(loc==null)return null;
        Object id=selected==null?Integer.valueOf(0):call(selected,"a");
        Object latitude=call(loc,"b"),longitude=call(loc,"d");
        if(!(id instanceof Number)||!(latitude instanceof Number)||!(longitude instanceof Number))return null;
        double lat=((Number)latitude).doubleValue(),lon=((Number)longitude).doubleValue();
        if(!Double.isFinite(lat)||!Double.isFinite(lon)||Math.abs(lat)>90||Math.abs(lon)>180||(lat==0&&lon==0))return null;
        StringBuilder key=new StringBuilder();
        part(key,(String)cartId);part(key,(String)account);part(key,basket);
        part(key,scalar(id));part(key,Double.toHexString(lat));part(key,Double.toHexString(lon));
        return new Key(hash(key.toString()),subtotal);
    }
    private static boolean route(Object params)throws Exception {
        if(!type(params,"com.blinkit.commons.core.models.ApiParams"))return false;
        Object method=call(params,"v"),url=call(params,"getUrl");
        if(!(method instanceof Enum<?>)||!(url instanceof String))return false;
        String name=((Enum<?>)method).name(),path=(String)url;
        // Scope to the exact observed native checkout route, not other cart actions.
        return name.equals("PATCH")&&(path.equals("v1/layout/cart/{cart_id}")||path.equals("/v1/layout/cart/{cart_id}"));
    }
    private static boolean simpleRequest(Object params)throws Exception{
        // Shared cart / deeplink parameters can refer to a different basket.
        // Only use an ordinary native checkout request for the active local cart.
        if(field(params,"body")!=null)return false;
        for(String fieldName:new String[]{"bodyParamsMap","queryParamsMap"}){
            Object value=field(params,fieldName);
            if(value==null)continue;
            if(!(value instanceof Map<?,?>))return false;
            Map<?,?> map=(Map<?,?>)value;
            if(!empty(map.get("shared_cart_id"))||!empty(map.get("deeplink_params")))return false;
        }
        return true;
    }
    public static void invalidate(){
        synchronized(LOCK){revision++;pending=null;latest=null;}
    }
    public static void mutation(Object action){
        if(action==null)return;
        String name=action.getClass().getName();
        if(name.equals(ACTIONS+"CartItemsUpdateAction$Add")||name.equals(ACTIONS+"CartItemsUpdateAction$Delete")||
            name.equals(ACTIONS+"CartStateAction$Reset")||name.equals(ACTIONS+"CartStateAction$ResetQuickCheckoutState")||
            name.equals(ACTIONS+"CartStateAction$UpdateCartSource"))invalidate();
    }
    public static void request(Object params){
        if(!RuntimePreferences.enabled("cart_value"))return;
        try{if(route(params)){invalidate();LiveCartValue.changed();}}
        catch(Exception|LinkageError ignored){}
    }
    public static void begin(Object params){
        if(!RuntimePreferences.enabled("cart_value")||params==null)return;
        try{
            if(!route(params))return;
            final long r;
            synchronized(LOCK){revision++;pending=null;latest=null;r=revision;}
            if(!simpleRequest(params))return;
            Key key=currentKey();
            if(key==null)return;
            synchronized(LOCK){if(revision==r)pending=new Pending(params,key,r,SystemClock.elapsedRealtime());}
        }catch(Exception|LinkageError ignored){}
    }
    public static void page(Object page,Object params){
        if(!RuntimePreferences.enabled("cart_value")||page==null)return;
        final Pending p;
        synchronized(LOCK){
            p=pending;
            if(p==null||p.request.get()!=params||revision!=p.revision)return;
            pending=null;
        }
        try{
            long now=SystemClock.elapsedRealtime();
            if(now<p.started||now-p.started>30000)return;
            if(!p.key.matches(currentKey()))return;
            CartBillPolicy.Bill bill=ParsedPricingShape.inspect(page).bill(now);
            if(bill==null)return;
            synchronized(LOCK){if(revision!=p.revision)return;latest=new Quote(p.key,bill,p.revision);}
            LiveCartValue.quoteChanged();
        }catch(Exception|LinkageError ignored){}
    }
    static boolean isCurrent(CartBillPolicy.Bill bill){
        Quote q=latest;
        return q!=null&&q.bill==bill&&CartBillPolicy.fresh(bill.captured,SystemClock.elapsedRealtime());
    }
    static CartBillPolicy.Bill current(BigDecimal subtotal){
        Quote q=latest;
        if(q==null||subtotal==null)return null;
        try{
            if(CartBillPolicy.fresh(q.bill.captured,SystemClock.elapsedRealtime())&&
                q.key.subtotal.compareTo(subtotal)==0&&q.key.matches(currentKey())&&latest==q)return q.bill;
        }catch(Exception|LinkageError ignored){}
        synchronized(LOCK){if(latest==q)latest=null;}
        return null;
    }
    static void attachDetails(View pill){
        if(pill==null||!pill.isClickable()||pill.isLongClickable())return;
        pill.setOnLongClickListener(v->LiveCartValue.showBill(v.getContext()));
    }
    static boolean show(Context context,BigDecimal subtotal,CartBillPolicy.Bill bill){
        Context c=context;
        for(int i=0;i<8&&c instanceof ContextWrapper&&!(c instanceof Activity);i++)c=((ContextWrapper)c).getBaseContext();
        if(!(c instanceof Activity))return false;
        Activity a=(Activity)c;
        if(a.isFinishing()||a.isDestroyed())return false;
        StringBuilder b=new StringBuilder();
        if(subtotal!=null)b.append("Items subtotal: ").append(CartBillPolicy.currency(subtotal)).append("\n\n");
        if(bill==null)b.append("No recent matching checkout bill. Open the normal checkout to refresh Blinkit's actual charges. No automatic price request is available.");
        else{
            b.append("Last checkout total: ").append(CartBillPolicy.currency(bill.total)).append("\n\n");
            for(CartBillPolicy.Row row:bill.rows)b.append(row.title).append(": ").append(row.value).append("\n");
            b.append("\nThese are the last received native bill lines. Fees and discounts may change before payment.");
        }
        new AlertDialog.Builder(a).setTitle("Cart bill details").setMessage(b.toString()).setPositiveButton("Close",null).show();
        return true;
    }
}
