package dev.vtsal.blinkitlit.extension;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/** Remember reflective lookups, including absent members, per runtime class.
 * Lookup rules match the direct Class calls. Values are never cached. */
final class MemberCache {
    private static final Object ABSENT=new Object();
    private static final ConcurrentHashMap<Class<?>,ConcurrentHashMap<String,Object>>
        DECLARED=new ConcurrentHashMap<>(),INHERITED=new ConcurrentHashMap<>(),METHODS=new ConcurrentHashMap<>();
    private MemberCache(){}
    private static ConcurrentHashMap<String,Object> members(ConcurrentHashMap<Class<?>,ConcurrentHashMap<String,Object>> cache,Class<?> type){
        ConcurrentHashMap<String,Object> found=cache.get(type);
        if(found!=null)return found;
        ConcurrentHashMap<String,Object> fresh=new ConcurrentHashMap<>();
        found=cache.putIfAbsent(type,fresh);
        return found!=null?found:fresh;
    }
    /** A field declared by exactly this class, or null. */
    static Field declared(Class<?> type,String name){
        ConcurrentHashMap<String,Object> known=members(DECLARED,type);
        Object member=known.get(name);
        if(member==null){
            try{Field f=type.getDeclaredField(name);f.setAccessible(true);member=f;}
            catch(NoSuchFieldException e){member=ABSENT;}
            known.put(name,member);
        }
        return member==ABSENT?null:(Field)member;
    }
    /** The nearest field of this name in the class hierarchy, or null. */
    static Field inherited(Class<?> type,String name){
        ConcurrentHashMap<String,Object> known=members(INHERITED,type);
        Object member=known.get(name);
        if(member==null){
            member=ABSENT;
            for(Class<?> c=type;c!=null;c=c.getSuperclass())try{
                Field f=c.getDeclaredField(name);f.setAccessible(true);member=f;break;
            }catch(NoSuchFieldException ignored){}
            known.put(name,member);
        }
        return member==ABSENT?null:(Field)member;
    }
    /** Invoke a public method without parameters. */
    static Object call(Object target,String name)throws ReflectiveOperationException{
        ConcurrentHashMap<String,Object> known=members(METHODS,target.getClass());
        Object member=known.get(name);
        if(member==null){
            try{member=target.getClass().getMethod(name);}
            catch(NoSuchMethodException e){member=ABSENT;}
            known.put(name,member);
        }
        if(member==ABSENT)throw new NoSuchMethodException(name);
        return ((Method)member).invoke(target);
    }
}
