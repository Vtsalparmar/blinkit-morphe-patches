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
import java.util.concurrent.atomic.AtomicReference;

/** Observe genuine native checkout quotes. No new requests, cart writes,
 * synthetic charges, payment actions, persistent storage or private logs. */
final class NativeCartBill {
    private static final String RESPONSE="com.blinkit.quickdelivery.ui.pagetransformer.transformers.cart.models.CartResponse";
    private static final String PRODUCT="com.blinkit.commons.ui.models.product.Product";
    private static final String ITEM="com.blinkit.commons.core.cart.models.CartItemData";
    private static final String DB="com.blinkit.quickdelivery.service.database.cart.b0";
    private static final String WIDGET="com.blinkit.quickdelivery.ui.widgets.common.models.WidgetModel";
    private static final String BILL_ROW="com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BillDetailItemData";
    private static final String BILL_GROUP="com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BType118Data";
    private static final String ACTIONS="com.blinkit.quickdelivery.service.store.cart.actions.";
    private static final AtomicReference<Quote> QUOTE=new AtomicReference<>();
    private NativeCartBill(){}
    private static final class Quote {
        final String cartId,basket,context;
        final WeakReference<Object> cartData;
        final CartBillPolicy.Bill bill;
        volatile boolean matched;
        Quote(String cartId,String basket,String context,Object data,CartBillPolicy.Bill bill){
            this.cartId=cartId;this.basket=basket;this.context=context;cartData=new WeakReference<>(data);this.bill=bill;
        }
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
        return o==null||(o instanceof List&&((List<?>)o).isEmpty())||
            (o instanceof Map&&((Map<?,?>)o).isEmpty());
    }
    private static String basket(Object source,boolean products)throws Exception{
        if(!(source instanceof List)||((List<?>)source).size()>128)return null;
        Class<?> db=Class.forName(DB),product=Class.forName(PRODUCT);
        Method toItem=db.getMethod("b");
        Method toDb=products?Class.forName("com.google.android.gms.maps.internal.d").getMethod("n0",product):null;
        List<String> keys=new ArrayList<>();
        for(Object raw:new ArrayList<>((List<?>)source)){
            if(products){
                if(!product.isInstance(raw))return null;
                raw=toDb.invoke(null,raw);
            }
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
    private static Object activeCart()throws ReflectiveOperationException{
        return Class.forName("com.blinkit.quickdelivery.base.cart.f").getMethod("q").invoke(null);
    }
    private static Object storedCartData()throws ReflectiveOperationException{
        Object store=Class.forName("com.google.android.gms.common.signatureverification.b").getMethod("z").invoke(null);
        Object map=field(store,"a");
        Object state=Class.forName("androidx.camera.camera2.impl.y").getMethod("y",Map.class).invoke(null,map);
        return call(state,"b");
    }
    private static boolean coordinate(double x,double y){
        return Double.isFinite(x)&&Double.isFinite(y)&&Math.abs(x)<=90&&Math.abs(y)<=180&&(x!=0||y!=0);
    }
    private static String context(Object cartData)throws Exception{
        Object pref=Class.forName("com.google.android.gms.common.signatureverification.b").getMethod("I").invoke(null);
        Object account=pref.getClass().getMethod("d",String.class,String.class).invoke(pref,"cell","");
        if(!(account instanceof String)||((String)account).trim().isEmpty())return null;
        Class<?> helper=Class.forName("com.blinkit.commons.ui.utils.address.a");
        Object selected=helper.getMethod("a").invoke(null),loc=helper.getMethod("d").invoke(null);
        Object quoted=call(cartData,"a");
        if(loc==null||quoted==null)return null;
        int id=selected==null?0:((Number)call(selected,"a")).intValue();
        int quotedId=((Number)call(quoted,"M")).intValue();
        double lat=((Number)call(loc,"b")).doubleValue(),lon=((Number)call(loc,"d")).doubleValue();
        double qLat=((Number)call(quoted,"U")).doubleValue(),qLon=((Number)call(quoted,"Z")).doubleValue();
        if(!coordinate(lat,lon)||!coordinate(qLat,qLon)||id!=quotedId||
            Math.abs(lat-qLat)>1e-6||Math.abs(lon-qLon)>1e-6)return null;
        StringBuilder b=new StringBuilder();
        part(b,(String)account);part(b,Integer.toString(id));
        part(b,Double.toHexString(lat));part(b,Double.toHexString(lon));
        return hash(b.toString());
    }
    private static String text(Object obj)throws ReflectiveOperationException{
        if(obj==null)return null;
        if(type(obj,"com.blinkit.commons.core.models.MarkdownTextData"))obj=field(obj,"textData");
        if(!type(obj,"com.zomato.ui.atomiclib.data.text.TextData"))return null;
        Object raw=field(obj,"text");
        if(!(raw instanceof String))return null;
        String s=((String)raw).replaceAll("[\\p{Cntrl}]"," ").trim();
        // Native formatted amount/label only. No HTML rendering or actions.
        return s.isEmpty()||s.length()>160?null:s;
    }
    private static void rows(Object node,List<CartBillPolicy.Row> out,int depth)throws ReflectiveOperationException{
        if(node==null||depth>6||out.size()>=64)return;
        if(node instanceof List){
            List<?> list=(List<?>)node;
            for(int i=0;i<Math.min(256,list.size())&&out.size()<64;i++)rows(list.get(i),out,depth+1);
        }else if(type(node,WIDGET)){
            rows(field(node,"data"),out,depth+1);
            rows(field(node,"objects"),out,depth+1);
        }else if(type(node,BILL_GROUP)){
            rows(field(node,"billComponents"),out,depth+1);
        }else if(type(node,BILL_ROW)){
            String left=text(field(node,"leftHeader"));
            if(left==null)left=text(field(node,"leftHeaderV2"));
            String right=text(field(node,"rightHeader"));
            if(left!=null&&right!=null)out.add(new CartBillPolicy.Row(left,right));
            // Do not sum or duplicate dropDownContainerList child breakdowns.
        }
    }
    static boolean capture(Object response){
        if(!type(response,RESPONSE))return false;
        try{
            if(Boolean.TRUE.equals(call(response,"V"))){QUOTE.set(null);return false;}
            Object state=call(response,"F");
            if(!(state instanceof Enum)||!("valid".equals(((Enum<?>)state).name())||
                "checkout_ready".equals(((Enum<?>)state).name()))){QUOTE.set(null);return false;}
            Object id=call(response,"w"),data=call(response,"v");
            BigDecimal total=CartBillPolicy.money(call(response,"s"));
            if(!(id instanceof String)||((String)id).isEmpty()||data==null||total==null){QUOTE.set(null);return false;}
            String context=context(data),basket=basket(call(data,"i"),true);
            if(context==null||basket==null){QUOTE.set(null);return false;}
            List<CartBillPolicy.Row> lines=new ArrayList<>();
            try{rows(call(response,"I"),lines,0);}catch(ReflectiveOperationException|RuntimeException ignored){lines.clear();}
            long now=SystemClock.elapsedRealtime();
            QUOTE.set(new Quote((String)id,basket,context,data,new CartBillPolicy.Bill(total,now,lines)));
            return true;
        }catch(Exception|LinkageError ignored){QUOTE.set(null);return false;}
    }
    static void invalidate(Object action){
        if(action==null)return;
        String name=action.getClass().getName();
        if(name.equals(ACTIONS+"CartItemsUpdateAction$Add")||name.equals(ACTIONS+"CartItemsUpdateAction$Delete")||
           name.equals(ACTIONS+"CartStateAction$Reset")||name.equals(ACTIONS+"CartStateAction$ResetQuickCheckoutState")||
           name.equals(ACTIONS+"CartStateAction$UpdateCartSource"))QUOTE.set(null);
    }
    static void clear(){QUOTE.set(null);}
    static CartBillPolicy.Bill current(Object localData){
        Quote q=QUOTE.get();
        if(q==null)return null;
        if(!CartBillPolicy.fresh(q.bill.captured,SystemClock.elapsedRealtime())){QUOTE.compareAndSet(q,null);return null;}
        try{
            Object cart=activeCart(),data=storedCartData();
            Object rows=localData==null?null:Class.forName("androidx.lifecycle.f0").getMethod("d").invoke(localData);
            boolean valid=data!=null&&data==q.cartData.get()&&cart!=null&&q.cartId.equals(call(cart,"a"))&&
                CartBillPolicy.matches(q.context,context(data))&&
                CartBillPolicy.matches(q.basket,basket(call(cart,"b"),false))&&
                CartBillPolicy.matches(q.basket,basket(rows,false));
            if(valid){q.matched=true;return QUOTE.get()==q?q.bill:null;}
            // A response can arrive before the stock state reducer finishes.
            // Once shown, never resurrect a quote after any context mismatch.
            if(q.matched)QUOTE.compareAndSet(q,null);
        }catch(Exception|LinkageError ignored){if(q.matched)QUOTE.compareAndSet(q,null);}
        return null;
    }
    static void attachDetails(View pill){
        // Do not replace a native long-click or attach to a nonclickable
        // wrapper, child label, checkout screen or global touch dispatcher.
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
        if(subtotal!=null)b.append("Current items subtotal: ").append(CartBillPolicy.currency(subtotal)).append("\n\n");
        if(bill==null){
            b.append("No recent confirmed bill for this cart. Charges are calculated by Blinkit at checkout; the item subtotal does not include them.");
        }else{
            b.append("Last confirmed bill: ").append(CartBillPolicy.currency(bill.total)).append("\n");
            b.append("Prices, fees and discounts can change before payment.\n");
            BigDecimal adjustment=bill.adjustment(subtotal);
            if(adjustment!=null)b.append("Net adjustment: ").append(CartBillPolicy.currency(adjustment)).append("\n");
            if(bill.rows.isEmpty())b.append("\nIndividual bill lines were not available in the native response.");
            else{
                b.append("\nAvailable bill lines:\n");
                for(CartBillPolicy.Row row:bill.rows)b.append(row.title).append(": ").append(row.value).append("\n");
            }
        }
        new AlertDialog.Builder(a).setTitle("Cart bill details").setMessage(b.toString()).setPositiveButton("Close",null).show();
        return true;
    }
}
