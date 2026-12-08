package dev.vtsal.blinkit.extension;

import android.app.Activity;
import java.util.Map;

/** Reuse the native authenticated model and fragment factory; never launch an activity. */
public final class OrderHistoryNavigation {
    private static final String CONTROLLER="com.blinkit.consumerapp.ui.bottomnavbar.i";
    private static final String TAB="com.blinkit.quickdelivery.config.models.PrimaryConfigData$BottomNavBarData$TabData";
    private static final String ROUTE="grofers://widgetized/order_history?requires_login=true";
    private static final String CW_MODEL="com.blinkit.commonwidgetized.ui.ui.view.activity.CwActivity$CwModel";
    private static final String COMPOSE_MODEL="com.blinkit.commonwidgetized.compose.screens.activity.ComposeCwActivity$ComposeCwActivityModel";
    private static final String CW_FRAGMENT="com.blinkit.commonwidgetized.ui.ui.view.fragment.CwFragment";
    private static final String COMPOSE_FRAGMENT="com.blinkit.commonwidgetized.compose.screens.fragment.ComposeCwFragment";
    private OrderHistoryNavigation(){}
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
    public static Object embedded(Object controller,Object tab,Object stock){
        if(stock==null||controller==null||tab==null||
            !CONTROLLER.equals(controller.getClass().getName())||!TAB.equals(tab.getClass().getName()))return stock;
        try{
            Object host=controller.getClass().getMethod("b").invoke(controller);
            if(!(host instanceof Activity))return stock;
            Activity a=(Activity)host;
            if(a.isFinishing()||a.isDestroyed()||!"com.blinkit.home.HomeActivity".equals(a.getClass().getName()))return stock;
            if(!orderAgain(tab))return stock;
            // Same existing account-presence predicate used by the login-required
            // model resolver. Never read, store, expose or modify the account value.
            Object signedIn=Class.forName("com.blinkit.commons.ui.ui.popup.d0")
                .getMethod("d",String.class,String.class).invoke(null,"cell","");
            if(!(signedIn instanceof Integer)||((Integer)signedIn)<=0)return stock;
            Object model=Class.forName("com.blinkit.consumerapp.deeplink.modelfetcher.a")
                .getMethod("b",String.class,Map.class,Map.class).invoke(null,ROUTE,null,null);
            if(model==null)return stock;
            String kind=model.getClass().getName();
            if(!CW_MODEL.equals(kind)&&!COMPOSE_MODEL.equals(kind))return stock;
            // Reject any unexpected model or layout, including a login model.
            Object params=model.getClass().getMethod("n").invoke(model);
            if(params==null)return stock;
            Object url=params.getClass().getMethod("getUrl").invoke(params);
            if(!"/v1/layout/order_history".equals(url)&&!"/v2/layout/order_history".equals(url)&&
                !"v1/layout/order_history".equals(url)&&!"v2/layout/order_history".equals(url))return stock;
            Class<?> transition=Class.forName("com.blinkit.commons.core.models.ScreenTransitionData");
            Object fragment=model.getClass().getMethod("N3",Boolean.class,transition).invoke(model,Boolean.FALSE,null);
            if(fragment==null)return stock;
            String name=fragment.getClass().getName();
            if(!CW_FRAGMENT.equals(name)&&!COMPOSE_FRAGMENT.equals(name))return stock;
            if(!Class.forName("androidx.fragment.app.Fragment").isInstance(fragment))return stock;
            return fragment;
        }catch(ReflectiveOperationException | RuntimeException | LinkageError ignored){return stock;}
    }
}
