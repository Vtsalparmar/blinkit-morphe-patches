package dev.vtsal.blinkitlit.extension;

/** Decide when a saved startup page may replace Home. */
final class StartupPolicy {
    static final String[] LABELS={"Home","Order Again / orders","Categories"};
    private StartupPolicy(){}
    /** Unknown saved values fall back to Home. */
    static int page(int saved){return saved>0&&saved<LABELS.length?saved:0;}
    /** Only a plain launcher start. Links, shortcuts and notifications keep their own destination. */
    static boolean plainLaunch(String action,boolean launcher,boolean hasData,Iterable<String> extras){
        if(!"android.intent.action.MAIN".equals(action)||!launcher||hasData)return false;
        for(String key:extras){
            if(key==null)continue;
            String k=key.toLowerCase(java.util.Locale.ROOT);
            if(k.startsWith("google.")||k.startsWith("gcm.")||k.contains("deeplink")||k.contains("deep_link")||
                k.contains("notification")||k.contains("push")||k.contains("url"))return false;
        }
        return true;
    }
}
