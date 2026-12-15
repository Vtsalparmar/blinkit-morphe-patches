import dev.vtsal.blinkit.extension.CartBillPolicy;
import dev.vtsal.blinkit.extension.CartValuePolicy;
import java.math.BigDecimal;
import java.util.Arrays;
public final class CartBillPolicyTest {
    private static void eq(Object x,Object y){
        if(!java.util.Objects.equals(x,y))throw new AssertionError(x+" != "+y);
    }
    private static BigDecimal m(String x){return new BigDecimal(x);}
    public static void main(String[] args){
        CartBillPolicy.Bill b=new CartBillPolicy.Bill(m("129"),1000,Arrays.asList(
            new CartBillPolicy.Row("Delivery charge","₹35"),
            new CartBillPolicy.Row("Handling charge","₹11"),
            new CartBillPolicy.Row("Small cart charge","₹20")));
        eq(CartBillPolicy.label("1 item",m("63"),b),"1 item · ₹129 last bill");
        eq(CartBillPolicy.label("1 item · ₹129 last bill",m("63"),null),"1 item · ₹63 items");
        eq(CartBillPolicy.label("1 item · ₹63 items",m("63"),b),"1 item · ₹129 last bill");
        eq(CartBillPolicy.label("1 item · ₹129 last bill",null,null),"1 item");
        eq(CartValuePolicy.count("1 item · ₹129 last bill"),1);
        eq(CartValuePolicy.count("1 item · ₹63 items"),1);
        eq(CartValuePolicy.count("1 item · ₹129 fake"),-1);
        eq(CartBillPolicy.label("Checkout",m("63"),b),"Checkout");
        eq(b.adjustment(m("63")),m("66.00"));
        eq(b.rows.get(2).title,"Small cart charge");
        eq(CartBillPolicy.money(Float.valueOf(129.25f)),m("129.25"));
        eq(CartBillPolicy.money(Double.NaN),null);
        eq(CartBillPolicy.money(Double.POSITIVE_INFINITY),null);
        eq(CartBillPolicy.money(-1),null);
        eq(CartBillPolicy.money(null),null);
        eq(CartBillPolicy.money(0),m("0.00"));
        CartBillPolicy.Bill discounted=new CartBillPolicy.Bill(m("90"),1000,Arrays.asList(new CartBillPolicy.Row("Coupon","-₹10")));
        eq(discounted.adjustment(m("100")),m("-10.00"));
        eq(CartBillPolicy.label("2 items",m("100"),discounted),"2 items · ₹90 last bill");
        eq(CartBillPolicy.fresh(1000,1000),true);
        eq(CartBillPolicy.fresh(1000,120999),true);
        eq(CartBillPolicy.fresh(1000,121000),false);
        eq(CartBillPolicy.fresh(1000,999),false);
        eq(CartBillPolicy.matches("same-cart","same-cart"),true);
        eq(CartBillPolicy.matches("same-cart","changed-cart"),false);
        eq(CartBillPolicy.matches("old-address","new-address"),false);
        eq(CartBillPolicy.matches(null,null),false);
        System.out.println("26 cart bill money, label, expiry and context policy cases passed.");
    }
}
