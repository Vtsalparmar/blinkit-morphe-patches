package dev.vtsal.blinkitlit.extension;

import android.app.Application;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

/** Process-scoped opt-in with the app's own native and Compose appearance gates. */
public final class AmoledTheme {
    private static volatile boolean active;
    private static boolean initialized;
    private AmoledTheme(){}
    public static synchronized void install(Application app){
        if(initialized)return;
        RuntimePreferences.install(app);
        active=RuntimePreferences.amoledEnabled();
        initialized=true;
    }
    static boolean active(){return active;}
    private static boolean isDark(Object mode){return mode instanceof Enum && "DARK".equals(((Enum<?>)mode).name());}
    private static final class Native {
        static final Field mode=field("com.zomato.ui.atomiclib.utils.g","a");
    }
    private static Field field(String type,String name){
        try{return Class.forName(type).getField(name);}
        catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}
    }
    public static int nativeColor(int attr,int stock){
        if(!active || AmoledPalette.role(attr)==0 || !AmoledPalette.neutral(stock))return stock;
        try{
            return AmoledPalette.nativeColor(attr,stock,true,Native.mode!=null&&isDark(Native.mode.get(null)));
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return stock;}
    }
    private static final class Compose {
        static final Field resolver=field("com.blinkit.blink.config.compose.theme.context.a","b");
        static final Field mode=field("com.blinkit.blink.config.compose.color.resolver.a","b");
        static final Field path=field("com.blinkit.blink.config.core.color.spec.b","a");
        static final Field lightOpacity=field("com.blinkit.blink.config.core.color.spec.b","b");
        static final Field darkOpacity=field("com.blinkit.blink.config.core.color.spec.b","c");
        static final Object black=box(AmoledPalette.BLACK),surface=box(AmoledPalette.SURFACE),
            elevated=box(AmoledPalette.ELEVATED),high=box(AmoledPalette.HIGH);
        private static Object box(int argb){
            try{
                Constructor<?> ctor=Class.forName("androidx.compose.ui.graphics.u").getConstructor(long.class);
                return ctor.newInstance(AmoledPalette.packed(argb));
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}
        }
        static Object color(int argb){
            switch(argb){
                case AmoledPalette.BLACK:return black;
                case AmoledPalette.SURFACE:return surface;
                case AmoledPalette.ELEVATED:return elevated;
                case AmoledPalette.HIGH:return high;
                default:return null;
            }
        }
    }
    // Null is the explicit fail-open signal: the original resolver then runs unchanged.
    public static Object composeColor(Object context,Object spec){
        if(!active||context==null||spec==null||
            !spec.getClass().getName().equals("com.blinkit.blink.config.core.color.spec.b"))return null;
        try{
            if(Compose.path==null||Compose.resolver==null||Compose.mode==null||
                Compose.lightOpacity==null||Compose.darkOpacity==null)return null;
            int role=AmoledPalette.token((String)Compose.path.get(spec));
            if(role==0)return null;
            if(Compose.lightOpacity.get(spec)!=null||Compose.darkOpacity.get(spec)!=null)return null;
            Object resolver=Compose.resolver.get(context);
            if(resolver==null||!isDark(Compose.mode.get(resolver)))return null;
            return Compose.color(role);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){return null;}
    }
}
