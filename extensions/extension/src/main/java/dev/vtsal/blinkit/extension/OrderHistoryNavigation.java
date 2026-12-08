package dev.vtsal.blinkit.extension;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.view.Window;
import java.util.Map;

/** Reuse the exact authenticated route used by legacy Profile's Your orders action. */
public final class OrderHistoryNavigation {
    private static final String TAB="com.blinkit.quickdelivery.config.models.PrimaryConfigData$BottomNavBarData$TabData";
    private static final String ROUTE="grofers://widgetized/order_history?requires_login=true";
    private OrderHistoryNavigation(){}
    private static Activity activity(Context c){
        for(int i=0;i<8 && c!=null;i++){
            if(c instanceof Activity)return (Activity)c;
            if(!(c instanceof ContextWrapper))break;
            Context next=((ContextWrapper)c).getBaseContext();if(next==c)break;c=next;
        }
        return null;
    }
    private static boolean orderAgain(Object tab)throws ReflectiveOperationException{
        for(String method:new String[]{"u2","w2"}){
            Object state=tab.getClass().getMethod(method).invoke(tab);
            if(state==null)continue;
            Object title=state.getClass().getMethod("getTitle").invoke(state);
            if(title==null)continue;
            Object value=title.getClass().getMethod("d3").invoke(title);
            if(value instanceof String && "Order Again".equalsIgnoreCase(((String)value).trim()))return true;
        }
        return false;
    }
    public static boolean open(Context c,Object tab){
        if(tab==null||!TAB.equals(tab.getClass().getName()))return false;
        Activity a=activity(c);
        if(a==null||a.isFinishing()||a.isDestroyed()||!"com.blinkit.home.HomeActivity".equals(a.getClass().getName()))return false;
        try{
            if(!orderAgain(tab))return false;
            Class<?> router=Class.forName("com.blinkit.consumerapp.deeplink.a");
            Class<?> callback=Class.forName("com.blinkit.commons.ui.base.action.interfaces.e");
            Object handled=router.getMethod("b",Context.class,callback,String.class,Map.class,Map.class)
                .invoke(null,a,null,ROUTE,null,null);
            return Boolean.TRUE.equals(handled);
        }catch(ReflectiveOperationException | RuntimeException | LinkageError ignored){return false;}
    }
}
