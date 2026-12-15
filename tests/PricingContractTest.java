import dev.vtsal.blinkit.extension.PricingContract;
public final class PricingContractTest {
    static void eq(Object a,Object b){if(!java.util.Objects.equals(a,b))throw new AssertionError(a+" != "+b);}
    public static void main(String[] args){
        eq(PricingContract.route("v5/carts/{cart_id}"),"/v5/carts/:param");
        eq(PricingContract.route("https://example.invalid/v5/carts/secret123?token=private"),"/v5/carts/:param");
        eq(PricingContract.route("/v1/layout/cart_preview_unmodified"),"/v1/layout/cart_preview_unmodified");
        eq(PricingContract.route("/v1/layout/cart_pricing?address=secret"),"/v1/layout/cart_pricing");
        eq(PricingContract.route("/v5/cart/Some-Private-Name"),"/v5/cart/:param");
        eq(PricingContract.route("/v1/cart/abc%2Fdef"),"/v1/cart/:param");
        eq(PricingContract.route(null),"other");
        eq(PricingContract.relevant("/v1/layout/cart_pricing"),true);
        eq(PricingContract.relevant("/v1/layout/feed"),false);
        eq(PricingContract.method("PATCH"),"PATCH");
        eq(PricingContract.method(null),"native-default");
        eq(PricingContract.method("secret"),"other-method");
        eq(PricingContract.field("bill_total"),1);
        eq(PricingContract.field("delivery_fee"),8);
        eq(PricingContract.field("address"),0);
        eq(PricingContract.fields(3),"bill total, grand/payable total");
        eq(PricingContract.label("Grand total"),2);
        eq(PricingContract.label("Delivery charge"),8);
        eq(PricingContract.label("Small cart charge"),32);
        eq(PricingContract.label("₹129"),0);
        eq(PricingContract.label("Private address"),0);
        System.out.println("21 native pricing discovery privacy and contract checks passed.");
    }
}