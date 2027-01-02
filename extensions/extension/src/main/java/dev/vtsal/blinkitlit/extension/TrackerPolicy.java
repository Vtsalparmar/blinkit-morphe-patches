package dev.vtsal.blinkitlit.extension;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Tables of Blinkit's own event log that only record what was shown and how fast the app was.
 * Taps, sign-in state, errors, security and links stay, because Blinkit ties them to the account and orders. */
final class TrackerPolicy {
    private static final Set<String> VIEWS_AND_SPEED=new HashSet<>(Arrays.asList(
        "impression_events","product_image_shown_events",
        "app_metric_events","app_request_metrics","app_debug_events","dev_logging_events"));
    private TrackerPolicy(){}
    static boolean drop(String table){return VIEWS_AND_SPEED.contains(table);}
}
