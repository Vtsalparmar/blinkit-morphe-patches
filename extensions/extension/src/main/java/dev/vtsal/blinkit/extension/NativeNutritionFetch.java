package dev.vtsal.blinkit.extension;

import android.os.Handler;
import android.os.Looper;
import java.lang.reflect.*;
import java.net.URI;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** One bounded read of the stock nutrition-sheet API supplied by the PDP.
 * No invented URL, POST, body, external host, token, or automatic UI action. */
final class NativeNutritionFetch {
    private static final String PARAM="com.blinkit.commons.core.models.ApiParams";
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final ThreadPoolExecutor IO=new ThreadPoolExecutor(1,1,30,TimeUnit.SECONDS,new ArrayBlockingQueue<>(1));
    interface Callback{void done(HealthScorePolicy.Result r,String status);}
    private static Class<?> type(String s)throws ClassNotFoundException{return Class.forName(s);}
    private static Object call(Object x,String n)throws ReflectiveOperationException{return x.getClass().getMethod(n).invoke(x);}
    private static boolean allowed(Object p)throws ReflectiveOperationException{
        if(p==null||!PARAM.equals(p.getClass().getName()))return false;
        Object v=call(p,"v");
        if(v!=null&&(!(v instanceof Enum)||!"GET".equals(((Enum<?>)v).name())))return false;
        if(call(p,"b")!=null)return false;
        Object body=HealthDetailsReader.get(p,"bodyParamsMap");
        if(body instanceof java.util.Map&&!((java.util.Map<?,?>)body).isEmpty())return false;
        Object raw=call(p,"getUrl");if(!(raw instanceof String))return false;
        try{
            String url=(String)raw;if(url.length()>2048||url.contains("\\")||url.startsWith("//"))return false;
            URI u=URI.create(url);String host=u.getHost(),scheme=u.getScheme();
            if(scheme!=null&&(!"https".equalsIgnoreCase(scheme)||host==null||!(host.equalsIgnoreCase("blinkit.com")||host.toLowerCase(Locale.ROOT).endsWith(".blinkit.com"))))return false;
            if(u.getUserInfo()!=null||u.getFragment()!=null)return false;
            String path=u.getPath();if(path==null||path.contains(".."))return false;
            path=path.toLowerCase(Locale.ROOT);
            return path.contains("nutri")||path.matches("/?v[0-9]+/layout(?:/.*)?");
        }catch(RuntimeException e){return false;}
    }
    static void fetch(Object params,Callback callback){
        AtomicBoolean finished=new AtomicBoolean();
        Runnable timeout=()->{if(finished.compareAndSet(false,true))callback.done(null,"Nutrition request timed out");};
        try{
            MAIN.postDelayed(timeout,12000);
            IO.execute(()->{
                HealthScorePolicy.Result r=null;String status="Native nutrition response not recognized";
                try{
                    if(!allowed(params))throw new IllegalArgumentException("Unsupported native route");
                    Class<?> param=type(PARAM);
                    Object prepared=type("com.blinkit.quickdelivery.common.helpers.e").getMethod("h",param).invoke(null,params);
                    prepared=type("com.blinkit.commonwidgetized.ui.utils.e").getMethod("e",param).invoke(null,prepared);
                    if(!allowed(prepared))throw new IllegalArgumentException();
                    final Object requestParams=prepared;
                    Class<?> transformer=type("com.google.firebase.heartbeatinfo.e");
                    Object t=transformer.getConstructor(byte.class).newInstance((byte)14);
                    Object repo=type("com.blinkit.commonwidgetized.ui.ui.repository.helper.b").getConstructor(Class.class,transformer).newInstance(type("com.blinkit.commonwidgetized.ui.repository.api.a"),t);
                    Class<?> fn=type("kotlin.jvm.functions.Function2");
                    Method request=type("com.blinkit.commonwidgetized.core.repository.m").getMethod("i",param,type("com.blinkit.commons.core.models.CacheParams"),boolean.class,type("kotlin.coroutines.e"));
                    Object op=Proxy.newProxyInstance(fn.getClassLoader(),new Class<?>[]{fn},(proxy,m,a)->{
                        switch(m.getName()){
                            case "hashCode":return System.identityHashCode(proxy);
                            case "equals":return a!=null&&a.length==1&&a[0]==proxy;
                            case "toString":return "CommunityNutritionRead";
                        }
                        if(!"G".equals(m.getName())||a==null||a.length!=2)throw new IllegalStateException();
                        try{return request.invoke(repo,requestParams,null,false,a[1]);}catch(InvocationTargetException e){throw e.getCause();}
                    });
                    Object response=type("kotlinx.coroutines.a0").getMethod("C",fn).invoke(null,op);
                    r=HealthDetailsReader.withIngredients(HealthDetailsReader.fromResponse(response),HealthDetailsReader.ingredients(response));
                    if(r!=null&&r.rated())status="Native nutrition 100 g table read";
                }catch(Exception|LinkageError e){status="Native nutrition read failed";}
                final HealthScorePolicy.Result result=r;final String message=status;
                MAIN.post(()->{MAIN.removeCallbacks(timeout);if(finished.compareAndSet(false,true))callback.done(result,message);});
            });
        }catch(Exception|LinkageError e){MAIN.removeCallbacks(timeout);if(finished.compareAndSet(false,true))callback.done(null,"Native nutrition read unavailable");}
    }
}
