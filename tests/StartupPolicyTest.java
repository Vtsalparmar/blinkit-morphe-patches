package dev.vtsal.blinkit.extension;

import java.util.Arrays;
import java.util.Collections;

public final class StartupPolicyTest {
    private static void check(boolean b){if(!b)throw new AssertionError();}
    private static boolean launch(String... extras){return StartupPolicy.plainLaunch("android.intent.action.MAIN",true,false,Arrays.asList(extras));}
    public static void main(String[] args){
        check(StartupPolicy.page(0)==0&&StartupPolicy.page(1)==1&&StartupPolicy.page(2)==2);
        check(StartupPolicy.page(-1)==0&&StartupPolicy.page(3)==0); // never Print or an unknown tab
        check(launch()&&launch("profile",null));
        check(!launch("google.message_id")&&!launch("gcm.n.e")&&!launch("DeepLink")&&!launch("push_payload")&&!launch("target_url"));
        check(!StartupPolicy.plainLaunch("android.intent.action.MAIN",true,true,Collections.<String>emptyList()));
        check(!StartupPolicy.plainLaunch("android.intent.action.MAIN",false,false,Collections.<String>emptyList()));
        check(!StartupPolicy.plainLaunch("android.intent.action.VIEW",true,false,Collections.<String>emptyList()));
        check(!StartupPolicy.plainLaunch(null,true,false,Collections.<String>emptyList()));
        System.out.println("Startup page launch and fallback policy passed");
    }
}
