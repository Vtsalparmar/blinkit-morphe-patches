package dev.vtsal.blinkit.extension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Money display only. Blinkit's billTotal, not a guessed fee formula, is authoritative. */
public final class CartBillPolicy {
    public static final long MAX_AGE_MS=90000;
    private CartBillPolicy(){}
    public static BigDecimal money(Object value){
        if(!(value instanceof Number))return null;
        try{
            BigDecimal n=new BigDecimal(value.toString());
            if(n.signum()<0||n.compareTo(new BigDecimal("10000000"))>0)return null;
            return n.setScale(2,RoundingMode.HALF_UP);
        }catch(NumberFormatException ex){return null;}
    }
    /** Parse only a complete, unambiguous native amount, not the last
     * number in a struck-out price or a promotional sentence. */
    public static BigDecimal payable(String raw){
        if(raw==null||raw.length()>48)return null;
        String s=raw.trim().replace('\u00a0',' ');
        if(!s.matches("₹\\s*(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{2})*,[0-9]{3})(?:\\.[0-9]{1,2})?"))return null;
        try{return money(new BigDecimal(s.substring(1).trim().replace(",","")));}
        catch(NumberFormatException ignored){return null;}
    }
    public static boolean totalLabel(String label){
        if(label==null)return false;
        String s=label.trim().toLowerCase(java.util.Locale.ROOT);
        return s.equals("grand total")||s.equals("amount payable")||s.equals("total payable");
    }
    public static String currency(BigDecimal value){
        if(value==null)return "Unavailable";
        return "₹"+value.setScale(2,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
    public static boolean fresh(long captured,long now){
        return captured>=0&&now>=captured&&now-captured<MAX_AGE_MS;
    }
    public static boolean matches(String expected,String actual){
        return expected!=null&&!expected.isEmpty()&&expected.equals(actual);
    }
    public static final class Row {
        public final String title,value;
        public Row(String title,String value){
            this.title=title;this.value=value;
        }
    }
    public static final class Bill {
        public final BigDecimal total;
        public final long captured;
        public final List<Row> rows;
        public Bill(BigDecimal total,long captured,List<Row> rows){
            this.total=total;this.captured=captured;
            this.rows=Collections.unmodifiableList(new ArrayList<>(rows));
        }
        public BigDecimal adjustment(BigDecimal subtotal){
            return subtotal==null||total==null?null:total.subtract(subtotal).setScale(2,RoundingMode.HALF_UP);
        }
    }
    public static String label(String original,BigDecimal subtotal,Bill bill){
        if(CartValuePolicy.count(original)<=0||subtotal==null)return CartValuePolicy.label(original,subtotal);
        String base=CartValuePolicy.stock(original);
        return base+" · "+(bill!=null?currency(bill.total)+" last bill":currency(subtotal)+" items");
    }
}
