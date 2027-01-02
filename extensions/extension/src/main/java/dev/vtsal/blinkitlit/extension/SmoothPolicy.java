package dev.vtsal.blinkitlit.extension;

import java.util.HashMap;
import java.util.Map;

/** Speed switches that Blinkit ships but decides from its server. Any other switch keeps Blinkit's answer. */
final class SmoothPolicy {
    private static final Map<String,Boolean> FLAGS=new HashMap<>();
    static {
        FLAGS.put("is_pause_animation_on_scroll_enabled",true);
        FLAGS.put("is_draw_optimisations_enabled",true);
        FLAGS.put("is_markdown_cache_enabled",true);
        // Searching the memory for leaks and reading the last exit report are only useful to Blinkit's developers.
        FLAGS.put("is_leak_detector_enabled",false);
        FLAGS.put("is_app_exit_info_monitoring_enabled",false);
    }
    private SmoothPolicy(){}
    static Boolean flag(String key){return FLAGS.get(key);}
    /** Same rules as Blinkit: every part must be a whole number and at least four are needed. */
    static Integer[] sides(String text){
        if(text==null)return null;
        String[] parts=text.split(",",-1);
        if(parts.length<4)return null;
        Integer[] out=new Integer[parts.length];
        try{for(int i=0;i<parts.length;i++)out[i]=Integer.valueOf(parts[i]);}
        catch(NumberFormatException invalid){return null;}
        return out;
    }
}
