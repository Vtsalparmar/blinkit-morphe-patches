package dev.vtsal.blinkit.extension;

import java.util.Locale;
import java.util.Set;
import java.util.HashSet;
import java.util.Arrays;

/** Diagnostic route shapes only; never authorizes a request or declares a quote. */
public final class PricingContract {
    private static final Set<String> WORDS=new HashSet<>(Arrays.asList(
        "cart","carts","checkout","preview","modified","unmodified","layout","feed","app","information",
        "ruleset","rules","price","pricing","prices","quote","estimate","estimated","bill","billing","details",
        "summary","total","fees","fee","charges","charge","delivery","handling","small","surge","discount",
        "coupon","coupons","promo","promotions","validate","order","status","get","update","create","items",
        "item","cost","breakdown","config","data","meta","calculate","calculation","payable","refresh","fetch",
        "user","service","bottom","sheet","info","rule","set","payment","orders","view","product","products"));
    private static final Set<String> VERBS=new HashSet<>(Arrays.asList("GET","POST","PATCH","PUT","DELETE","HEAD","OPTIONS"));
    private PricingContract(){}
    public static String method(String name){return name==null?"native-default":VERBS.contains(name)?name:"other-method";}
    public static String route(String raw){
        if(raw==null||raw.length()>2048)return "other";
        // Drop origin, query, fragment and path parameters before recording.
        String s=raw.split("[?#]",2)[0];
        int scheme=s.indexOf("://");
        if(scheme>=0){int start=s.indexOf('/',scheme+3);s=start<0?"":s.substring(start);}
        StringBuilder out=new StringBuilder();
        int count=0;
        for(String piece:s.split("/")){
            if(piece.isEmpty())continue;
            if(++count>12)break;
            String token=piece.toLowerCase(Locale.ROOT);
            boolean safe=token.matches("v[0-9]{1,2}")||token.matches("[a-z_-]{1,48}");
            if(safe&&!token.matches("v[0-9]{1,2}")){
                for(String word:token.split("[_-]",-1))if(!WORDS.contains(word)){safe=false;break;}
            }
            out.append('/').append(safe?token:":param");
        }
        return out.length()==0?"other":out.toString();
    }
    public static boolean relevant(String route){
        return route.matches(".*(?:cart|checkout|pricing|price|quote|bill|fees|charges|ruleset|information).*");
    }
    public static int field(String key){
        switch(key){
            case "bill_total": case "billTotal": return 1;
            case "grand_total": case "grandTotal": case "payable_amount": case "payableAmount": return 2;
            case "bill_details": case "billDetails": return 4;
            case "delivery_charge": case "deliveryCharge": case "delivery_fee": return 8;
            case "handling_charge": case "handlingCharge": case "handling_fee": return 16;
            case "small_cart_charge": case "smallCartCharge": return 32;
            case "surge_charge": case "surgeCharge": return 64;
            default:return 0;
        }
    }
    // Fixed UI labels only. Never retain arbitrary native text or values.
    public static int label(String text){
        if(text==null||text.length()>64)return 0;
        switch(text.trim().toLowerCase(Locale.ROOT)){
            case "grand total": case "amount payable": case "total payable": return 2;
            case "bill details": return 4;
            case "delivery charge": case "delivery fee": return 8;
            case "handling charge": case "handling fee": return 16;
            case "small cart charge": case "small cart fee": return 32;
            case "surge charge": case "rain surge charge": case "high demand surge": return 64;
            default:return 0;
        }
    }
    public static boolean currencyText(String text){
        return text!=null&&text.length()<=48&&text.trim().matches("[-+]?\\s*(?:₹|Rs\\.?\\s*)\\s*[0-9][0-9,]*(?:\\.[0-9]{1,2})?");
    }
    public static String fields(int flags){
        String[] names={"bill total","grand/payable total","bill details","delivery fee","handling fee","small-cart fee","surge fee"};
        StringBuilder b=new StringBuilder();
        for(int i=0;i<names.length;i++)if((flags&(1<<i))!=0){if(b.length()>0)b.append(", ");b.append(names[i]);}
        return b.length()==0?"none observed":b.toString();
    }
}
