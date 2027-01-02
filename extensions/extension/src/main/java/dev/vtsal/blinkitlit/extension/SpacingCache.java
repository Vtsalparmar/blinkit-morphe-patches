package dev.vtsal.blinkitlit.extension;

import java.util.concurrent.ConcurrentHashMap;

/** Blinkit uses a handful of spacing texts for thousands of cards, so each one is read only once. */
public final class SpacingCache {
    private static final int LIMIT=256;
    private static final ConcurrentHashMap<String,Object> READY=new ConcurrentHashMap<>();
    private SpacingCache(){}
    public static Object get(String text){return text==null||!RuntimePreferences.smooth()?null:READY.get(text);}
    /** Null hands the text back to Blinkit, which reports what is wrong with it. */
    public static Integer[] sides(String text){return RuntimePreferences.smooth()?SmoothPolicy.sides(text):null;}
    public static void put(String text,Object sides){
        if(READY.size()>=LIMIT)READY.clear();
        READY.put(text,sides);
    }
}
