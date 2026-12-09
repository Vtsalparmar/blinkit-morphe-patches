package dev.vtsal.blinkit.extension;
import java.net.URI;
import java.util.HashSet;
import java.util.Set;

/** Restrict all extra requests to the native read-only history route.
 * Never follow arbitrary redirects, action/deeplink payloads or other APIs. */
public final class HistorySyncPolicy {
    public static final int MAX_PAGES=200;
    public static final int MAX_ROWS=20000;
    private final Set<String> seen=new HashSet<>();
    public static boolean route(String raw){
        if(raw==null||raw.length()>8192)return false;
        try{
            URI u=new URI(raw);
            if(u.getFragment()!=null||u.getUserInfo()!=null)return false;
            String path=u.getRawPath();
            if("grofers".equals(u.getScheme())){
                return "widgetized".equals(u.getRawAuthority())&&"/order_history".equals(path);
            }
            if(u.getScheme()!=null||u.getRawAuthority()!=null)return false;
            return "v1/layout/order_history".equals(path)||"/v1/layout/order_history".equals(path)||
                   "v2/layout/order_history".equals(path)||"/v2/layout/order_history".equals(path);
        }catch(Exception e){return false;}
    }
    public static boolean method(String method){return "GET".equals(method)||"POST".equals(method);}
    public boolean accept(String fingerprint){return fingerprint!=null&&seen.size()<MAX_PAGES&&seen.add(fingerprint);}
}
