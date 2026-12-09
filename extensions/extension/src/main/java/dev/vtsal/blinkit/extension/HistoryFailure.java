package dev.vtsal.blinkit.extension;

import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** A bounded diagnostic of exception classes and code locations only.
 * No exception messages, URLs, requests, account data or response content. */
public final class HistoryFailure {
    private HistoryFailure(){}
    public static String describe(Throwable error){
        if(error==null)return "Unknown";
        StringBuilder result=new StringBuilder();
        Set<Throwable> seen=Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current=error;
        for(int depth=0;current!=null&&depth<5&&seen.add(current);depth++){
            if(depth>0)result.append(" → ");
            result.append(safe(current.getClass().getName()));
            try{
                int count=0;
                for(StackTraceElement frame:current.getStackTrace()){
                    String cls=frame.getClassName();
                    if(!cls.startsWith("dev.vtsal.blinkit.")&&!cls.startsWith("com.blinkit.")&&
                       !cls.startsWith("kotlin.")&&!cls.startsWith("kotlinx.coroutines.")&&
                       !cls.startsWith("retrofit2.")&&!cls.startsWith("okhttp3.")&&!cls.startsWith("io.ktor."))continue;
                    result.append("\n  ").append(safe(cls)).append(".").append(safe(frame.getMethodName()));
                    if(++count>=3)break;
                }
                current=current instanceof InvocationTargetException?((InvocationTargetException)current).getTargetException():current.getCause();
            }catch(RuntimeException e){break;}
        }
        return result.toString();
    }
    private static String safe(String name){
        if(name==null||name.length()>180||!name.matches("[A-Za-z0-9_.$<>-]+"))return "Unknown";
        return name;
    }
}
