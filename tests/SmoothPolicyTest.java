package dev.vtsal.blinkit.extension;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;

public final class SmoothPolicyTest {
    private static int checks;
    private static void eq(Object got,Object want,String what){
        checks++;
        if(!Objects.equals(got,want))throw new AssertionError(what+": want <"+want+"> got <"+got+">");
    }
    /** Blinkit's own rules: left, top and bottom, or nothing at all when any part cannot be read. */
    private static List<Integer> stock(String text){
        try{
            List<Integer> all=new ArrayList<>();
            for(String part:text.split(",",-1))all.add(Integer.parseInt(part));
            return Arrays.asList(all.get(0),all.get(1),all.get(3));
        }catch(RuntimeException invalid){return null;}
    }
    private static List<Integer> cached(String text){
        Integer[] sides=SmoothPolicy.sides(text);
        return sides==null?null:Arrays.asList(sides[0],sides[1],sides[3]);
    }
    private static void same(String text){eq(cached(text),stock(text),"sides of \""+text+"\"");}
    public static void main(String[] args){
        for(String on:new String[]{"is_pause_animation_on_scroll_enabled","is_draw_optimisations_enabled","is_markdown_cache_enabled"})
            eq(SmoothPolicy.flag(on),true,on);
        for(String off:new String[]{"is_leak_detector_enabled","is_app_exit_info_monitoring_enabled"})eq(SmoothPolicy.flag(off),false,off);
        // Every other switch keeps the answer of Blinkit's server.
        for(String other:new String[]{null,"","is_cart_enabled","is_payment_enabled","IS_MARKDOWN_CACHE_ENABLED","is_markdown_cache_enabled "})
            eq(SmoothPolicy.flag(other),null,"switch "+other);

        for(String text:new String[]{null,"","0","1,2","1,2,3","1,2,3,4","12,0,12,8","1,2,3,4,5","-4,0,+4,2","1,2,3,",",,,","1, 2,3,4",
            " 1,2,3,4","1.5,2,3,4","a,2,3,4","1,2,3,4,x","1,2,3,4,","2147483647,0,0,-2147483648","2147483648,0,0,0","१,२,३,४","1;2;3;4","1,2,x,4"})same(text);
        eq(cached("12,6,10,8"),Arrays.asList(12,6,8),"order of the sides");
        Random random=new Random(7);String letters="0123456789,,,,-+ .x";
        for(int i=0;i<20000;i++){
            StringBuilder text=new StringBuilder();
            for(int n=random.nextInt(14);n>0;n--)text.append(letters.charAt(random.nextInt(letters.length())));
            same(text.toString());
        }
        for(int i=0;i<2000;i++)same(random.nextInt(99)+","+random.nextInt(99)+","+random.nextInt(99)+","+random.nextInt(99));
        System.out.println("SmoothPolicyTest passed ("+checks+" checks)");
    }
}
