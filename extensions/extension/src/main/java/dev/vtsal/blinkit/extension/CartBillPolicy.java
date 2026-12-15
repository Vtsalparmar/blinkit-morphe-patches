package dev.vtsal.blinkit.extension;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Money display only. Blinkit's billTotal, not a guessed fee formula, is authoritative. */
public final class CartBillPolicy {
    public static final long MAX_AGE_MS=120000;
    private CartBillPolicy(){}
    public static BigDecimal money(Object value){
        if(!(value instanceof Number))return null;
        try{
            BigDecimal n=new BigDecimal(value.toString());
            if(n.signum()<0||n.compareTo(new BigDecimal("10000000"))>0)return null;
            return n.setScale(2,RoundingMode.HALF_UP);
        }catch(NumberFormatException ex){return null;}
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
