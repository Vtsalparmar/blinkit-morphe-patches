package dev.vtsal.blinkit.extension;

import java.util.concurrent.atomic.AtomicReference;

public final class MemberCacheTest {
    static class Base {private int hidden=1;protected String kept="base";public int value(){return hidden;}}
    static class Child extends Base {private int hidden=2;private Object nothing;}
    public static class Open {int reads;public int next(){return ++reads;}public void fail(){throw new IllegalStateException("native");}}
    private static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Child child=new Child();
        for(int pass=0;pass<2;pass++){ // second pass reads the cache
            check(MemberCache.declared(Child.class,"hidden").getInt(child)==2);
            check(MemberCache.inherited(Child.class,"hidden").getInt(child)==2);
            check(MemberCache.declared(Base.class,"hidden").getInt(child)==1);
            check("base".equals(MemberCache.inherited(Child.class,"kept").get(child)));
            // A declared lookup must not start seeing superclass fields.
            check(MemberCache.declared(Child.class,"kept")==null);
            check(MemberCache.inherited(Child.class,"missing")==null);
            check(MemberCache.inherited(Child.class,"nothing").get(child)==null);
        }
        Open first=new Open(),second=new Open();
        check((Integer)MemberCache.call(first,"next")==1&&(Integer)MemberCache.call(first,"next")==2);
        check((Integer)MemberCache.call(second,"next")==1); // never cache a value or receiver
        for(int pass=0;pass<2;pass++){
            try{MemberCache.call(first,"absent");check(false);}catch(NoSuchMethodException expected){}
            try{MemberCache.call(first,"fail");check(false);}
            catch(java.lang.reflect.InvocationTargetException e){check(e.getCause() instanceof IllegalStateException);}
        }
        AtomicReference<Throwable> failure=new AtomicReference<>();
        Thread[] threads=new Thread[8];
        for(int i=0;i<threads.length;i++){
            threads[i]=new Thread(()->{
                try{for(int n=0;n<2000;n++)check(MemberCache.inherited(Child.class,"hidden").getInt(child)==2&&MemberCache.inherited(Open.class,"none"+n%50)==null);}
                catch(Throwable e){failure.set(e);}
            });
            threads[i].start();
        }
        for(Thread t:threads)t.join();
        check(failure.get()==null);
        System.out.println("Reflection member cache lookup rules passed");
    }
}
