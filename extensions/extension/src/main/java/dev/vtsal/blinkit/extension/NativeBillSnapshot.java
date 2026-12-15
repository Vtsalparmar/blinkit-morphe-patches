package dev.vtsal.blinkit.extension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Extract the typed, server-rendered checkout bill, never calculate fees. */
public final class NativeBillSnapshot {
    static final String ROW="com.blinkit.commons.ui.ui.snippets.typeCartBillItem.data.BillDetailItemData";
    public final BigDecimal total;
    public final List<Row> rows;
    public static final class Row {
        public final String label, value;
        Row(String label,String value){this.label=label;this.value=value;}
    }
    private NativeBillSnapshot(BigDecimal total,List<Row> rows){
        this.total=total;this.rows=Collections.unmodifiableList(new ArrayList<>(rows));
    }
    public static BigDecimal money(String value){
        if(value==null||value.length()>48)return null;
        String v=value.replace('\u00a0',' ').replace('\u202f',' ').trim();
        if(!v.matches("(?:₹|Rs\\.?)[ ]*(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{2,3})+)(?:\\.[0-9]{1,2})?"))return null;
        try{
            BigDecimal n=new BigDecimal(v.replaceFirst("^(?:₹|Rs\\.?)[ ]*","").replace(",",""));
            return n.signum()>=0&&n.compareTo(new BigDecimal("10000000"))<=0?n.stripTrailingZeros():null;
        }catch(NumberFormatException e){return null;}
    }
    static String label(String value){
        if(value==null||value.length()>120)return null;
        String s=value.trim().replaceAll("\\s+"," ");
        if(s.isEmpty()||s.matches(".*[0-9@].*"))return null;
        // Fixed label categories only; arbitrary user or address text cannot
        // become part of this in-memory bill snapshot.
        String lower=s.toLowerCase(Locale.ROOT);
        if(lower.equals("items total")||lower.equals("item total")||lower.equals("grand total")||
            lower.equals("amount payable")||lower.equals("total payable")||lower.equals("subtotal")||
            lower.equals("total savings")||lower.equals("tip")||lower.equals("delivery partner tip")||
            lower.matches("[a-z -]{1,80}(?:charge|charges|fee|fees|discount|discounts|tax|taxes)")||
            lower.equals("coupon discount")||lower.equals("gst"))return s;
        return null;
    }
    static boolean grand(String label){return label!=null&&(PricingContract.label(label)&2)!=0;}
    static String displayValue(String value){
        if(value==null||value.length()>64)return null;
        String s=value.replace('\u00a0',' ').replace('\u202f',' ').trim();
        if(money(s)!=null)return s;
        if(s.equalsIgnoreCase("free"))return "FREE";
        if(s.startsWith("-")&&money(s.substring(1).trim())!=null)return s;
        // A crossed-out price and a final price in the same field are
        // ambiguous without verified native styling. Do not choose one.
        return null;
    }
    static final class Builder{
        final Map<String,Row> rows=new LinkedHashMap<>();
        BigDecimal total;boolean ambiguous;
        void add(String left,String alternate,String right){
            String a=label(left),b=label(alternate);
            if(a!=null&&b!=null&&!a.equalsIgnoreCase(b)){if(grand(a)||grand(b))ambiguous=true;return;}
            String name=a!=null?a:b;
            if(name==null)return;
            String val=displayValue(right);
            if(grand(name)){
                BigDecimal n=money(right);
                if(n==null){ambiguous=true;return;}
                if(total!=null&&total.compareTo(n)!=0){ambiguous=true;return;}
                total=n;return;
            }
            // Preserve explicit unknown rather than treat unreadable fees as zero.
            String key=name.toLowerCase(Locale.ROOT);
            Row old=rows.get(key);
            String shown=val==null?"Not available":val;
            if(old!=null&&!old.value.equals(shown))shown="Not available";
            if(rows.size()<64||old!=null)rows.put(key,new Row(name,shown));
        }
        NativeBillSnapshot finish(){return ambiguous||total==null?null:new NativeBillSnapshot(total,new ArrayList<>(rows.values()));}
    }
    public static NativeBillSnapshot extract(Object page){
        Builder b=new Builder();
        ParsedPricingShape shape=ParsedPricingShape.inspect(page,row->{
            b.add(text(field(row,"leftHeader")),text(field(row,"leftHeaderV2")),text(field(row,"rightHeader")));
        });
        return shape.kind==1&&shape.errors==0&&!shape.truncated?b.finish():null;
    }
    private static Object field(Object o,String name)throws ReflectiveOperationException{
        if(o==null)return null;
        java.lang.reflect.Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    private static String text(Object o)throws ReflectiveOperationException{
        if(o==null)return null;
        if("com.blinkit.commons.core.models.MarkdownTextData".equals(o.getClass().getName()))o=field(o,"textData");
        if(o==null||!"com.zomato.ui.atomiclib.data.text.TextData".equals(o.getClass().getName()))return null;
        Object s=field(o,"text");return s instanceof String?(String)s:null;
    }
}
