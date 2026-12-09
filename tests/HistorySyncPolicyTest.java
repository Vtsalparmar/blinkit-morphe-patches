import dev.vtsal.blinkit.extension.HistorySyncPolicy;
public final class HistorySyncPolicyTest{
    static void ok(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        ok(HistorySyncPolicy.route("grofers://widgetized/order_history?requires_login=true"));
        ok(HistorySyncPolicy.route("/v2/layout/order_history?cursor=abc"));
        ok(HistorySyncPolicy.route("v1/layout/order_history"));
        ok(!HistorySyncPolicy.route("https://example.com/v1/layout/order_history"));
        ok(!HistorySyncPolicy.route("grofers://widgetized/checkout"));
        ok(!HistorySyncPolicy.route("/v1/layout/order_history/../checkout"));
        ok(!HistorySyncPolicy.route("//other/v1/layout/order_history"));
        ok(!HistorySyncPolicy.route("/v1/layout/order_history#other"));
        ok(HistorySyncPolicy.method("GET")&&HistorySyncPolicy.method("POST"));
        ok(!HistorySyncPolicy.method("PUT")&&!HistorySyncPolicy.method("PATCH"));
        HistorySyncPolicy p=new HistorySyncPolicy();
        ok(p.accept("page1"));ok(!p.accept("page1"));ok(!p.accept(null));
        for(int i=2;i<=HistorySyncPolicy.MAX_PAGES;i++)ok(p.accept("page"+i));
        ok(!p.accept("extra"));
        System.out.println("History route, request method, cursor loop and page-limit tests passed");
    }
}
