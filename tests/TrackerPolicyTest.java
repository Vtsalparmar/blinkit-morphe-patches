package dev.vtsal.blinkit.extension;

public final class TrackerPolicyTest {
    private static int checks;
    private static void drop(String table,boolean want){
        checks++;
        if(TrackerPolicy.drop(table)!=want)throw new AssertionError(table+" should "+(want?"":"not ")+"be dropped");
    }
    public static void main(String[] args){
        // What was on screen and how fast the app was.
        for(String table:new String[]{"impression_events","product_image_shown_events","app_metric_events",
            "app_request_metrics","app_debug_events","dev_logging_events"})drop(table,true);
        // Taps, sign-in, support chat, links, errors and security belong to the account and its orders.
        for(String table:new String[]{"click_events","blinkit_identify_events","one_support_events","unified_chat_events",
            "zsearch_events_log","deeplink_events","app_error_metrics","app_ssl_pinning_metrics","app_backup_pending_events"})drop(table,false);
        // Only exact names count. Anything new or unknown stays.
        for(String table:new String[]{null,"","IMPRESSION_EVENTS"," impression_events","impression_events_v2","events","payment_events","order_events"})drop(table,false);
        System.out.println("TrackerPolicyTest passed ("+checks+" checks)");
    }
}
