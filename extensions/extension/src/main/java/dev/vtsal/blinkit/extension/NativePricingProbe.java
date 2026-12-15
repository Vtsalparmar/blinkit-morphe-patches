package dev.vtsal.blinkit.extension;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.SystemClock;
import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

/** Opt-in, in-memory probe of existing native calls. Never sends a request,
 * retains a payload/amount/identifier, executes an action or changes cart state. */
public final class NativePricingProbe {
    private static final long WINDOW=180000L;
    private static volatile long until;
    private static int generation;
    private static final Map<String,Record> records=new LinkedHashMap<>();
    private static int checkoutBills,failures,renderedRows,renderedLabels,renderedAmounts,renderedPairs;
    private static final class Record {int entries,responses,pages,fields,numericTotals,labelFlags,composePages,legacyPages,unknownPages,parsedNodes,parsedLabels,parsedFields,parsedNumeric,currencyTexts,scanErrors,truncated,wrappers,billRows;}
    private static final class Shape {int flags,numeric,labels;}
    private NativePricingProbe(){}
    private static boolean active(){return SystemClock.elapsedRealtime()<until;}
    private static boolean enabled(){return active()&&RuntimePreferences.enabled("cart_value");}
    private static Object call(Object obj,String name)throws Exception{return obj.getClass().getMethod(name).invoke(obj);}
    private static Object field(Object obj,String name)throws Exception{
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    private static String route(Object params)throws Exception{
        if(params==null||!"com.blinkit.commons.core.models.ApiParams".equals(params.getClass().getName()))return "other";
        Object raw=call(params,"getUrl");
        return PricingContract.route(raw instanceof String?(String)raw:null);
    }
    private static String method(Object params)throws Exception{
        Object v=call(params,"v");
        return PricingContract.method(v instanceof Enum<?>?((Enum<?>)v).name():v==null?null:"unknown");
    }
    private static Record record(String key){
        Record row=records.get(key);
        if(row==null&&records.size()<32){row=new Record();records.put(key,row);}
        return row;
    }
    private static synchronized int epoch(){return generation;}
    private static synchronized void failure(int e){if(e==generation&&active())failures++;}
    public static void request(Object params){
        if(!enabled())return;
        int e=epoch();
        try{
            String path=route(params);
            if(!PricingContract.relevant(path))return;
            String key=method(params)+" "+path;
            synchronized(NativePricingProbe.class){
                if(e!=generation||!active())return;
                Record row=record(key);if(row!=null)row.entries++;
            }
        }catch(Exception|LinkageError ignored){failure(e);}
    }
    private static boolean number(Object value)throws Exception{
        if(value==null||!"com.google.gson.q".equals(value.getClass().getName()))return false;
        Object raw=field(value,"a");
        return raw instanceof Number&&Double.isFinite(((Number)raw).doubleValue());
    }
    private static final class Node {
        final Object value;final int depth;
        Node(Object v,int d){value=v;depth=d;}
    }
    private static Shape inspect(Object json)throws Exception{
        Shape shape=new Shape();
        ArrayDeque<Node> queue=new ArrayDeque<>();
        if(json!=null)queue.add(new Node(json,0));
        int budget=3072;
        while(!queue.isEmpty()&&budget-->0){
            Node n=queue.removeFirst();
            if(n.depth>16)continue;
            String type=n.value.getClass().getName();
            if("com.google.gson.p".equals(type)){
                Object map=field(n.value,"a");
                if(!(map instanceof Map))continue;
                int entries=0;
                for(Map.Entry<?,?> entry:((Map<?,?>)map).entrySet()){
                    if(++entries>96)break;
                    Object value=entry.getValue();
                    if(entry.getKey() instanceof String&&value!=null){
                        int flag=PricingContract.field((String)entry.getKey());
                        shape.flags|=flag;
                        if("text".equals(entry.getKey())||"title".equals(entry.getKey())||"label".equals(entry.getKey())){
                            if("com.google.gson.q".equals(value.getClass().getName())){
                                Object primitive=field(value,"a");
                                if(primitive instanceof String)shape.labels|=PricingContract.label((String)primitive);
                            }
                        }
                        if((flag&3)!=0&&number(value))shape.numeric|=flag;
                    }
                    if(value!=null&&queue.size()<3072)queue.addLast(new Node(value,n.depth+1));
                }
            }else if("com.google.gson.l".equals(type)){
                Object list=field(n.value,"a");
                if(!(list instanceof List))continue;
                int count=0;
                for(Object value:(List<?>)list){
                    if(++count>48)break;
                    if(value!=null&&queue.size()<3072)queue.addLast(new Node(value,n.depth+1));
                }
            }
        }
        return shape;
    }
    public static void response(Object json,Object params){
        if(!enabled())return;
        int e=epoch();
        try{
            String path=route(params);
            Shape shape=inspect(json);
            if(!PricingContract.relevant(path)&&shape.flags==0&&shape.labels==0)return;
            String key=method(params)+" "+path;
            synchronized(NativePricingProbe.class){
                if(e!=generation||!active())return;
                Record row=record(key);
                if(row!=null){row.responses++;row.fields|=shape.flags;row.numericTotals|=shape.numeric;row.labelFlags|=shape.labels;}
            }
        }catch(Exception|LinkageError ignored){failure(e);}
    }
    public static void page(Object response,Object params){
        if(!enabled()||response==null)return;
        int e=epoch();
        try{
            String path=route(params);
            if(!PricingContract.relevant(path))return;
            String key=method(params)+" "+path;
            ParsedPricingShape shape=ParsedPricingShape.inspect(response);
            synchronized(NativePricingProbe.class){
                if(e!=generation||!active())return;
                Record row=record(key);
                if(row!=null){
                    row.pages++;
                    if(shape.kind==2)row.composePages++;else if(shape.kind==1)row.legacyPages++;else row.unknownPages++;
                    row.wrappers+=shape.wrappers;row.billRows+=shape.billRows;
                    row.parsedNodes+=shape.visited;row.parsedLabels|=shape.labels;row.parsedFields|=shape.fields;
                    row.parsedNumeric|=shape.numeric;row.currencyTexts+=shape.currencyTexts;row.scanErrors+=shape.errors;
                    if(shape.truncated)row.truncated++;
                }
            }
        }catch(Exception|LinkageError ignored){failure(e);}
    }
    public static void checkout(Object response){
        if(!enabled())return;
        int e=epoch();
        try{
            if(response==null||!"com.blinkit.quickdelivery.ui.pagetransformer.transformers.cart.models.CartResponse".equals(response.getClass().getName()))return;
            Object amount=call(response,"s");
            if(amount instanceof Number&&Double.isFinite(((Number)amount).doubleValue())){
                synchronized(NativePricingProbe.class){if(e==generation&&active())checkoutBills++;}
            }
        }catch(Exception|LinkageError ignored){failure(e);}
    }
    // Observe the actual native bill row binding, independent of page wrappers.
    // No UI text or monetary value is retained; only fixed label/amount flags.
    private static String textData(Object value)throws Exception{
        if(value==null)return null;
        if("com.blinkit.commons.core.models.MarkdownTextData".equals(value.getClass().getName()))value=field(value,"textData");
        if(value==null||!"com.zomato.ui.atomiclib.data.text.TextData".equals(value.getClass().getName()))return null;
        Object raw=field(value,"text");return raw instanceof String?(String)raw:null;
    }
    public static void billRow(Object row){
        if(!enabled()||row==null||!"com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BillDetailItemData".equals(row.getClass().getName()))return;
        int e=epoch();
        try{
            int labels=PricingContract.label(textData(field(row,"leftHeader")));
            labels|=PricingContract.label(textData(field(row,"leftHeaderV2")));
            boolean amount=PricingContract.currencyText(textData(field(row,"rightHeader")));
            synchronized(NativePricingProbe.class){
                if(e!=generation||!active())return;
                renderedRows++;renderedLabels|=labels;
                if(amount){renderedAmounts++;renderedPairs|=labels;}
            }
        }catch(Exception|LinkageError ignored){failure(e);}
    }
    private static synchronized void start(){
        generation++;records.clear();checkoutBills=failures=renderedRows=renderedLabels=renderedAmounts=renderedPairs=0;until=SystemClock.elapsedRealtime()+WINDOW;
    }
    private static synchronized void stop(){generation++;until=0;}
    private static synchronized String report(){
        StringBuilder b=new StringBuilder("Discovery v4 · ").append(active()?"Recording: "+Math.max(0,(until-SystemClock.elapsedRealtime())/1000)+" seconds left":"Recording stopped");
        b.append("\nNative checkout bill responses: ").append(checkoutBills).append("\nProbe errors: ").append(failures)
            .append("\nRendered bill rows: ").append(renderedRows).append(" · currency values: ").append(renderedAmounts)
            .append("\nRendered labels: ").append(PricingContract.fields(renderedLabels))
            .append("\nRendered label + amount: ").append(PricingContract.fields(renderedPairs));
        for(Map.Entry<String,Record> entry:records.entrySet()){
            Record r=entry.getValue();
            b.append("\n\n").append(entry.getKey()).append("\nRepository entries: ").append(r.entries).append(" · raw callbacks: ").append(r.responses).append(" · parsed pages: ").append(r.pages)
                .append("\nFields: ").append(PricingContract.fields(r.fields)).append("\nNumeric totals: ").append(PricingContract.fields(r.numericTotals)).append("\nBill labels: ").append(PricingContract.fields(r.labelFlags))
                .append("\nParsed model: Compose ").append(r.composePages).append(" · legacy ").append(r.legacyPages).append(" · other ").append(r.unknownPages)
                .append("\nSnippet wrappers: ").append(r.wrappers).append(" · bill rows: ").append(r.billRows)
                .append("\nParsed nodes: ").append(r.parsedNodes).append(" · currency text: ").append(r.currencyTexts)
                .append("\nParsed bill labels: ").append(PricingContract.fields(r.parsedLabels))
                .append("\nParsed bill fields: ").append(PricingContract.fields(r.parsedFields))
                .append("\nParsed numeric totals: ").append(PricingContract.fields(r.parsedNumeric))
                .append("\nScan errors: ").append(r.scanErrors).append(" · truncated: ").append(r.truncated);
        }
        b.append("\n\nCounts are observations, not network-request counts or verified quotes. No amounts, account data or raw responses retained.");
        return b.toString();
    }
    static void show(Activity a){
        if(a==null||a.isFinishing()||a.isDestroyed())return;
        new AlertDialog.Builder(a).setTitle("Native pricing discovery")
            .setMessage("Start once. Add/remove products, take a shopping-only snapshot here, then close without resetting. Open Checkout once and return here to stop. No additional requests are sent.\n\n"+report())
            .setPositiveButton("Start / reset",(d,w)->start())
            .setNeutralButton("Stop",(d,w)->{stop();show(a);})
            .setNegativeButton("Close",null).show();
    }
}
