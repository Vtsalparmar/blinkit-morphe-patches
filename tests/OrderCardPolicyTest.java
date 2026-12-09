import dev.vtsal.blinkit.extension.OrderCardPolicy;
import dev.vtsal.blinkit.extension.SpendingLedger;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
public final class OrderCardPolicyTest{
    static void ok(boolean b){if(!b)throw new AssertionError();}
    static OrderCardPolicy.Evidence card(String...text){
        OrderCardPolicy.Evidence e=new OrderCardPolicy.Evidence();
        e.action("grofers://widgetized/order_details/123");
        for(String s:text)e.text(s);return e;
    }
    public static void main(String[] args){
        var a=card("Delivered in 8 mins","10 Nov 2025, 12:10 PM · ₹341");
        ok(a.row()!=null&&a.row().amount.compareTo(new BigDecimal("341"))==0&&a.row().date.equals(LocalDate.of(2025,11,10)));
        var b=card("Order delivered","Nov 10, 2025","Order total: INR 341.00","₹341");
        ok(b.row()!=null);
        ok(card("Delivered","10 Nov 2025","₹341","₹100").row()==null);
        ok(card("Delivered","10 Nov 2025","11 Nov 2025","₹341").row()==null);
        ok(card("Delivered","10 Nov","₹341").row()==null);
        ok(card("Delivered","10 Nov 2025","₹100 saved").row()==null);
        ok(card("Will be delivered","10 Nov 2025","₹341").row()==null);
        ok(card("Delivered","10 Nov 2025","₹341","Partially refunded").row()==null);
        ok(card("Delivered","Cancelled","10 Nov 2025","₹341").row()==null);
        var cancelled=card("Cancelled");
        ok(cancelled.row()!=null&&cancelled.row().amount==null);
        var c=card("Delivered on 10 Nov 2025","Total paid: ₹341");ok(c.row()!=null);
        c.id("456");ok(c.row()==null);
        ok(OrderCardPolicy.detailId("https://example.com/order_details/123")==null);
        ok(OrderCardPolicy.detailId("grofers://widgetized/order_details/0")==null);
        ok(OrderCardPolicy.detailId("grofers://widgetized/order_details/123/extra")==null);
        ok(OrderCardPolicy.detailId("grofers://widgetized/order_details/123?ref=test").equals("123"));
        var noId=new OrderCardPolicy.Evidence();noId.text("Delivered · 10 Nov 2025 · ₹341");ok(noId.row()==null);
        ok(!a.shape().contains("341")&&!a.shape().contains("123")&&!a.shape().contains("2025"));
        SpendingLedger ledger=new SpendingLedger();ledger.merge(Arrays.asList(a.row(),b.row()));ok(ledger.delivered().size()==1);
        ledger.merge(Arrays.asList(cancelled.row()));ok(ledger.delivered().isEmpty());
        System.out.println("20 scoped order-card identity, amount, status, date and ambiguity cases passed");
    }
}
