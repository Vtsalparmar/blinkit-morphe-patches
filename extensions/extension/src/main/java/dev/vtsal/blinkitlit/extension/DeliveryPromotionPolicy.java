package dev.vtsal.blinkitlit.extension;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;

/** Remove only a positively identified standalone tracking promotion. */
public final class DeliveryPromotionPolicy {
    private DeliveryPromotionPolicy(){}
    private static String normalize(String s){
        return s.toLowerCase(Locale.ROOT).replaceAll("[*_<>&!]", " ").replaceAll("\\s+"," ").trim();
    }
    static boolean voucher(String s){
        String n=normalize(s);
        return n.equals("your free zomato voucher is unlocked")||n.equals("free zomato voucher is unlocked")||
            n.equals("your free zomato voucher is unlocked!");
    }
    static boolean essential(String s){
        String n=normalize(s);
        return n.contains("delivery partner")||n.contains("delivery instructions")||n.contains("arriving in")||
            n.contains("packing your order")||n.contains("order is on the way")||n.contains("share current location")||
            n.contains("order details")||n.contains("contact support")||n.contains("order delivered")||
            n.contains("payment")||n.contains("order cancelled")||n.contains("refund");
    }
    private static final class Match {
        boolean voucher,essential;int remaining=180;
        final IdentityHashMap<Object,Boolean> seen=new IdentityHashMap<>();
        void read(Object o,int depth){
            if(o==null||o instanceof Number||o instanceof Boolean||o instanceof Enum||depth>7||remaining--<=0)return;
            if(o instanceof String){String s=(String)o;voucher|=voucher(s);essential|=essential(s);return;}
            if(seen.put(o,true)!=null)return;
            if(o instanceof List){for(Object child:(List<?>)o)read(child,depth+1);return;}
            String name=o.getClass().getName();
            if(name.endsWith(".MapData")||name.contains("CrystalMapSnippet")){essential=true;return;}
            if(!(name.startsWith("com.blinkit.commons.")||name.startsWith("com.zomato.ui.")||
                 name.startsWith("com.blinkit.quickdelivery.")||name.startsWith("com.blinkit.commonwidgetized.")))return;
            for(Class<?> c=o.getClass();c!=null&&c!=Object.class;c=c.getSuperclass()){
                for(Field f:c.getDeclaredFields()){
                    if(Modifier.isStatic(f.getModifiers())||f.isSynthetic())continue;
                    String key=f.getName().toLowerCase(Locale.ROOT);
                    if(key.contains("action")||key.contains("tracking")||key.contains("analytics")||
                        key.contains("image")||key.contains("color")||key.contains("icon")||key.contains("url"))continue;
                    try{f.setAccessible(true);Object value=f.get(o);
                        if(value instanceof String&&!key.matches(".*(text|title|subtitle|label|description|message|heading).*"))continue;
                        read(value,depth+1);
                    }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
                }
            }
        }
    }
    public static List<?> filter(List<?> source){
        ArrayList<Object> copy=null;
        for(int i=0;i<source.size();i++){
            Object row=source.get(i);
            Match m=new Match();m.read(row,0);
            if(m.voucher&&!m.essential&&m.remaining>0){
                if(copy==null)copy=new ArrayList<>(source.subList(0,i));
            }else if(copy!=null)copy.add(row);
        }
        return copy==null?source:copy;
    }
}
